package ytslim.ui

import android.content.Context
import android.graphics.Canvas
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.Image
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import ytslim.data.SearchItem
import ytslim.data.Video

/** Só os pedidos adiantados entram na fila. As imagens na tela vão direto para o Coil. */
object Thumbnails {
    private const val MAX_REMEMBERED = 3000
    private val downloaded = HashSet<String>()
    private val slots = Semaphore(4)

    /** Imagem vazia devolvida pelo [DiskOnlyDecoder] (o prefetch não grava na memória, só no disco). */
    private object EmptyImage : Image {
        override val size: Long = 0L
        override val width: Int = 0
        override val height: Int = 0
        override val shareable: Boolean = true
        override fun draw(canvas: Canvas) = Unit
    }

    /**
     * Fecha a fonte depois de o [coil3.network.NetworkFetcher] gravar a resposta no cache de disco,
     * sem decodificar JPEG nem disputar as 4 vagas do BitmapFactoryDecoder com os cards na tela.
     */
    private val DiskOnlyDecoder = Decoder.Factory { result: SourceFetchResult, _: Options, _: ImageLoader ->
        Decoder {
            result.source.close()
            DecodeResult(EmptyImage, isSampled = false)
        }
    }

    /** Primeira tela de uma aba carregada por trás. */
    suspend fun prefetch(context: Context, urls: List<String>) = withContext(Dispatchers.IO) {
        val batch = coroutineContext.job
        for (url in urls) if (url.isNotBlank()) {
            launch(start = CoroutineStart.UNDISPATCHED) { fetch(context, url, batch) }
        }
    }

    /** O limite é do app inteiro, inclusive durante o aquecimento das abas. Só lembra sucessos. */
    internal suspend fun fetch(context: Context, url: String, batch: Job) {
        if (known(url)) return
        slots.withPermit {
            // Ao fechar a fila, um pedido cancelado libera a vaga antes do cancelamento
            // chegar aos demais. Não começar outro download de uma fila já encerrada.
            batch.ensureActive()
            if (known(url)) return
            val request = ImageRequest.Builder(context)
                .data(url)
                .decoderFactory(DiskOnlyDecoder)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            if (SingletonImageLoader.get(context).execute(request) is SuccessResult) {
                synchronized(downloaded) {
                    if (downloaded.size >= MAX_REMEMBERED) downloaded.clear()
                    downloaded.add(url)
                }
            }
        }
    }

    private fun known(url: String) = synchronized(downloaded) { url in downloaded }
}

@Composable
fun PrefetchThumbnails(videos: List<Video>, grid: LazyGridState, headerCount: Int = 0) =
    PrefetchImages(videos, grid, headerCount) { it.thumbnailUrl }

/** Um resultado de canal ou playlist também ocupa um índice na grade. */
@Composable
internal fun PrefetchSearchThumbnails(items: List<SearchItem>, grid: LazyGridState) =
    PrefetchImages(items, grid, 0) { item ->
        when (item) {
            is SearchItem.VideoItem -> item.video.thumbnailUrl
            is SearchItem.ChannelItem -> item.channel.thumbnailUrl
            is SearchItem.PlaylistItem -> item.playlist.thumbnailUrl
        }
    }

internal data class ThumbnailViewport<T>(val items: List<T>, val first: Int, val last: Int)

/**
 * Acompanha também a seta segurada na TV e a rolagem contínua no celular. A cada intervalo
 * interessa só a posição mais recente. Um debounce sempre recomeçava e só baixava ao parar.
 */
@Composable
private fun <T> PrefetchImages(items: List<T>, grid: LazyGridState, headerCount: Int, url: (T) -> String?) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val current by rememberUpdatedState(items)
    LaunchedEffect(grid, headerCount, lifecycle) {
        // A tela de listas continua composta atrás do player. Ao abrir o vídeo libera a rede.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(400)
            val positions = snapshotFlow {
                val visible = grid.layoutInfo.visibleItemsInfo
                ThumbnailViewport(current, visible.firstOrNull()?.index ?: 0, visible.lastOrNull()?.index ?: -1)
            }
            // Ler o layout na tela. Criar, cancelar e liberar os pedidos da fila fora dela.
            withContext(Dispatchers.IO) {
                val batch = coroutineContext.job
                followThumbnails(positions.flowOn(Dispatchers.Main.immediate), headerCount, url) {
                    Thumbnails.fetch(context, it, batch)
                }
            }
        }
    }
}

internal suspend fun <T> followThumbnails(
    positions: Flow<ThumbnailViewport<T>>,
    headerCount: Int,
    url: (T) -> String?,
    fetch: suspend (String) -> Unit,
) = coroutineScope {
    val active = HashMap<String, Job>()
    var previous = -1
    var backwards = false
    positions.conflate().collect { (list, first, last) ->
        if (first != previous) backwards = first < previous
        previous = first
        val window = thumbnailWindow(list.size, first, last, headerCount, backwards)
        val wanted = LinkedHashSet<String>()
        for (i in window.ahead) url(list[i])?.takeIf { it.isNotBlank() }?.let(wanted::add)
        // A imagem que acabou de entrar na tela pode estar sendo baixada para o card
        // pelo mesmo pedido do Coil. Não o interromper no momento em que ele mais conta.
        val keep = HashSet(wanted)
        for (i in window.visible) url(list[i])?.let(keep::add)
        val iterator = active.entries.iterator()
        while (iterator.hasNext()) {
            val (key, job) = iterator.next()
            if (key !in keep || job.isCancelled) {
                job.cancel()
                iterator.remove()
            }
        }
        for (key in wanted) {
            // Entrar na fila na ordem dos próximos cartões, sem disputar uma thread por item.
            if (key !in active) active[key] = launch(start = CoroutineStart.UNDISPATCHED) { fetch(key) }
        }
        delay(UPDATE_MS)
    }
}

internal data class ThumbnailWindow(val visible: IntRange, val ahead: IntProgression)

/** Índices dos dados, sem o cabeçalho e sem o rodapé da grade. O mais próximo vem primeiro. */
internal fun thumbnailWindow(size: Int, first: Int, last: Int, headers: Int, backwards: Boolean): ThumbnailWindow {
    if (last < first || size == 0) return ThumbnailWindow(IntRange.EMPTY, IntRange.EMPTY)
    val start = (first - headers).coerceIn(0, size)
    val end = (last + 1 - headers).coerceIn(start, size)
    val ahead = if (backwards) {
        start - 1 downTo maxOf(0, start - AHEAD)
    } else {
        end until minOf(size, end + AHEAD)
    }
    return ThumbnailWindow(start until end, ahead)
}

private const val AHEAD = 24
private const val UPDATE_MS = 120L
