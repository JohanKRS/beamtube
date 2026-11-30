package ytslim.ui.mobile

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

/**
 * Onde o menu do toque longo abre no celular e no tablet (pedido do Johan, 2026-11-30: "está
 * sempre encostando de um lado ou de outro da tela [...] se ele estiver no centro, ele aparecer
 * flutuando no centro" e "uma margem pequena nos cantos da tela"). O ponto do dedo vem como o canto
 * de cima do [anchorBounds] (uma âncora de tamanho zero).
 *
 * Na horizontal, o menu fica centralizado no dedo, a pelo menos [margin] das bordas. Na vertical,
 * ele começa no dedo se couber embaixo; senão, termina no dedo; se não couber nem em cima nem
 * embaixo, fica o mais perto possível do dedo, também a [margin] do alto e do pé da tela.
 *
 * Até a 1.0.19 era o DropdownMenu do Material, que só abre à direita ou à esquerda do dedo e,
 * quando o menu não cabe inteiro de nenhum dos dois lados (no celular, quase sempre: o menu tem
 * 320 dp), encosta na borda da tela.
 *
 * [onPlaced] recebe o ponto do dedo dentro do menu, de onde a animação de abrir cresce.
 */
internal class VideoMenuPosition(
    private val margin: Int,
    private val onPlaced: (TransformOrigin) -> Unit = {},
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height
        val touchX = anchorBounds.left
        val touchY = anchorBounds.top
        val x = (touchX - width / 2).coerceIn(margin, maxOf(margin, windowSize.width - width - margin))
        val bottom = windowSize.height - margin
        val y = when {
            touchY + height <= bottom -> maxOf(touchY, margin)
            touchY - height >= margin -> touchY - height
            else -> (touchY - height / 2).coerceIn(margin, maxOf(margin, bottom - height))
        }
        if (width > 0 && height > 0) {
            onPlaced(
                TransformOrigin(
                    ((touchX - x).toFloat() / width).coerceIn(0f, 1f),
                    ((touchY - y).toFloat() / height).coerceIn(0f, 1f),
                ),
            )
        }
        return IntOffset(x, y)
    }
}
