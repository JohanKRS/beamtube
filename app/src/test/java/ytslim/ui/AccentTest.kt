package ytslim.ui

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class AccentTest {
    /** Quem tinha uma cor que saiu na 1.0.22 fica com a mais perto, e não volta para o padrão. */
    @Test
    fun retiredColorsBecomeTheNearestOne() {
        assertEquals(Accent.AMBER, Accents.named("MUSTARD"))
        assertEquals(Accent.VIOLET, Accents.named("PLUM"))
        assertEquals(Accent.VIOLET, Accents.named("VIVID"))
        Accent.entries.forEach { assertEquals(it, Accents.named(it.name)) }
        assertNull(Accents.named("PINK"))
    }

    /** O texto escuro em cima do foco ([Accent.soft]) e do que fica marcado ([Accent.fill]) se lê em qualquer cor. */
    @Test
    fun darkTextReadsOnFocusAndFillInEveryColor() {
        val dark = Look.OnGlow.toArgb().toLong() and 0xFFFFFFFFL
        Accent.entries.forEach {
            assertTrue("${it.name} soft", contrast(dark, it.soft) >= 7.0)
            assertTrue("${it.name} fill", contrast(dark, it.fill) >= 7.0)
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
