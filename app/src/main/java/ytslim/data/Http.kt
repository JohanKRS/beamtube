package ytslim.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Executa um pedido OkHttp sem prender thread de IO; cancelar a corrotina cancela o pedido na rede.
 */
internal suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { runCatching { cancel() } }
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, _, _ -> response.close() }
        }

        override fun onFailure(call: Call, e: IOException) {
            if (!continuation.isCancelled) continuation.resumeWithException(e)
        }
    })
}

/**
 * Cliente OkHttp HTTP/2 compartilhado para imagens do YouTube (`i.ytimg.com`, `yt3.ggpht.com`):
 * usado pelo Coil ([ytslim.ui.ImageHttp]) e pela verificação de imagem parada da rádio
 * ([YouTubeMusicRadio]), reaproveitando o mesmo pool de conexões e sessões TLS.
 */
internal val MediaImageClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 24
        })
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
}
