package ytslim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ytslim.AppVisibility
import ytslim.data.AppIcon
import ytslim.data.AppIcons
import ytslim.data.AppScope
import ytslim.data.AuthRepository
import ytslim.data.AuthRepository.SignInEvent
import ytslim.data.CaptionLanguage
import ytslim.data.ContentFilters
import ytslim.data.EndAction
import ytslim.data.Engine
import ytslim.data.ExploreRepository
import ytslim.data.ExternalLinks
import ytslim.data.FeedCache
import ytslim.data.FeedMerge
import ytslim.data.Channel
import ytslim.data.FeedRepository
import ytslim.data.FeedRules
import ytslim.data.SubscriptionVideos
import ytslim.data.LibraryRepository
import ytslim.data.ListCache
import ytslim.data.OwnPlaylist
import ytslim.data.PlayQueue
import ytslim.data.Playlist
import ytslim.data.PlaylistEditor
import ytslim.data.PlaylistEntryMove
import ytslim.data.PlaylistSubscriptions
import ytslim.data.SaveTarget
import ytslim.data.SavedVideos
import ytslim.data.Settings
import ytslim.data.SettingsRepository
import ytslim.data.Timed
import ytslim.data.Topic
import ytslim.data.TopicRules
import ytslim.data.User
import ytslim.data.Users
import ytslim.data.Video
import ytslim.data.VideoPage

@Immutable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    @Immutable
    data class Ready<T>(val data: T) : UiState<T>
    @Immutable
    data class Error(val reason: PageError) : UiState<Nothing>
}

/**
 * Uma lista que dá para recarregar sem tirar da tela o que já está nela: puxar para atualizar, no
 * celular e no tablet. Se a lista ainda não carregou, [refresh] é o mesmo que carregar de novo.
 */
interface Refreshable {
    val refreshing: StateFlow<Boolean>
    fun refresh()
}

internal fun Throwable.toMessage(): String = message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName

class SignInViewModel : ViewModel() {
    @Immutable
    sealed interface State {
        data object Requesting : State
        data class ShowCode(val code: String) : State
        data object SignedIn : State
        data class Error(val reason: PageError) : State
    }

    private val _state = MutableStateFlow<State>(State.Requesting)
    val state: StateFlow<State> = _state.asStateFlow()
    private var job: Job? = null

    /** As contas de antes do login: a que entrar a mais é o usuário novo ([Users.signedIn]). */
    private val before = Engine.signIn.accounts.orEmpty().toList()

    init {
        requestCode()
    }

    fun requestCode() {
        job?.cancel()
        _state.value = State.Requesting
        job = viewModelScope.launch {
            AuthRepository.signIn()
                .catch { _state.value = State.Error(it.pageError(PageError.SIGN_IN)) }
                .collect { event ->
                    when (event) {
                        is SignInEvent.Code -> _state.value = State.ShowCode(event.code)
                        SignInEvent.Done -> {
                            // Fora do viewModelScope: abrir o usuário novo refaz as telas (e limpa este ViewModel).
                            AppScope.launch {
                                Users.signedIn(before)
                                _state.value = State.SignedIn
                            }
                        }
                    }
                }
        }
    }
}

/**
 * Uma lista de vídeos na tela, com paginação.
 *
 * @param cached a lista guardada no aparelho ([ListCache]), na tela até a da conta chegar.
 * @param jumpToTop muda quando o conteúdo exige voltar ao começo (por exemplo, ao retirar as
 * fileiras antigas das Recomendações). A volta ao app é tratada à parte por [ListTop].
 */
@Immutable
data class VideoListContent(
    val videos: List<Video>,
    val hasMore: Boolean,
    val loadingMore: Boolean,
    val title: String? = null,
    val cached: Boolean = false,
    val jumpToTop: Int = 0,
)

/**
 * Feed de Inscrições: o feed dos canais mais os vídeos novos das playlists inscritas,
 * filtrado pelas regras (sem Shorts; lives só com o toggle).
 */
