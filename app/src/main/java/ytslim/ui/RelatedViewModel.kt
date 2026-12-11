package ytslim.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ytslim.data.ContentFilters
import ytslim.data.RelatedVideos
import ytslim.data.SearchFilters
import ytslim.data.SettingsRepository
import ytslim.data.Video
import ytslim.data.VideoPage

/**
 * Os vídeos relacionados a [videoId], de título [title] (o menu do toque longo, 1.0.15; do mesmo
 * assunto desde a 1.0.16). A primeira página costuma já ter chegado quando a tela abre: o menu
 * pediu a página do vídeo e a busca pelo título assim que apareceu. As outras vêm conforme a lista
 * rola. Os filtros (canais bloqueados, tópicos de "see less") valem na hora
 * de mostrar, fora da thread da tela.
 *
 * Os filtros de data, duração e ordem (pedido do Johan, 2026-11-30: "filtrar por duração, data,
 * essas coisas que nem tem no Explorar") vão para a busca pelo título, que o YouTube já devolve
 * filtrada; da lista ao lado do vídeo, o app olha cada um. A tela abre com os da última vez
 * ([RelatedVideos.filters]), e mudar um filtro busca de novo.
 */
class RelatedViewModel(private val videoId: String, private val title: String) : ViewModel() {
    private sealed interface Raw {
        data object Loading : Raw
        data class Error(val message: String) : Raw
        data class Loaded(val pages: List<List<Video>>, val lastPage: VideoPage, val loadingMore: Boolean) : Raw
    }

    private val raw = MutableStateFlow<Raw>(Raw.Loading)
    private val contentFilters = SettingsRepository.settings
        .map { it.filters }
        .distinctUntilChanged { a, b -> a.blocked == b.blocked && a.excluded == b.excluded }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ContentFilters())

    private val _filters = MutableStateFlow(RelatedVideos.filters)
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    val state: StateFlow<UiState<VideoListContent>> = combine(raw, contentFilters, ::content)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    private var job: Job? = null

    /** Páginas pedidas sozinhas desde o último pedido da pessoa ([fillScreen]). */
    private var autoPages = 0

    init {
        reload()
    }

    private fun content(raw: Raw, filters: ContentFilters): UiState<VideoListContent> = when (raw) {
        Raw.Loading -> UiState.Loading
        is Raw.Error -> UiState.Error(raw.message)
        is Raw.Loaded -> UiState.Ready(
            VideoListContent(RelatedVideos.keep(videoId, raw.pages, filters), raw.lastPage.hasMore, raw.loadingMore),
        )
    }

    fun reload() {
        job?.cancel()
        autoPages = 0
        raw.value = Raw.Loading
        val filters = _filters.value
        job = viewModelScope.launch {
            raw.value = runCatching { RelatedVideos.first(videoId, title, filters) }.fold(
                { Raw.Loaded(listOf(it.videos), it, loadingMore = false) },
                { Raw.Error(it.toMessage()) },
            )
            fillScreen()
        }
    }

    /**
     * Outros filtros: a busca recomeça com eles (a lista de agora sai, porque foi a pessoa que
     * pediu), e a próxima tela de relacionados abre com eles.
     */
    fun setFilters(filters: SearchFilters) {
        if (filters == _filters.value) return
        _filters.value = filters
        RelatedVideos.filters = filters
        reload()
    }

    fun loadMore() {
        autoPages = 0
        more()
    }

    private fun more() {
        val loaded = raw.value as? Raw.Loaded ?: return
        if (!loaded.lastPage.hasMore || loaded.loadingMore || job?.isActive == true) return
        raw.value = loaded.copy(loadingMore = true)
        val filters = _filters.value
        job = viewModelScope.launch {
            // Sem rede, a lista para onde está, com o "Load more" para tentar de novo.
            val next = runCatching { RelatedVideos.more(loaded.lastPage, filters) }.getOrNull()
            raw.value = if (next == null) {
                loaded.copy(loadingMore = false)
            } else {
                Raw.Loaded(loaded.pages + listOf(next.videos), next, loadingMore = false)
            }
            if (next != null) fillScreen()
        }
    }

    /**
     * Com filtros, a tela pode ficar com poucos vídeos (o "30 minutos ou mais" corta parte da busca;
     * a lista ao lado quase nunca passa por "Today"): o app pede mais algumas páginas sozinho, até
     * encher a primeira tela, sem passar de [MAX_AUTO_PAGES].
     */
    private suspend fun fillScreen() {
        if (_filters.value.isDefault || autoPages >= MAX_AUTO_PAGES) return
        val loaded = raw.value as? Raw.Loaded ?: return
        if (!loaded.lastPage.hasMore) return
        val shown = withContext(Dispatchers.Default) { RelatedVideos.keep(videoId, loaded.pages, contentFilters.value).size }
        if (shown >= MIN_ON_SCREEN) return
        autoPages++
        job = null
        more()
    }

    private companion object {
        const val MIN_ON_SCREEN = 12
        const val MAX_AUTO_PAGES = 3
    }
}
