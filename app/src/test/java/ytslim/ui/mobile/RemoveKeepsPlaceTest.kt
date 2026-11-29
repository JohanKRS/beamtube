package ytslim.ui.mobile

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.VideoListContent

/**
 * No celular, deslizar um vídeo para fora da playlist: a lista fica onde estava, e o vídeo seguinte
 * sobe para o lugar dele (pedido do Johan, 2026-11-29, junto com o foco da TV).
 */
@RunWith(RobolectricTestRunner::class)
// Sem qualificador de tela: com o do celular (xxhdpi) o toque do teste não chega à linha.
@Config(sdk = [35])
class RemoveKeepsPlaceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val videos = (1..40).map { i ->
        Video(
            id = "v$i", title = "Video number $i", channelName = "Channel", channelId = "c$i", thumbnailUrl = null,
            info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = "PL", playlistIndex = i,
        )
    }
    private val list = mutableStateOf(videos)

    private fun show() {
        compose.setContent {
            MobileUi.Theme {
                MobileUi.VideoRows(
                    content = VideoListContent(list.value, hasMore = false, loadingMore = false),
                    onNearEnd = {},
                    onPlay = {},
                    onOpenChannel = {},
                    showSaved = false,
                    header = null,
                    onRemove = { gone -> list.value = list.value.filterNot { it.id == gone.id } },
                )
            }
        }
        compose.waitForIdle()
    }

    private fun topOf(title: String) = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun theNextVideoMovesUpIntoThePlace() {
        show()
        compose.onNode(hasScrollAction()).performScrollToIndex(20)
        compose.waitForIdle()
        val above = topOf("Video number 21")
        val place = topOf("Video number 22")
        compose.onNodeWithText("Video number 22").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(listOf("v22"), videos.map { it.id }.filter { id -> list.value.none { it.id == id } })
        assertEquals(above, topOf("Video number 21"), 2f)
        assertEquals(place, topOf("Video number 23"), 2f)
    }
}