class FeedViewModel : ViewModel(), Refreshable {
    private sealed interface Raw {
        data object Loading : Raw
        data class Error(val reason: PageError) : Raw
        /**
         * [cached]: o feed guardado no aparelho ([FeedCache]), na tela até o novo chegar.
         */
        data class Loaded(
            val feed: List<Timed>,
            val lastPage: VideoPage,
            val loadingMore: Boolean,
            val cached: Boolean = false,
        ) : Raw
    }

    private data class FeedPrefs(val showLives: Boolean = false, val filters: ContentFilters = ContentFilters())

    private val raw = MutableStateFlow<Raw>(Raw.Loading)
    private val extras = MutableStateFlow<List<Timed>>(emptyList())
    private val selection = SubscriptionVideos()
    private val prefs = SettingsRepository.settings
        .map { FeedPrefs(it.showLives, it.filters) }
        .distinctUntilChanged { a, b ->
            a.showLives == b.showLives && a.filters.blocked == b.filters.blocked && a.filters.excluded == b.filters.excluded
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FeedPrefs())

    // Os filtros (canais bloqueados, tópicos) rodam fora da thread da tela, como nas Recomendações.
    val state: StateFlow<UiState<VideoListContent>> = combine(raw, extras, prefs, ::content)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    private fun content(raw: Raw, extras: List<Timed>, prefs: FeedPrefs): UiState<VideoListContent> = when (raw) {
        Raw.Loading -> UiState.Loading
        is Raw.Error -> UiState.Error(raw.reason)
        is Raw.Loaded -> {
            val complete = !raw.lastPage.hasMore && !raw.cached
            val videos = selection.shown(raw.feed, extras, prefs.showLives, prefs.filters, complete)
            UiState.Ready(VideoListContent(videos, raw.lastPage.hasMore, raw.loadingMore))
        }
    }

    private var loadJob: Job? = null
    private var extrasJob: Job? = null

    private val _refreshing = MutableStateFlow(false)
    override val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    init {
        // Abre com o feed guardado da última vez, se houver, e atualiza por trás.
        viewModelScope.launch {
            launch { FeedRepository.savedChannels() }
            FeedCache.read()?.let { saved ->
                extras.value = saved.extras
                raw.value = Raw.Loaded(saved.feed, VideoPage(emptyList(), null), loadingMore = false, cached = true)
            }
            load(quiet = raw.value is Raw.Loaded)
        }
        // Depois de um tempo fora (a TV desligada, outro app), as Inscrições se atualizam sozinhas e
        // voltam ao começo, com os vídeos novos (pedido do Johan, 2026-11-13: na TV só atualizava
        // fechando e abrindo o app). O que estava na tela fica até a lista nova chegar.
        viewModelScope.launch {
            AppVisibility.returns.collect { awayMs ->
                if (FeedRules.refreshesAfterAway(awayMs)) load(quiet = raw.value is Raw.Loaded, afterAway = true)
            }
        }
    }

    fun reload() = load(quiet = false)

    override fun refresh() = load(quiet = raw.value is Raw.Loaded)

    /**
     * @param afterAway tenta de novo se o Wi-Fi ainda não voltou. O [ListTop] já levou a aba
     * ao começo. Se a pessoa desceu durante a espera, a resposta não deve puxá-la de novo.
     */
    private fun load(quiet: Boolean, afterAway: Boolean = false) {
        loadJob?.cancel()
        extrasJob?.cancel()
        autoPages = 0
        _refreshing.value = quiet
        if (!quiet) raw.value = Raw.Loading
        loadJob = viewModelScope.launch {
            val result = subscriptions(retries = if (afterAway) FeedRules.AWAY_RETRIES else 0)
            ensureActive()
            raw.value = result.fold(
                { page ->
                    val feed = withContext(Dispatchers.Default) { FeedMerge.estimate(page.videos, System.currentTimeMillis()) }
                    AppScope.launch { FeedCache.saveFeed(feed) }
                    Raw.Loaded(feed, page, loadingMore = false)
                },
                // Sem rede, a lista que está na tela (a guardada, ou a de antes do puxar) fica.
                { if (quiet) raw.value else Raw.Error(it.pageError()) },
            )
            _refreshing.value = false
            fillScreen()
        }
        // As playlists inscritas chegam depois, sem segurar o feed dos canais.
        extrasJob = viewModelScope.launch {
            val channels = FeedRepository.subscribedChannelIds().orEmpty()
            ensureActive()
            runCatching { PlaylistSubscriptions.newVideos(channels) }.onSuccess { found ->
                ensureActive()
                extras.value = found
                AppScope.launch { FeedCache.saveExtras(found) }
            }
            // Com as inscrições lidas, a Explore lê em segundo plano o que os canais destacam.
            ensureActive()
            ExploreRepository.prepare()
        }
    }

