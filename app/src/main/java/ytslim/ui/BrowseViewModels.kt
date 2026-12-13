package ytslim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ytslim.data.AppScope
import ytslim.data.AuthRepository
import ytslim.data.BlockedChannel
import ytslim.data.ChannelFeedback
import ytslim.data.ChannelRepository
import ytslim.data.ContentFilters
import ytslim.data.FeedRepository
import ytslim.data.LibraryRepository
import ytslim.data.ListCache
import ytslim.data.RecentSearches
import ytslim.data.RecommendedVideos
import ytslim.data.Users
import ytslim.data.Channel
import ytslim.data.Playlist
import ytslim.data.SearchDuration
import ytslim.data.SearchFilters
import ytslim.data.SearchItem
import ytslim.data.SearchPage
import ytslim.data.SearchOrder
import ytslim.data.SearchRepository
import ytslim.data.SettingsRepository
import ytslim.data.TopicRules
import ytslim.data.Video
import ytslim.data.VideoActions
import ytslim.data.VideoPage

/**
 * Recomendações da conta, com os filtros do BeamTube: sem Shorts, sem lives, sem canais bloqueados
 * e sem tópicos excluídos; tópicos preferidos sobem (ver [TopicRules.recommend]). Os filtros de
 * data, duração e ordem saíram daqui para a Explore (pedido do Johan, 2026-11-03: as
 * Recomendações vêm poucas por vez). Cada página passa antes pelo [ChannelFeedback], que manda o
 * "Don't recommend channel" dos canais bloqueados.
 */
@OptIn(FlowPreview::class)
class RecommendedViewModel : ViewModel(), Refreshable {
    private sealed interface Raw {
        data object Loading : Raw
        data class Error(val message: String) : Raw
        /**
         * [cached]: a lista guardada no aparelho ([ListCache]), na tela até a da conta chegar.
         * [kept]: a primeira página são as fileiras da lista guardada que a pessoa já tinha visto,
         * e as outras são a lista da conta ([FreshBelow]); saem quando a aba sai da tela.
         */
        data class Loaded(
            val pages: List<List<Video>>,
            val lastPage: VideoPage,
            val loadingMore: Boolean,
            val cached: Boolean = false,
            val kept: Boolean = false,
            val jump: Int = 0,
        ) : Raw {
            /** As páginas da conta, sem as fileiras antigas. */
            val fresh: List<List<Video>> get() = if (kept) pages.drop(1) else pages
        }
    }

