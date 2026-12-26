package ytslim.player

import android.content.Intent
import android.os.Looper
import kotlinx.coroutines.awaitCancellation
import org.junit.rules.ExternalResource
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import ytslim.R

/** Um carregamento independente por tela. Fechar ou trocar o vídeo cancela a espera. */
internal fun pendingPlayer(intent: Intent): ActivityController<PlayerActivity> =
    Robolectric.buildActivity(PlayerActivity::class.java, intent).apply {
        get().loadStream = { awaitCancellation() }
    }

/** Destrói também as telas em que o teste só chamou finish(), sem esperar outra rodada da UI. */
class PlayerFixture : ExternalResource() {
    private val screens = mutableListOf<ActivityController<PlayerActivity>>()

    fun open(intent: Intent): ActivityController<PlayerActivity> =
        pendingPlayer(intent).also { screens += it }.setup()

    override fun after() {
        for (screen in screens.asReversed()) {
            if (!screen.get().isDestroyed) screen.close()
        }
        screens.clear()
    }
}

/** O caminho real de falha da tela, sem depender de como a rede do aparelho responde. */
internal fun simulatePlaybackFailure(player: PlayerActivity): PlaybackController {
    val controller = PlayerActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(player) as PlaybackController
    PlaybackController::class.java.getDeclaredMethod("fail", String::class.java)
        .apply { isAccessible = true }.invoke(controller, player.getString(R.string.player_load_failed))
    shadowOf(Looper.getMainLooper()).idle()
    return controller
}
