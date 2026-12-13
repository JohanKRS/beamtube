package ytslim

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import ytslim.data.FeedRules

/**
 * Quando o app inteiro sai da tela (nenhuma tela dele visível: TV desligada, Home, outro app) e
 * quando volta. Passar do início para o player e voltar não conta: as duas são telas do app.
 *
 * [returns] diz, a cada volta, quanto tempo o app ficou fora. As Inscrições usam isso para se
 * atualizar sozinhas depois de um tempo (pedido do Johan, 2026-11-13).
 */
object AppVisibility : Application.ActivityLifecycleCallbacks {
    private val tracker = VisibilityTracker()
    private val _returns = MutableSharedFlow<Long>(extraBufferCapacity = 1)

    /** Quanto tempo (ms) o app ficou fora da tela, emitido quando uma tela dele volta. */
    val returns: SharedFlow<Long> = _returns.asSharedFlow()

    /** Cada aba, inclusive a que está guardada, compara a visita com a da sua última rolagem. */
    val tabVisit = tracker.tabVisit.asStateFlow()

    fun init(app: Application) {
        app.registerActivityLifecycleCallbacks(this)
        if (!app.isTv()) return
        // Há TVs que suspendem a imagem mantendo a Activity iniciada. O ciclo da tela também
        // vale como uma nova visita, sem confundir pausa do player com desligar a TV.
        val screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> tracker.screenOff()
                    Intent.ACTION_SCREEN_ON -> tracker.screenOn()
                }
            }
        }
        val actions = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) }
        ContextCompat.registerReceiver(app, screen, actions, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onActivityStarted(activity: Activity) {
        tracker.started(SystemClock.elapsedRealtime())?.let { _returns.tryEmit(it) }
    }

    override fun onActivityStopped(activity: Activity) {
        // Girar a tela recria a tela, mas o app não saiu.
        if (!activity.isChangingConfigurations) tracker.stopped(SystemClock.elapsedRealtime())
        else tracker.stoppedForChange()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

/** A conta de telas visíveis por trás do [AppVisibility] (separada para os testes). */
internal class VisibilityTracker {
    private var visible = 0
    private var awaySinceMs = -1L
    private var sleeping = false
    private var visitAtExit = 0L
    val tabVisit = MutableStateFlow(0L)

    fun screenOff() { sleeping = true }

    fun screenOn() {
        if (!sleeping) return
        sleeping = false
        tabVisit.value++
    }

    /** Uma tela do app ficou visível. Devolve quanto tempo o app ficou fora, se ele estava fora. */
    fun started(nowMs: Long): Long? {
        val back = visible == 0 && awaySinceMs >= 0
        visible++
        if (!back) return null
        val away = nowMs - awaySinceMs
        awaySinceMs = -1L
        // A Activity pode voltar antes ou depois de SCREEN_ON. Contar só uma vez.
        if (tabVisit.value == visitAtExit && FeedRules.refreshesAfterAway(away)) {
            sleeping = false
            tabVisit.value++
        }
        return away
    }

    fun stopped(nowMs: Long) {
        visible = (visible - 1).coerceAtLeast(0)
        if (visible == 0) {
            awaySinceMs = nowMs
            visitAtExit = tabVisit.value
        }
    }

    /** A tela parou só para ser recriada (girar): a nova começa logo, e o app não saiu. */
    fun stoppedForChange() {
        visible = (visible - 1).coerceAtLeast(0)
    }
}
