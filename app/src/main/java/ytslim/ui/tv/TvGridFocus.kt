package ytslim.ui.tv

import android.view.KeyEvent
import android.view.View
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import ytslim.ui.LocalTabVisit

/** Trocar de aba recupera a rolagem, mas o foco deve continuar no menu. */
internal val LocalTabsFocused = compositionLocalOf<State<Boolean>?> { null }

/** A lista pode sair da composição ao entrar numa página. Só a chave precisa sobreviver. */
@Composable
internal fun rememberTvGridFocus(
    grid: LazyGridState,
    columns: Int,
    items: List<*>,
    takeFocus: Boolean = false,
): TvGridFocus {
    val last = key(LocalTabVisit.current) { rememberSaveable { arrayOfNulls<String>(1) } }
    val latest = rememberUpdatedState(items)
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val navigation = remember(grid, columns, last, view, rtl) {
        TvGridFocus(grid, columns, last, latest, scope, view, if (rtl) -1 else 1)
    }
    val tabs = LocalTabsFocused.current
    val returning = remember(navigation) { !takeFocus && last[0] != null }
    if (returning) LaunchedEffect(navigation) {
        withFrameNanos { }
        if (tabs?.value != true) navigation.restore()
    }
    return navigation
}

internal class TvGridFocus(
    private val grid: LazyGridState,
    private val columns: Int,
    private val last: Array<String?>,
    private val items: State<List<*>>,
    private val scope: CoroutineScope,
    private val view: View,
    private val right: Int,
) {
    private val restored = last[0]
    var focused: String? = null
        private set
    val mounted = HashMap<String, GridNode>()

    fun focusChanged(key: String, active: Boolean) {
        if (active) {
            focused = key
            last[0] = key
        } else if (focused == key) {
            focused = null
        }
    }

    fun restore(): Boolean =
        restored != null && grid.layoutInfo.visibleItemsInfo.any { it.key == restored } &&
            mounted[restored]?.requestFocus() == true

    // A primeira seta é normal. Só juntamos as seguintes se a fileira de destino ainda não
    // foi montada. Em TV lenta, medir vários cards para cada seta pode prender a thread da tela.
    private var movedThisFrame = false
    private var pending: Move? = null

    private class Move(val origin: String, val list: List<*>, var index: Int, val anchor: Int) {
        var moving = false
        val after = ArrayList<KeyEvent>(2)
    }

    private fun stepFor(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_DOWN -> columns
        KeyEvent.KEYCODE_DPAD_UP -> -columns
        KeyEvent.KEYCODE_DPAD_RIGHT -> right
        KeyEvent.KEYCODE_DPAD_LEFT -> -right
        else -> 0
    }

    val keys = Modifier.onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        val move = pending
        if (move != null) return@onPreviewKeyEvent append(move, key)
        val step = stepFor(key.keyCode)
        if (step == 0) return@onPreviewKeyEvent false
        val origin = focused ?: return@onPreviewKeyEvent false
        val index = mounted[origin]?.index ?: return@onPreviewKeyEvent false
        // Na última fileira incompleta a busca espacial pode escolher um card da fileira de cima.
        if (step == 1 && index == items.value.lastIndex && items.value.size % columns != 0) {
            return@onPreviewKeyEvent true
        }
        key.action == KeyEvent.ACTION_DOWN && prepareMove(key, step, origin, index)
    }

    private fun prepareMove(key: KeyEvent, step: Int, origin: String, index: Int): Boolean {
        val info = grid.layoutInfo
        val visible = info.visibleItemsInfo
        val current = visible.firstOrNull { it.key == origin }
        if (current != null && (step == 1 || step == -1)) return false
        val repeated = movedThisFrame
        if (!repeated) {
            movedThisFrame = true
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                withFrameNanos { }
                movedThisFrame = false
                pending?.let { finish(it) }
            }
        }
        // Ao inverter o sentido, a animação anterior pode tirar o card da área visível por
        // um quadro. Ele ainda tem o foco. Partir de sua posição evita trocar de coluna.
        val height = (current ?: visible.firstOrNull() ?: return false).size.height
        val anchor = (info.viewportSize.height - height).coerceAtLeast(0) * 0.45f
        if (current == null) {
            if (index !in items.value.indices) return false
            val move = Move(origin, items.value, index, anchor.toInt())
            pending = move
            return append(move, key)
        }
        val next = current.index + step
        val row = next - current.column
        if (row !in 0 until info.totalItemsCount || visible.any { it.index == row }) return false
        val gap = info.mainAxisItemSpacing
        if (repeated && next in items.value.indices) {
            pending = Move(origin, items.value, next, anchor.toInt())
            return true
        }
        // Toque isolado na borda. Mantém a fileira atual visível e deixa o Compose escolher o vizinho.
        val y = if (step > 0) {
            minOf(anchor, (info.viewportEndOffset - height - gap - 1).toFloat())
        } else {
            maxOf(anchor, (info.viewportStartOffset + gap + 1).toFloat())
        }
        val delta = current.offset.y - y
        if (delta * step > 0) grid.dispatchRawDelta(delta)
        return false
    }

    private fun append(move: Move, key: KeyEvent): Boolean {
        val step = stepFor(key.keyCode)
        if (step == 0 && key.keyCode !in OkKeys) {
            if (key.keyCode == KeyEvent.KEYCODE_BACK) pending = null
            return false
        }
        if (!move.moving && move.after.isEmpty() && step != 0) {
            if (key.action != KeyEvent.ACTION_DOWN) return true
            if (step == 1 && move.index == move.list.lastIndex && move.list.size % columns != 0) return true
            val next = move.index + step
            if (next in move.list.indices && (step == columns || step == -columns || next / columns == move.index / columns)) {
                move.index = next
                return true
            }
        }
        // Uma saída da grade ou um OK pertence ao novo card. Preserva a ordem da pressão
        // e da soltura sem repassar o evento Android original, que pode ser reciclado.
        move.after.add(KeyEvent(key))
        return true
    }

    private suspend fun finish(move: Move) {
        try {
            if (focused != move.origin || items.value !== move.list) return
            move.moving = true
            if (grid.layoutInfo.visibleItemsInfo.none { it.index == move.index }) {
                grid.scrollToItem(move.index, -move.anchor)
            }
            if (pending !== move || items.value !== move.list || focused != move.origin) return
            val item = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.index == move.index } ?: return
            val key = item.key as? String ?: return
            pending = null
            if (focused != key && mounted[key]?.requestFocus() != true) return
            if (focused == key) move.after.forEach { view.dispatchKeyEvent(it) }
        } finally {
            if (pending === move) pending = null
        }
    }
}

