package ytslim.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ytslim.data.ContentFilters
import ytslim.data.RelatedVideos
import ytslim.data.SettingsRepository
import ytslim.data.Video
import ytslim.data.VideoPage

/**
 * Os vídeos relacionados a [videoId], de título [title] (o menu do toque longo, 1.0.15; do mesmo
 * assunto desde a 1.0.16). A primeira página costuma já ter chegado quando a tela abre: o menu
 * pediu a página do vídeo e a busca pelo título assim que apareceu. As outras vêm conforme a lista
 * rola. Os filtros (canais bloqueados, tópicos de "see less") valem na hora
 * de mostrar, fora da thread da tela.
 */
class RelatedViewModel(private val videoId: String, private val title: String) : ViewModel() {
    private sealed interface Raw {
        data object Loading : Raw
        data class Error(val message: String) : Raw
        data class Loaded(val pages: List<List<Video>>, val lastPage: VideoPage, val loadingMore: Boolean) : Raw
    }

    private val raw = MutableStateFlow<Raw>(Raw.Loading)
    private val filters = SettingsRepository.settings
        .map { it.filters }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, ContentFilters())

    val state: StateFlow<UiState<VideoListContent>> = combine(raw, filters, ::content)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    private var job: Job? = null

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
        raw.value = Raw.Loading
        job = viewModelScope.launch {
            raw.value = runCatching { RelatedVideos.first(videoId, title) }.fold(
                { Raw.Loaded(listOf(it.videos), it, loadingMore = false) },
                { Raw.Error(it.toMessage()) },
            )
        }
    }

    fun loadMore() {
        val loaded = raw.value as? Raw.Loaded ?: return
        if (!loaded.lastPage.hasMore || loaded.loadingMore || job?.isActive == true) return
        raw.value = loaded.copy(loadingMore = true)
        job = viewModelScope.launch {
            // Sem rede, a lista para onde está, com o "Load more" para tentar de novo.
            val next = runCatching { RelatedVideos.more(loaded.lastPage) }.getOrNull()
            raw.value = if (next == null) {
                loaded.copy(loadingMore = false)
            } else {
                Raw.Loaded(loaded.pages + listOf(next.videos), next, loadingMore = false)
            }
        }
    }
}