    /** O feed dos canais; sem rede, tenta de novo [retries] vezes, esperando cada vez o dobro. */
    private suspend fun subscriptions(retries: Int): Result<VideoPage> {
        var attempt = 0
        while (true) {
            val result = runCatching { FeedRepository.subscriptions() }
            if (result.isSuccess || attempt >= retries) return result
            delay(FeedRules.RETRY_FIRST_MS shl attempt)
            attempt++
        }
    }

    fun loadMore() {
        val loaded = raw.value as? Raw.Loaded ?: return
        if (!loaded.lastPage.hasMore || loaded.loadingMore || _refreshing.value) return
        raw.value = loaded.copy(loadingMore = true)
        loadJob = viewModelScope.launch {
            val next = runCatching { LibraryRepository.more(loaded.lastPage) }.getOrNull()
            val feed = withContext(Dispatchers.Default) {
                val known = loaded.feed.mapTo(HashSet()) { it.video.id }
                val startAt = loaded.feed.lastOrNull()?.atMs ?: System.currentTimeMillis()
                val added = FeedMerge.estimate(next?.videos.orEmpty().filter { known.add(it.id) }, System.currentTimeMillis(), startAt)
                if (added.isEmpty()) loaded.feed else loaded.feed + added
            }
            raw.value = Raw.Loaded(feed, next ?: VideoPage(emptyList(), null), loadingMore = false)
            fillScreen()
        }
    }

    /** Se os filtros esvaziaram a página (ex.: muitos Shorts), busca mais sozinho. */
    private suspend fun fillScreen() {
        val loaded = raw.value as? Raw.Loaded ?: return
        if (!loaded.lastPage.hasMore || autoPages >= MAX_AUTO_PAGES) return
        val shown = withContext(Dispatchers.Default) {
            (content(loaded, extras.value, prefs.value) as? UiState.Ready)?.data?.videos?.size ?: 0
        }
        if (shown < MIN_ON_SCREEN) {
            autoPages++
            loadMore()
        }
    }

    private var autoPages = 0

    private companion object {
        const val MIN_ON_SCREEN = 12
        const val MAX_AUTO_PAGES = 5
    }
}

class PlaylistsViewModel : ViewModel(), Refreshable {
    private val _state = MutableStateFlow<UiState<List<Playlist>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Playlist>>> = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    override val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()
    private var job: Job? = null

    init {
        load(quiet = false, maxAgeMs = LibraryRepository.PLAYLISTS_MAX_AGE_MS)
    }

    fun reload() = load(quiet = false, maxAgeMs = 0)

    override fun refresh() = load(quiet = _state.value is UiState.Ready, maxAgeMs = 0)

    private fun load(quiet: Boolean, maxAgeMs: Long) {
        job?.cancel()
        _refreshing.value = quiet
        if (!quiet) _state.value = UiState.Loading
        job = viewModelScope.launch {
            _state.value = runCatching { LibraryRepository.playlists(maxAgeMs = maxAgeMs) }
                .fold({ UiState.Ready(it) }, { UiState.Error(it.pageError()) })
            _refreshing.value = false
        }
    }
}

/**
 * Lista paginada de vídeos (uma playlist, o Histórico). Com [cacheKey], a lista fica guardada no
 * aparelho ([ListCache]): abre na hora com ela, e a da conta chega por trás.
 */
