package ytslim.ui.mobile

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.LocalOpenRelated
import ytslim.ui.VideoListContent

/**
 * O toque longo num vídeo abre o menu (1.0.15, pedido do Johan): salvar no Watch later, ir para o
 * canal e os relacionados. Até a 1.0.14 ele salvava direto, sem menu.
 */
@RunWith(RobolectricTestRunner::class)
// Sem qualificador de tela: com o do celular (xxhdpi) o toque do teste não chega ao card.
@Config(sdk = [35])
class VideoMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val videos = (1..3).map { i ->
        Video(
            id = "v$i", title = "Video number $i", channelName = "Channel $i", channelId = "c$i", thumbnailUrl = null,
            info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
        )
    }

    private val played = mutableListOf<String>()
    private val related = mutableListOf<String>()
    private val channels = mutableListOf<String>()

    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalOpenRelated provides { related += it.id }) {
                MobileUi.Theme {
                    MobileUi.VideoGrid(
                        content = VideoListContent(videos, hasMore = false, loadingMore = false),
                        emptyText = "",
                        onNearEnd = {},
                        onPlay = { played += it.id },
                        onOpenChannel = { channels += it.id },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun holdOn(title: String) {
        compose.onNodeWithText(title).performTouchInput { longClick(center) }
        compose.waitForIdle()
    }

    @Test
    fun holdingOpensTheMenuWithTheThreeOptions() {
        show()
        holdOn("Video number 2")
        compose.onNodeWithText("Save to Watch later").assertIsDisplayed()
        compose.onNodeWithText("Go to channel").assertIsDisplayed()
        compose.onNodeWithText("Related videos").assertIsDisplayed()
        // Segurar não abre o vídeo.
        assertEquals(emptyList<String>(), played)
    }

    @Test
    fun relatedOpensTheVideosRelatedToThatOne() {
        show()
        holdOn("Video number 2")
        compose.onNodeWithText("Related videos").performClick()
        compose.waitForIdle()
        assertEquals(listOf("v2"), related)
        compose.onNodeWithText("Related videos").assertDoesNotExist()
    }

    @Test
    fun goToChannelOpensTheChannelOfThatVideo() {
        show()
        holdOn("Video number 1")
        compose.onNodeWithText("Go to channel").performClick()
        compose.waitForIdle()
        assertEquals(listOf("c1"), channels)
        assertEquals(emptyList<String>(), related)
    }
}
