package ytslim.data

/**
 * Contar para completar a tela e montar a grade usam a mesma seleção. Os sorteios são imutáveis
 * e têm sementes próprias, então páginas novas não alteram as anteriores. Uma instância por aba.
 */
internal class ExploreVideos {
    private var previous = emptyList<ExploreDraw>()
    private var content: ContentFilters? = null
    private var search: SearchFilters? = null
    private var videos = emptyList<Video>()
    private val seen = HashSet<String>()

    @Synchronized
    fun shown(
        draws: List<ExploreDraw>,
        filters: ContentFilters,
        query: SearchFilters,
        nowMs: Long = System.currentTimeMillis(),
    ): List<Video> {
        // "Antes de ..." depende do relógio, mesmo com os mesmos vídeos e filtros.
        val reusable = query.beforeYear == null && content == filters && search == query
        if (reusable && draws === previous) return videos
        val append = reusable && previous.size <= draws.size && previous.indices.all { draws[it] === previous[it] }
        if (!append) {
            seen.clear()
            videos = emptyList()
        }
        val start = if (append) previous.size else 0
        if (start < draws.size) {
            val added = ExploreRules.screen(draws.subList(start, draws.size), filters, seen, FeedFilter.matcher(query, nowMs))
            if (added.isNotEmpty()) {
                // Ordenação estável: os empates continuam na ordem dos sorteios.
                videos = FeedFilter.sort(if (videos.isEmpty()) added else videos + added, query.sort)
            }
        }
        previous = draws
        content = filters
        search = query
        return videos
    }
}
