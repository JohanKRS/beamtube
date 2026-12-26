package ytslim.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

/**
 * Os vídeos relacionados a [videoId], de título [title] (o menu do toque longo, 1.0.15; do mesmo
 * assunto desde a 1.0.16). A primeira página costuma já ter chegado quando a tela abre: o menu
 * começou a pedir a página do vídeo e a busca por assunto. As outras vêm conforme a lista
 * rola. Os filtros (canais bloqueados, tópicos de "see less") valem na hora
 * de mostrar, fora da thread da tela.
 *
 * Os filtros de data, duração e ordem (pedido do Johan, 2026-11-30: "filtrar por duração, data,
 * essas coisas que nem tem no Explorar") vão para a busca por assunto, que o YouTube já devolve
 * filtrada; da lista ao lado do vídeo, o app olha cada um. A tela abre com os da última vez
 * ([RelatedVideos.filters]), e mudar um filtro busca de novo.
 */
class RelatedViewModel(private val videoId: String, private val title: String) : ViewModel() {
    private sealed interface Raw {
        data object Loading : Raw
        data class Error(val reason: PageError) : Raw
        data class Loaded(val pages: List<List<Video>>, val lastPage: RelatedVideos.Page, val loadingMore: Boolean) : Raw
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

    init {
        reload()
    }

    private fun content(raw: Raw, filters: ContentFilters): UiState<VideoListContent> = when (raw) {
        Raw.Loading -> UiState.Loading
        is Raw.Error -> UiState.Error(raw.reason)
        is Raw.Loaded -> UiState.Ready(
            VideoListContent(RelatedVideos.keep(videoId, raw.pages, filters), raw.lastPage.hasMore, raw.loadingMore),
        )
    }

    fun reload() {
        job?.cancel()
        raw.value = Raw.Loading
        val filters = _filters.value
        job = viewModelScope.launch {
            val result = runCatching {
                RelatedVideos.first(videoId, title, filters, SettingsRepository.current().filters)
            }
            ensureActive()
            val first = result.getOrElse {
                raw.value = Raw.Error(it.pageError())
                return@launch
            }
            fillScreen(Raw.Loaded(listOf(first.videos), first, loadingMore = false), filters)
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
        val loaded = raw.value as? Raw.Loaded ?: return
        if (!loaded.lastPage.hasMore || loaded.loadingMore || job?.isActive == true) return
        raw.value = loaded.copy(loadingMore = true)
        val filters = _filters.value
        job = viewModelScope.launch {
            val next = nextPage(loaded, filters)
            if (next == null) raw.value = loaded else fillScreen(next, filters)
        }
    }

    /** Se a rede falhar mantém os resultados e o botão de carregar mais para tentar de novo. */
    private suspend fun nextPage(loaded: Raw.Loaded, filters: SearchFilters): Raw.Loaded? {
        val next = runCatching { RelatedVideos.more(loaded.lastPage, filters) }.getOrNull()
        currentCoroutineContext().ensureActive()
        return next?.let { Raw.Loaded(loaded.pages + listOf(it.videos), it, loadingMore = false) }
    }

    /**
     * Mesmo sem filtros, uma estreia pode deixar a primeira página vazia depois de retirar o
     * próprio vídeo e as cópias. Enquanto houver tentativas, mostra os resultados parciais ou
     * mantém o carregamento inicial. Uma troca de filtro cancela toda a sequência.
     */
    private suspend fun fillScreen(first: Raw.Loaded, filters: SearchFilters) {
        var loaded = first
        val minimum = if (filters.isDefault) RelatedVideos.MIN_RESULTS else MIN_ON_SCREEN
        for (attempt in 1..MAX_AUTO_PAGES) {
            if (!loaded.lastPage.hasMore) break
            val shown = withContext(Dispatchers.Default) {
                RelatedVideos.keep(videoId, loaded.pages, contentFilters.value).size
            }
            if (shown >= minimum) break
            if (shown > 0) raw.value = loaded.copy(loadingMore = true)
            loaded = nextPage(loaded, filters) ?: break
        }
        raw.value = loaded
    }

    private companion object {
        const val MIN_ON_SCREEN = 12
        const val MAX_AUTO_PAGES = 3
    }
}