    private val raw = MutableStateFlow<Raw>(Raw.Loading)
    private val filters = SettingsRepository.settings
        .map { it.filters }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, ContentFilters())

    private val recommendations = RecommendedVideos()

    // Os filtros olham o título de cada vídeo: fora da thread da tela, para a rolagem não engasgar.
    val state: StateFlow<UiState<VideoListContent>> = combine(raw, filters, ::content)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    private fun shown(pages: List<List<Video>>, filters: ContentFilters): List<Video> = recommendations.shown(pages, filters)

    private fun content(raw: Raw, filters: ContentFilters): UiState<VideoListContent> = when (raw) {
        Raw.Loading -> UiState.Loading
        is Raw.Error -> UiState.Error(raw.message)
        is Raw.Loaded -> UiState.Ready(
            VideoListContent(shown(raw.pages, filters), raw.lastPage.hasMore, raw.loadingMore, cached = raw.cached, jumpToTop = raw.jump),
        )
    }

    private var loadJob: Job? = null
    private var fillJob: Job? = null
    private var jumps = 0
    private val _refreshing = MutableStateFlow(false)
    override val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    // Estes três ficam antes do init: o viewModelScope roda no Main.immediate, então a coleta que o
    // init começa já lê o [seen] ali dentro do construtor. Declarado depois, ele ainda era nulo, e o
    // app fechava toda vez que abria (1.0.11).
    private var onScreen = false

    /** Até onde a grade já mostrou a lista da tela ([SeenRows]). */
    private val seen = MutableStateFlow(0)

    /** Quantos vídeos, do começo, a grade mostra agora (vale para a lista que entrar no lugar). */
    private var visible = 0

    init {
        // Abre com a lista guardada da última vez, e a da conta chega por trás, como nas Inscrições
        // (1.0.11, pedido do Johan: logo depois de ligar a TV, as Recomendações demoravam a aparecer).
        viewModelScope.launch {
            ListCache.read(CACHE_KEY)?.let { saved ->
                raw.value = Raw.Loaded(listOf(saved.videos), VideoPage(emptyList(), null), loadingMore = false, cached = true)
            }
            load(quiet = raw.value is Raw.Loaded, byUser = false)
        }
        // Guarda as páginas da conta (os filtros valem na hora de mostrar), depois que a tela enche e
        // a cada vez que a pessoa desce mais: os vídeos que ela ainda não viu vão na frente, para a
        // lista guardada não abrir igual à da última vez ([FreshBelow.unseenFirst]).
        viewModelScope.launch {
            combine(raw, seen) { loaded, count -> (loaded as? Raw.Loaded)?.takeIf { !it.cached && !it.loadingMore }?.let { it to count } }
                .filterNotNull()
                .distinctUntilChanged()
                .debounce(1_000)
                .collect { (loaded, count) ->
                    val currentFilters = filters.value
                    AppScope.launch(Dispatchers.Default) {
                        val seenIds = shown(loaded.pages, currentFilters).take(count).mapTo(HashSet()) { it.id }
                        ListCache.save(CACHE_KEY, null, FreshBelow.unseenFirst(loaded.fresh.flatten(), seenIds))
                    }
                }
        }
    }

    fun reload() = load(quiet = false)

    override fun refresh() = load(quiet = raw.value is Raw.Loaded)

    /** A grade está mostrando os [count] primeiros vídeos. */
    fun seen(count: Int) {
        visible = count
        if (count > seen.value) seen.value = count
    }

    /** Uma lista nova inteira na tela: dela, a pessoa só viu o que a grade mostra agora (nada, com a aba fora da tela). */
    private fun newListSeen() {
        seen.value = if (onScreen) visible else 0
    }

    /**
     * A aba apareceu ou saiu da tela. Com ela na tela, a lista da conta que chega depois da
     * guardada entra logo abaixo das fileiras já vistas ([FreshBelow], ideia do Johan, 1.0.11);
     * quando a aba sai, as fileiras antigas saem e fica só a lista da conta.
     */
    fun onScreen(shown: Boolean) {
        onScreen = shown
        val loaded = raw.value as? Raw.Loaded ?: return
        if (shown || !loaded.kept) return
        // Uma página a caminho ainda conta com as fileiras antigas: recomeça sem elas, e a volta
        // para a aba abre no começo da lista nova (sem herdar a rolagem que incluía as antigas).
        loadJob?.cancel()
        fillJob?.cancel()
        jumps++
        raw.value = loaded.copy(pages = loaded.fresh, kept = false, loadingMore = false, jump = jumps)
        newListSeen()
        fill(extra = 0)
    }

    /**
     * @param byUser a pessoa pediu (OK na aba, puxar para atualizar): a lista nova entra inteira
     * na hora. Na carga da abertura, com a guardada na tela, só abaixo do que já foi visto ([onScreen]).
     */
    private fun load(quiet: Boolean, byUser: Boolean = true) {
        loadJob?.cancel()
        fillJob?.cancel()
        _refreshing.value = quiet
        if (!quiet) raw.value = Raw.Loading
        loadJob = viewModelScope.launch {
            val fresh = runCatching { LibraryRepository.recommended() }
                .onSuccess { ChannelFeedback.note(it.videos) }
                // Sem rede, a lista que está na tela (a guardada, ou a de antes do puxar) fica.
                .fold({ Raw.Loaded(listOf(it.videos), it, loadingMore = false, jump = jumps) }, { if (quiet) raw.value else Raw.Error(it.toMessage()) })
            val old = raw.value
            val below = quiet && !byUser && onScreen && fresh is Raw.Loaded && old is Raw.Loaded && fresh !== old
            val keep = if (below) withContext(Dispatchers.Default) { FreshBelow.keep(shown(old.pages, filters.value), seen.value) } else null
            // A aba pode ter saído da tela enquanto os filtros rodavam: aí a lista nova entra inteira.
            if (keep != null && onScreen && fresh is Raw.Loaded) {
                raw.value = fresh.copy(pages = listOf(keep) + fresh.pages, kept = true)
            } else {
                if (fresh !== old) newListSeen()
                raw.value = fresh
            }
            _refreshing.value = false
            fill(extra = 0)
        }
    }

    /** Fim da lista na tela: busca a próxima página (e mais, se os filtros deixarem poucos vídeos). */
    fun loadMore() = fill(extra = MIN_NEW)

    /** Busca páginas até a tela ter pelo menos [MIN_ON_SCREEN] vídeos (e [extra] a mais que agora), até [MAX_PAGES]. */
    private fun fill(extra: Int) {
        val start = raw.value as? Raw.Loaded ?: return
        if (start.loadingMore || _refreshing.value || !start.lastPage.hasMore || fillJob?.isActive == true) return
        fillJob = viewModelScope.launch {
            var current = start
            var have = count(current)
            val target = maxOf(MIN_ON_SCREEN, have + extra)
            if (have >= target) return@launch
            ensureActive()
            current = current.copy(loadingMore = true)
            raw.value = current
            var pages = 0
            while (current.lastPage.hasMore && pages < MAX_PAGES && have < target) {
                val next = runCatching { LibraryRepository.more(current.lastPage) }.getOrNull()
                // Um recarregar cancelou esta busca: não escreve por cima dele.
                ensureActive()
                next?.let { ChannelFeedback.note(it.videos) }
                current = current.copy(pages = current.pages + listOf(next?.videos.orEmpty()), lastPage = next ?: VideoPage(emptyList(), null), loadingMore = true)
                raw.value = current
                pages++
                if (current.lastPage.hasMore && pages < MAX_PAGES) have = count(current)
            }
            raw.value = current.copy(loadingMore = false)
        }
    }

    private suspend fun count(loaded: Raw.Loaded): Int =
        withContext(Dispatchers.Default) { shown(loaded.pages, filters.value).size }

    private companion object {
        const val MIN_ON_SCREEN = 12
        const val MIN_NEW = 6
        const val MAX_PAGES = 5

        /** A lista no [ListCache] (a fileira "Up next" do player da TV lê a mesma, [ytslim.data.ShelfVideos]). */
        const val CACHE_KEY = ListCache.RECOMMENDED
    }
}

