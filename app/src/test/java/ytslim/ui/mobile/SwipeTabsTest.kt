package ytslim.ui.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.ui.HomeTab

/**
 * As abas do celular lado a lado ([MobileUi.Home]): uma aba composta fora de hora (a que aparece
 * pela borda ao deslizar, ou a que o pager adianta) não conta como aberta. Era assim que o aviso
 * da Explore aparecia ao chegar nos Recomendados (Johan, 1.0.0). O adiantamento do pager não roda
 * no Robolectric; o gesto pela metade mostra a mesma situação.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SwipeTabsTest {
    @get:Rule val compose = createComposeRule()

    private var tab by mutableStateOf(HomeTab.RECOMMENDED)
    private val shown = mutableMapOf<HomeTab, Boolean>()
    private val changes = mutableListOf<HomeTab>()

    private fun changeTab(next: HomeTab) {
        changes += next
        tab = next
    }

    private fun open() {
        compose.setContent {
            MobileUi.Theme {
                MobileUi.Home(tab, ::changeTab, {}) { current ->
                    val isShown = LocalTabShown.current
                    SideEffect { shown[current] = isShown }
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertTitleAndIndicator(title: String) {
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithContentDescription(title).assertIsSelected()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
    }

    private fun withPausedClock(gestures: () -> Unit) {
        compose.mainClock.autoAdvance = false
        try {
            gestures()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
    }

    private fun startDraggingLeft(fraction: Float) {
        compose.onRoot().performTouchInput {
            down(Offset(width * 0.85f, centerY))
            repeat(10) { moveBy(Offset(-width * fraction / 10, 0f)) }
        }
    }

    @Test
    fun aTabPeekingInFromTheSideIsNotOpen() {
        open()
        compose.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-width / 30f, 0f)) }
        }
        compose.waitForIdle()
        // A Explore já está composta, aparecendo pela borda, mas a aba aberta ainda é a dos Recomendados.
        assertEquals(false, shown[HomeTab.EXPLORE])
        assertEquals(true, shown[HomeTab.RECOMMENDED])
        compose.onRoot().performTouchInput { up() }
    }

    @Test
    fun titleAndChannelsButtonFollowTheFingerAcrossHalfwayAndBack() {
        tab = HomeTab.SUBSCRIPTIONS
        open()
        startDraggingLeft(0.45f)
        assertTitleAndIndicator("Subscriptions")
        compose.onRoot().performTouchInput { repeat(3) { moveBy(Offset(-width * 0.05f, 0f)) } }
        assertTitleAndIndicator("Recommended")
        compose.onNodeWithContentDescription("Subscribed channels").assertDoesNotExist()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        assertEquals(false, shown[HomeTab.RECOMMENDED])

        // Ainda com o dedo na tela, a primeira aba volta a ocupar mais da metade.
        compose.onRoot().performTouchInput { repeat(4) { moveBy(Offset(width * 0.05f, 0f)) } }
        assertTitleAndIndicator("Subscriptions")
        compose.onNodeWithContentDescription("Subscribed channels").assertIsDisplayed()
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        assertEquals(emptyList<HomeTab>(), changes)
        assertTitleAndIndicator("Subscriptions")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-port-mdpi")
    fun bottomIndicatorChangesOnTheSameFrameAsTheTitleAfterLiftingTheFinger() {
        open()
        startDraggingLeft(0.35f)
        assertTitleAndIndicator("Recommended")
        withPausedClock {
            compose.onRoot().performTouchInput { up() }
            repeat(24) {
                compose.mainClock.advanceTimeByFrame()
                val next = compose.onNodeWithText("Explore").isDisplayed()
                assertTitleAndIndicator(if (next) "Explore" else "Recommended")
            }
        }
        assertTitleAndIndicator("Explore")
        assertEquals(listOf(HomeTab.EXPLORE), changes)
    }

    @Test
    fun consecutiveSwipesShowEachTitleButOnlyOpenTheLastTab() {
        tab = HomeTab.SUBSCRIPTIONS
        open()
        withPausedClock {
            val steps = listOf(
                HomeTab.RECOMMENDED to "Recommended",
                HomeTab.EXPLORE to "Explore",
                HomeTab.MUSIC to "Music",
                HomeTab.PLAYLISTS to "Playlists",
            )
            for ((page, title) in steps) {
                startDraggingLeft(0.60f)
                compose.mainClock.advanceTimeBy(32)
                compose.onRoot().performTouchInput { up() }
                // A aba já ocupa a maior parte da tela, mas a animação ainda não parou.
                compose.mainClock.advanceTimeBy(160)
                assertTitleAndIndicator(title)
                assertEquals(page == HomeTab.EXPLORE, compose.onNodeWithContentDescription("Show filters").isDisplayed())
                assertEquals(false, shown[page])
                assertEquals(emptyList<HomeTab>(), changes)
            }
        }
        assertTitleAndIndicator("Playlists")
        assertEquals(listOf(HomeTab.PLAYLISTS), changes)
        assertEquals(true, shown[HomeTab.PLAYLISTS])
    }

    @Test
    fun tappingADistantTabKeepsItsTitleDuringTheJump() {
        tab = HomeTab.SUBSCRIPTIONS
        open()
        withPausedClock {
            compose.onNodeWithContentDescription("History").performClick()
            compose.mainClock.advanceTimeByFrame()
            repeat(16) {
                compose.mainClock.advanceTimeByFrame()
                assertTitleAndIndicator("History")
            }
        }
        assertEquals(listOf(HomeTab.HISTORY), changes)
        assertEquals(true, shown[HomeTab.HISTORY])
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun interruptingATabTapReturnsTheTitleToTheVisiblePage() {
        tab = HomeTab.SUBSCRIPTIONS
        open()
        withPausedClock {
            compose.onNodeWithContentDescription("Recommended").performClick()
            compose.mainClock.advanceTimeBy(48)
            assertTitleAndIndicator("Recommended")
            // Interrompe o salto pelo ícone e volta para a primeira aba, sem soltar o dedo.
            compose.onRoot().performTouchInput {
                down(Offset(width * 0.2f, centerY))
                repeat(8) { moveBy(Offset(width * 0.05f, 0f)) }
            }
            compose.mainClock.advanceTimeBy(48)
            assertTitleAndIndicator("Subscriptions")
            compose.onNodeWithContentDescription("Subscribed channels").assertIsDisplayed()
            compose.onRoot().performTouchInput { up() }
        }
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        assertEquals(true, shown[HomeTab.SUBSCRIPTIONS])
    }

    @Test
    fun catchingTheAnimationAndSwipingBackRestoresTheTitle() {
        open()
        // Solta antes da metade, com velocidade para passar dela durante a animação.
        startDraggingLeft(0.35f)
        assertTitleAndIndicator("Recommended")
        withPausedClock {
            compose.onRoot().performTouchInput { up() }
            for (frame in 1..30) {
                compose.mainClock.advanceTimeByFrame()
                if (compose.onNodeWithText("Explore").isDisplayed()) break
            }
            assertTitleAndIndicator("Explore")
            assertEquals(HomeTab.RECOMMENDED, tab)
            compose.onRoot().performTouchInput {
                down(Offset(width * 0.15f, centerY))
                repeat(9) { moveBy(Offset(width * 0.05f, 0f)) }
                up()
            }
        }
        assertTitleAndIndicator("Recommended")
        assertEquals(HomeTab.RECOMMENDED, tab)
        assertEquals(emptyList<HomeTab>(), changes)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tabletShowsExploreToolsBeforeOpeningExplore() {
        open()
        startDraggingLeft(0.60f)
        assertTitleAndIndicator("Explore")
        compose.onNodeWithContentDescription("Show filters").assertIsDisplayed()
        assertEquals(HomeTab.RECOMMENDED, tab)
        assertEquals(false, shown[HomeTab.EXPLORE])
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(HomeTab.EXPLORE, tab)
        assertEquals(true, shown[HomeTab.EXPLORE])
        assertEquals(listOf(HomeTab.EXPLORE), changes)
        assertTitleAndIndicator("Explore")
    }

    @Test
    fun theTabSwipedToIsOpen() {
        open()
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(HomeTab.EXPLORE, tab)
        assertEquals(true, shown[HomeTab.EXPLORE])
    }
}
