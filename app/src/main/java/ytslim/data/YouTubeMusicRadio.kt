package ytslim.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * A rádio do YouTube Music ([MusicRadio]), pedida sem a conta (não mexe no histórico nem nas
 * recomendações dela), como o gráfico da barra de tempo ([HeatmapRepository]).
 *
 * É o "Iniciar rádio" de lá: `playlistId = "RDAMVM" + id` no `next` do cliente WEB_REMIX dá 50
 * músicas de artistas e gêneros parecidos e uma continuação para mais (conferido em 2026-12-03). O
 * Mix do site (`RD` + id) repete muito o mesmo artista. Sem a conta, todas vêm como vídeo comum (não
 * separa clipe de faixa), então quem separa é [isStill].
 */
object YouTubeMusicRadio : RadioSource {
    private const val ENDPOINT = "https://music.youtube.com/youtubei/v1/next?prettyPrint=false"
    private const val REMIX_VERSION = "1.20251117.01.00"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    /**
     * A maior diferença média (0 a 255, em cinza) entre as três imagens automáticas para o vídeo
     * contar como imagem parada. Conferido em 2026-12-03: áudio oficial e capas ficam de 0 a 4
     * (o "1.6" de uma capa com o nome mudando), clipes de 20 a 120.
     */
    internal const val STILL_DIFF = 8.0

    private val JSON_MEDIA = MediaType.parse("application/json; charset=utf-8")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun radio(videoId: String): RadioPage =
        post(base().apply { put("videoId", JsonPrimitive(videoId)); put("playlistId", JsonPrimitive("RDAMVM$videoId")) })

    override suspend fun more(continuation: String): RadioPage =
        post(base().apply { put("continuation", JsonPrimitive(continuation)) })

    private fun base(): MutableMap<String, JsonElement> {
        val locale = Locale.getDefault()
        val context = buildJsonObject {
            putJsonObject("client") {
                put("clientName", "WEB_REMIX")
                put("clientVersion", REMIX_VERSION)
                put("hl", locale.language.ifEmpty { "en" })
                if (locale.country.length == 2) put("gl", locale.country)
            }
        }
        return linkedMapOf(
            "context" to context,
            "enablePersistentPlaylistPanel" to JsonPrimitive(true),
            "isAudioOnly" to JsonPrimitive(true),
        )
    }

    private suspend fun post(body: Map<String, JsonElement>): RadioPage {
        val request = Request.Builder()
            .url(ENDPOINT)
            .header("User-Agent", BROWSER_UA)
            .header("Origin", "https://music.youtube.com")
            .post(RequestBody.create(JSON_MEDIA, JsonObject(body).toString()))
            .build()
        client.newCall(request).awaitResponse().use { response ->
            return io {
                check(response.code() == 200) { "HTTP ${response.code()}" }
                parse(response.body()?.string().orEmpty())
            }
        }
    }

    /** As músicas (`playlistPanelVideoRenderer`) e a continuação, onde estiverem na resposta. */
    internal fun parse(text: String): RadioPage {
        val root = AppJson.parseToJsonElement(text)
        val items = ArrayList<JsonObject>()
        val tokens = ArrayList<String>()
        walk(root) { key, value ->
            when (key) {
                "playlistPanelVideoRenderer" -> (value as? JsonObject)?.let(items::add)
                "nextRadioContinuationData" ->
                    (value as? JsonObject)?.get("continuation")?.jsonPrimitive?.contentOrNull?.let(tokens::add)
            }
        }
        return RadioPage(items.mapNotNull(::toVideo), tokens.firstOrNull())
    }

    private fun walk(element: JsonElement, visit: (String, JsonElement) -> Unit) {
        when (element) {
            is JsonObject -> element.forEach { (key, value) ->
                visit(key, value)
                walk(value, visit)
            }
            is JsonArray -> element.forEach { walk(it, visit) }
            else -> Unit
        }
    }