@OptIn(FlowPreview::class)
open class VideoListViewModel(
    private val cacheKey: String?,
    private val firstPage: suspend () -> VideoPage,
) : ViewModel(), Refreshable {
    private val _state = MutableStateFlow<UiState<VideoListContent>>(UiState.Loading)
    val state: StateFlow<UiState<VideoListContent>> = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    override val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()
    private var lastPage: VideoPage? = null
    private var loadJob: Job? = null
    private var moreJob: Job? = null

    /** Vídeos tirados da tela que a conta ainda não tirou (dentro do prazo do Undo): não voltam ao recarregar. */
    private val removing = HashSet<String>()

    /** A última página carregada, para continuar a lista além do que está na tela. */
    protected val loadedPage: VideoPage? get() = lastPage

    /** Os vídeos na tela, ou null enquanto a lista não carregou. */
    protected val shown: VideoListContent? get() = (_state.value as? UiState.Ready)?.data

    init {
        reload()
        if (cacheKey != null) {
            // Guarda a lista um segundo depois da última mudança (página nova, vídeo movido ou tirado).
            viewModelScope.launch {
                state.mapNotNull { (it as? UiState.Ready)?.data?.takeUnless { content -> content.cached || content.loadingMore } }
                    .map { it.title to it.videos }
                    .distinctUntilChanged()
                    .debounce(1_000)
                    .collect { (title, videos) -> AppScope.launch { ListCache.save(cacheKey, title, videos) } }
            }
        }
    }

    fun reload() = load(quiet = false)

    override fun refresh() = load(quiet = _state.value is UiState.Ready)

    private fun load(quiet: Boolean) {
        loadJob?.cancel()
        moreJob?.cancel()
        _refreshing.value = quiet
        if (!quiet) _state.value = UiState.Loading
        loadJob = viewModelScope.launch {
            if (!quiet && cacheKey != null) {
                ListCache.read(cacheKey)?.let { saved ->
                    val videos = saved.videos.filterNot { it.id in removing }
                    _state.value = UiState.Ready(VideoListContent(videos, hasMore = false, loadingMore = false, title = saved.title, cached = true))
                    _refreshing.value = true
                }
            }
            val onScreen = _state.value
            _state.value = runCatching { firstPage() }.fold(
                { page ->
                    lastPage = page
                    val videos = page.videos.filterNot { it.id in removing }
                    UiState.Ready(VideoListContent(videos, page.hasMore, loadingMore = false, title = page.title))
                },
                // Sem rede, a lista que está na tela (a guardada, ou a de antes do puxar) fica.
                { if (onScreen is UiState.Ready) onScreen else UiState.Error(it.pageError()) },
            )
            _refreshing.value = false
        }
    }

    private fun setVideos(videos: List<Video>) {
        val current = shown ?: return
        _state.value = UiState.Ready(current.copy(videos = videos))
    }

    /**
     * Tira [video] da tela na hora e só manda [commit] para a conta depois de [Notices.UNDO_MS].
     * Devolve o "Undo": chamado a tempo, o vídeo volta ao mesmo lugar e a conta não muda. Se a
     * conta recusar, [onError] avisa e a lista volta a ser a da conta. Roda no [AppScope]: sair da
     * tela não cancela a mudança.
     */
    protected fun removeLater(video: Video, onError: (String) -> Unit, commit: suspend () -> Unit): () -> Unit {
        val videos = shown?.videos ?: return {}
        val index = videos.indexOfFirst { it.sameEntry(video) }
        if (index < 0) return {}
        removing += video.id
        setVideos(videos.filterIndexed { i, _ -> i != index })
        val edit = PendingEdit(AppScope, Notices.UNDO_MS) {
            val result = runCatching { commit() }
            removing -= video.id
            result.onFailure {
                onError(it.toMessage())
                refresh()
            }
        }
        return undo@{
            if (!edit.undo()) return@undo
            removing -= video.id
            val now = shown?.videos ?: return@undo
            if (now.none { it.sameEntry(video) }) setVideos(ListEdits.putBack(now, video, index))
        }
    }

    /** Leva o vídeo da posição [from] para [to], só na tela. */
    protected fun moveShown(from: Int, to: Int) {
        val videos = shown?.videos ?: return
        setVideos(ListEdits.moved(videos, from, to))
    }

    /** Carrega a próxima página e espera. true se carregou (ou se não havia mais). */
    protected suspend fun loadNext(): Boolean {
        moreJob?.join()
        val page = lastPage ?: return false
        if (!page.hasMore) return true
        val next = runCatching { LibraryRepository.more(page) }.getOrElse { return false }
        append(next)
        return true
    }

    fun loadMore() {
        val current = shown ?: return
        val page = lastPage ?: return
        if (!page.hasMore || moreJob?.isActive == true || _refreshing.value) return
        _state.value = UiState.Ready(current.copy(loadingMore = true))
        moreJob = viewModelScope.launch {
            append(runCatching { LibraryRepository.more(page) }.getOrNull() ?: VideoPage(emptyList(), null))
        }
    }

    /** Junta [next] ao que está na tela agora (que pode ter mudado enquanto a página carregava). */
    private fun append(next: VideoPage) {
        lastPage = next
        val current = shown ?: return
        val known = current.videos.mapTo(HashSet()) { it.id }
        val added = next.videos.filter { it.id !in removing && known.add(it.id) }
        _state.value = UiState.Ready(current.copy(videos = current.videos + added, hasMore = next.hasMore, loadingMore = false))
    }
}

