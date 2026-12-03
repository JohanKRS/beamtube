package ytslim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ytslim.data.ContentFilters
import ytslim.data.LibraryRepository
import ytslim.data.ListCache
import ytslim.data.MusicRules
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
 * do Histórico. Escolher um clipe começa a rádio de clipes parecidos.
 *
 * Abre na hora com o Histórico guardado no aparelho ([ListCache]) e depois troca pela primeira
 * página do Histórico da conta (o Histórico saiu da barra de baixo e pode ficar dias sem abrir).
 */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MusicViewModel private constructor(preset: Pair<Shelf, UiState<Results>?>?) : ViewModel() {
    constructor() : this(null)

    /** Para as fotos de tela: a página já com [shelf] e [results], sem ler o Histórico. */
    internal constructor(shelf: Shelf, results: UiState<Results>?) : this(shelf to results)

    /** O que aparece antes de buscar: os clipes do Histórico (null: ainda lendo). */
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

    val suggestions: StateFlow<List<String>> = _query
        .debounce(250)
        .distinctUntilChanged()
        .mapLatest { text ->
            val done = (_results.value as? UiState.Ready)?.data?.query
            if (text.isBlank() || text == done) emptyList() else runCatching { SearchRepository.suggestions(text) }.getOrDefault(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var lastPage: SearchPage? = null
    private var blocked = ContentFilters()
    private var job: Job? = null

    init {
        if (preset != null) {
            _shelf.value = preset.first
            _results.value = preset.second
            (preset.second as? UiState.Ready)?.let { _query.value = it.data.query }
        } else viewModelScope.launch {
            val saved = runCatching { ListCache.read(HISTORY) }.getOrNull()?.videos
            if (saved != null) _shelf.value = Shelf(clipsOf(saved))
            val fresh = runCatching { LibraryRepository.history().videos }.getOrNull()
            if (fresh != null) _shelf.value = Shelf(clipsOf(fresh)) else if (saved == null) _shelf.value = Shelf(emptyList())
        }
    }

    private suspend fun clipsOf(history: List<Video>): List<Video> {
        val filters = SettingsRepository.settings.first().filters
        return withContext(Dispatchers.Default) {
            history.filter { MusicRules.looksLikeClip(it) && !TopicRules.isBlocked(it, filters) }.distinctBy { it.id }.take(MAX_SHELF)
        }
    }

    fun onQueryChange(text: String) {
        _query.value = text
        // Apagar o texto volta para os clipes tocados e o Histórico.
        if (text.isBlank()) clear()
    }

    fun clear() {
        job?.cancel()
        lastPage = null
        _results.value = null
    }

    fun search(text: String = _query.value) {
        val query = text.trim()
        if (query.isEmpty()) return
        _query.value = query
        job?.cancel()
        _results.value = UiState.Loading
        job = viewModelScope.launch {
            _results.value = runCatching { SearchRepository.search(query, FILTERS) to SettingsRepository.settings.first().filters }.fold(
                { (page, filters) ->
                    lastPage = page
                    blocked = filters
                    UiState.Ready(Results(query, videosOf(page, emptySet()), page.hasMore, loadingMore = false))
                },
                { UiState.Error(it.toMessage()) },
            )
        }
    }

    fun loadMore() {
        val current = (_results.value as? UiState.Ready)?.data ?: return
        val page = lastPage ?: return
        if (!page.hasMore || current.loadingMore) return
        _results.value = UiState.Ready(current.copy(loadingMore = true))
        job = viewModelScope.launch {
            val next = runCatching { SearchRepository.more(page) }.getOrNull()
            lastPage = next ?: SearchPage(emptyList(), null)
            val added = next?.let { videosOf(it, current.videos.mapTo(HashSet()) { v -> v.id }) }.orEmpty()
            _results.value = UiState.Ready(current.copy(videos = current.videos + added, hasMore = next?.hasMore == true, loadingMore = false))
        }
    }

    /**
     * Só os vídeos que podem ser clipes ([MusicRules.ruledOut]: sem áudio oficial, letra, Shorts,
     * lives...) e de canais não bloqueados. Os canais e as playlists ficam na Busca.
     */
    private fun videosOf(page: SearchPage, known: Set<String>): List<Video> =
        page.items.mapNotNull { (it as? SearchItem.VideoItem)?.video }
            .filter { it.id !in known && !MusicRules.ruledOut(it) && !TopicRules.isBlocked(it, blocked) }
            .distinctBy { it.id }

    private companion object {
        val FILTERS = SearchFilters(type = ResultType.VIDEO)
        const val HISTORY = "history"
        const val MAX_SHELF = 40
    }
}
