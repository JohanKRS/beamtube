package ytslim.ui.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ytslim.ui.Look

/**
 * Um botão de ícone sem fundo (1.0.24, pedido do Johan: "eu gosto de ícones sem fundo... quando tá
 * no hover, só muda a cor do ícone mesmo, não acrescenta um fundo"). No lugar do IconButton do
 * Material, que acende um círculo ao tocar: aqui o toque só põe o ícone na cor de destaque (no branco
 * do texto nas cores de duas metades, [Look.Pressed]). A área
 * de toque continua com 48 dp. [tint] é a cor parada; o conteúdo a recebe por [LocalContentColor]
 * (o Icon do Material já a usa).
 */
@Composable
internal fun BareIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier.minimumInteractiveComponentSize().size(40.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Tocado, a cor do toque; num ícone que já está nela parado (os ícones ao lado do nome da página
        // nas cores sem duas metades, [Look.Tool]), o creme do texto, para o toque aparecer.
        val touched = if (Look.Pressed == tint) Look.Text else Look.Pressed
        CompositionLocalProvider(LocalContentColor provides if (pressed) touched else tint) { content() }
    }
}