/** O mesmo item da lista (um vídeo pode aparecer duas vezes numa playlist). */
private fun Video.sameEntry(other: Video) = id == other.id && playlistIndex == other.playlistIndex

/** O botão de inscrição, na playlist e no canal: escondido até saber (ou quando não se aplica). */
@Immutable
sealed interface Subscription {
    data object Hidden : Subscription
    @Immutable
    data class Shown(val subscribed: Boolean, val busy: Boolean = false, val error: String? = null) : Subscription
}

/**
 * Página de uma playlist: os vídeos; se for de outro canal, o botão de inscrição; se for do
 * usuário (inclui Assistir mais tarde), tirar vídeos e mudar a ordem.
 */
class PlaylistViewModel(private val playlist: Playlist) : VideoListViewModel(
    playlist.playlistId?.let { "playlist-$it" },
    { LibraryRepository.playlistVideos(playlist) },
) {
    val playlistId: String? get() = playlist.playlistId

    /** Abrir [video] daqui começa a sequência: os vídeos seguintes da playlist tocam depois dele. */
    fun queueFrom(video: Video) {
        val videos = shown?.videos
        if (videos == null) PlayQueue.clear() else PlayQueue.start(videos, video.id, loadedPage)
    }

    private val _subscription = MutableStateFlow<Subscription>(Subscription.Hidden)
    val subscription: StateFlow<Subscription> = _subscription.asStateFlow()

    private val _editable = MutableStateFlow(false)
    /** Playlist do próprio usuário (inclui Watch later): dá para tirar vídeos dela e mudar a ordem. */
    val editable: StateFlow<Boolean> = _editable.asStateFlow()

    /** O vídeo sendo arrastado e quem vinha logo depois dele antes de arrastar. */
    private var dragged: Video? = null
    private var successorBefore: String? = null

    init {
        viewModelScope.launch {
            val own = PlaylistSubscriptions.ownPlaylistIds()
            if (own != null && playlist.playlistId in own) _editable.value = true
            _subscription.value = when (val status = PlaylistSubscriptions.status(playlist.playlistId, own)) {
                PlaylistSubscriptions.Status.NotApplicable -> Subscription.Hidden
                is PlaylistSubscriptions.Status.Foreign -> Subscription.Shown(status.subscribed)
            }
        }
    }

    /**
     * Tira [video] da playlist: some da tela na hora, e a conta muda quando o prazo do Undo passa
     * (devolve o Undo). Na playlist do botão Save, passa pelo [SavedVideos] (para o marcador dos
     * cards acompanhar). Se a conta não mudar, [onError] avisa e a lista volta a ser a da conta.
     */
    fun remove(video: Video, onError: (String) -> Unit): () -> Unit {
        val id = playlist.playlistId ?: return {}
        if (!_editable.value) return {}
        return removeLater(video, onError) {
            if (id == SavedVideos.target.value.playlistId) {
                SavedVideos.toggle(video.id, current = true) { error ->
                    onError(error.toMessage())
                    refresh()
                }
            } else {
                PlaylistEditor.setSaved(video.id, id, saved = false)
            }
        }
    }

    /**
     * Arrastando: leva o vídeo da posição [from] para [to], só na tela. A conta muda ao soltar
     * ([drop]), com um movimento só, sem precisar da playlist inteira (pedido do Johan, 2026-11-03).
     */
    fun move(from: Int, to: Int) {
        if (!_editable.value) return
        // A lista guardada pode estar velha: mover espera a da conta chegar (um instante).
        val videos = shown?.takeUnless { it.cached }?.videos ?: return
        if (from !in videos.indices || to !in videos.indices || from == to) return
        val video = videos[from]
        if (dragged?.sameEntry(video) != true) {
            dragged = video
            successorBefore = videos.getOrNull(from + 1)?.id
        }
        moveShown(from, to)
    }

    /** Na TV a prévia só chega ao ViewModel quando a pessoa confirma com OK. */
    internal fun moveInGrid(from: Int, to: Int, onError: (String) -> Unit) {
        val id = playlist.playlistId ?: return
        val content = shown?.takeIf { !it.cached && _editable.value } ?: return
        if (from !in content.videos.indices || to !in content.videos.indices || from == to) return
        val repeated = PlaylistEntryMove.ifRepeated(content.videos, from, to, content.hasMore)
        if (repeated == null) {
            move(from, to)
            drop(onError)
        } else {
            moveShown(from, to)
            edit(onError) { PlaylistEditor.moveEntry(id, repeated) }
        }
    }

    /**
     * Soltou o vídeo arrastado: a posição nova vai para a conta ("pôr antes de" quem ficou logo
     * depois dele). Os movimentos vão um por vez, na ordem em que foram feitos.
     */
    fun drop(onError: (String) -> Unit) {
        val video = dragged ?: return
        dragged = null
        val id = playlist.playlistId ?: return
        val content = shown ?: return
        val index = content.videos.indexOfFirst { it.sameEntry(video) }
        if (index < 0) return
        // Solto no fim do que já carregou: quem vem depois está na próxima página.
        val atLoadedEnd = index == content.videos.lastIndex && content.hasMore
        val successor = content.videos.getOrNull(index + 1)?.id
        if (!atLoadedEnd && successor == successorBefore) return
        send(id, video, onError) {
            if (!atLoadedEnd) {
                successor
            } else {
                check(loadNext()) { "couldn't load the rest of the playlist" }
                val videos = shown?.videos.orEmpty()
                videos.getOrNull(videos.indexOfFirst { it.sameEntry(video) } + 1)?.id
            }
        }
    }

    /**
     * Leva [video] para o topo da playlist (pedido do Johan, 2026-11-03: sem rolar a lista toda
     * arrastando). O topo já está carregado, então é um movimento só. true se mudou algo.
     */
    fun moveToTop(video: Video, onError: (String) -> Unit): Boolean {
        val id = playlist.playlistId ?: return false
        if (!_editable.value) return false
        val videos = shown?.takeUnless { it.cached }?.videos ?: return false
        val index = videos.indexOfFirst { it.sameEntry(video) }
        if (index <= 0) return false
        val first = videos[0].id
        moveShown(index, 0)
        send(id, video, onError) { first }
        return true
    }

    /** Manda para a conta "pôr [video] antes de [successor]", depois dos movimentos anteriores. */
    private fun send(playlistId: String, video: Video, onError: (String) -> Unit, successor: suspend () -> String?) {
        edit(onError) { PlaylistEditor.move(playlistId, video.id, successor()) }
    }

    private fun edit(onError: (String) -> Unit, action: suspend () -> Unit) {
        AppScope.launch {
            edits.withLock {
                runCatching { action() }.onFailure {
                    onError(it.toMessage())
                    refresh()
                }
            }
        }
    }

    private companion object {
        /** Os movimentos (de qualquer playlist) vão para a conta um por vez, na ordem. */
        val edits = Mutex()
    }

    fun toggleSubscription(title: String?) {
        val current = _subscription.value as? Subscription.Shown ?: return
        if (current.busy) return
        val id = playlist.playlistId ?: return
        _subscription.value = current.copy(busy = true, error = null)
        viewModelScope.launch {
            val result = runCatching {
                if (current.subscribed) PlaylistSubscriptions.unsubscribe(id)
                else PlaylistSubscriptions.subscribe(playlist.copy(title = title?.takeIf { it.isNotBlank() } ?: playlist.title))
            }
            _subscription.value = result.fold(
                { Subscription.Shown(subscribed = !current.subscribed) },
                { current.copy(busy = false, error = it.toMessage()) },
            )
        }
    }
}

