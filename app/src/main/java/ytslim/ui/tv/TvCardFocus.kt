package ytslim.ui.tv

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ytslim.data.PlaybackRepository
import ytslim.ui.Look

/**
 * O foco da miniatura só muda o desenho. A escala é lida na camada e o contorno no desenho,
 * sem recompor nem medir o card. Só há animação nos cards que ganham ou perdem o foco.
 */
internal class TvCardFocus(private val scope: CoroutineScope) {
    private var preloadId: String? = null
    private var focused by mutableStateOf(false)
    private var hasFocus = false
    private var hasMenu = false
    private var pressed = false
    private var scale by mutableFloatStateOf(1f)
    private var animation: Job? = null

    /** Trocar a preparação do vídeo sem reiniciar o contorno ou a animação. */
    fun preload(id: String?) {
        val previous = preloadId
        if (previous == id) return
        preloadId = id
        if (!focused) return
        if (previous != null) PlaybackRepository.unfocused(previous)
        if (id != null) PlaybackRepository.focused(id)
    }

    fun press(down: Boolean) {
        if (pressed == down) return
        pressed = down
        resize()
    }

    fun focusChanged(active: Boolean) {
        hasFocus = active
        update()
    }

    fun menuVisible(visible: Boolean) {
        hasMenu = visible
        update()
    }

    private fun update() {
        val active = hasFocus || hasMenu
        if (focused == active) return
        focused = active
        preloadId?.let { id ->
            if (active) PlaybackRepository.focused(id) else PlaybackRepository.unfocused(id)
        }
        if (!active) pressed = false
        resize()
    }

    private fun resize() {
        animation?.cancel()
        val target = if (focused && !pressed) 1.06f else 1f
        if (target == scale) return
        animation = scope.launch {
            animate(scale, target, animationSpec = Zoom) { value, _ -> scale = value }
        }
    }

    fun dispose() {
        animation?.cancel()
        preload(null)
    }

    // A área usada pelo D-pad é a célula original. Só a imagem dentro dela cresce.
    val drawing = Modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            shape = ThumbShape
            clip = true
        }
        .drawWithContent {
            drawContent()
            // Metade do traço fica fora do recorte da miniatura. Sobram 3 dp por dentro.
            if (focused) drawRoundRect(
                color = Look.GlowSoft,
                cornerRadius = CornerRadius(ThumbRadius.toPx()),
                style = Stroke(6.dp.toPx()),
            )
        }

    private companion object {
        val Zoom = tween<Float>(durationMillis = 110)
    }
}