/** Histórico da conta (o que foi assistido). */
class HistoryViewModel : VideoListViewModel("history", { LibraryRepository.history() }) {
    /**
     * Tira [video] do histórico: some da tela na hora, e a conta muda quando o prazo do Undo passa
     * (devolve o Undo). Se a conta não mudar, [onError] avisa e a lista volta a ser a da conta.
     */
    fun remove(video: Video, onError: (String) -> Unit): () -> Unit =
        removeLater(video, onError) { LibraryRepository.removeFromHistory(video) }
}

/** Busca com filtros. Shorts e canais bloqueados ficam de fora; lives aparecem (só aqui). */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SearchViewModel private constructor(private val preset: Preset?) : ViewModel() {
    constructor() : this(null)

    /** Para as fotos de tela: o texto, as sugestões e os resultados já prontos, sem rede. */
    internal constructor(query: String, suggestions: List<String>, results: Results) : this(Preset(query, suggestions, results))

    internal class Preset(val query: String, val suggestions: List<String>, val results: Results)

    @Immutable
    data class Results(val query: String, val items: List<SearchItem>, val hasMore: Boolean, val loadingMore: Boolean)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    /** null = nada buscado ainda. */
    private val raw = MutableStateFlow<UiState<Results>?>(null)
    private var lastPage: SearchPage? = null
    private val contentFilters = SettingsRepository.settings
        .map { it.filters }
        .distinctUntilChanged { a, b -> a.blocked == b.blocked }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ContentFilters())

    val results: StateFlow<UiState<Results>?> = combine(raw, contentFilters, _filters) { state, content, filters ->
        if (state !is UiState.Ready) return@combine state
        UiState.Ready(state.data.copy(items = shown(state.data.items, content, filters)))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun shown(items: List<SearchItem>, content: ContentFilters, filters: SearchFilters) =
        items.filter { it.isAllowed(content, filters.duration) }

    /**
     * A última busca pedida pela pessoa (a tecla de busca, uma sugestão, uma busca recente), e não a
     * que o app fez sozinho enquanto ela digitava na TV ([type]).
     */
    private var asked: String? = null

    /** Sugestões do YouTube para o texto digitado (somem quando a busca é pedida). */
    val suggestions: StateFlow<List<String>> = if (preset != null) MutableStateFlow(preset.suggestions) else _query
        .map { it.trim() }
        .debounce(250)
        .distinctUntilChanged()
        .mapLatest { text ->
            if (text.isEmpty() || text == asked) emptyList() else SearchRepository.suggestions(text)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (preset != null) {
            _query.value = preset.query
            raw.value = UiState.Ready(preset.results)
        }
    }

    private var job: Job? = null

    /** A busca que o app faz sozinho enquanto a pessoa digita na TV ([type]), esperando a pausa. */
    private var liveJob: Job? = null

    /** O usuário desta busca (os ViewModels são de cada usuário, [UserStores]). */
    private val slot = Users.slot
    private val _recent = MutableStateFlow<List<String>>(emptyList())

    /** As últimas buscas, para a Busca vazia da TV ([RecentSearches]); lidas só por [loadRecent]. */
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    /** 0: ninguém pediu (o celular não usa), 1: lendo o arquivo, 2: lido. */
    private var recentStep = 0

    /** Lê as buscas recentes do aparelho (a TV chama ao abrir a Busca). */
    fun loadRecent() {
        if (recentStep != 0) return
        recentStep = 1
        viewModelScope.launch {
            val saved = RecentSearches.load(slot)
            // As buscas feitas enquanto o arquivo era lido ficam na frente, a mais nova primeiro.
            val merged = _recent.value.asReversed().fold(saved) { list, query -> RecentSearches.added(list, query) }
            _recent.value = merged
            recentStep = 2
            if (merged != saved) AppScope.launch { RecentSearches.save(slot, merged) }
        }
    }

    fun clearRecent() {
        _recent.value = emptyList()
        AppScope.launch { RecentSearches.save(slot, emptyList()) }
    }

    fun onQueryChange(text: String) {
        _query.value = text
    }

    /**
     * O texto mudou no teclado da TV: os resultados vêm sozinhos, uma pausa depois da última tecla
     * (pedido do Johan, 2026-12-11: "no momento que aparecer ali ... eu já posso clicar direto no
     * vídeo"). Os resultados que estão na tela ficam até os novos chegarem, sem piscar o carregando,
     * e a busca só entra nas recentes quando a pessoa abre um resultado ([keep]). Sem texto, a tela
     * volta para as buscas recentes.
     */
    fun type(text: String) {
        _query.value = text
        liveJob?.cancel()
        val query = text.trim()
        if (query.isEmpty()) {
            job?.cancel()
            lastPage = null
            raw.value = null
            return
        }
        if (query.length < LiveSearch.MIN_CHARS) return
        liveJob = viewModelScope.launch {
            delay(LiveSearch.PAUSE_MS)
            if ((raw.value as? UiState.Ready)?.data?.query == query) return@launch
            run(query, live = true)
        }
    }

    /**
     * O foco entrou nos resultados: o que está na tela não troca mais por baixo do foco (a busca que
     * esperava a pausa, ou estava a caminho, fica para a próxima tecla).
     */
    fun settle() {
        liveJob?.cancel()
        if (live && raw.value is UiState.Ready) {
            job?.cancel()
            live = false
        }
    }

    /** A pessoa abriu um resultado da busca que o app fez sozinho: ela entra nas buscas recentes. */
    fun keep() {
        val query = (raw.value as? UiState.Ready)?.data?.query ?: return
        remember(query)
    }

    private fun remember(query: String) {
        if (recentStep != 0 && !Users.isGuest) {
            val recent = RecentSearches.added(_recent.value, query)
            _recent.value = recent
            if (recentStep == 2) AppScope.launch { RecentSearches.save(slot, recent) }
        }
    }

    /** A busca em curso é a que o app fez sozinho ([type]). */
    private var live = false

    /** Os resultados na tela vieram da busca que o app fez sozinho, com este texto. */
    private var liveShown: String? = null

    fun search(text: String = _query.value) {
        val query = text.trim()
        if (query.isEmpty()) return
        _query.value = query
        asked = query
        remember(query)
        liveJob?.cancel()
        // Os resultados deste texto já estão na tela: não busca de novo.
        if (query == liveShown && !live) return
        run(query, live = false)
    }

    /**
     * Busca [query]. Na busca que o app faz sozinho ([live]), os resultados que estão na tela ficam
     * até os novos chegarem, e um erro não apaga os que estão lá.
     */
    private fun run(query: String, live: Boolean) {
        job?.cancel()
        this.live = live
        liveShown = null
        autoPages = 0
        val before = raw.value as? UiState.Ready
        if (!live || before == null) raw.value = UiState.Loading
        val filters = _filters.value
        job = viewModelScope.launch {
            raw.value = runCatching { SearchRepository.search(query, filters) }.fold(
                { page ->
                    lastPage = page
                    if (live) liveShown = query
                    val ordered = withContext(Dispatchers.Default) {
                        SearchOrder.ordered(page.items.distinctBy { it.key }, filters.sort)
                    }
                    UiState.Ready(Results(query, ordered, page.hasMore, loadingMore = false))
                },
                { if (live && before != null) before else UiState.Error(it.toMessage()) },
            )
            this@SearchViewModel.live = false
            fillScreen()
        }
    }

    fun setFilters(filters: SearchFilters) {
        if (filters == _filters.value) return
        _filters.value = filters
        liveShown = null
        (raw.value as? UiState.Ready)?.data?.query?.let { search(it) }
    }

    fun loadMore() {
        autoPages = 0
        more()
    }

    private fun more() {
        val current = (raw.value as? UiState.Ready)?.data ?: return
        val page = lastPage ?: return
        if (!page.hasMore || current.loadingMore) return
        raw.value = UiState.Ready(current.copy(loadingMore = true))
        val sort = _filters.value.sort
        job = viewModelScope.launch {
            val next = runCatching { SearchRepository.more(page) }.getOrNull()
            lastPage = next ?: SearchPage(emptyList(), null)
            // Cada página na ordem pedida, abaixo das que já estão na tela ([SearchOrder]).
            val added = withContext(Dispatchers.Default) {
                val known = current.items.mapTo(HashSet(current.items.size * 2)) { it.key }
                SearchOrder.ordered(next?.items.orEmpty().filter { known.add(it.key) }, sort)
            }
            raw.value = UiState.Ready(current.copy(items = current.items + added, hasMore = next?.hasMore == true, loadingMore = false))
            fillScreen()
        }
    }

    private var autoPages = 0

    /** Com "30 min ou mais" (e afins) o app corta resultados: se sobrou pouco, busca mais páginas sozinho. */
    private suspend fun fillScreen() {
        val data = (raw.value as? UiState.Ready)?.data ?: return
        val filters = _filters.value
        if (!filters.duration.checkedLocally || !data.hasMore || autoPages >= MAX_AUTO_PAGES) return
        val count = withContext(Dispatchers.Default) { shown(data.items, contentFilters.value, filters).size }
        if (count >= MIN_ON_SCREEN) return
        autoPages++
        more()
    }

    private fun SearchItem.isAllowed(filters: ContentFilters, duration: SearchDuration): Boolean = when (this) {
        is SearchItem.VideoItem -> !video.isShorts && !TopicRules.isBlocked(video, filters) &&
            (!duration.checkedLocally || duration.matches(video.durationMs))
        is SearchItem.ChannelItem -> channel.id !in filters.blockedIds
        is SearchItem.PlaylistItem -> true
    }

    private companion object {
        const val MIN_ON_SCREEN = 12
        const val MAX_AUTO_PAGES = 5
    }
}

