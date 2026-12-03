package ytslim.ui.mobile

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ytslim.ui.Look

/**
 * Deslizar o vídeo para a esquerda tira ele da lista (Histórico e playlists do usuário).
 *
 * Com [onSwipeRight] (só nas playlists do usuário, que abrem fora das abas), deslizar para a
 * direita leva o vídeo para o topo (pedido do Johan, 2026-11-03, no lugar da seta na linha). Sem
 * ele, deslizar para a direita fica para as abas (o Histórico é a última delas, então não há aba
 * à direita para disputar o gesto).
 *
 * Desde a 1.0.22 (pedido do Johan: soltando, "parece que o vídeo só some"), o fundo da direita mostra
 * a seta e "Move to top" num cinza enquanto soltar ainda devolve o vídeo, e acende na cor de destaque
 * (com a seta um pouco maior) quando soltar já leva ao topo. Soltando, o vídeo sai pela direita antes
 * de subir; a lista ([MobileUi.VideoRows]) sobe até ele e o destaca no topo.
 *
 * @param label o nome da ação de tirar para leitores de tela ("Remove from history").
 * @param rightLabel o nome da ação de [onSwipeRight] ("Move to top").
 */
@Composable
fun SwipeToRemove(
    enabled: Boolean,
    label: String,
    corner: Dp,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onSwipeRight: (() -> Unit)? = null,
    rightLabel: String = "",
    content: @Composable () -> Unit,
) {
    if (!enabled && onSwipeRight == null) {
        Box(modifier) { content() }
        return
    }
    val remove by rememberUpdatedState(onRemove)
    val right by rememberUpdatedState(onSwipeRight)
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableIntStateOf(0) }
    Box(
        modifier
            .onSizeChanged { width = it.width }
            .semantics {
                customActions = buildList {
                    if (enabled) add(CustomAccessibilityAction(label) { remove(); true })
                    if (onSwipeRight != null) add(CustomAccessibilityAction(rightLabel) { right?.invoke(); true })
                }
            }
            .pointerInput(enabled, onSwipeRight != null) {
                val velocity = VelocityTracker()
                val canRight = onSwipeRight != null
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocity.resetTracking()
                    velocity.addPointerInputChange(down)
                    // Só pega os lados que têm ação (ou a volta, já com o vídeo deslocado).
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                        if ((over < 0f && enabled) || (over > 0f && canRight) || offset.value != 0f) change.consume()
                    } ?: return@awaitEachGesture
                    velocity.addPointerInputChange(start)
                    val ok = horizontalDrag(start.id) { change ->
                        val next = (offset.value + change.positionChange().x)
                            .coerceIn(if (enabled) -Float.MAX_VALUE else 0f, if (canRight) Float.MAX_VALUE else 0f)
                        scope.launch { offset.snapTo(next) }
                        velocity.addPointerInputChange(change)
                        change.consume()
                    }
                    val speed = velocity.calculateVelocity().x
                    scope.launch {
                        val toLeft = offset.value < 0f && (offset.value < -width * REMOVE_FRACTION || speed < -FLING_VELOCITY)
                        val toRight = offset.value > 0f && (offset.value > width * REMOVE_FRACTION || speed > FLING_VELOCITY)
                        when {
                            ok && toLeft && width > 0 -> {
                                offset.animateTo(-width.toFloat())
                                remove()
                            }
                            ok && toRight && width > 0 -> {
                                // O vídeo sai pela direita e sobe para o topo; a linha volta ao lugar e a lista anda.
                                offset.animateTo(width.toFloat(), tween(SEND_MS))
                                right?.invoke()
                                offset.snapTo(0f)
                            }
                            else -> offset.animateTo(0f)
                        }
                    }
                }
            },
    ) {
        val direction by remember { derivedStateOf { offset.value.compareTo(0f) } }
        // Soltar agora leva ao topo: passou de 40% da largura.
        val armed by remember { derivedStateOf { width > 0 && offset.value > width * REMOVE_FRACTION } }
        val shape = remember(corner) { RoundedCornerShape(corner) }
        if (direction < 0) {
            Box(
                Modifier.matchParentSize().clip(shape).background(Look.Live),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = Look.Text, modifier = Modifier.padding(end = 24.dp).size(24.dp))
            }
        }
        if (direction > 0) {
            val back by animateColorAsState(if (armed) Look.Fill else Look.SurfaceHigh, tween(ARM_MS), label = "to top back")
            val ink by animateColorAsState(if (armed) Look.OnGlow else Look.Text, tween(ARM_MS), label = "to top ink")
            val grow by animateFloatAsState(if (armed) 1.15f else 1f, tween(ARM_MS), label = "to top arrow")
            Box(
                Modifier.matchParentSize().clip(shape).background(back),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(Modifier.padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.VerticalAlignTop,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(28.dp).graphicsLayer { scaleX = grow; scaleY = grow },
                    )
                    Text(
                        rightLabel,
                        color = ink,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        modifier = Modifier.padding(start = 10.dp).widthIn(max = 120.dp),
                    )
                }
            }
        }
        Box(Modifier.graphicsLayer { translationX = offset.value }) { content() }
    }
}

/** Passar de 40% da largura (ou soltar rápido) faz a ação; menos que isso, o vídeo volta. */
private const val REMOVE_FRACTION = 0.4f

/** O fundo do "Move to top" acendendo ao passar do ponto, e o vídeo saindo pela direita. */
private const val ARM_MS = 120
private const val SEND_MS = 160
private const val FLING_VELOCITY = 1_500f
