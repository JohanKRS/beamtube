package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.tv.material3.ListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.R
import ytslim.ui.SettingsViewModel

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvSettingsNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun press(key: Int, repeats: Int = 0) {
        compose.runOnUiThread {
            for (i in 0..repeats) compose.activity.dispatchKeyEvent(KeyEvent(0, i * 60L, KeyEvent.ACTION_DOWN, key, i))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        }
        compose.waitForIdle()
    }

    private fun next(count: Int) = repeat(count) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }

    @Test
    fun oneSectionPerPressAndVerticalArrowsStillSelectIndividualRows() {
        val vm = SettingsViewModel()
        compose.setContent { TvUi.Theme { TvUi.Settings(vm, {}, {}, {}, {}) } }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 4)
        compose.onNodeWithText("Show live streams").assertIsFocused()
        next(1)
        compose.onNodeWithText("Saves videos to").assertIsFocused()
        next(1)
        compose.onNodeWithText("Show suggestions").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Go back").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Saves videos to").assertIsFocused()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun usingSectionsReachesLayoutWithFewerPresses() {
        val vm = SettingsViewModel()
        compose.setContent { TvUi.Theme { TvUi.Settings(vm, {}, {}, {}, {}) } }
        compose.waitForIdle()
        val label = compose.activity.getString(R.string.tv_layout_top_tabs)
        var presses = 0
        while (compose.onAllNodes(hasText(label) and isFocused()).fetchSemanticsNodes().isEmpty() && presses < 35) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            presses++
        }
        compose.onNodeWithText(label).assertIsFocused()
        repeat(9) { press(KeyEvent.KEYCODE_DPAD_LEFT) }
        next(9)
        compose.onNodeWithText(label).assertIsFocused()
        assertTrue("Vertical path used $presses presses", presses > 9)
        println("pt-BR | $label | down=$presses | right=9")
    }

    @Test
    fun separatePressesBeforeTheNextFrameAccumulateWithoutSelectingAnOption() {
        val vm = SettingsViewModel()
        compose.setContent { TvUi.Theme { TvUi.Settings(vm, {}, {}, {}, {}) } }
        compose.waitForIdle()
        compose.runOnUiThread {
            repeat(9) {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT))
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Tabs on top").assertIsFocused()
    }

    @Test
    fun okBeforeTheJumpFinishesDoesNotActivateThePreviousOption() {
        val clicks = clickableSections()
        compose.runOnUiThread {
            tap(KeyEvent.KEYCODE_DPAD_RIGHT)
            tap(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        compose.waitForIdle()
        compose.onNodeWithText("Option 1").assertIsFocused()
        assertTrue(clicks.isEmpty())
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(1), clicks)
    }

    @Test
    fun releasingOkOnAnotherSectionDoesNotActivateTheNewOption() {
        val clicks = clickableSections()
        compose.runOnUiThread {
            tap(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        }
        compose.waitForIdle()
        compose.onNodeWithText("Option 1").assertIsFocused()
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        compose.waitForIdle()
        assertTrue(clicks.isEmpty())
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Option 0").assertIsFocused()
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(listOf(0), clicks)
    }

    private fun clickableSections(): List<Int> {
        val clicks = mutableListOf<Int>()
        compose.setContent {
            TvUi.Theme {
                val groups = TvSettingsSections()
                repeat(2) { index ->
                    groups.group("s$index", R.string.tab_settings, rows = listOf(
                        index to @Composable {
                            ListItem(
                                selected = false,
                                onClick = { clicks += index },
                                headlineContent = { BasicText("Option $index") },
                            )
                        },
                    ))
                }
                TvUi.SettingsList(groups)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Option 0").assertIsFocused()
        return clicks
    }

    private fun tap(code: Int) {
        compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    @Test
    fun lateFocusFromAnEarlierSectionDoesNotConsumeTheNextPress() {
        delayedFocus(reverse = false)
    }

    @Test
    fun lateFocusDoesNotUndoAChangeOfDirection() {
        delayedFocus(reverse = true)
    }

    // No Android TV 9 o pedido de foco de um quadro podia chegar depois da tecla seguinte,
    // antes de a lista recompor. Mantemos as quatro opções montadas para reproduzir essa ordem.
    private fun delayedFocus(reverse: Boolean) {
        val requesters = List(4) { FocusRequester() }
        compose.setContent {
            TvUi.Theme {
                val groups = TvSettingsSections()
                requesters.forEachIndexed { index, requester ->
                    val label = "Option $index"
                    groups.group("s$index", R.string.tab_settings, rows = listOf(
                        label to @Composable {
                            BasicText(label, Modifier.focusRequester(requester).focusable())
                        },
                    ))
                }
                TvUi.SettingsList(groups)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Option 0").assertIsFocused()
        compose.runOnUiThread {
            tap(KeyEvent.KEYCODE_DPAD_RIGHT)
            tap(KeyEvent.KEYCODE_DPAD_RIGHT)
            if (reverse) tap(KeyEvent.KEYCODE_DPAD_LEFT)
            // A linha de um destino anterior recebe o foco com atraso.
            assertTrue(requesters[if (reverse) 2 else 1].requestFocus())
            tap(if (reverse) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
        }
        compose.waitForIdle()
        compose.onNodeWithText(if (reverse) "Option 0" else "Option 3").assertIsFocused()
    }

    @Test
    fun collapsingPlaylistChoicesReturnsToTheSaveDestination() {
        var expanded by mutableStateOf(true)
        compose.setContent {
            TvUi.Theme {
                val groups = TvSettingsSections()
                val labels = if (expanded) listOf("Save here", "Playlist") else listOf("Save here")
                groups.group("target", R.string.settings_save_target, rows = labels.map { label ->
                    label to @Composable { BasicText(label, Modifier.focusable()) }
                })
                TvUi.SettingsList(groups)
            }
        }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Playlist").assertIsFocused()
        compose.runOnIdle { expanded = false }
        compose.waitForIdle()
        compose.onNodeWithText("Save here").assertIsFocused()
    }

    @Test
    fun skipAnEmptyGroupAndReturnToTheSameRowFromAPage() {
        val vm = SettingsViewModel()
        var away by mutableStateOf(false)
        compose.setContent {
            TvUi.Theme {
                val holder = rememberSaveableStateHolder()
                if (!away) holder.SaveableStateProvider("settings") {
                    TvUi.Settings(vm, {}, {}, { away = true }, {})
                }
            }
        }
        compose.waitForIdle()
        next(5)
        compose.onNodeWithText("Choose from suggestions").assertIsFocused()
        next(2)
        compose.onNodeWithText("Open Accessibility settings").assertIsFocused()
        repeat(2) { press(KeyEvent.KEYCODE_DPAD_LEFT) }
        compose.onNodeWithText("Choose from suggestions").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Your topics").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNode(hasText("Your topics") and isFocused()).assertDoesNotExist()
        compose.runOnIdle { away = false }
        compose.waitForIdle()
        compose.onNodeWithText("Your topics").assertIsFocused()
    }
}
