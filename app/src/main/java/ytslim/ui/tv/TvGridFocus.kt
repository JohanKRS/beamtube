package ytslim.ui.tv

import android.view.KeyEvent
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import ytslim.ui.LocalTabVisit

/** Trocar de aba recupera a rolagem, mas o foco deve continuar no menu. */
internal val LocalTabsFocused = compositionLocalOf<State<Boolean>?> { null }

/**
 * A lista pode sair da composição ao entrar numa página. Guarda só a chave, sem reexecutar a
 * composição da grade a cada seta. O foco normal (inclusive ao sair para o menu) é do Compose.
 */
@Composable
internal fun rememberTvGridFocus(grid: LazyGridState, columns: Int, takeFocus: Boolean = false): TvGridFocus {
    val last = key(LocalTabVisit.current) { rememberSaveable { arrayOfNulls<String>(1) } }
    val navigation = remember(grid, columns, last) { TvGridFocus(grid, columns, last) }
    val tabs = LocalTabsFocused.current
    // Se a própria página já vai pedir o foco, ela chama restore antes de recorrer ao primeiro card.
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
) {
    private val restored = last[0]
    private val target = FocusRequester()
    private var focused: String? = null

    fun targetFor(key: String): FocusRequester? = target.takeIf { key == restored }

    fun focusChanged(key: String, active: Boolean) {
        if (active) {
            focused = key
            last[0] = key
        } else if (focused == key) {
            focused = null
        }
    }

    fun restore(): Boolean =
        restored != null && grid.layoutInfo.visibleItemsInfo.any { it.key == restored } && target.requestFocus()

    val keys = Modifier.onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        if (key.action == KeyEvent.ACTION_DOWN) {
            when (key.keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> prepareRow(1)
                KeyEvent.KEYCODE_DPAD_UP -> prepareRow(-1)
            }
        }
        false
    }

    /**
     * Com a seta segurada a próxima tecla pode chegar antes da animação da linha anterior.
     * Quando a próxima linha ainda não existe, a busca espacial pode falhar ou mudar de coluna.
     * Só neste caso adianta a rolagem até a linha atual, sincronicamente, antes de o Compose
     * escolher o vizinho. Sem fila de animações, descarte de teclas ou atraso no toque normal.
     */
    private fun prepareRow(direction: Int) {
        val key = focused ?: return
        val info = grid.layoutInfo
        val visible = info.visibleItemsInfo
        val current = visible.firstOrNull { it.key == key } ?: return
        val next = current.index - current.column + direction * columns
        if (next !in 0 until info.totalItemsCount || visible.any { it.index == next }) return
        val gap = info.mainAxisItemSpacing
        val height = current.size.height
        val anchor = (info.viewportSize.height - height).coerceAtLeast(0) * 0.45f
        val y = if (direction > 0) {
            minOf(anchor, (info.viewportEndOffset - height - gap - 1).toFloat())
        } else {
            maxOf(anchor, (info.viewportStartOffset + gap + 1).toFloat())
        }
        val delta = current.offset.y - y
        if (delta * direction > 0) grid.dispatchRawDelta(delta)
    }
}

@Composable
internal fun Modifier.gridItem(navigation: TvGridFocus, key: String): Modifier = then(
    remember(navigation, key) {
        val target = navigation.targetFor(key)
        (if (target != null) Modifier.focusRequester(target) else Modifier)
            .onFocusChanged { navigation.focusChanged(key, it.hasFocus) }
    },
)
