package ytslim.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async

/**
 * A página de um vídeo no YouTube (o "watch next": o canal e os vídeos relacionados), pedida uma
 * vez e guardada por alguns minutos. O menu do toque longo pede assim que abre ([prefetch]):
 * enquanto a pessoa escolhe, a página chega, e tanto os relacionados quanto o "Go to channel" dos
 * cards que vêm sem o canal (as Recomendações) abrem sem esperar a rede.
 *
 * O player não usa: ele quer a avaliação e a inscrição do momento ([VideoActions.state]).
 */
internal object WatchPages {
    private const val KEPT = 8
    private const val MAX_AGE_MS = 10 * 60_000L

    private class Entry(val at: Long, val page: Deferred<MediaItemMetadata>)

    private val entries = object : LinkedHashMap<String, Entry>(KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > KEPT
    }

    /** Começa a pedir a página de [videoId], por trás (no máximo uma vez enquanto ela vale). */
    fun prefetch(videoId: String) {
        entry(videoId)
    }

    /** A página de [videoId]: a já pedida, ou uma nova. Falhou: a próxima vez pede de novo. */
    suspend fun get(videoId: String): MediaItemMetadata {
        val entry = entry(videoId)
        return try {
            entry.page.await()
        } catch (e: Throwable) {
            synchronized(entries) { if (entries[videoId] === entry) entries.remove(videoId) }
            throw e
        }
    }

    private fun entry(videoId: String): Entry {
        val now = System.currentTimeMillis()
        return synchronized(entries) {
            // Um pedido que falhou também conta como cancelado: pede de novo.
            entries[videoId]?.takeIf { now - it.at < MAX_AGE_MS && !it.page.isCancelled }
                ?: Entry(now, AppScope.async(Dispatchers.IO) { Engine.mediaItems.getMetadata(videoId) ?: error("no video page") })
                    .also { entries[videoId] = it }
        }
    }
}

/**
 * Os vídeos relacionados a um vídeo (pedido do Johan, 2026-11-29: no menu do toque longo, "ver os
 * relacionados àquele vídeo", e não as recomendações). São os que o YouTube põe ao lado do vídeo,
 * na ordem dele, com mais páginas pela continuação da fileira principal.
 */
object RelatedVideos {
    /** O menu do toque longo abriu: a página do vídeo começa a vir, para os relacionados e o canal. */
    fun prefetch(videoId: String) = WatchPages.prefetch(videoId)

    /** A primeira página: todas as fileiras da página do vídeo, e a continuação da que tem mais. */
    suspend fun first(videoId: String): VideoPage {
        val page = WatchPages.get(videoId)
        val groups = page.suggestions.orEmpty().filterNotNull()
        val videos = groups.flatMap { group -> group.mediaItems.orEmpty().mapNotNull { it?.toVideo() } }
        return VideoPage(videos, next = groups.firstOrNull { it.nextPageKey != null }, title = page.title)
    }

    /** As próximas, pela continuação da fileira. */
    suspend fun more(page: VideoPage): VideoPage = LibraryRepository.more(page)

    /**
     * O que entra na tela: sem o próprio vídeo, sem mixes e playlists (listas, não um vídeo), sem
     * Shorts nem lives (que só aparecem na busca), sem canais bloqueados e sem os tópicos de "see
     * less", como nas Recomendações. A ordem é a do YouTube (o mais parecido primeiro), sem subir
     * os tópicos de "see more": aqui o que vale é o vídeo de onde se veio.
     */
    fun keep(videoId: String, pages: List<List<Video>>, filters: ContentFilters): List<Video> {
        val seen = HashSet<String>()
        seen += videoId
        return pages.flatMap { page ->
            page.filter { video ->
                video.title.isNotBlank() && video.playlistId == null && !video.isShorts && !video.isLive && !video.isUpcoming &&
                    !TopicRules.isExcluded(video, filters) && seen.add(video.id)
            }
        }
    }
}
