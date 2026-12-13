package ytslim.ui

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.NetworkClient
import coil3.network.NetworkFetcher
import coil3.network.NetworkHeaders
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.NetworkResponseBody
import coil3.request.crossfade
import okhttp3.OkHttpClient
import okhttp3.Request
import ytslim.data.MediaImageClient
import ytslim.data.awaitResponse
import ytslim.isTv

/**
 * As miniaturas e as fotos dos canais. Vêm pelo OkHttp que o motor já traz (o 3.12), que fala
 * HTTP/2 com o servidor de imagens do YouTube: muitas miniaturas numa conexão só, em paralelo. Antes
 * vinham pelo HttpURLConnection, em HTTP/1.1, poucas por vez, e ao rolar rápido elas faziam fila.
 *
 * Dois pedidos da mesma imagem ao mesmo tempo (o adiantado de [Thumbnails] e o da tela) baixam uma
 * vez só.
 *
 * Na TV, mostrar cada miniatura assim que ficar pronta evita misturar as imagens de uma fileira
 * inteira por vários quadros enquanto a lista rola. No toque, mantém o esmaecer curto ([FADE_MS]).
 */
object ImageHttp {
    private const val FADE_MS = 120

    @OptIn(ExperimentalCoilApi::class)
    fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(
                NetworkFetcher.Factory(
                    networkClient = { OkHttp3Client(MediaImageClient) },
                    concurrentRequestStrategy = { DeDupeConcurrentRequestStrategy() },
                ),
            )
        }
        .apply { if (!context.isTv()) crossfade(FADE_MS) }
        .build()
}

/** O [NetworkClient] do Coil sobre o OkHttp 3 (o adaptador oficial do Coil pede o OkHttp 4+, que quebra o motor). */
private class OkHttp3Client(private val client: OkHttpClient) : NetworkClient {
    override suspend fun <T> executeRequest(request: NetworkRequest, block: suspend (response: NetworkResponse) -> T): T {
        val builder = Request.Builder().url(request.url)
        request.headers.asMap().forEach { (name, values) -> values.forEach { builder.addHeader(name, it) } }
        // O Coil só faz GET para imagens.
        val response = client.newCall(builder.get().build()).awaitResponse()
        return response.use { r ->
            val headers = NetworkHeaders.Builder().apply {
                val h = r.headers()
                for (i in 0 until h.size()) add(h.name(i), h.value(i))
            }.build()
            block(
                NetworkResponse(
                    code = r.code(),
                    requestMillis = r.sentRequestAtMillis(),
                    responseMillis = r.receivedResponseAtMillis(),
                    headers = headers,
                    body = r.body()?.source()?.let(::NetworkResponseBody),
                    delegate = r,
                ),
            )
        }
    }
}