/**
 * Configurações: lives nas Inscrições, links externos, playlist do botão Save, tópicos e canais
 * bloqueados, ícone e conta. As playlists inscritas têm a tela delas ([SubscribedPlaylistsViewModel]).
 */
class SettingsViewModel : ViewModel() {
    val settings: StateFlow<Settings> = SettingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** O usuário aberto e as contas deste aparelho (o grupo Users, em cima). */
    val user: StateFlow<User?> = Users.current
    val accounts: StateFlow<List<User>> = Users.accounts

    /** Abre outro usuário (as telas são refeitas nele). */
    fun switchTo(user: User) {
        AppScope.launch { Users.switchTo(user) }
    }

    fun setShowLives(value: Boolean) {
        viewModelScope.launch { SettingsRepository.setShowLives(value) }
    }

    fun setExternalLinks(value: ExternalLinks) {
        viewModelScope.launch { SettingsRepository.setExternalLinks(value) }
    }

    fun setEndAction(value: EndAction) {
        viewModelScope.launch { SettingsRepository.setEndAction(value) }
    }

    fun setCaptionLanguage(value: CaptionLanguage) {
        viewModelScope.launch { SettingsRepository.setCaptionLanguage(value) }
    }

    /** As playlists do usuário, para escolher a do botão "Save". Carregadas ao abrir a escolha. */
    private val _ownPlaylists = MutableStateFlow<UiState<List<OwnPlaylist>>?>(null)
    val ownPlaylists: StateFlow<UiState<List<OwnPlaylist>>?> = _ownPlaylists.asStateFlow()