/** A busca que vem sozinha enquanto a pessoa digita no teclado da TV (Busca e Music, 2026-12-11). */
internal object LiveSearch {
    /** A pausa depois da última tecla antes de buscar: a seta até a próxima letra costuma levar mais que isso. */
    const val PAUSE_MS = 700L

    /** Com uma letra só, os resultados não dizem nada: busca a partir da segunda. */
    const val MIN_CHARS = 2
}

/** Página do canal: vídeos (paginados), playlists, a inscrição e o bloqueio do canal. */
class ChannelViewModel(private val channelId: String, private val name: String) : ViewModel(), Refreshable {
    @Immutable
    data class Content(val videos: VideoListContent, val playlists: List<Playlist>, val channels: List<Channel> = emptyList())

    private val _state = MutableStateFlow<UiState<Content>>(UiState.Loading)
    val state: StateFlow<UiState<Content>> = _state.asStateFlow()
    private var lastPage: VideoPage? = null
    private var job: Job? = null
    private val _refreshing = MutableStateFlow(false)
    override val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    val blocked: StateFlow<Boolean> = SettingsRepository.settings
        .map { s -> channelId in s.filters.blockedIds }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _subscription = MutableStateFlow<Subscription>(Subscription.Hidden)
    /** Subscribe / Subscribed (pedido do Johan, 2026-11-04): escondido até saber se a conta está inscrita. */
    val subscription: StateFlow<Subscription> = _subscription.asStateFlow()

