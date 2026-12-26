package ytslim.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.PopupPositionProvider

/** Existe só enquanto o menu do vídeo estiver visível. */
internal class VideoMenuAnchor(ready: Boolean) {
    var ready by mutableStateOf(ready)
    val origin = FocusRequester()
    var bounds by mutableStateOf<IntRect?>(null)
    var closing = false
        private set

    fun close() {
        if (closing) return
        closing = true
        origin.requestFocus()
    }
}

private class VideoMenuSlot {
    var layer by mutableStateOf<State<@Composable () -> Unit>?>(null)
}

private val LocalVideoMenuSlot = staticCompositionLocalOf<VideoMenuSlot> { error("TV sem tema") }

/** O clique de um controle com ponteiro deve chegar à opção antes do fundo que fecha o menu. */
internal fun Modifier.menuTap(onClick: () -> Unit): Modifier =
    pointerInput(Unit) { detectTapGestures { onClick() } }

/** Mostra o menu por cima da página, fora da grade recortada, sem outra janela do Android. */
@Composable
internal fun VideoMenuLayer(content: @Composable () -> Unit) {
    val slot = remember { VideoMenuSlot() }
    CompositionLocalProvider(LocalVideoMenuSlot provides slot) {
        val current = slot.layer
        val behind = if (current != null) Modifier.semantics { hideFromAccessibility() } else Modifier
        Box(behind.fillMaxSize(), propagateMinConstraints = true) { content() }
        current?.value?.invoke()
    }
}

/** Observa as coordenadas apenas no cartão que abriu o menu. */
@Composable
internal fun BoxScope.InlineVideoMenu(
    anchor: VideoMenuAnchor,
    label: String,
    position: PopupPositionProvider,
    dismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val slot = LocalVideoMenuSlot.current
    Box(Modifier.matchParentSize().onGloballyPositioned {
        anchor.bounds = IntRect(it.positionInRoot().round(), it.size)
    })
    val draw = rememberUpdatedState<@Composable () -> Unit> {
        val bounds = anchor.bounds
        if (bounds != null) {
            BackHandler(onBack = dismiss)
            val latest by rememberUpdatedState(dismiss)
            Layout(
                modifier = Modifier.fillMaxSize()
                    .pointerInput(anchor) { detectTapGestures { latest() } }
                    .semantics {
                        if (anchor.ready) paneTitle = label else hideFromAccessibility()
                    }
                    .focusProperties { onExit = { if (!anchor.closing) cancelFocusChange() } }
                    .focusGroup(),
                content = content,
            ) { children, constraints ->
                val child = children.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
                val size = IntSize(constraints.maxWidth, constraints.maxHeight)
                val offset = position.calculatePosition(bounds, size, layoutDirection, IntSize(child.width, child.height))
                layout(size.width, size.height) { child.place(offset.x, offset.y) }
            }
        }
    }
    DisposableEffect(slot, anchor) {
        slot.layer = draw
        onDispose { if (slot.layer === draw) slot.layer = null }
    }
}