    fun loadOwnPlaylists() {
        if (_ownPlaylists.value is UiState.Loading || _ownPlaylists.value is UiState.Ready) return
        _ownPlaylists.value = UiState.Loading
        viewModelScope.launch {
            _ownPlaylists.value = runCatching { PlaylistEditor.ownPlaylists() }
                .fold({ UiState.Ready(it) }, { UiState.Error(it.pageError()) })
        }
    }

    fun setSaveTarget(playlist: OwnPlaylist) {
        // Fora do viewModelScope: o marcador dos cards precisa da nova playlist mesmo se a tela fechar.
        AppScope.launch {
            SettingsRepository.setSaveTarget(SaveTarget(playlist.id, playlist.title))
            SavedVideos.refresh()
        }
    }

    fun unblock(channelId: String) {
        viewModelScope.launch { SettingsRepository.unblock(channelId) }
    }

    private var iconChosen = false
    private val _appIcon = MutableStateFlow(AppIcon.DEFAULT)
    val appIcon: StateFlow<AppIcon> = _appIcon.asStateFlow()

    init {
        viewModelScope.launch {
            val current = withContext(Dispatchers.IO) { AppIcons.current() }
            if (!iconChosen) _appIcon.value = current
        }
    }

    fun setAppIcon(icon: AppIcon) {
        iconChosen = true
        if (icon == _appIcon.value) return
        _appIcon.value = icon
        viewModelScope.launch(Dispatchers.IO) { AppIcons.select(icon) }
    }

    /** Sai da conta do usuário aberto neste aparelho; o app abre na próxima conta, ou na tela de entrar. */
    fun signOut() {
        val user = Users.current.value ?: return
        AppScope.launch { Users.signOut(user) }
    }
}

/**
 * As playlists de outros canais inscritas na conta (1.0.9, pedido do Johan: numa tela só delas,
 * aberta pelos Ajustes, como os tópicos; até a 1.0.8 a lista ficava no meio dos Ajustes).
 */
/**
 * Os canais inscritos, em ordem alfabética (pedido do Johan, 2026-11-29). Abre na hora com a lista
 * guardada no aparelho e troca pela da conta quando ela chega (a mesma leitura que a Explore e o
 * botão de inscrever usam, então quase sempre já está na memória).
 */
