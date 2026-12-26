package ytslim.data

import android.util.Base64
import androidx.compose.runtime.Immutable
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream

/**
 * Filtros da busca (e da Explore, onde o app aplica o mesmo filtro localmente: ver
 * [FeedFilter]). Cada [code] é o número que o próprio YouTube usa no parâmetro de filtros
 * (o "sp" da busca no site); 0 é "sem filtro".
 */
enum class UploadDate(val code: Int, internal val maxAgeMs: Long?) {
    ANY(0, null),
    HOUR(1, HOUR_MS),
    TODAY(2, DAY_MS),
    WEEK(3, 7 * DAY_MS),
    MONTH(4, 30 * DAY_MS),
    YEAR(5, 365 * DAY_MS),
}

/**
 * Duração. O YouTube só filtra por menos de 4, 4 a 20 e mais de 20 minutos; "30, 45 e 60 minutos
 * ou mais" pedem ao YouTube "mais de 20" e o app corta o resto pela duração de cada vídeo.
 */
enum class SearchDuration(val code: Int, private val minMs: Long, private val maxMs: Long) {
    ANY(0, 0, Long.MAX_VALUE),
    UNDER_4(1, 1, 4 * MINUTE_MS - 1),
    FROM_4_TO_20(3, 4 * MINUTE_MS, 20 * MINUTE_MS),
    OVER_20(2, 20 * MINUTE_MS + 1, Long.MAX_VALUE),
    AT_LEAST_30(2, 30 * MINUTE_MS, Long.MAX_VALUE),
    AT_LEAST_45(2, 45 * MINUTE_MS, Long.MAX_VALUE),
    AT_LEAST_60(2, 60 * MINUTE_MS, Long.MAX_VALUE),
    ;

    /** O vídeo tem esta duração? Duração desconhecida (0) só passa sem filtro. */
    fun matches(durationMs: Long): Boolean = this == ANY || durationMs in minMs..maxMs

    /** O filtro do YouTube não basta: o app confere a duração de cada resultado. */
    val checkedLocally: Boolean get() = minMs > OVER_20.minMs
}

enum class ResultType(val code: Int) { ANY(0), VIDEO(1), CHANNEL(2), PLAYLIST(3) }

enum class SortBy(val code: Int) { RELEVANCE(0), RATING(1), DATE(2), VIEWS(3) }

/**
 * @param beforeYear só vídeos publicados antes de 1º de janeiro deste ano (ex.: 2022). Fica no
 * lugar do [date]: os dois não se combinam.
 */
@Immutable
data class SearchFilters(
    val date: UploadDate = UploadDate.ANY,
    val duration: SearchDuration = SearchDuration.ANY,
    val type: ResultType = ResultType.ANY,
    val sort: SortBy = SortBy.RELEVANCE,
    val beforeYear: Int? = null,
) {
    val isDefault: Boolean get() = this == SearchFilters()
}

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

/**
 * O parâmetro de filtros do YouTube: um protobuf pequeno em base64.
 * Campo 1 = ordem; campo 2 = filtros (1 data, 2 tipo, 3 duração). Qualquer combinação vale,
 * ao contrário da tabela do motor, que só tem algumas.
 */
object SearchParams {
    fun of(filters: SearchFilters): String? {
        val inner = ByteArrayOutputStream()
        if (filters.date.code != 0) inner.varintField(1, filters.date.code)
        if (filters.type.code != 0) inner.varintField(2, filters.type.code)
        if (filters.duration.code != 0) inner.varintField(3, filters.duration.code)
        val outer = ByteArrayOutputStream()
        if (filters.sort.code != 0) outer.varintField(1, filters.sort.code)
        if (inner.size() > 0) {
            outer.write(2 shl 3 or 2)
            outer.varint(inner.size())
            outer.write(inner.toByteArray())
        }
        if (outer.size() == 0) return null
        // Mesmo formato do motor: base64 com o "=" escapado.
        return Base64.encodeToString(outer.toByteArray(), Base64.NO_WRAP).replace("=", "%3D")
    }

    /**
     * O texto buscado. "Antes de um ano" não existe no parâmetro de filtros, mas a busca do YouTube
     * entende o operador "before:AAAA-MM-DD" no próprio texto (testado com os clientes TV e WEB).
     */
    fun query(text: String, filters: SearchFilters): String =
        filters.beforeYear?.let { "$text before:$it-01-01" } ?: text

    private fun ByteArrayOutputStream.varintField(field: Int, value: Int) {
        write(field shl 3)
        varint(value)
    }

