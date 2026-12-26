package ytslim.data

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Na TV, preparar o primeiro vídeo ou o card em foco pode iniciar o WebView na thread da tela.
 * O cabo conectado não garante acesso à internet. Sem a validação do Android, deixe o motor
 * para o OK. Uma TV que bloqueia a verificação do sistema continua podendo tocar vídeos.
 */
internal object TvPlaybackNetwork {
    @Volatile private var tv: Application? = null
    private val skipped = AtomicBoolean()

    fun init(app: Application, isTv: Boolean) {
        tv = app.takeIf { isTv }
    }

    /** Consultar só depois da pausa e fora da thread da tela. Nenhuma consulta por seta. */
    suspend fun canPrepare(): Boolean {
        val app = tv ?: return true
        return io {
            val ready = validated(app)
            val wasSkipped = skipped.getAndSet(!ready)
            if (!ready && !wasSkipped) {
                Log.i("BeamTube", "TV: waiting for validated internet before preparing videos")
            }
            ready
        }
    }

    private fun validated(app: Application): Boolean {
        return try {
            val service = app.getSystemService(ConnectivityManager::class.java) ?: return false
            val network = service.activeNetwork ?: return false
            val caps = service.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: RuntimeException) {
            // Alguns aparelhos restringem a consulta. O pedido explícito não depende dela.
            false
        }
    }
}