class SubscribedChannelsViewModel : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Channel>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Channel>>> = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            if (_state.value !is UiState.Ready) {
                FeedRepository.savedChannels()?.let { saved -> _state.value = UiState.Ready(sorted(saved)) }
            }
            val fresh = FeedRepository.subscribedChannels()
            when {
                fresh != null -> _state.value = UiState.Ready(sorted(fresh))
                _state.value !is UiState.Ready -> _state.value = UiState.Error(PageError.SUBSCRIPTIONS)
            }
        }
    }

    private suspend fun sorted(channels: List<Channel>) = withContext(Dispatchers.Default) { sortedChannels(channels) }
}

class SubscribedPlaylistsViewModel : ViewModel() {
    @Immutable
    data class SubscribedPlaylist(val playlist: Playlist, val busy: Boolean = false)

    private val _playlists = MutableStateFlow<UiState<List<SubscribedPlaylist>>>(UiState.Loading)
    val playlists: StateFlow<UiState<List<SubscribedPlaylist>>> = _playlists.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        _playlists.value = UiState.Loading
        viewModelScope.launch {
            _playlists.value = runCatching { PlaylistSubscriptions.subscribed() }
                .fold({ list -> UiState.Ready(list.map { SubscribedPlaylist(it) }) }, { UiState.Error(it.pageError()) })
        }
    }

    fun unsubscribe(playlist: Playlist) {
        val id = playlist.playlistId ?: return
        markBusy(id, true)
        _error.value = null
        viewModelScope.launch {
            runCatching { PlaylistSubscriptions.unsubscribe(id) }.fold(
                {
                    _playlists.update { state ->
                        (state as? UiState.Ready)?.let { UiState.Ready(it.data.filterNot { p -> p.playlist.playlistId == id }) } ?: state
                    }
                },
                {
                    markBusy(id, false)
                    _error.value = it.toMessage()
                },
            )
        }
    }

    private fun markBusy(id: String, busy: Boolean) {
        _playlists.update { state ->
            (state as? UiState.Ready)?.let { ready ->
                UiState.Ready(ready.data.map { if (it.playlist.playlistId == id) it.copy(busy = busy) else it })
            } ?: state
        }
    }
}

/**
 * Os tópicos de ver mais e ver menos, um por um (1.0.8: numa tela só deles, aberta pelos Ajustes;
 * até a 1.0.7 as duas listas ficavam no meio dos Ajustes e a página crescia com elas).
 */
class TopicListsViewModel : ViewModel() {
    val settings: StateFlow<Settings> = SettingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    enum class TopicList { EXCLUDED, PREFERRED }

    private fun topics(list: TopicList): List<Topic> = when (list) {
        TopicList.EXCLUDED -> settings.value.filters.excluded
        TopicList.PREFERRED -> settings.value.filters.preferred
    }

    private fun setTopics(list: TopicList, topics: List<Topic>) {
        viewModelScope.launch {
            when (list) {
                TopicList.EXCLUDED -> SettingsRepository.setExcludedTopics(topics)
                TopicList.PREFERRED -> SettingsRepository.setPreferredTopics(topics)
            }
        }
    }

    /** Cria ([index] null) ou altera um tópico. Palavras-chave separadas por vírgula. */
    fun saveTopic(list: TopicList, index: Int?, name: String, keywords: String) {
        val current = topics(list).toMutableList()
        // Um tópico das sugestões continua ligado a elas se o nome não mudou (só as palavras).
        val before = index?.let(current::getOrNull)
        val topic = Topic(name.trim(), TopicRules.parseKeywords(keywords), id = before?.id?.takeIf { before.name == name.trim() })
        if (topic.name.isEmpty() || topic.keywords.isEmpty()) return
        if (index != null && index in current.indices) current[index] = topic else current += topic
        setTopics(list, current)
    }

    fun removeTopic(list: TopicList, index: Int) {
        val current = topics(list)
        if (index in current.indices) setTopics(list, current.filterIndexed { i, _ -> i != index })
    }
}
