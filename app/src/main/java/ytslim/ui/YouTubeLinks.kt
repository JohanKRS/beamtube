package ytslim.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting

/**
 * Se os links do YouTube vindos de outros apps abrem no BeamTube (pedido do Johan, 2026-11-29: os
 * links não abriam nem com o app do YouTube desativado).
 *
 * Do Android 12 em diante, um link web só vai para um app dono do domínio (verificado) ou para um
 * que a pessoa escolheu, endereço por endereço, na tela "Abrir por padrão" do app. Sem isso o toque
 * vai direto para o navegador padrão, sem perguntar, e desativar o YouTube não muda nada (no celular
 * do Johan, pelo ADB: os cinco endereços desmarcados e os links indo para o Firefox). O BeamTube não
 * pode se verificar (o domínio é do YouTube), então mostra como está e abre aquela tela. Até o
 * Android 11 o próprio Android pergunta com qual app abrir, e a linha não aparece.
 */
object YouTubeLinks {
    /** [SOME]: parte dos endereços abre aqui, parte ainda em outro app. */
    enum class State { ON, SOME, OFF }

    /** [missing]: os endereços que ainda abrem em outro app, na ordem de [ORDER]. */
    data class Status(val state: State, val missing: List<String>)

    /**
     * O endereço do YouTube Music não entra na conta: o app do YouTube Music é dono dele
     * (verificado), e nenhum outro app consegue marcá-lo enquanto ele estiver instalado e ligado.
     */
    private const val MUSIC = "music.youtube.com"

    /** A ordem em que os endereços aparecem para a pessoa (o Android os entrega sem ordem). */
    private val ORDER = listOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be", MUSIC)

    /** Se a linha aparece: só do Android 12 em diante, onde essa escolha existe. */
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /** As fotos de tela: o Robolectric não tem o serviço de verificação de domínios. */
    @VisibleForTesting
    internal var forTests: Status? = null

    /**
     * O estado de agora, lido do Android (uma chamada ao sistema, barata: é lido de novo a cada volta
     * para o app). null abaixo do Android 12 ou se o sistema não responder.
     */
    fun read(context: Context): Status? {
        forTests?.let { return it }
        if (!supported) return null
        return runCatching { readFromSystem(context) }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun readFromSystem(context: Context): Status? {
        val manager = context.getSystemService(DomainVerificationManager::class.java) ?: return null
        val user = manager.getDomainVerificationUserState(context.packageName) ?: return null
        val hosts = user.hostToStateMap.mapValues { (_, state) -> state != DomainVerificationUserState.DOMAIN_STATE_NONE }
        return status(user.isLinkHandlingAllowed, hosts)
    }

    /**
     * O estado a partir do que o Android diz: [allowed] é o "Abrir links compatíveis" do app, e
     * [hosts] diz, para cada endereço do manifesto, se ele foi escolhido (ou verificado).
     */
    fun status(allowed: Boolean, hosts: Map<String, Boolean>): Status {
        val counted = hosts.keys.filter { it != MUSIC }.ifEmpty { hosts.keys.toList() }
        val missing = counted.filter { !allowed || hosts[it] != true }.sortedBy(::rank)
        val state = when {
            counted.isNotEmpty() && missing.isEmpty() -> State.ON
            missing.size == counted.size -> State.OFF
            else -> State.SOME
        }
        return Status(state, missing)
    }

    private fun rank(host: String): Int = ORDER.indexOf(host).let { if (it < 0) ORDER.size else it }

    /**
     * Abre a tela "Abrir por padrão" do BeamTube; num aparelho sem ela, a página do app nos ajustes
     * (onde ela fica). false se nenhuma das duas abrir.
     */
    fun openSettings(context: Context): Boolean {
        val uri = Uri.fromParts("package", context.packageName, null)
        val actions = buildList {
            if (supported) add(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS)
            add(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
        for (action in actions) {
            val intent = Intent(action, uri)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }
}
