package ytslim.ui.mobile

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Onde o menu do toque longo abre (1.0.20, pedido do Johan: "se ele estiver no centro, ele aparecer
 * flutuando no centro" e "uma margem pequena nos cantos da tela"). Uma tela de 1000 x 2000 px, um
 * menu de 800 x 600 px e 30 px de folga.
 */
class VideoMenuPositionTest {
    private val screen = IntSize(1000, 2000)
    private val menu = IntSize(800, 600)
    private var origin: TransformOrigin? = null
    private val position = VideoMenuPosition(margin = 30) { origin = it }

    private fun openAt(x: Int, y: Int, size: IntSize = menu): IntOffset =
        position.calculatePosition(IntRect(x, y, x, y), screen, LayoutDirection.Ltr, size)

    @Test
    fun inTheMiddleTheMenuIsCenteredOnTheFinger() {
        assertEquals(IntOffset(100, 500), openAt(500, 500))
        assertEquals(TransformOrigin(0.5f, 0f), origin)
    }

    @Test
    fun nearTheLeftEdgeItKeepsTheMargin() {
        assertEquals(30, openAt(40, 500).x)
    }

    @Test
    fun nearTheRightEdgeItKeepsTheMargin() {
        assertEquals(1000 - 800 - 30, openAt(980, 500).x)
    }

    @Test
    fun aSmallMenuFollowsTheFingerSideways() {
        val small = IntSize(300, 600)
        assertEquals(650, openAt(800, 500, small).x)
        assertEquals(200, openAt(350, 500, small).x)
    }

    @Test
    fun nearTheBottomItOpensAboveTheFinger() {
        val at = openAt(500, 1800)
        assertEquals(1800 - 600, at.y)
        assertEquals(1f, origin!!.pivotFractionY)
    }

    @Test
    fun nearTheTopItKeepsTheMargin() {
        assertEquals(30, openAt(500, 10).y)
    }

    @Test
    fun whenItFitsNeitherAboveNorBelowItStaysInsideTheScreen() {
        val tall = IntSize(800, 1500)
        // Centrado no dedo (1000 - 750), entre as duas folgas.
        assertEquals(250, openAt(500, 1000, tall).y)
        assertEquals(1970 - 1500, openAt(500, 1300, tall).y)
    }

    @Test
    fun aMenuWiderThanTheScreenStartsAtTheMargin() {
        assertEquals(30, openAt(500, 500, IntSize(1200, 600)).x)
    }
}
