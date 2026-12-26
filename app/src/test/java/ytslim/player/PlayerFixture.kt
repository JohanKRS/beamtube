package ytslim.player

import android.os.Looper
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import ytslim.R
import ytslim.data.PlaybackRepository

/** Os testes que ligam um player de mentira não dependem da rede do motor real em paralelo. */
internal fun pendingStream(): TestRule = TestRule { test, _ ->
    object : Statement() {
        override fun evaluate() = withPendingStream { test.evaluate() }
    }
}

/**
 * Mantém o pedido do vídeo na fila do motor. Uma falha imediata da rede já tiraria o pôster
 * durante o setup da Activity. Os testes de carregamento precisam observar a espera, e os de
 * erro e primeiro quadro exercitam separadamente a saída dela.
 */
internal fun withPendingStream(checkPlayer: () -> Unit) {
    val gate = PlaybackRepository.engineGate
    // Ao terminar uma captura, uma requisição anterior ainda pode estar liberando o motor.
    runBlocking { withTimeout(10_000) { gate.lock() } }
    try {
        checkPlayer()
    } finally {
        gate.unlock()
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