    private fun toVideo(item: JsonObject): Video? {
        val id = item.string("videoId") ?: return null
        val title = item.runs("title").joinToString("") { it.string("text").orEmpty() }.ifBlank { return null }
        val byline = item.runs("longBylineText")
        val artist = byline.firstOrNull()
        val channel = artist?.string("text")
        val channelId = artist?.get("navigationEndpoint")?.jsonObject?.get("browseEndpoint")?.jsonObject?.string("browseId")
        // "Artista • 38 mil visualizações • 184 marcações..." : o canal e as visualizações.
        val views = byline.getOrNull(2)?.string("text")
        val length = item.runs("lengthText").firstOrNull()?.string("text")
        return Video(
            id = id,
            title = title,
            channelName = channel,
            channelId = channelId?.takeIf { it.startsWith("UC") },
            thumbnailUrl = "https://i.ytimg.com/vi/$id/mqdefault.jpg",
            info = listOfNotNull(channel, views).joinToString(" • ").ifEmpty { null },
            published = null,
            durationMs = length?.let(::parseLength) ?: 0L,
            isLive = false,
            isUpcoming = false,
            isShorts = false,
            percentWatched = 0,
            playlistId = null,
            playlistIndex = 0,
        )
    }

    /** "3:17" ou "1:02:03" em milissegundos. */
    internal fun parseLength(text: String): Long? {
        var seconds = 0L
        for (part in text.trim().split(':')) seconds = seconds * 60 + (part.toLongOrNull() ?: return null)
        return seconds * 1000
    }

    private fun JsonObject.string(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.runs(key: String): List<JsonObject> =
        (get(key) as? JsonObject)?.get("runs")?.jsonArray?.mapNotNull { it as? JsonObject }.orEmpty()

    /**
     * O YouTube tira três imagens de cada vídeo (`1.jpg`, `2.jpg` e `3.jpg`, 120x90, de pedaços
     * diferentes do vídeo). Numa faixa com uma capa parada as três são praticamente iguais; num
     * clipe, não. São uns 3 KB cada, sem abrir o vídeo. Na dúvida (uma imagem não veio), não é parada.
     */
    override suspend fun isStill(videoId: String): Boolean = coroutineScope {
        val frames = (1..3).map { n -> async { runCatching { frame(videoId, n) }.getOrNull() } }.map { it.await() }
        val a = frames[0] ?: return@coroutineScope false
        val b = frames[1] ?: return@coroutineScope false
        val c = frames[2] ?: return@coroutineScope false
        withContext(Dispatchers.Default) {
            maxOf(difference(a, b), difference(b, c), difference(a, c)) < STILL_DIFF
        }
    }

    private suspend fun frame(videoId: String, n: Int): IntArray? {
        val request = Request.Builder().url("https://i.ytimg.com/vi/$videoId/$n.jpg").build()
        // Reaproveita o pool HTTP/2 das miniaturas (`i.ytimg.com`).
        MediaImageClient.newCall(request).awaitResponse().use { response ->
            return io {
                if (response.code() != 200) return@io null
                val stream = response.body()?.byteStream() ?: return@io null
                val bitmap = BitmapFactory.decodeStream(stream) ?: return@io null
                gray(bitmap).also { bitmap.recycle() }
            }
        }
    }

    private fun gray(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        for (i in pixels.indices) pixels[i] = luma(pixels[i])
        return pixels
    }

    /** O cinza de um ponto ARGB, com os pesos de sempre (os do "L" do PIL usado na conferência). */
    internal fun luma(argb: Int): Int =
        ((argb shr 16 and 0xFF) * 299 + (argb shr 8 and 0xFF) * 587 + (argb and 0xFF) * 114) / 1000

    /** A diferença média entre duas imagens em cinza do mesmo tamanho (tamanhos diferentes: o máximo). */
    internal fun difference(a: IntArray, b: IntArray): Double {
        if (a.size != b.size || a.isEmpty()) return 255.0
        var sum = 0L
        for (i in a.indices) sum += abs(a[i] - b[i])
        return sum.toDouble() / a.size
    }
}
