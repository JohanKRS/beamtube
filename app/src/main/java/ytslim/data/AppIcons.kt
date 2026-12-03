package ytslim.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ytslim.R

/**
 * As cores do ícone do app. O desenho é sempre a fresta com o facho de luz; muda só a cor.
 * Cada uma é um activity-alias no AndroidManifest.xml (`alias`), com o ícone e o banner da TV dela.
 * Os recursos saem de tools/make_icons.py.
 *
 * Desde a 1.0.22 as cores são as mesmas das cores de destaque, e na mesma ordem (pedido do Johan,
 * 2026-12-02): âmbar no azul-noite, verde, azul-petróleo, azul, violeta, vermelho e prata no preto.
 * O nome de um alias nunca muda (quem o tivesse escolhido ficaria sem o app no launcher), então três
 * aliases antigos ganharam cores novas: o da ameixa virou o violeta, o da mostarda o verde e o do
 * vivo o azul.
 */
enum class AppIcon(
    val alias: String,
    @StringRes val label: Int,
    @DrawableRes val foreground: Int,
    @ColorRes val top: Int,
    @ColorRes val bottom: Int,
) {
    NIGHT("ytslim.LauncherNight", R.string.icon_night, R.drawable.ic_launcher_night_foreground, R.color.launcher_night_top, R.color.launcher_night_bottom),
    GREEN("ytslim.LauncherMustard", R.string.icon_green, R.drawable.ic_launcher_green_foreground, R.color.launcher_green_top, R.color.launcher_green_bottom),
    TEAL("ytslim.LauncherTeal", R.string.icon_teal, R.drawable.ic_launcher_teal_foreground, R.color.launcher_teal_top, R.color.launcher_teal_bottom),
    BLUE("ytslim.LauncherVivid", R.string.icon_blue, R.drawable.ic_launcher_blue_foreground, R.color.launcher_blue_top, R.color.launcher_blue_bottom),
    VIOLET("ytslim.LauncherPlum", R.string.icon_violet, R.drawable.ic_launcher_violet_foreground, R.color.launcher_violet_top, R.color.launcher_violet_bottom),
    RED("ytslim.LauncherRed", R.string.icon_red, R.drawable.ic_launcher_red_foreground, R.color.launcher_red_top, R.color.launcher_red_bottom),
    BLACK("ytslim.LauncherBlack", R.string.icon_black, R.drawable.ic_launcher_black_foreground, R.color.launcher_black_top, R.color.launcher_black_bottom),
    ;

    companion object {
        /** O que vem ligado no manifest. */
        val DEFAULT = NIGHT
    }
}

/**
 * Troca o ícone ligando o alias da cor escolhida e desligando os outros.
 * A escolha fica no próprio Android (estado dos componentes), não nas configurações do app,
 * então a tela sempre mostra o ícone que o launcher está usando.
 */
object AppIcons {
    private lateinit var context: Context

    fun init(context: Context) {
        this.context = context.applicationContext
    }

    fun current(): AppIcon = AppIcon.entries.firstOrNull { isEnabled(it) } ?: AppIcon.DEFAULT

    fun select(icon: AppIcon) {
        val pm = context.packageManager
        // Liga o novo antes de desligar os outros, para o app nunca ficar sem entrada no launcher.
        pm.setComponentEnabledSetting(component(icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        AppIcon.entries.filter { it != icon }.forEach {
            pm.setComponentEnabledSetting(component(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }

    private fun isEnabled(icon: AppIcon): Boolean = when (context.packageManager.getComponentEnabledSetting(component(icon))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.DEFAULT
        else -> false
    }

    private fun component(icon: AppIcon) = ComponentName(context.packageName, icon.alias)
}
