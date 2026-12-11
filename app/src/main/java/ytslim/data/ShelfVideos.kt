package ytslim.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * A fileira "Up next" do player da TV (1.0.21, pedido do Johan, 2026-12-02: "pegar daquela lista dos
 * vídeos relacionados [...] e colocar abaixo do vídeo no player, como é o player do YouTube padrão
 * mais ou menos na TV", "um mix um pouco dos relacionados com os recomendados", "com uma navegação
 * bem leve e com uma performance boa").
 *
 * Primeiro o vídeo que vinha depois na lista de onde este foi aberto, como na tela do fim
 * ([UpNext.after]); depois dois relacionados do mesmo assunto ([RelatedVideos.blend]: a busca pelo
 * título e, da lista ao lado, os de título parecido) para cada recomendado da conta (a lista
 * guardada da aba, [ListCache.RECOMMENDED]), até [MAX]. Só a busca pelo título sai para a rede (e,
 * sem a conta, a página do vídeo): o resto já está no aparelho.
 */
object ShelfVideos {
    /**
     * Quantos vídeos entram na fileira. Eram 18 (três telas e meia de cards); o Johan pediu que ela
     * fosse trazendo mais (2026-12-02), e os relacionados com os recomendados guardados dão bem mais
     * que isso sem pedido novo. A fileira só monta os cards em volta do foco ([ytslim.player.PlayerShelf]),
     * então o tamanho da lista não pesa.
     */
    const val MAX = 120

    /** Visto até aqui (%) já conta como assistido, como na tela do fim ([UpNext]). */
    private const val WATCHED = 90

    /**
     * @param beside os relacionados da página do vídeo, quando o player já a tem (com a conta); null
     * pede a página ([WatchPages]).
     */
    suspend fun load(
        videoId: String,
        title: String,
        beside: List<Video>?,
        after: List<Video>,
        filters: ContentFilters,
    ): List<Video> = load(videoId, title, besideProvider = { beside }, after = after, filters = filters)

    /**
     * Mesmo que [load], mas recebendo [besideProvider] para a busca pelo título e o cache de
     * Recomendações rodarem em paralelo enquanto a página do vídeo ainda chega.
     */
    suspend fun load(
        videoId: String,
        title: String,
        besideProvider: suspend () -> List<Video>?,
        after: List<Video>,
        filters: ContentFilters,
    ): List<Video> = coroutineScope {
        val search = async {
            if (title.isBlank()) null else runCatching { TitleSearches.get(TitleSearch(title, SearchFilters())) }.getOrNull()
        }
        val recommended = async { runCatching { ListCache.read(ListCache.RECOMMENDED) }.getOrNull()?.videos.orEmpty() }
        val provided = besideProvider()
        val page = if (provided == null) runCatching { WatchPages.get(videoId) }.getOrNull() else null
        val found = search.await()?.items.orEmpty().mapNotNull { (it as? SearchItem.VideoItem)?.video }
        val mine = recommended.await()
        withContext(Dispatchers.Default) {
            val near = provided ?: page?.suggestions.orEmpty().filterNotNull()
                .flatMap { group -> group.mediaItems.orEmpty().mapNotNull { it?.toVideo() } }
            mix(videoId, RelatedVideos.blend(videoId, title, near, found), mine, after, filters)
        }
    }

    /**
     * A ordem da fileira. Ficam de fora o próprio vídeo, os repetidos, mixes e playlists, Shorts,
     * lives, os já assistidos, os canais bloqueados e os tópicos de "see less", como nas
     * Recomendações. Quando uma das duas listas acaba, a outra segue sozinha.
     */
    internal fun mix(
        currentId: String,
        related: List<Video>,
        recommended: List<Video>,
        after: List<Video>,
        filters: ContentFilters,
        max: Int = MAX,
    ): List<Video> {
        fun ok(video: Video) =
            video.id != currentId && video.title.isNotBlank() && !video.isShorts && !video.isLive && !video.isUpcoming &&
                video.percentWatched < WATCHED && !TopicRules.isExcluded(video, filters)

        val picked = LinkedHashMap<String, Video>(max + 1)
        after.firstOrNull(::ok)?.let { picked[it.id] = it }
        val topic = related.asSequence().filter { ok(it) && it.playlistId == null }.iterator()
        val mine = recommended.asSequence().filter { ok(it) && it.playlistId == null }.iterator()

        /** Põe o próximo de [from] que ainda não entrou; false quando a lista acabou. */
        fun take(from: Iterator<Video>): Boolean {
            while (from.hasNext()) {
                val video = from.next()
                if (video.id !in picked) {
                    picked[video.id] = video
                    return true
                }
            }
            return false
        }
        var more = true
        while (more && picked.size < max) {
            more = false
            repeat(RELATED_PER_ROUND) { if (picked.size < max && take(topic)) more = true }
            if (picked.size < max && take(mine)) more = true
        }
        return picked.values.toList()
    }

    private const val RELATED_PER_ROUND = 2
}
