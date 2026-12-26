package ytslim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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
class MusicViewModel private constructor(preset: Pair<Shelf, UiState<Results>?>?, private val tv: Boolean = false) : ViewModel() {
    constructor() : this(null)
    internal constructor(tv: Boolean) : this(null, tv)

    /** Para as fotos de tela: a página já com [shelf] e [results], sem ler o Histórico. */
    internal constructor(shelf: Shelf, results: UiState<Results>?) : this(shelf to results)

    /** O que aparece antes de buscar: os clipes do histórico, até [MusicShelf.LIMIT] (null: ainda lendo). */
    @Immutable
    data class Shelf(val fromHistory: List<Video>? = null)

    @Immutable
    data class Results(
        val query: String, val videos: List<Video>, val hasMore: Boolean, val loadingMore: Boolean,
        val moreFailed: Boolean = false,
    )

    private val _shelf = MutableStateFlow(Shelf())
    val shelf: StateFlow<Shelf> = _shelf.asStateFlow()

    private val session = SearchSession(viewModelScope, initial = (preset?.second as? UiState.Ready)?.data?.query.orEmpty())
    val query = session.query
    val suggestions = session.suggestions

    /** null: nada buscado (aparece a [shelf]). */
    private val _results = MutableStateFlow<UiState<Results>?>(null)
    val results: StateFlow<UiState<Results>?> = _results.asStateFlow()

    // Antes do init: o viewModelScope roda no Main.immediate e a coleta começa dentro do construtor
    // (declarado depois, ainda seria nulo ali, como o crash da 1.0.11).
    /** O Histórico da conta lido até agora (null: nem o guardado foi lido ainda). */
    private val account = MutableStateFlow<List<Video>?>(null)

    private var blocked = ContentFilters()

    init {
        if (preset != null) {
            _shelf.value = preset.first
            _results.value = preset.second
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
        session.edit(text)
        if (text.isBlank()) clear()
    }

    fun clear() {
        session.clear()
        _results.value = null
    }

    fun type(text: String) {
        val shown = (_results.value as? UiState.Ready)?.data?.query
        session.type(text, shown, onClear = { _results.value = null }) { run(it, live = true) }
    }

    fun settle() = session.settle(_results.value is UiState.Ready)

    fun search(text: String = query.value) {
        val input = text.trim()
        if (input.isNotEmpty() && session.submit(input)) run(input, live = false)
    }

    private fun run(query: String, live: Boolean) {
        val before = if (live) (_results.value as? UiState.Ready)?.data?.copy(loadingMore = false) else null
        _results.value = before?.let { UiState.Ready(it) } ?: UiState.Loading
        session.first(query, FILTERS, live, prepare = { page ->
            val filters = SettingsRepository.current().filters
            val videos = withContext(Dispatchers.Default) { videosOf(page, emptySet(), filters) }
            filters to Results(query, videos, page.hasMore, loadingMore = false)
        }) { result ->
            _results.value = result.fold(
                { (filters, ready) ->
                    blocked = filters
                    UiState.Ready(ready)
                },
                { error -> UiState.Error(error.pageError()) },
            )
        }
    }

    fun loadMore() {
        val current = (_results.value as? UiState.Ready)?.data ?: return
        if (current.loadingMore || !session.canLoadMore) return
        _results.value = UiState.Ready(current.copy(loadingMore = true, moreFailed = false))
        val filters = blocked
        session.next(prepare = { next ->
            withContext(Dispatchers.Default) {
                val known = current.videos.mapTo(HashSet(current.videos.size * 2)) { v -> v.id }
                val added = videosOf(next, known, filters)
                if (added.isEmpty()) current.videos else current.videos + added
            }
        }, onError = {
            _results.value = UiState.Ready(current.copy(loadingMore = false, moreFailed = true))
        }) { videos, hasMore ->
            _results.value = UiState.Ready(current.copy(videos = videos, hasMore = hasMore, loadingMore = false, moreFailed = false))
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