    private fun ByteArrayOutputStream.varint(value: Int) {
        var v = value
        while (v >= 0x80) {
            write(v and 0x7F or 0x80)
            v = v ushr 7
        }
        write(v)
    }
}

/**
 * A ordem "Newest" da busca, feita no app (1.0.17, pedido do Johan): o YouTube não ordena mais a
 * busca por data (conferido em 2026-11-30: com "Upload date", os resultados voltam na ordem da
 * relevância; "View count" ainda vale). Cada página que chega é ordenada sozinha, e as seguintes
 * entram abaixo, sem mexer no que já está na tela. Os canais e as playlists ficam onde o YouTube
 * os pôs; os vídeos, nos lugares de vídeo, vão do mais novo ao mais antigo, pelo "3 days ago" de
 * cada um. Uma live no ar é a mais nova; uma estreia marcada e um vídeo sem data vão para o fim.
 */
object SearchOrder {
    fun ordered(items: List<SearchItem>, sort: SortBy): List<SearchItem> {
        if (sort != SortBy.DATE) return items
        val videos = items.filterIsInstance<SearchItem.VideoItem>()
        if (videos.size < 2) return items
        val newestFirst = videos.map { it to age(it.video) }.sortedBy { it.second }.iterator()
        return items.map { if (it is SearchItem.VideoItem) newestFirst.next().first else it }
    }

    private fun age(video: Video): Long = when {
        video.isUpcoming -> Long.MAX_VALUE
        video.isLive -> 0
        else -> RelativeTime.agoMs(video.published) ?: RelativeTime.agoMs(video.info) ?: Long.MAX_VALUE
    }
}

/** Uma página de resultados. [next] é a continuação opaca do motor. */
class SearchPage(val items: List<SearchItem>, internal val next: MediaGroup?) {
    val hasMore: Boolean get() = next != null
}

/** Busca do YouTube, com os filtros e as sugestões enquanto se digita. */
object SearchRepository {
    private const val MAX_SUGGESTIONS = 8

    // Uma conexão lenta não deve ocupar um novo worker a cada pausa da digitação. Uma consulta
    // nova ainda pode passar por uma antiga que não respondeu à interrupção. Sugestões são opcionais.
    private val pages = Dispatchers.IO.limitedParallelism(2)
    private val suggestions = Dispatchers.IO.limitedParallelism(2)

    private fun fields(query: String, filters: SearchFilters): String {
        val params = SearchParams.of(filters)
        return "\"query\":" + JsonPrimitive(SearchParams.query(query, filters)) + (params?.let { ",\"params\":\"$it\"" } ?: "")
    }

    suspend fun search(query: String, filters: SearchFilters): SearchPage = runInterruptible(pages) {
        results(EngineSearch.search(PostDataHelper.createQueryTV(fields(query, filters))))
    }

    // A consulta do player e do menu não deve ocupar a fila das buscas digitadas.
    private val automatic = Dispatchers.IO.limitedParallelism(2)
    private val related by lazy { RelatedSearchClient(RelatedSearchClient.guestClient()) }

    internal suspend fun forRelated(request: TitleSearch, client: RelatedSearchClient = related): SearchPage =
        runInterruptible(automatic) {
            results(client.first(fields(request.title, request.filters.copy(type = ResultType.VIDEO))))
        }

    internal suspend fun moreRelated(next: String, client: RelatedSearchClient = related): VideoPage =
        runInterruptible(automatic) {
            client.more("\"continuation\":" + JsonPrimitive(next)).toPage()
        }

    // O primeiro grupo é o dos resultados. Os outros são prateleiras e Shorts.
    private fun results(groups: List<MediaGroup>): SearchPage =
        (groups.firstOrNull { it.nextPageKey != null } ?: groups.firstOrNull { !it.isEmpty }).toSearchPage()

    suspend fun more(page: SearchPage): SearchPage {
        val next = page.next ?: return SearchPage(emptyList(), null)
        return runInterruptible(pages) { Engine.content.continueGroup(next).toSearchPage() }
    }

    suspend fun suggestions(text: String): List<String> =
        runInterruptible(suggestions) { Engine.content.getSearchTags(text) }.orEmpty().take(MAX_SUGGESTIONS)

    private fun MediaGroup?.toSearchPage() = SearchPage(
        items = this?.mediaItems.orEmpty().mapNotNull { it.toSearchItem() },
        next = this?.takeIf { it.nextPageKey != null },
    )
}