    init {
        reload()
        // A página do canal que o motor lê não diz se a conta está inscrita: a lista de canais
        // inscritos (a mesma das Inscrições e da Explore) diz. Sem ela, o botão não aparece.
        viewModelScope.launch {
            if (!withContext(Dispatchers.IO) { AuthRepository.isSigned() }) return@launch
            val ids = FeedRepository.subscribedChannelIds(maxAgeMs = FeedRepository.CHANNELS_MAX_AGE_MS) ?: return@launch
            _subscription.value = Subscription.Shown(subscribed = channelId in ids)
        }
    }

    fun toggleSubscribed() {
        val current = _subscription.value as? Subscription.Shown ?: return
        if (current.busy) return
        val to = !current.subscribed
        _subscription.value = current.copy(busy = true, error = null)
        viewModelScope.launch {
            _subscription.value = runCatching { VideoActions.setSubscribed(channelId, to) }.fold(
                { Subscription.Shown(subscribed = to) },
                { current.copy(busy = false, error = it.toMessage()) },
            )
        }
    }

    fun reload() = load(quiet = false)

    override fun refresh() = load(quiet = _state.value is UiState.Ready)

    private fun load(quiet: Boolean) {
        job?.cancel()
        _refreshing.value = quiet
        if (!quiet) _state.value = UiState.Loading
        job = viewModelScope.launch {
            _state.value = runCatching { ChannelRepository.channel(channelId) }.fold(
                { page ->
                    lastPage = page.videos
                    val videos = page.videos.videos.filterNot { it.isShorts }
                    UiState.Ready(Content(VideoListContent(videos, page.videos.hasMore, loadingMore = false), page.playlists, page.channels))
                },
                { UiState.Error(it.toMessage()) },
            )
            _refreshing.value = false
        }
    }

