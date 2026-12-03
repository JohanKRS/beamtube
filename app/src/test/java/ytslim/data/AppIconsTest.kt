package ytslim.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** O seletor de ícone: cada cor é um alias da MainActivity, e só o escolhido aparece no launcher. */
@RunWith(RobolectricTestRunner::class)
class AppIconsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() = AppIcons.init(context)

    private fun launcherEntries(category: String): List<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.name }
    }

    private fun assertOnlyInLaunchers(icon: AppIcon) {
        assertEquals(icon, AppIcons.current())
        assertEquals(listOf(icon.alias), launcherEntries(Intent.CATEGORY_LAUNCHER))
        assertEquals(listOf(icon.alias), launcherEntries(Intent.CATEGORY_LEANBACK_LAUNCHER))
    }

    @Test
    fun everyColorIsAnAliasOfMainActivity() {
        AppIcon.entries.forEach {
            val info = context.packageManager.getActivityInfo(
                ComponentName(context.packageName, it.alias),
                PackageManager.MATCH_DISABLED_COMPONENTS,
            )
            assertEquals(it.name, "ytslim.MainActivity", info.targetActivity)
        }
    }

    @Test
    fun startsWithTheDefaultIcon() = assertOnlyInLaunchers(AppIcon.DEFAULT)

    @Test
    fun selectingAnIconLeavesOnlyThatOneInTheLauncher() {
        AppIcons.select(AppIcon.TEAL)
        assertOnlyInLaunchers(AppIcon.TEAL)
        AppIcons.select(AppIcon.VIOLET)
        assertOnlyInLaunchers(AppIcon.VIOLET)
        AppIcons.select(AppIcon.NIGHT)
        assertOnlyInLaunchers(AppIcon.NIGHT)
    }

    @Test
    fun theDefaultIsGraphite() = assertEquals(AppIcon.GRAPHITE, AppIcon.DEFAULT)

    /** Quem escolheu uma cor antes do grafite existir (1.0.23) tem ele no estado do manifest, agora ligado. */
    @Test
    fun anOldChoiceKeepsTheGraphiteOutOfTheLauncher() {
        val pm = context.packageManager
        val prefs = context.getSharedPreferences("look-test", Context.MODE_PRIVATE)
        AppIcon.entries.filter { it != AppIcon.GRAPHITE }.forEach {
            val state = if (it == AppIcon.RED) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            pm.setComponentEnabledSetting(ComponentName(context.packageName, it.alias), state, PackageManager.DONT_KILL_APP)
        }
        AppIcons.settleDefault(prefs)
        assertOnlyInLaunchers(AppIcon.RED)
    }

    @Test
    fun withoutAChoiceTheGraphiteStays() {
        AppIcons.settleDefault(context.getSharedPreferences("look-test", Context.MODE_PRIVATE))
        assertOnlyInLaunchers(AppIcon.GRAPHITE)
    }
}
