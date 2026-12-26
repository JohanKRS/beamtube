package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ytslim.data.Channel
import ytslim.data.Playlist
import ytslim.data.RecentSearches
import ytslim.data.SearchItem
import ytslim.data.SearchFilters
import ytslim.data.Users
import ytslim.data.Video
import ytslim.ui.ChannelViewModel
import ytslim.ui.HomeTab
import ytslim.ui.ListEdits
import ytslim.ui.MusicViewModel
import ytslim.ui.PageError
import ytslim.ui.SearchViewModel
import ytslim.ui.SignInViewModel
import ytslim.ui.Subscription
import ytslim.ui.UiState
import ytslim.ui.VideoListContent

/** As rajadas chegam antes de a animação de rolagem terminar, como num controle com a seta segurada. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvGridNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val videos = (1..150).map { i ->
        Video(
            id = "v$i", title = "Video $i", channelName = "Channel $i", channelId = "c$i", thumbnailUrl = null,
            info = null, published = null, durationMs = i * 60_000L, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
        )
    }
    private val grid = VideoListContent(videos, hasMore = false, loadingMore = false)
    private val playlists = (1..72).map { Playlist("p$it", null, null, "Playlist $it", null, null) }
    private val channels = (1..100).map { Channel("c$it", "Channel $it", null, null) }

    private fun press(code: Int, count: Int = 1, held: Boolean = false) {
        compose.runOnUiThread {
            repeat(count) { i ->
                compose.activity.dispatchKeyEvent(KeyEvent(0, i * 50L, KeyEvent.ACTION_DOWN, code, if (held) i else 0))
                if (!held || i == count - 1) compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun fastArrowsKeepTheColumnAndOpenTheIntendedVideo() {
        var chosen = ""
        compose.setContent {
            TvUi.Theme { TvUi.VideoGrid(grid, "", {}, { chosen = it.id }, null, takeFocus = true, onFocusTaken = {}) }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_DOWN, 12)
        compose.onNodeWithContentDescription("Video 50").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_UP, 6, held = true)
        compose.onNodeWithContentDescription("Video 26").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("v26", chosen)
    }

    @Test
    @Config(qualifiers = "w854dp-h480dp-land-television-hdpi")
    fun fastArrowsOnAShortTvKeepTheColumn() = fastArrowsKeepTheColumnAndOpenTheIntendedVideo()

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-television-hdpi")
    fun fastArrowsOnALargeTvKeepTheColumn() = fastArrowsKeepTheColumnAndOpenTheIntendedVideo()

    @Test
    fun returningToALongListRestoresTheCardEvenWhenTheFirstRowIsNotMounted() {
        var away by mutableStateOf(false)
        compose.setContent {
            TvUi.Theme {
                val holder = rememberSaveableStateHolder()
                if (!away) holder.SaveableStateProvider("page") {
                    TvUi.VideoGrid(grid, "", {}, { away = true }, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
        press(KeyEvent.KEYCODE_DPAD_DOWN, 7)
        compose.onNodeWithContentDescription("Video 31").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { away = false }
        compose.onNodeWithContentDescription("Video 31").assertIsFocused()
    }

    @Test
    fun reopeningAPlaylistGridRestoresFocusButChangingTabsDoesNotStealIt() {
        var away by mutableStateOf(false)
        var tab by mutableStateOf(HomeTab.PLAYLISTS)
        compose.setContent {
            TvUi.Theme {
                val root = rememberSaveableStateHolder()
                if (!away) root.SaveableStateProvider("root") {
                    val tabs = rememberSaveableStateHolder()
                    TvUi.Home(tab, { tab = it }, {}) { current ->
                        tabs.SaveableStateProvider(current.name) {
                            if (current == HomeTab.PLAYLISTS) TvUi.PlaylistGrid(playlists) { away = true }
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Playlist 3").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 7)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { away = false }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Playlist 31").assertIsFocused()
        compose.onNodeWithText("Playlists").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("History").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Playlists").assertIsFocused()
    }

    @Test
    fun aChannelOpenedFromTheSubscriptionsGridKeepsItsPlace() {
        var away by mutableStateOf(false)
        compose.setContent {
            TvUi.Theme {
                val holder = rememberSaveableStateHolder()
                if (!away) holder.SaveableStateProvider("channels") {
                    TvUi.SubscribedChannelsPage(UiState.Ready(channels), {}, { away = true })
                }
            }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 3)
        press(KeyEvent.KEYCODE_DPAD_DOWN, 9)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { away = false }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Channel 58").assertIsFocused()
    }

    @Test
    fun oneChannelTabPerPressAndNoJumpIntoTheGrid() {
        compose.setContent {
            TvUi.Theme {
                TvUi.ChannelPage(
                    "Channel", UiState.Ready(ChannelViewModel.Content(grid, playlists, channels)), false, Subscription.Hidden,
                    onSubscribe = {}, onBlock = {}, onRetry = {}, onNearEnd = {}, onPlay = {}, onOpenPlaylist = {},
                )
            }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.onNodeWithText("Videos").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 4, held = true)
        compose.onNodeWithText("Playlists").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Videos").assertIsFocused()
    }

    @Test
    fun musicHasThreeColumnsEvenDuringAKeyBurst() {
        val vm = MusicViewModel(MusicViewModel.Shelf(videos), null)
        compose.setContent { TvUi.Theme { TvUi.Home(HomeTab.MUSIC, {}, {}) { TvUi.Music(vm, {}, {}) } } }
        compose.onNodeWithContentDescription("Video 2").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 11, held = true)
        compose.onNodeWithContentDescription("Video 35").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_UP, 7)
        compose.onNodeWithContentDescription("Video 14").assertIsFocused()
    }

    @Test
    fun rightFromEveryKeyboardRowReachesVideosAndLeftBringsBackTheSameKey() {
        val result = SearchViewModel.Results("query", videos.take(24).map { SearchItem.VideoItem(it) }, false, false)
        val vm = SearchViewModel("query", emptyList(), result)
        compose.setContent { TvUi.Theme { TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(vm, {}, {}, {}) } } }
        compose.waitUntil(5_000) { vm.results.value is UiState.Ready }
        for (last in listOf("r", "l", "f", "x", "4", "0", "Clear")) {
            compose.onNodeWithText(last).requestFocus()
            compose.onNodeWithText(last).assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.onNode(hasContentDescription("Video ", substring = true) and isFocused()).assertExists()
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            compose.onNodeWithText(last).assertIsFocused()
        }
    }

    @Test
    fun searchKeepsTheColumnAcrossDifferentKindsOfResults() {
        val mixed = (0..59).map { index ->
            when (index / 3 % 3) {
                0 -> SearchItem.VideoItem(videos[index])
                1 -> SearchItem.ChannelItem(channels[index])
                else -> SearchItem.PlaylistItem(playlists[index])
            }
        }
        val results = SearchViewModel.Results("test", mixed, hasMore = false, loadingMore = false)
        val vm = SearchViewModel("test", emptyList(), results)
        var away by mutableStateOf(false)
        compose.setContent {
            TvUi.Theme {
                val holder = rememberSaveableStateHolder()
                if (!away) holder.SaveableStateProvider("search") {
                    TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(vm, {}, {}, { away = true }) }
                }
            }
        }
        compose.waitUntil(5_000) { vm.results.value is UiState.Ready }
        compose.onNodeWithContentDescription("Video 3").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 10, held = true)
        compose.onNodeWithContentDescription("Channel 33").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_UP, 5)
        compose.onNodeWithContentDescription("Playlist 18").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.runOnIdle { away = false }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Playlist 18").assertIsFocused()
    }

    @Test
    fun reorderingMovesOnlyThePickedVideoAcrossFastRepeats() {
        var order by mutableStateOf(videos)
        val preview = TvPlaylistOrder { order = ListEdits.moved(order, it.from, it.to) }
        compose.setContent {
            TvUi.Theme {
                TvUi.VideoGrid(grid.copy(videos = order), "", {}, {}, null, true, {}, order = preview)
            }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(0, preview.held?.to)
        press(KeyEvent.KEYCODE_DPAD_DOWN, 12, held = true)
        assertEquals(48, preview.held?.to)
        assertEquals(videos, order)
        compose.onNodeWithContentDescription("Video 1").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_UP, 5, held = true)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(null, preview.held)
        assertEquals(ListEdits.moved(videos, 0, 29), order)
        compose.onNodeWithContentDescription("Video 1").assertIsFocused()
    }

    @Test
    fun theLastRowsOfReorderRequestOneMorePage() {
        var calls = 0
        val order = TvPlaylistOrder {}
        compose.setContent {
            TvUi.Theme {
                TvUi.VideoGrid(grid.copy(videos = videos.take(6)), "", { calls++ }, {}, null, true, {}, order = order)
            }
        }
        compose.waitForIdle()
        assertEquals(1, calls)
    }

    @Test
    fun longPlaylistsAndChannelsKeepTheirColumns() {
        var showChannels by mutableStateOf(false)
        compose.setContent {
            TvUi.Theme {
                if (showChannels) TvUi.ChannelGrid(channels, "", {})
                else TvUi.PlaylistGrid(playlists, {})
            }
        }
        compose.onNodeWithContentDescription("Playlist 4").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 10, held = true)
        compose.onNodeWithContentDescription("Playlist 44").assertIsFocused()
        compose.runOnIdle { showChannels = true }
        compose.onNodeWithContentDescription("Channel 5").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 8, held = true)
        compose.onNodeWithContentDescription("Channel 53").assertIsFocused()
    }

    @Test
    fun clearIsAlsoAValidSearchAndClearingReturnsToTheKeyboard() {
        runBlocking { RecentSearches.save(Users.slot, listOf("clear")) }
        val vm = SearchViewModel()
        compose.setContent {
            TvUi.Theme { TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(vm, {}, {}, {}) } }
        }
        compose.waitUntil(5_000) { vm.recent.value.isNotEmpty() }
        compose.onNodeWithText("clear").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("a").assertIsFocused()
        assertEquals(emptyList<String>(), vm.recent.value)
    }

    @Test
    fun searchRetryIsOneRightPressAwayFromEveryKeyboardRow() {
        val vm = SearchViewModel("oo", PageError.TIMEOUT)
        compose.setContent { TvUi.Theme { TvUi.Search(vm, {}, {}, {}) } }
        compose.waitUntil(5_000) { vm.results.value is UiState.Error }
        compose.waitForIdle()
        val retry = compose.onNodeWithText("Try again")
        for (last in listOf("r", "l", "f", "x", "4", "0", "Clear")) {
            compose.onNodeWithText(last).requestFocus()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            retry.assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            compose.onNodeWithText(last).assertIsFocused()
        }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        retry.assertIsFocused()
    }

    @Test
    @Config(qualifiers = "w854dp-h480dp-land-television-hdpi")
    fun searchRetryOnAShortTv() = searchRetryIsOneRightPressAwayFromEveryKeyboardRow()

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-television-hdpi")
    fun searchRetryOnALargeTv() = searchRetryIsOneRightPressAwayFromEveryKeyboardRow()

    @Test
    fun downFromTheFirstSearchFilterReachesRetryInsteadOfTheKeyboard() {
        val vm = SearchViewModel("oo", PageError.TIMEOUT)
        compose.setContent { TvUi.Theme { TvUi.Search(vm, {}, {}, {}) } }
        compose.waitUntil(5_000) { vm.results.value is UiState.Error }
        compose.onNodeWithText("Upload date").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Try again").assertIsFocused()
    }

    @Test
    fun musicRetryReturnsToTheSameKeyFromEveryKeyboardRow() {
        val vm = MusicViewModel(MusicViewModel.Shelf(emptyList()), UiState.Error(PageError.TIMEOUT))
        compose.setContent { TvUi.Theme { TvUi.Music(vm, {}, {}) } }
        compose.waitForIdle()
        for (last in listOf("r", "l", "f", "x", "4", "0", "Clear")) {
            compose.onNodeWithText(last).requestFocus()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.onNodeWithText("Try again").assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            compose.onNodeWithText(last).assertIsFocused()
        }
    }

    @Test
    fun aFilteredSearchPageWithAContinuationOffersAKeyboardSafeAction() {
        val vm = SearchViewModel("query", emptyList(), SearchViewModel.Results("query", emptyList(), true, false))
        compose.setContent { TvUi.Theme { TvUi.Search(vm, {}, {}, {}) } }
        compose.waitForIdle()
        for (last in listOf("r", "l", "x", "4", "0", "Clear", "f")) {
            compose.onNodeWithText(last).requestFocus()
            compose.onNodeWithText(last).assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.onNodeWithText("Load more").assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            compose.onNodeWithText(last).assertIsFocused()
        }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("f").assertIsFocused()
    }

    @Test
    @Config(qualifiers = "w854dp-h480dp-land-television-hdpi")
    fun aFilteredSearchOnAShortTv() = aFilteredSearchPageWithAContinuationOffersAKeyboardSafeAction()

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-television-hdpi")
    fun aFilteredSearchOnALargeTv() = aFilteredSearchPageWithAContinuationOffersAKeyboardSafeAction()

    @Test
    fun aFailedMusicPageCanBeRetriedFromTheKeyboard() {
        val result = MusicViewModel.Results("query", emptyList(), true, false, moreFailed = true)
        val vm = MusicViewModel(MusicViewModel.Shelf(emptyList()), UiState.Ready(result))
        compose.setContent { TvUi.Theme { TvUi.Music(vm, {}, {}) } }
        compose.waitForIdle()
        compose.onNodeWithText("f").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Try again").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("f").assertIsFocused()
    }

    @Test
    fun signInFailureKeepsGuestAccessAndRetryRestoresFocus() {
        var state by mutableStateOf<SignInViewModel.State>(SignInViewModel.State.Error(PageError.NETWORK))
        var guest = false
        compose.setContent {
            TvUi.Theme {
                TvUi.SignInContent(state, onRetry = { state = SignInViewModel.State.Requesting }, onGuest = { guest = true }, onCancel = null)
            }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("Use without an account").assertIsFocused()
        compose.runOnIdle { state = SignInViewModel.State.Error(PageError.NETWORK) }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(true, guest)
    }

    @Test
    fun retryReceivesFocusAndOpensTheFirstAvailableChannel() {
        var state by mutableStateOf<UiState<List<Channel>>>(UiState.Error(PageError.NETWORK))
        var opened = ""
        compose.setContent {
            TvUi.Theme {
                TvUi.SubscribedChannelsPage(state, onRetry = { state = UiState.Ready(channels) }) { opened = it.id }
            }
        }
        compose.onNodeWithText("Try again").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("c1", opened)
    }

    @Test
    fun aFailedRequestKeepsTheFocusedFilterInRelatedVideos() {
        var state by mutableStateOf<UiState<VideoListContent>>(UiState.Loading)
        compose.setContent {
            TvUi.Theme { TvUi.RelatedPage("Title", state, SearchFilters(), {}, {}, {}, {}, {}) }
        }
        compose.onNodeWithText("Duration").requestFocus()
        compose.runOnIdle { state = UiState.Error(PageError.TIMEOUT) }
        compose.onNodeWithText("Duration").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Try again").assertIsFocused()
    }

    @Test
    fun accessibilityCanOpenVideoOptionsWithoutAKeyRelease() {
        compose.setContent {
            TvUi.Theme {
                TvUi.VideoGrid(
                    grid, "", {}, {}, null, takeFocus = true, onFocusTaken = {},
                    showSaved = false, onRemove = {}, removeLabel = "Remove from list",
                )
            }
        }
        compose.onNodeWithContentDescription("Video 1").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Remove from list").assertIsFocused()
    }

    private fun tapWithinFrame(code: Int, times: Int = 1) {
        repeat(times) {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }

    @Test
    fun reversingAtTheTopKeepsTheNewColumnInChannels() =
        afterReversingInChannels(11, KeyEvent.KEYCODE_DPAD_DOWN, 77)

    @Test
    fun rightWhileTheChannelsAreStillMovingGoesToTheAdjacentCard() =
        afterReversingInChannels(4, KeyEvent.KEYCODE_DPAD_RIGHT, 30)

    @Test
    fun leftWhileTheChannelsAreStillMovingGoesToTheAdjacentCard() =
        afterReversingInChannels(4, KeyEvent.KEYCODE_DPAD_LEFT, 28)

    private fun afterReversingInChannels(rowsDown: Int, lastArrow: Int, target: Int) {
        val chosen = mutableListOf<String>()
        compose.setContent { TvUi.Theme { TvUi.ChannelGrid(channels, "", { chosen += it.id }) } }
        compose.onNodeWithContentDescription("Channel 4").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 6)
        compose.onNodeWithContentDescription("Channel 40").assertIsFocused()
        compose.mainClock.autoAdvance = false
        try {
            fun step(code: Int) {
                compose.runOnUiThread { tapWithinFrame(code) }
                compose.mainClock.advanceTimeByFrame()
            }
            // Sobe até o canal 4. Desce pela quinta coluna antes de a animação de subida acabar.
            repeat(6) { step(KeyEvent.KEYCODE_DPAD_UP) }
            step(KeyEvent.KEYCODE_DPAD_RIGHT)
            repeat(rowsDown) { step(KeyEvent.KEYCODE_DPAD_DOWN) }
            compose.runOnUiThread {
                tapWithinFrame(lastArrow)
                tapWithinFrame(KeyEvent.KEYCODE_DPAD_CENTER)
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
        assertEquals(listOf("c$target"), chosen)
        compose.onNodeWithContentDescription("Channel $target").assertIsFocused()
    }

    @Test
    fun reverseAndConfirmBeforeTheNextFrame() {
        val chosen = mutableListOf<String>()
        compose.setContent {
            TvUi.Theme { TvUi.VideoGrid(grid, "", {}, { chosen += it.id }, null, true, {}) }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.runOnUiThread {
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 12)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_RIGHT)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_UP, 6)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        compose.waitForIdle()
        assertEquals(listOf("v27"), chosen)
        compose.onNodeWithContentDescription("Video 27").assertIsFocused()
    }

    @Test
    fun pressOkDuringAScrollAndReleaseAfterItSettles() {
        val chosen = mutableListOf<String>()
        compose.setContent {
            TvUi.Theme { TvUi.VideoGrid(grid, "", {}, { chosen += it.id }, null, true, {}) }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread {
                tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 12)
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
            }
            compose.mainClock.advanceTimeBy(96)
            compose.runOnUiThread {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
        assertEquals(listOf("v49"), chosen)
        compose.onNodeWithContentDescription("Video 49").assertIsFocused()
    }

    @Test
    fun aLongPressDuringABurstOpensOnlyTheDestinationMenu() {
        val chosen = mutableListOf<String>()
        val removed = mutableListOf<String>()
        compose.setContent {
            TvUi.Theme {
                TvUi.VideoGrid(
                    grid, "", {}, { chosen += it.id }, null, true, {},
                    showSaved = false, onRemove = { removed += it.id }, removeLabel = "Remove from list",
                )
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread {
                tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 10)
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
            }
            compose.mainClock.advanceTimeBy(OkHold.HOLD_MS + 160)
            compose.runOnUiThread {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
        compose.onNodeWithText("Remove from list").assertIsFocused()
        assertEquals(emptyList<String>(), chosen)
        assertEquals(emptyList<String>(), removed)
        // Um segundo OK escolhe a opção. Soltar a tecla original só entrega o foco.
        compose.onNodeWithText("Remove from list").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(listOf("v41"), removed)
    }

    @Test
    fun oneBackCancelsAnUnseenDestination() {
        var away by mutableStateOf(false)
        val chosen = mutableListOf<String>()
        compose.setContent {
            TvUi.Theme {
                androidx.activity.compose.BackHandler { away = true }
                if (!away) TvUi.VideoGrid(grid, "", {}, { chosen += it.id }, null, true, {})
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 10)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_CENTER)
            tapWithinFrame(KeyEvent.KEYCODE_BACK)
        }
        compose.waitForIdle()
        assertEquals(true, away)
        assertEquals(emptyList<String>(), chosen)
    }

    @Test
    fun aBurstAtTheBottomCanReachTheLoadMoreButton() {
        val chosen = mutableListOf<String>()
        val short = VideoListContent(videos.take(48), hasMore = true, loadingMore = false)
        compose.setContent {
            TvUi.Theme { TvUi.VideoGrid(short, "", {}, { chosen += it.id }, null, true, {}) }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 12)
        compose.onNodeWithText("Load more").assertIsFocused()
        assertEquals(emptyList<String>(), chosen)
    }

    @Test
    fun atTheLastRowSidewaysAndOkStayOnAvailableCards() {
        val chosen = mutableListOf<String>()
        val small = VideoListContent(videos.take(50), hasMore = false, loadingMore = false)
        compose.setContent {
            TvUi.Theme { TvUi.VideoGrid(small, "", {}, { chosen += it.id }, null, true, {}) }
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 12)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_RIGHT)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_RIGHT)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        compose.waitForIdle()
        assertEquals(listOf("v50"), chosen)
        compose.onNodeWithContentDescription("Video 50").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithContentDescription("Video 50").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithContentDescription("Video 49").assertIsFocused()
    }

    @Test
    fun leavingSearchResultsDuringAScrollRestoresTheSameKey() {
        val content = SearchViewModel.Results("query", videos.map { SearchItem.VideoItem(it) }, false, false)
        val vm = SearchViewModel("query", emptyList(), content)
        compose.setContent { TvUi.Theme { TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(vm, {}, {}, {}) } } }
        compose.waitUntil(5_000) { vm.results.value is UiState.Ready }
        compose.onNodeWithText("r").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNode(hasContentDescription("Video ", substring = true) and isFocused()).assertExists()
        compose.runOnUiThread {
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 12)
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_LEFT)
        }
        compose.waitForIdle()
        compose.onNodeWithText("r").assertIsFocused()
    }

    @Test
    fun scrollingBackPastTheFirstRowReachesTheActiveTab() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, { tab = it }, {}) {
                    TvUi.VideoGrid(grid, "", {}, {}, null, true, {})
                }
            }
        }
        compose.onNodeWithContentDescription("Video 3").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_DOWN, 12, held = true)
        compose.onNodeWithContentDescription("Video 51").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_UP, 13, held = true)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
    }

    @Test
    fun canceledOkInABurstLeavesTheNewCardReadyForTheNextPress() {
        val chosen = mutableListOf<String>()
        compose.setContent { TvUi.Theme { TvUi.VideoGrid(grid, "", {}, { chosen += it.id }, null, true, {}) } }
        compose.waitForIdle()
        compose.runOnUiThread {
            tapWithinFrame(KeyEvent.KEYCODE_DPAD_DOWN, 12)
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
            val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)
            compose.activity.dispatchKeyEvent(KeyEvent.changeFlags(up, up.flags or KeyEvent.FLAG_CANCELED))
        }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), chosen)
        compose.onNodeWithContentDescription("Video 49").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("v49"), chosen)
    }
}
