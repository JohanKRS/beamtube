package ytslim.data

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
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
 * Primeiro as sete das cores de destaque, na mesma ordem (1.0.22, pedido do Johan, 2026-12-02):
 * âmbar no azul-noite, verde, verde-azulado, azul, violeta, vermelho e prata no preto. Depois as três
 * antigas que saíram das cores de destaque, mas continuam à escolha no ícone ("as antigas e as novas").
 * Por último, as prateadas com vermelho (1.0.23, pedido do Johan): prata, prata com a fresta vermelha,
 * quase branco e grafite, com o "tube" vermelho no banner da TV.
 *
 * O grafite é o padrão desde a 1.0.24 (pedido do Johan: "eu gostei tanto daquele banner grafite com
 * branco e vermelho que eu quero transformar esse aí no padrão do projeto"); até então era o azul-noite.
 */
enum class AppIcon(
    val alias: String,
    @StringRes val label: Int,
    @DrawableRes val foreground: Int,
    @ColorRes val top: Int,
    @ColorRes val bottom: Int,
    /** Degradê do canto de cima à esquerda ao de baixo à direita, em vez de vertical. */
    val diagonal: Boolean = false,
) {
    NIGHT("ytslim.LauncherNight", R.string.icon_night, R.drawable.ic_launcher_night_foreground, R.color.launcher_night_top, R.color.launcher_night_bottom),
    GREEN("ytslim.LauncherGreen", R.string.icon_green, R.drawable.ic_launcher_green_foreground, R.color.launcher_green_top, R.color.launcher_green_bottom),
    TEAL("ytslim.LauncherTeal", R.string.icon_teal, R.drawable.ic_launcher_teal_foreground, R.color.launcher_teal_top, R.color.launcher_teal_bottom),
    BLUE("ytslim.LauncherBlue", R.string.icon_blue, R.drawable.ic_launcher_blue_foreground, R.color.launcher_blue_top, R.color.launcher_blue_bottom),
    VIOLET("ytslim.LauncherViolet", R.string.icon_violet, R.drawable.ic_launcher_violet_foreground, R.color.launcher_violet_top, R.color.launcher_violet_bottom),
    RED("ytslim.LauncherRed", R.string.icon_red, R.drawable.ic_launcher_red_foreground, R.color.launcher_red_top, R.color.launcher_red_bottom),
    BLACK("ytslim.LauncherBlack", R.string.icon_black, R.drawable.ic_launcher_black_foreground, R.color.launcher_black_top, R.color.launcher_black_bottom),
    PLUM("ytslim.LauncherPlum", R.string.icon_plum, R.drawable.ic_launcher_plum_foreground, R.color.launcher_plum_top, R.color.launcher_plum_bottom),
    MUSTARD("ytslim.LauncherMustard", R.string.icon_mustard, R.drawable.ic_launcher_mustard_foreground, R.color.launcher_mustard_top, R.color.launcher_mustard_bottom),
    VIVID("ytslim.LauncherVivid", R.string.icon_vivid, R.drawable.ic_launcher_vivid_foreground, R.color.launcher_vivid_top, R.color.launcher_vivid_bottom, diagonal = true),
    SILVER("ytslim.LauncherSilver", R.string.icon_silver, R.drawable.ic_launcher_silver_foreground, R.color.launcher_silver_top, R.color.launcher_silver_bottom),
    SILVER_RED("ytslim.LauncherSilverRed", R.string.icon_silver_red, R.drawable.ic_launcher_silver_red_foreground, R.color.launcher_silver_red_top, R.color.launcher_silver_red_bottom),
    WHITE("ytslim.LauncherWhite", R.string.icon_white, R.drawable.ic_launcher_white_foreground, R.color.launcher_white_top, R.color.launcher_white_bottom),
    GRAPHITE("ytslim.LauncherGraphite", R.string.icon_graphite, R.drawable.ic_launcher_graphite_foreground, R.color.launcher_graphite_top, R.color.launcher_graphite_bottom),
    ;

    companion object {
        /** O que vem ligado no manifest. */
        val DEFAULT = GRAPHITE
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

    fun current(): AppIcon {
        // O grafite é o padrão (último do enum): checar primeiro evita 13 chamadas Binder ao PackageManager.
        if (isEnabled(AppIcon.DEFAULT)) return AppIcon.DEFAULT
        return AppIcon.entries.firstOrNull { it != AppIcon.DEFAULT && isEnabled(it) } ?: AppIcon.DEFAULT
    }

    fun select(icon: AppIcon) {
        val pm = context.packageManager
        // Liga o novo antes de desligar os outros, para o app nunca ficar sem entrada no launcher.
        pm.setComponentEnabledSetting(component(icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        AppIcon.entries.filter { it != icon }.forEach {
            pm.setComponentEnabledSetting(component(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }

    /**
     * Na 1.0.24 o alias ligado no manifest passou do azul-noite ao grafite. Quem escolheu uma cor
     * antes da 1.0.23, quando o grafite ainda não existia, ficou com ele no estado "o que o manifest
     * disser", que agora é ligado: o launcher mostraria dois BeamTube. Quando outra cor está escolhida,
     * o grafite é desligado de vez. Quem nunca escolheu passa ao grafite, o padrão novo. Roda fora da
     * thread principal (são chamadas ao sistema) e só até dar certo uma vez.
     */
    fun settleDefault(prefs: SharedPreferences) {
        if (prefs.getBoolean(SETTLED, false)) return
        val pm = context.packageManager
        val default = component(AppIcon.DEFAULT)
        if (pm.getComponentEnabledSetting(default) == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
            AppIcon.entries.any { it != AppIcon.DEFAULT && pm.getComponentEnabledSetting(component(it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }
        ) {
            pm.setComponentEnabledSetting(default, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        prefs.edit().putBoolean(SETTLED, true).apply()
    }

    private const val SETTLED = "icon_default_graphite"

    private fun isEnabled(icon: AppIcon): Boolean = when (context.packageManager.getComponentEnabledSetting(component(icon))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.DEFAULT
        else -> false
    }

    private fun component(icon: AppIcon) = ComponentName(context.packageName, icon.alias)
}
