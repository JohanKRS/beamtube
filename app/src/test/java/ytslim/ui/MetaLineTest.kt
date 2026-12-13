package ytslim.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "mdpi")
class MetaLineTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun detailsWrapOnlyWhenNeededOrWhenStacked() {
        compose.setContent {
            Column {
                listOf(120, 119, 200).forEach { width ->
                    MetaLine(
                        channel = { Box(Modifier.size(60.dp, 20.dp).testTag("channel$width")) },
                        rest = { Box(Modifier.size(56.dp, 20.dp).testTag("details$width")) },
                        separator = { Box(Modifier.size(4.dp, 20.dp)) },
                        modifier = Modifier.width(width.dp),
                        stacked = width == 200,
                        lineGap = (-3).dp,
                    )
                }
            }
        }
        fun top(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top
        fun gap(width: Int) = top("details$width") - top("channel$width")
        assertEquals(0f, gap(120), 0.01f)
        assertEquals(17f, gap(119), 0.01f)
        assertEquals(17f, gap(200), 0.01f)
    }
}
