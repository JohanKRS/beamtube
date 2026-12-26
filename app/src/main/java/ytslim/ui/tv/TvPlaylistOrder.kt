package ytslim.ui.tv

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ytslim.data.Video

/** A grade de vídeos da TV usa as mesmas colunas para navegar e para mover. */
internal const val VIDEO_COLUMNS = 4

/** Uma soltura cancelada pelo Android não pode gravar a nova posição na conta. */
@Composable
internal fun Modifier.playlistOk(onClick: () -> Unit): Modifier {
    val click by rememberUpdatedState(onClick)
    return then(remember {
        var down: Int? = null
        Modifier.onFocusChanged { if (!it.isFocused) down = null }
            .onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                if (key.keyCode !in OkKeys) return@onPreviewKeyEvent false
                when (event.type) {
                    KeyEventType.KeyDown -> if (key.repeatCount == 0) down = key.keyCode
                    KeyEventType.KeyUp -> {
                        val confirm = down == key.keyCode && !key.isCanceled
                        down = null
                        if (confirm) click()
                    }
                }
                true
            }
    })
}

/**
 * Prévia de uma inserção. Cada card visível consulta sua posição de origem em tempo constante.
 * Sem copiar uma playlist grande a cada seta, nem alterar a fila de reprodução antes do OK.
 */
internal data class TvPlaylistMove(val key: String, val from: Int, val to: Int, val destinationKey: String) {
    fun source(index: Int): Int = when {
        index == to -> from
        index >= from && index < to -> index + 1
        index > to && index <= from -> index - 1
        else -> index
    }

    // Uma página a mais é normal. Se uma atualização substituiu o vídeo ou o vizinho,
    // não se deve mover quem passou a ocupar as mesmas posições.
    fun matches(videos: List<Video>): Boolean =
        videos.getOrNull(from)?.rowKey == key && videos.getOrNull(to)?.rowKey == destinationKey

    fun next(direction: Key, count: Int, rtl: Boolean): Int {
        val column = to % VIDEO_COLUMNS
        val row = to - column
        return when (direction) {
            Key.DirectionUp -> if (row == 0) to else to - VIDEO_COLUMNS
            Key.DirectionDown -> if (row + VIDEO_COLUMNS >= count) to else minOf(to + VIDEO_COLUMNS, count - 1)
            Key.DirectionLeft, Key.DirectionRight -> {
                val step = if ((direction == Key.DirectionRight) != rtl) 1 else -1
                if (column + step in 0 until VIDEO_COLUMNS && to + step < count) to + step else to
            }
            else -> to
        }
    }
}

/** Só existe uma prévia por vez. Soltar confirma uma única vez, Voltar descarta a prévia. */
@Stable
internal class TvPlaylistOrder(private val submit: (TvPlaylistMove) -> Unit) {
    var held by mutableStateOf<TvPlaylistMove?>(null)
        private set
    private var landing by mutableStateOf<Pair<String, Int>?>(null)

    fun select(key: String, index: Int, videos: List<Video>) {
        val picked = held
        if (picked == null) {
            if (videos.getOrNull(index)?.rowKey != key) return
            landing = null
            held = TvPlaylistMove(key, index, index, key)
        } else if (picked.key == key) {
            if (!picked.matches(videos)) return cancel(videos)
            held = null
            landing = key to picked.to
            if (picked.from != picked.to) submit(picked)
        }
    }

    fun cancel(updated: List<Video>? = null) {
        val picked = held ?: return
        held = null
        // Se uma atualização tirou o card da grade, devolve o foco ao vizinho. Nunca
        // reaplica a mudança ao vídeo que herdou a posição do original.
        landing = when {
            updated == null || updated.getOrNull(picked.from)?.rowKey == picked.key -> picked.key to picked.from
            updated.isEmpty() -> null
            else -> {
                val index = updated.indexOfFirst { it.rowKey == picked.key }.takeIf { it >= 0 }
                    ?: minOf(picked.from, updated.lastIndex)
                updated[index].rowKey to index
            }
        }
    }

    /** Lê a posição atual em cada repetição, inclusive quando várias setas chegam no mesmo quadro. */
    fun arrow(direction: Key, videos: List<Video>, rtl: Boolean) {
        val picked = held ?: return
        if (!picked.matches(videos)) return cancel(videos)
        val to = picked.next(direction, videos.size, rtl)
        if (to != picked.to) held = picked.copy(to = to, destinationKey = videos[to].rowKey)
    }

    @Composable
    fun Modifier.controls(grid: LazyGridState, navigation: TvGridFocus, videos: List<Video>): Modifier {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val picked = held
        val target = picked?.let { it.key to it.to } ?: landing
        val valid = picked == null || picked.matches(videos)
        // Posicionar na mesma medição que aplica a prévia ou a devolve à origem.
        // Só rolar depois da primeira medição mostraria, por um quadro, uma fileira sem foco.
        if (valid && target != null) SideEffect {
            val index = target.second
            val info = grid.layoutInfo
            val cell = info.visibleItemsInfo.firstOrNull { it.index == index }
            if (cell == null || cell.offset.y < 0 || cell.offset.y + cell.size.height > info.viewportEndOffset) {
                val height = cell?.size?.height ?: info.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
                val anchor = (info.viewportSize.height - height).coerceAtLeast(0) * 0.45f
                grid.requestScrollToItem(index, -anchor.toInt())
            }
        }
        LaunchedEffect(target, valid, picked != null) {
            if (!valid) return@LaunchedEffect cancel(videos)
            val (key, index) = target ?: return@LaunchedEffect
            // Ao confirmar, a lista definitiva pode chegar um quadro depois da prévia.
            for (attempt in 0 until 4) {
                val node = navigation.mounted[key]
                if (node != null && node.index == index && node.requestFocus()) break
                withFrameNanos { }
            }
            // A próxima atualização da lista não deve trazer de volta um destino antigo.
            if (picked == null && landing == target) landing = null
        }
        return onPreviewKeyEvent { event ->
            if (held == null) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown -> {
                    if (event.type == KeyEventType.KeyDown) arrow(event.key, videos, rtl)
                    true
                }
                else -> false
            }
        }
    }
}
