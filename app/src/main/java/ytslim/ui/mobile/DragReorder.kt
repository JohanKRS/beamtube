package ytslim.ui.mobile

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.sign

/** A linha cresce um pouco ao ser levantada. O toque dentro dela usa a mesma escala. */
internal const val LIFT_SCALE = 1.03f

private const val RAMP_SECONDS = 1.2f
private const val START_ROWS_PER_SECOND = 2f
private const val MAX_ROWS_PER_SECOND = 16f

// Os offsets da grade incluem o espaço atrás das barras do app e do sistema.
private val LazyGridLayoutInfo.contentTop get() = viewportStartOffset + beforeContentPadding
private val LazyGridLayoutInfo.contentBottom get() = viewportEndOffset - afterContentPadding

/**
 * Arrastar para mudar a ordem numa [androidx.compose.foundation.lazy.grid.LazyVerticalGrid] (as
 * playlists do usuário no celular e no tablet). Segurar o vídeo pega ele (sem alça nem ícone na
 * linha: pedido do Johan, 2026-11-03); ele segue o dedo, os outros abrem espaço, e perto da borda
 * a lista rola sozinha. Ao soltar, [onDrop] manda a posição nova para a conta (sem um modo de
 * reordenar antes).
 *
 * Os itens que se movem têm como chave a mesma de [keys], na ordem da lista; os outros itens (o
 * fim da lista) ficam parados.
 */
@Stable
class DragReorderState internal constructor(
    private val grid: LazyGridState,
    private val keys: State<List<Any>>,
    private val onMove: State<(Int, Int) -> Unit>,
    private val onDrop: State<() -> Unit>,
) {
    /** O vídeo pego, ou null. */
    var draggingKey by mutableStateOf<Any?>(null)
        private set

    private var dragged by mutableStateOf<Offset?>(null)
    private var initialOffset by mutableStateOf(IntOffset.Zero)
    private var grabY = 0f
    private var rowHeight = 0
    private var pendingIndex: Int? = null
    private var pinFirst = false

    private val draggingItem: LazyGridItemInfo?
        get() = draggingKey?.let { key -> grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } }

    /** Quanto o vídeo pego está deslocado do lugar dele na grade (para o graphicsLayer). */
    val offset: Offset
        get() = draggingItem?.let {
            val delta = dragged ?: Offset.Zero
            Offset(initialOffset.x + delta.x - it.offset.x, initialOffset.y + delta.y - it.offset.y)
        } ?: Offset.Zero

    /** Pega o vídeo [key]. */
    internal fun start(key: Any, at: Offset) {
        val item = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        draggingKey = key
        initialOffset = item.offset
        grabY = item.offset.y + at.y
        rowHeight = item.size.height
        dragged = null
        pendingIndex = null
    }

    /** Solta o vídeo onde ele está. */
    internal fun stop() {
        if (draggingKey == null) return
        draggingKey = null
        dragged = null
        onDrop.value()
    }

    internal fun drag(distance: Offset) {
        if (draggingKey == null) return
        dragged = distance
        moveToTarget()
    }

    /** De -1 no topo a +1 embaixo. O dedo entra na faixa antes de sair da parte útil da lista. */
    private fun edge(): Float {
        val distance = dragged ?: return 0f
        val info = grid.layoutInfo
        val top = info.contentTop
        val bottom = info.contentBottom
        val band = minOf(rowHeight.toFloat(), (bottom - top) * 0.3f)
        if (band <= 0f) return 0f
        val y = grabY + distance.y
        return when {
            y < top + band && grid.canScrollBackward -> ((y - top) / band - 1f).coerceAtLeast(-1f)
            y > bottom - band && grid.canScrollForward -> (1f - (bottom - y) / band).coerceAtMost(1f)
            else -> 0f
        }
    }

    /** Continua mesmo com o dedo parado. Sair da faixa ou trocar de sentido zera a aceleração. */
    internal suspend fun autoScroll() {
        snapshotFlow { edge().sign }.collectLatest { direction ->
            if (direction == 0f) return@collectLatest
            var last = withFrameNanos { it }
            var elapsed = 0f
            while (true) {
                val now = withFrameNanos { it }
                val proximity = edge()
                if (proximity.sign != direction) break
                // Mesmo se um quadro atrasar, avance no máximo meia linha por vez.
                val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(0.5f / MAX_ROWS_PER_SECOND)
                last = now
                elapsed = (elapsed + seconds).coerceAtMost(RAMP_SECONDS)
                val speed = lerp(START_ROWS_PER_SECOND, MAX_ROWS_PER_SECOND, elapsed / RAMP_SECONDS)
                // Perto do centro, deixe espaço para ajustar uma posição de cada vez.
                val step = rowHeight * speed * seconds * proximity * lerp(0.35f, 1f, abs(proximity))
                if (grid.scrollBy(step) != 0f) moveToTarget()
            }
        }
    }

    private fun moveToTarget() {
        val item = draggingItem ?: return
        val distance = dragged ?: return
        val info = grid.layoutInfo
        // O alvo continua na grade mesmo se o dedo passar da borda ou cair no vão entre vídeos.
        val lastTop = maxOf(info.contentTop, info.contentBottom - rowHeight)
        val top = (initialOffset.y + distance.y).coerceIn(info.contentTop.toFloat(), lastTop.toFloat())
        val left = initialOffset.x + distance.x
        val target = info.visibleItemsInfo.minWithOrNull(
            compareBy<LazyGridItemInfo> {
                if (it.contentType == item.contentType) abs(it.offset.y - top) else Float.MAX_VALUE
            }.thenBy { abs(it.offset.x - left) },
        ) ?: return
        if (target.key == item.key && pendingIndex == null) return
        // Mais de um evento pode chegar no mesmo quadro. O ViewModel já moveu o vídeo, mas as
        // chaves que a grade mostra ainda são as do quadro anterior.
        val ids = keys.value
        val from = pendingIndex ?: ids.indexOf(item.key)
        val to = ids.indexOf(target.key)
        if (from < 0 || to < 0 || from == to) return
        pendingIndex = to
        if (item.index == grid.firstVisibleItemIndex || target.index == grid.firstVisibleItemIndex) {
            pinFirst = true
        }
        onMove.value(from, to)
    }

    /**
     * Ao trocar o primeiro visível, fixa a rolagem quando a nova ordem entra na grade. Antes
     * disso uma medida da lista antiga pode prender a grade à chave errada e soltar o vídeo.
     */
    internal fun onItemsApplied() {
        pendingIndex = null
        if (!pinFirst) return
        pinFirst = false
        grid.requestScrollToItem(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
    }
}

