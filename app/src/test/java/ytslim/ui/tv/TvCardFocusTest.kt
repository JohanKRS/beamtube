package ytslim.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvCardFocusTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun zoomKeepsTargetsFixedAndDoesNotRecomposeOrMeasureTheThumbnails() {
        var compositions = 0
        var measurements = 0
        compose.setContent {
            TvUi.Theme {
                Row {
                    repeat(4) {
                        Box(Modifier.width(200.dp)) {
                            TvUi.GlowCard(onClick = {}, onLongClick = {}) {
                                SideEffect { compositions++ }
                                Box(Modifier.fillMaxSize().layout { measurable, constraints ->
                                    measurements++
                                    val image = measurable.measure(constraints)
                                    layout(image.width, image.height) { image.place(0, 0) }
                                })
                            }
                        }
                    }
                }
            }
        }
        val cards = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val targets = cards.fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(4, targets.size)
        assertTrue(compositions >= 4 && measurements >= 4)
        val before = compositions to measurements
        for (index in listOf(0, 1, 2, 3, 2, 1, 0)) {
            cards[index].requestFocus()
            compose.waitForIdle()
            cards[index].assertIsFocused()
            assertEquals(targets, cards.fetchSemanticsNodes().map { it.boundsInRoot })
        }
        assertEquals(before, compositions to measurements)
    }
}
