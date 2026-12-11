package ytslim.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SpaceBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ClickableSurfaceColors
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceShape
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ytslim.R
import ytslim.ui.Look

/**
 * O teclado da Busca e da Music na TV, desenhado pelo app (pedido do Johan, 2026-12-11). Com o
 * teclado do sistema aberto, as setas ficavam com ele, e para chegar a uma sugestão ou a um vídeo
 * era preciso confirmar e fechar o teclado antes. Aqui as teclas são botões como os outros da TV:
 * a seta que sai da borda do teclado vai direto para as sugestões e os resultados.
 */
@Stable
internal object TvKeyboard {
    /** Uma tecla: [text] entra no texto; sem ele, é uma das teclas de ação. [span] em larguras de tecla. */
    @Immutable
    data class Cap(val text: String? = null, val action: Action? = null, val span: Float = 1f)

    enum class Action { SPACE, DELETE, CLEAR }

    private fun chars(row: String) = row.map { Cap(it.toString()) }

    /** As letras em ordem, seis por linha, com os números embaixo (como nas TVs). */
    val Alphabet: List<List<Cap>> = listOf(
        chars("abcdef"),
        chars("ghijkl"),
        chars("mnopqr"),
        chars("stuvwx"),
        chars("yz1234"),
        chars("567890"),
        listOf(Cap(action = Action.SPACE, span = 2f), Cap(action = Action.DELETE, span = 2f), Cap(action = Action.CLEAR, span = 2f)),
    )

    private val KeyShape = RoundedCornerShape(6.dp)

    /** Aplica [cap] ao texto [text] atual. */
    fun apply(text: String, cap: Cap): String = when (cap.action) {
        null -> text + cap.text
        Action.SPACE -> if (text.isEmpty() || text.endsWith(' ')) text else "$text "
        Action.DELETE -> text.dropLast(1)
        Action.CLEAR -> ""
    }

    /**
     * O teclado. [onChange] recebe o texto inteiro depois de cada tecla. As teclas são leves (uma caixa
     * com o texto), para o foco correr sem engasgar nas TVs fracas.
     */
    @Composable
    fun Keys(
        rows: List<List<Cap>>,
        text: String,
        onChange: (String) -> Unit,
        modifier: Modifier = Modifier,
        keyWidth: Dp = 40.dp,
        keyHeight: Dp = 34.dp,
        gap: Dp = 4.dp,
    ) {
        val currentText by rememberUpdatedState(text)
        val currentOnChange by rememberUpdatedState(onChange)
        val onKey = remember { { cap: Cap -> currentOnChange(apply(currentText, cap)) } }
        Keys(rows, onKey, modifier, keyWidth, keyHeight, gap)
    }

    /**
     * O teclado desacoplado do texto atual: digitar não recompõe nenhuma das 39 teclas.
     */
    @Composable
    fun Keys(
        rows: List<List<Cap>>,
        onKey: (Cap) -> Unit,
        modifier: Modifier = Modifier,
        keyWidth: Dp = 40.dp,
        keyHeight: Dp = 34.dp,
        gap: Dp = 4.dp,
    ) {
        val shape = ClickableSurfaceDefaults.shape(KeyShape)
        val colors = keyColors()
        Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { cap ->
                        val width = keyWidth * cap.span + gap * (cap.span - 1f)
                        val click = remember(cap, onKey) { { onKey(cap) } }
                        Key(cap, shape, colors, Modifier.width(width).height(keyHeight), click)
                    }
                }
            }
        }
    }

    @Composable
    private fun Key(
        cap: Cap,
        shape: ClickableSurfaceShape,
        colors: ClickableSurfaceColors,
        modifier: Modifier,
        onClick: () -> Unit,
    ) {
        val label = when (cap.action) {
            Action.SPACE -> stringResource(R.string.keyboard_space)
            Action.DELETE -> stringResource(R.string.keyboard_delete)
            Action.CLEAR -> stringResource(R.string.keyboard_clear)
            null -> null
        }
        // Como os filtros e os outros botões da TV: cinza um pouco mais claro que o fundo, e creme no
        // foco, sem crescer (as teclas ficam coladas).
        Surface(
            onClick = onClick,
            modifier = if (label != null) modifier.semantics { contentDescription = label } else modifier,
            shape = shape,
            colors = colors,
            scale = NoScale,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (cap.action) {
                    null -> Text(cap.text.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    Action.SPACE -> KeyIcon(Icons.Outlined.SpaceBar)
                    Action.DELETE -> KeyIcon(Icons.AutoMirrored.Outlined.Backspace)
                    Action.CLEAR -> Text(label.orEmpty(), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    private val NoScale = ClickableSurfaceDefaults.scale(focusedScale = 1f)

    @Composable
    private fun keyColors() = ClickableSurfaceDefaults.colors(
        containerColor = Look.Surface,
        contentColor = Look.Text,
        focusedContainerColor = Look.Text,
        focusedContentColor = Look.Ground,
        pressedContainerColor = Look.Sub,
        pressedContentColor = Look.Ground,
    )

    /**
     * Uma sugestão embaixo do teclado: uma linha baixa (as do menu, de 44 dp, não cabiam quatro), com
     * o foco como o das listas da TV.
     */
    @Composable
    fun Suggestion(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
        Surface(
            onClick = onClick,
            modifier = modifier.height(36.dp),
            shape = ClickableSurfaceDefaults.shape(KeyShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Look.Text,
                focusedContainerColor = Look.GlowSoft,
                focusedContentColor = Look.OnGlow,
                pressedContainerColor = Look.GlowSoft.copy(alpha = 0.22f),
                pressedContentColor = Look.Text,
            ),
            scale = NoScale,
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    @Composable
    private fun KeyIcon(icon: ImageVector) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}
