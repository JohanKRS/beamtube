package ytslim.ui.mobile

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.VideoListContent

/**
 * Os gestos numa playlist do usuário, sem ícones na linha (pedido do Johan, 2026-11-03): tocar
 * abre, segurar e arrastar muda a ordem, deslizar para a direita leva ao topo e para a esquerda tira.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaylistRowGesturesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun videos(count: Int) = (1..count).map { i ->
        Video(
            id = "v$i", title = "Video number $i", channelName = "Channel", channelId = "c$i", thumbnailUrl = null,
            info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = "PL", playlistIndex = i,
        )
    }

    private val list = mutableStateOf(emptyList<Video>())
    private val played = mutableListOf<String>()
    private val moves = mutableListOf<Pair<Int, Int>>()
    private var drops = 0
    private val toTop = mutableListOf<String>()
    private val removed = mutableListOf<String>()

    private fun show(count: Int = 4, loaded: Int = count) {
        list.value = videos(loaded)
        compose.setContent {
            MobileUi.Theme {
                val loading = list.value.size < count
                MobileUi.VideoRows(
                    content = VideoListContent(list.value, hasMore = loading, loadingMore = loading),
                    onNearEnd = {},
                    onPlay = { played += it.id },
                    onOpenChannel = {},
                    showSaved = false,
                    header = null,
                    onRemove = { removed += it.id },
                    onMove = { from, to ->
                        moves += from to to
                        list.value = list.value.toMutableList().apply { add(to, removeAt(from)) }
                    },
                    onDrop = { drops++ },
                    onMoveToTop = { toTop += it.id },
                )
            }
        }
        compose.waitForIdle()
    }

    private fun position() = list.value.indexOfFirst { it.id == "v2" }

    private fun advanceAndLayout(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    /** Mantém o dedo na tela enquanto o relógio avança, mesmo sem novos eventos de toque. */
    private fun dragSecondVideo(gesture: () -> Unit) {
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("Video number 2").performTouchInput {
                down(center)
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                moveBy(Offset(0f, height * 0.18f))
            }
            advanceAndLayout(64)
            gesture()
            assertEquals(0, drops)
        } finally {
            compose.onRoot().performTouchInput { up() }
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
        assertEquals(1, drops)
        assertTrue(played.isEmpty() && removed.isEmpty() && toTop.isEmpty())
        assertEquals(videos(list.value.size).filterNot { it.id == "v2" }, list.value.filterNot { it.id == "v2" })
    }

    private fun moveFinger(y: Float, x: Float = 0.5f) {
        compose.onRoot().performTouchInput { moveTo(Offset(width * x, height * y)) }
        advanceAndLayout(80)
    }

    @Test
    fun holdingNearAnEdgeAcceleratesAndTheCenterStopsScrolling() {
        show(80)
        dragSecondVideo {
            // O vídeo ainda cabe inteiro na tela. Deixar o dedo parado já deve rolar.
            moveFinger(0.86f)
            val start = position()
            compose.mainClock.advanceTimeBy(600)
            val first = position() - start
            compose.mainClock.advanceTimeBy(600)
            val before = position()
            compose.mainClock.advanceTimeBy(600)
            assertTrue(first > 0)
            assertTrue(position() - before > first)

            moveFinger(0.5f)
            val middle = position()
            compose.mainClock.advanceTimeBy(800)
            assertEquals(middle, position())

            moveFinger(0.02f)
            compose.mainClock.advanceTimeBy(2_000)
            assertEquals(0, position())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun movingCloserToTheEdgeSpeedsUpEvenAfterTheInitialRamp() {
        show(100)
        dragSecondVideo {
            moveFinger(0.90f)
            compose.mainClock.advanceTimeBy(1_400)
            val start = position()
            compose.mainClock.advanceTimeBy(1_000)
            val slow = position() - start
            moveFinger(0.985f)
            val nearEdge = position()
            compose.mainClock.advanceTimeBy(1_000)
            assertTrue(slow > 0)
            assertTrue(position() - nearEdge > slow)
        }
    }

    @Test
    fun heldAtTheBottomContinuesWhenTheNextPageArrivesAndStopsOnRelease() {
        show(count = 80, loaded = 13)
        dragSecondVideo {
            moveFinger(0.99f)
            compose.mainClock.advanceTimeBy(2_000)
            assertEquals(12, position())
            list.value = list.value + videos(80).drop(13)
            compose.mainClock.advanceTimeBy(2_000)
            assertTrue(position() > 25)
        }
        val dropped = position()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(dropped, position())
        assertEquals(1, drops)
    }

    @Test
    @Config(qualifiers = "w1281dp-h811dp-land-mdpi")
    fun tabletReachesTheLastPartialRowAndCanReverseToTheFirstColumn() {
        show(39)
        dragSecondVideo {
            moveFinger(y = 0.99f, x = 0.75f)
            compose.mainClock.advanceTimeBy(2_600)
            assertEquals(38, position())
            moveFinger(y = 0.02f, x = 0.25f)
            compose.mainClock.advanceTimeBy(2_600)
            assertEquals(0, position())
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-mdpi")
    fun severalMovesInOneFrameOnlyMoveTheHeldVideo() {
        show(80)
        dragSecondVideo {
            compose.onRoot().performTouchInput {
                repeat(60) { moveTo(Offset(centerX, height * (0.35f + it * 0.01f)), delayMillis = 1) }
            }
            advanceAndLayout(80)
            compose.mainClock.advanceTimeBy(1_200)
            assertTrue(position() > 8)
            assertTrue(moves.zipWithNext().all { (previous, next) -> previous.second == next.first })
        }
    }

    @Test
    fun tappingOpensTheVideo() {
        show()
        compose.onNodeWithText("Video number 2").performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(listOf("v2"), played)
    }

    @Test
    fun holdingAndDraggingMovesTheVideoWithoutOpeningIt() {
        show()
        compose.onNodeWithText("Video number 1").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(Offset(0f, height * 0.12f)) }
            up()
        }
        compose.waitForIdle()
        assertTrue("moves: $moves", moves.isNotEmpty())
        assertEquals(0, moves.first().first)
        assertEquals(1, drops)
        assertEquals(emptyList<String>(), played)
    }

    @Test
    fun holdingWithoutMovingDoesNotOpenTheVideo() {
        show()
        compose.onNodeWithText("Video number 3").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), played)
        assertEquals(emptyList<Pair<Int, Int>>(), moves)
    }

    /** Segurar e soltar sem arrastar abre o menu do vídeo, como nas outras listas (1.0.15). */
    @Test
    fun holdingWithoutMovingOpensTheMenu() {
        show()
        compose.onNodeWithText("Video number 3").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.waitForIdle()
        compose.onNodeWithText("Go to channel").assertIsDisplayed()
    }

    @Test
    fun aSmallTremorNearTheEdgeStillOpensTheMenu() {
        show(30)
        compose.onNodeWithText("Video number 3").performTouchInput {
            down(Offset(centerX, height * 0.9f))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, viewConfiguration.touchSlop / 2))
            advanceEventTime(1_500)
            up()
        }
        compose.onNodeWithText("Go to channel").assertIsDisplayed()
        assertTrue(moves.isEmpty())
    }

    @Test
    fun draggingDoesNotOpenTheMenu() {
        show()
        compose.onNodeWithText("Video number 1").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(Offset(0f, height * 0.12f)) }
            up()
        }
        compose.waitForIdle()
        assertTrue("moves: $moves", moves.isNotEmpty())
        compose.onNodeWithText("Go to channel").assertDoesNotExist()
    }

    @Test
    fun swipingRightSendsTheVideoToTheTop() {
        show()
        compose.onNodeWithText("Video number 3").performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(listOf("v3"), toTop)
        assertEquals(emptyList<String>(), removed)
        assertEquals(emptyList<String>(), played)
    }

    @Test
    fun theFirstVideoIsAlreadyOnTop() {
        show()
        compose.onNodeWithText("Video number 1").performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), toTop)
    }

    @Test
    fun swipingLeftStillRemoves() {
        show()
        compose.onNodeWithText("Video number 2").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf("v2"), removed)
        assertEquals(emptyList<String>(), toTop)
    }
}