/** Guarda somente os cards montados. O próprio nó recebe eventos e pode pedir o foco do item. */
internal fun Modifier.gridItem(navigation: TvGridFocus, key: String, index: Int): Modifier =
    then(GridItem(navigation, key, index))

private data class GridItem(val navigation: TvGridFocus, val key: String, val index: Int) :
    ModifierNodeElement<GridNode>() {
    override fun create() = GridNode(navigation, key, index)
    override fun update(node: GridNode) = node.bind(navigation, key, index)

    override fun InspectorInfo.inspectableProperties() {
        name = "tvGridItem"
    }
}

internal class GridNode(private var navigation: TvGridFocus, private var key: String, index: Int) :
    Modifier.Node(), FocusEventModifierNode, FocusRequesterModifierNode {
    var index: Int = index
        private set

    override fun onAttach() {
        navigation.mounted[key] = this
    }

    override fun onDetach() {
        if (navigation.mounted[key] === this) {
            navigation.mounted.remove(key)
            navigation.focusChanged(key, false)
        }
    }

    fun bind(newNavigation: TvGridFocus, newKey: String, newIndex: Int) {
        index = newIndex
        if (newNavigation === navigation && newKey == key) return
        if (isAttached) onDetach()
        navigation = newNavigation
        key = newKey
        if (isAttached) onAttach()
    }

    override fun onFocusEvent(focusState: FocusState) = navigation.focusChanged(key, focusState.hasFocus)
}
