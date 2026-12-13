package ytslim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ytslim.data.ContentFilters
import ytslim.data.LibraryRepository
import ytslim.data.ListCache
import ytslim.data.MusicHistory
import ytslim.data.MusicRules
import ytslim.data.MusicShelf
import ytslim.data.ResultType
import ytslim.data.SearchFilters
import ytslim.data.SearchItem
import ytslim.data.SearchPage
import ytslim.data.SearchRepository
import ytslim.data.SettingsRepository
import ytslim.data.TopicRules
import ytslim.data.Video

/**
 * A aba Music (pedido do Johan, 2026-12-03): uma busca só de vídeos e, antes de buscar, os clipes
 * do histórico. Escolher um clipe começa a rádio de clipes parecidos.
 *
 * O histórico da Music (2026-12-11: "os últimos 40 ou 50") junta os clipes que a rádio tocou neste
 * aparelho ([MusicHistory], na hora e a cada clipe que toca) com os clipes do Histórico da conta
 * ([MusicShelf]). Abre na hora com o que está no aparelho; depois as páginas da conta chegam uma de
 * cada vez, até [MusicShelf.LIMIT] clipes ou [MAX_PAGES] páginas, e o que é mais velho entra embaixo.
 */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MusicViewModel private constructor(preset: Pair<Shelf, UiState<Results>?>?, private val tv: Boolean = false) : ViewModel() {
    constructor() : this(null)
    internal constructor(tv: Boolean) : this(null, tv)

    /** Para as fotos de tela: a página já com [shelf] e [results], sem ler o Histórico. */
    internal constructor(shelf: Shelf, results: UiState<Results>?) : this(shelf to results)

    /** O que aparece antes de buscar: os clipes do histórico, até [MusicShelf.LIMIT] (null: ainda lendo). */
    @Immutable
    data class Shelf(val fromHistory: List<Video>? = null)

    @Immutable
    data class Results(val query: String, val videos: List<Video>, val hasMore: Boolean, val loadingMore: Boolean)

    private val _shelf = MutableStateFlow(Shelf())
    val shelf: StateFlow<Shelf> = _shelf.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** null: nada buscado (aparece a [shelf]). */
    private val _results = MutableStateFlow<UiState<Results>?>(null)
    val results: StateFlow<UiState<Results>?> = _results.asStateFlow()

    /** A última busca pedida pela pessoa (tecla de busca ou sugestão), e não a que veio sozinha ([type]). */
    private var asked: String? = null

    val suggestions: StateFlow<List<String>> = _query
        .map { it.trim() }
        .debounce(250)
        .distinctUntilChanged()
        .mapLatest { text ->
            if (text.isEmpty() || text == asked) emptyList() else runCatching { SearchRepository.suggestions(text) }.getOrDefault(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Antes do init: o viewModelScope roda no Main.immediate e a coleta começa dentro do construtor
    // (declarado depois, ainda seria nulo ali, como o crash da 1.0.11).
    /** O Histórico da conta lido até agora (null: nem o guardado foi lido ainda). */
    private val account = MutableStateFlow<List<Video>?>(null)

    private var lastPage: SearchPage? = null
    private var blocked = ContentFilters()
    private var job: Job? = null

    /** A busca que espera a pausa depois da última tecla ([type]). */
    private var liveJob: Job? = null

    /** A busca em curso é a que veio sozinha. */
    private var live = false

    /** Os clipes na tela vieram da busca que veio sozinha, com este texto. */
    private var liveShown: String? = null

    init {
        if (preset != null) {
            _shelf.value = preset.first
            _results.value = preset.second
            (preset.second as? UiState.Ready)?.let {
                asked = it.data.query
                _query.value = it.data.query
            }
        } else {
            viewModelScope.launch { MusicHistory.load() }
            // Os clipes da rádio mudam enquanto o player está na frente: a lista volta já com eles.
            viewModelScope.launch {
                val blockedFilters = SettingsRepository.settings
                    .map { it.filters }
                    .distinctUntilChanged { a, b -> a.blocked == b.blocked }
                combine(MusicHistory.plays, account, blockedFilters) { plays, history, filters ->
                    if (plays == null || history == null) null else MusicShelf.merge(plays, history, filters)
                }
                    .flowOn(Dispatchers.Default)
                    .collect { clips -> if (clips != null) _shelf.value = Shelf(clips) }
            }
            viewModelScope.launch { readHistory() }
        }
    }

    /**
     * O guardado da última vez na hora e, por trás, as páginas da conta, uma de cada vez, até ter
     * [MusicShelf.LIMIT] clipes. Enquanto lê, os guardados que ainda não vieram ficam embaixo (são
     * mais velhos), para a lista não encolher e crescer de novo.
     */
    private suspend fun readHistory() {
        val saved = runCatching { ListCache.read(SCANNED) ?: ListCache.read(HISTORY) }.getOrNull()?.videos.orEmpty()
        account.value = saved
        // Passar pela Music a caminho das Playlists não deve iniciar até oito páginas de rede.
        // A lista local aparece de imediato. O coletor só existe enquanto a aba está na tela.
        if (tv) awaitMusicHistory(_shelf.subscriptionCount, _results)
        var page = runCatching { LibraryRepository.history() }.getOrNull() ?: return
        val fresh = ArrayList<Video>()
        var pages = 1
        while (true) {
            fresh += page.videos
            val snapshot = fresh.toList()
            val plays = MusicHistory.plays.value.orEmpty()
            val filters = SettingsRepository.current().filters
            val (combined, hasEnough) = withContext(Dispatchers.Default) {
                withSavedBelow(snapshot, saved) to (MusicShelf.merge(plays, snapshot, filters).size >= MusicShelf.LIMIT)
            }
            account.value = combined
            if (!page.hasMore || pages >= MAX_PAGES || hasEnough) break
            if (tv && (_shelf.subscriptionCount.value == 0 || _results.value != null)) {
                awaitMusicHistory(_shelf.subscriptionCount, _results)
            }
            page = runCatching { LibraryRepository.more(page) }.getOrNull() ?: break
            pages++
        }
        ListCache.save(SCANNED, null, fresh)
    }

    private fun withSavedBelow(fresh: List<Video>, saved: List<Video>): List<Video> {
        if (saved.isEmpty()) return fresh
        val ids = fresh.mapTo(HashSet(fresh.size * 2)) { it.id }
        return fresh + saved.filter { it.id !in ids }
    }

    fun onQueryChange(text: String) {
        _query.value = text
        // Apagar o texto volta para os clipes tocados e o Histórico.
        if (text.isBlank()) clear()
    }

    fun clear() {
        job?.cancel()
        liveJob?.cancel()
        lastPage = null
        liveShown = null
        _results.value = null
    }

    /**
     * O texto mudou no teclado da TV: os clipes vêm sozinhos, uma pausa depois da última tecla, como
     * na Busca ([SearchViewModel.type]). Os que estão na tela ficam até os novos chegarem.
     */
    fun type(text: String) {
        _query.value = text
        liveJob?.cancel()
        val query = text.trim()
        if (query.isEmpty()) {
            clear()
            return
        }
        if (query.length < LiveSearch.MIN_CHARS) return
        liveJob = viewModelScope.launch {
            delay(LiveSearch.PAUSE_MS)
            if ((_results.value as? UiState.Ready)?.data?.query == query) return@launch
            run(query, live = true)
        }
    }

    /** O foco entrou nos clipes: o que está na tela não troca mais por baixo do foco. */
    fun settle() {
        liveJob?.cancel()
        if (live && _results.value is UiState.Ready) {
            job?.cancel()
            live = false
        }
    }

    fun search(text: String = _query.value) {
        val query = text.trim()
        if (query.isEmpty()) return
        _query.value = query
        asked = query
        liveJob?.cancel()
        if (query == liveShown && !live) return
        run(query, live = false)
    }

    private fun run(query: String, live: Boolean) {
        job?.cancel()
        this.live = live
        liveShown = null
        val before = _results.value as? UiState.Ready
        if (!live || before == null) _results.value = UiState.Loading
        job = viewModelScope.launch {
            _results.value = runCatching { SearchRepository.search(query, FILTERS) to SettingsRepository.current().filters }.fold(
                { (page, filters) ->
                    lastPage = page
                    blocked = filters
                    if (live) liveShown = query
                    val videos = withContext(Dispatchers.Default) { videosOf(page, emptySet(), filters) }
                    UiState.Ready(Results(query, videos, page.hasMore, loadingMore = false))
                },
                { if (live && before != null) before else UiState.Error(it.toMessage()) },
            )
            this@MusicViewModel.live = false
        }
    }

    fun loadMore() {
        val current = (_results.value as? UiState.Ready)?.data ?: return
        val page = lastPage ?: return
        if (!page.hasMore || current.loadingMore) return
        _results.value = UiState.Ready(current.copy(loadingMore = true))
        val filters = blocked
        job = viewModelScope.launch {
            val next = runCatching { SearchRepository.more(page) }.getOrNull()
            lastPage = next ?: SearchPage(emptyList(), null)
            val added = if (next == null) {
                emptyList()
            } else {
                withContext(Dispatchers.Default) {
                    videosOf(next, current.videos.mapTo(HashSet(current.videos.size * 2)) { v -> v.id }, filters)
                }
            }
            _results.value = UiState.Ready(current.copy(videos = current.videos + added, hasMore = next?.hasMore == true, loadingMore = false))
        }
    }

    /**
     * Só os vídeos que podem ser clipes ([MusicRules.ruledOut]: sem áudio oficial, letra, Shorts,
     * lives...) e de canais não bloqueados. Os canais e as playlists ficam na Busca.
     */
    private fun videosOf(page: SearchPage, known: Set<String>, filters: ContentFilters): List<Video> =
        page.items.mapNotNull { (it as? SearchItem.VideoItem)?.video }
            .filter { it.id !in known && !MusicRules.ruledOut(it) && !TopicRules.isBlocked(it, filters) }
            .distinctBy { it.id }

    private companion object {
        val FILTERS = SearchFilters(type = ResultType.VIDEO)
        /** O Histórico guardado pela aba Histórico, para a primeira vez (antes de haver o [SCANNED]). */
        const val HISTORY = "history"

        /** As páginas do Histórico da conta que a Music leu da última vez. */
        const val SCANNED = "music-history"

        /** Páginas do Histórico da conta, no máximo, para achar os clipes. */
        const val MAX_PAGES = 8
    }
}

/** Espera só ao entrar na Music da TV ou voltar aos clipes, nunca entre páginas visíveis. */
@OptIn(FlowPreview::class)
internal suspend fun awaitMusicHistory(subscribers: StateFlow<Int>, results: StateFlow<*>) {
    combine(subscribers, results) { count, search -> count > 0 && search == null }
        .distinctUntilChanged()
        .debounce { if (it) 350L else 0L }
        .first { it }
}
