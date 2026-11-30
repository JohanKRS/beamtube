package ytslim.ui.mobile

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.LocalOpenRelated
import ytslim.ui.VideoListContent

/**
 * O toque longo num vídeo abre o menu (1.0.15, pedido do Johan): salvar no Watch later, ir para o
 * canal e os relacionados. Até a 1.0.14 ele salvava direto, sem menu. Na 1.0.18, o vídeo em cima
 * do menu e Save e Share como botões.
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

    private fun show(withRelated: Boolean = true, withChannel: Boolean = true) {
        compose.setContent {
            CompositionLocalProvider(LocalOpenRelated provides if (withRelated) { video -> related += video.id } else null) {
                MobileUi.Theme {
                    MobileUi.VideoGrid(
                        content = VideoListContent(videos, hasMore = false, loadingMore = false),
                        emptyText = "",
                        onNearEnd = {},
                        onPlay = { played += it.id },
                        onOpenChannel = if (withChannel) { channel -> channels += channel.id } else null,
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
    fun holdingOpensTheMenuWithTheFourOptions() {
        show()
        holdOn("Video number 2")
        // Save e Share como botões em cima (1.0.18); o Save diz o mesmo que o do player.
        compose.onNodeWithText("Save").assertIsDisplayed()
        compose.onNodeWithText("Go to channel").assertIsDisplayed()
        compose.onNodeWithText("Related videos").assertIsDisplayed()
        compose.onNodeWithText("Share").assertIsDisplayed()
        // Em cima, o vídeo que se segurou (1.0.18): o título aparece no card e no menu.
        compose.onAllNodesWithText("Video number 2").assertCountEquals(2)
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

    @Test
    fun shareOpensTheAndroidShareSheetWithTheYouTubeLink() {
        show()
        holdOn("Video number 2")
        compose.onNodeWithText("Share").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Share").assertDoesNotExist()
        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals("https://youtu.be/v2", send.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals("Video number 2", send.getStringExtra(Intent.EXTRA_TITLE))
        assertNull(send.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(emptyList<String>(), played)
    }

    /** Sem o canal e sem os relacionados (uma lista que não os tem), o menu ainda abre, com o Share. */
    @Test
    fun theMenuAlwaysHasShare() {
        show(withRelated = false, withChannel = false)
        holdOn("Video number 1")
        compose.onNodeWithText("Share").assertIsDisplayed()
        compose.onNodeWithText("Go to channel").assertDoesNotExist()
        compose.onNodeWithText("Related videos").assertDoesNotExist()
    }
}