@Composable
fun rememberDragReorderState(
    grid: LazyGridState,
    keys: List<Any>,
    onMove: (Int, Int) -> Unit,
    onDrop: () -> Unit,
): DragReorderState {
    val currentKeys = rememberUpdatedState(keys)
    val currentMove = rememberUpdatedState(onMove)
    val currentDrop = rememberUpdatedState(onDrop)
    val state = remember(grid) { DragReorderState(grid, currentKeys, currentMove, currentDrop) }
    SideEffect { state.onItemsApplied() }
    LaunchedEffect(state) { state.autoScroll() }
    return state
}

/**
 * Na linha de um vídeo: segurar pega ele ([onLift] avisa, para a vibração), e arrastar move. Fica
 * depois do clique da linha na cadeia de modificadores, para soltar sem arrastar não abrir o vídeo.
 * Rolar a lista ou deslizar para o lado antes do tempo do toque longo cancela a pegada.
 *
 * Segurar e soltar sem arrastar (o dedo não andou mais que o toque) chama [onHold] com o ponto
 * onde o dedo desceu: é o menu do vídeo (1.0.15), o mesmo das outras listas.
 */
fun Modifier.dragReorderOnLongPress(
    state: DragReorderState,
    key: Any,
    onLift: () -> Unit,
    onHold: ((Offset) -> Unit)? = null,
): Modifier =
    pointerInput(state, key, onHold) {
        var at = Offset.Zero
        var moved = Offset.Zero
        var farthest = 0f
        detectDragGesturesAfterLongPress(
            onDragStart = { start ->
                at = start
                moved = Offset.Zero
                farthest = 0f
                onLift()
                state.start(key, start)
            },
            onDrag = { change, amount ->
                change.consume()
                // O evento vem na escala da linha ampliada. A rolagem e a posição são as da grade.
                moved += amount * LIFT_SCALE
                farthest = maxOf(farthest, moved.getDistance())
                if (farthest >= viewConfiguration.touchSlop) state.drag(moved)
            },
            onDragEnd = {
                state.stop()
                if (farthest < viewConfiguration.touchSlop) onHold?.invoke(at)
            },
            onDragCancel = state::stop,
        )
    }
