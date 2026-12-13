package ytslim.ui

import android.content.Context
import android.util.TypedValue
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.R
import kotlin.math.pow

/**
 * O player (Views) usa as mesmas cores de [Accent] (values/accents.xml). Até a 1.0.22, a resolução
 * escolhida no vermelho ficava no vermelho cheio com texto preto (achado do Johan): agora o que fica
 * marcado usa [Accent.fill], o rosa claro no vermelho.
 */
@RunWith(RobolectricTestRunner::class)
class PlayerAccentTest {
    @Test
    fun thePlayerStylesHaveTheSameColorsAsTheApp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Accent.entries.forEach { accent ->
            val theme = context.resources.newTheme().apply { applyStyle(accent.playerStyle, true) }
            fun color(attr: Int): Long = TypedValue().also { theme.resolveAttribute(attr, it, true) }.data.toLong() and 0xFFFFFFFFL
            assertEquals("${accent.name} glow", accent.glow, color(R.attr.beamAccent))
            assertEquals("${accent.name} soft", accent.soft, color(R.attr.beamAccentSoft))
            assertEquals("${accent.name} fill", accent.fill, color(R.attr.beamAccentFill))
            assertEquals("${accent.name} strong", accent.strong, color(R.attr.beamAccentStrong))
        }
    }

    /**
     * Na TV (2026-12-13, pedido do Johan): o parado no creme, o foco na cor do tema, ligado ou não, e
     * o ligado num tom mais forte dela. Assim o foco aparece em qualquer botão, e o ligado muda de cor
     * quando o foco chega, em qualquer cor de destaque.
     */
    @Test
    @Config(qualifiers = "television")
    fun onTheTvTheFocusIsTheAccentAndOnIsStronger() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val focused = android.R.attr.state_focused
        val on = android.R.attr.state_activated
        Accent.entries.forEach { accent ->
            val theme = context.resources.newTheme().apply { applyStyle(accent.playerStyle, true) }
            val tint = context.resources.getColorStateList(R.color.player_icon_tint, theme)
            fun tone(vararg state: Int) = tint.getColorForState(state, 0).toLong() and 0xFFFFFFFFL
            assertEquals(accent.name, 0xFFF3EFE4L, tone())
            assertEquals(accent.name, accent.glow, tone(focused))
            assertEquals(accent.name, accent.strong, tone(on))
            assertEquals(accent.name, accent.glow, tone(on, focused))
            // A legenda faz a própria cor: um desenho diferente em cada um dos quatro (com o foco, as
            // letras vazadas na desligada e por cima na ligada).
            val captions = context.resources.getDrawable(R.drawable.player_captions, theme) as android.graphics.drawable.StateListDrawable
            val shown = listOf(intArrayOf(), intArrayOf(focused), intArrayOf(on), intArrayOf(on, focused))
                .map { state -> captions.state = state; captions.current.constantState }
            assertEquals(accent.name, 4, shown.toSet().size)
        }
    }

    /** O tom do ligado é a cor do tema mais forte: mais escuro que ela, e ainda visível no fundo escuro (3:1). */
    @Test
    fun theStrongToneIsDarkerAndStillReads() {
        Accent.entries.forEach { accent ->
            assert(luminance(accent.strong) < luminance(accent.glow)) { accent.name }
            assert(contrast(accent.strong, 0xFF0A0A0CL) >= 3.0) { accent.name }
        }
    }

    /**
     * As letras da legenda ligada (1.0.24, pedido do Johan: "o CC em branco"): brancas onde o branco
     * se lê na cor de destaque (3:1, o mínimo para ícones), como nos vermelhos; nas cores claras,
     * transparentes, com as letras vazadas como antes.
     */
    @Test
    fun theLettersOfALitIconAreWhiteWhereWhiteReads() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Accent.entries.forEach { accent ->
            val theme = context.resources.newTheme().apply { applyStyle(accent.playerStyle, true) }
            val on = TypedValue().also { theme.resolveAttribute(R.attr.beamOnAccent, it, true) }.data.toLong() and 0xFFFFFFFFL
            val whiteReads = contrast(0xFFFFFFFFL, accent.glow) >= 3.0
            assertEquals(accent.name, if (whiteReads) 0xFFFFFFFFL else 0L, on)
        }
    }

    private fun contrast(a: Long, b: Long): Double {
        val (light, dark) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
