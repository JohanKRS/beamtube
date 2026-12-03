package ytslim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * A amostra de uma cor de destaque nos Ajustes: um círculo na cor dela. As de duas cores ([Accent.duo],
 * 1.0.24) mostram as duas metades: à esquerda a do foco e do marcado ([Accent.fill]), à direita a das
 * marcas ([Accent.glow]).
 */
@Composable
fun AccentSwatch(accent: Accent, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        if (!accent.duo) {
            drawCircle(Color(accent.glow))
        } else {
            drawArc(Color(accent.fill), startAngle = 90f, sweepAngle = 180f, useCenter = true, topLeft = Offset.Zero, size = Size(this.size.width, this.size.height))
            drawArc(Color(accent.glow), startAngle = 270f, sweepAngle = 180f, useCenter = true, topLeft = Offset.Zero, size = Size(this.size.width, this.size.height))
        }
    }
}