    fun loadMore() {
        val current = (_state.value as? UiState.Ready)?.data ?: return
        val page = lastPage ?: return
        if (!page.hasMore || current.videos.loadingMore || _refreshing.value) return
        _state.value = UiState.Ready(current.copy(videos = current.videos.copy(loadingMore = true)))
        job = viewModelScope.launch {
            val next = runCatching { LibraryRepository.more(page) }.getOrNull()
            lastPage = next ?: VideoPage(emptyList(), null)
            val added = withContext(Dispatchers.Default) {
                val known = current.videos.videos.mapTo(HashSet(current.videos.videos.size * 2)) { it.id }
                next?.videos.orEmpty().filter { !it.isShorts && known.add(it.id) }
            }
            _state.value = UiState.Ready(
                current.copy(videos = current.videos.copy(videos = current.videos.videos + added, hasMore = next?.hasMore == true, loadingMore = false)),
            )
        }
    }

    /** O que o toque no bloquear fez, para o aviso ([blockNotice]). */
    enum class BlockOutcome { BLOCKED_HERE, BLOCKED_AND_ACCOUNT, UNBLOCKED, UNBLOCKED_ACCOUNT_STAYS }

    /**
     * Bloqueia o canal neste aparelho (na hora) e manda o "Don't recommend channel" para a conta
     * ([ChannelFeedback]), ou desbloqueia. [onDone] recebe o resultado para o aviso, que espera a
     * resposta do YouTube por até [ACCOUNT_WAIT_MS]. Roda no [AppScope]: sair da página logo depois
     * do toque não cancela o pedido.
     */
    fun toggleBlocked(onDone: (BlockOutcome) -> Unit) {
        val wasBlocked = blocked.value
        AppScope.launch {
            if (wasBlocked) {
                val onAccount = SettingsRepository.current().filters.blocked.any { it.id == channelId && it.onAccount }
                SettingsRepository.unblock(channelId)
                onDone(if (onAccount) BlockOutcome.UNBLOCKED_ACCOUNT_STAYS else BlockOutcome.UNBLOCKED)
            } else {
                val channel = BlockedChannel(channelId, name)
                SettingsRepository.block(channel)
                val sending = async { ChannelFeedback.dontRecommend(channel) }
                val sent = withTimeoutOrNull(ACCOUNT_WAIT_MS) { sending.await() } == true
                onDone(if (sent) BlockOutcome.BLOCKED_AND_ACCOUNT else BlockOutcome.BLOCKED_HERE)
            }
        }
    }

    private companion object {
        const val ACCOUNT_WAIT_MS = 5_000L
    }
}
