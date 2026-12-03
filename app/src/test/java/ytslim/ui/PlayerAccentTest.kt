package ytslim.ui

import android.content.Context
import android.util.TypedValue
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ytslim.R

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
        }
    }
}
