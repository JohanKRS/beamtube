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
            assertEquals("${accent.name} lift", accent.lift, color(R.attr.beamAccentLift))
        }
    }

    /**
     * Na TV, o foco tem um tom próprio em cada botão da barra (2026-12-11, pedido do Johan: a legenda
     * ligada não mudava de cor com o foco): parado, com foco, ligado e ligado com foco, os quatro
     * diferentes, em qualquer cor de destaque.
     */
    @Test
    @Config(qualifiers = "television")
    fun onTheTvTheFocusHasItsOwnTone() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val focused = android.R.attr.state_focused
        val on = android.R.attr.state_activated
        Accent.entries.forEach { accent ->
            val theme = context.resources.newTheme().apply { applyStyle(accent.playerStyle, true) }
            val tint = context.resources.getColorStateList(R.color.player_icon_tint, theme)
            val tones = listOf(intArrayOf(), intArrayOf(focused), intArrayOf(on), intArrayOf(on, focused))
                .map { tint.getColorForState(it, 0) }
            assertEquals("${accent.name}: $tones", 4, tones.toSet().size)
            // A legenda faz a própria cor: um desenho diferente em cada um dos quatro.
            val captions = context.resources.getDrawable(R.drawable.player_captions, theme) as android.graphics.drawable.StateListDrawable
            val shown = listOf(intArrayOf(), intArrayOf(focused), intArrayOf(on), intArrayOf(on, focused))
                .map { state -> captions.state = state; captions.current.constantState }
            assertEquals(accent.name, 4, shown.toSet().size)
        }
    }

    /** O ligado com foco é a cor de destaque clareada: [Accent.lift] fica entre ela e o branco. */
    @Test
    fun theLiftIsTheAccentTowardWhite() {
        assertEquals(0xFFFB9F9BL, Accent.WHITE_RED.lift)
        assertEquals(0xFFFF7373L, Accent.RED.lift)
        assertEquals(0xFFFFE1A8L, Accent.AMBER.lift)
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
