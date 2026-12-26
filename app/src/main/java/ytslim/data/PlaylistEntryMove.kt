package ytslim.data

/**
 * O ID de um vídeo pode aparecer várias vezes na mesma playlist. O setVideoId, ao contrário,
 * identifica uma entrada. Na TV, a prévia guarda as posições anteriores até o OK, então é
 * possível confirmar a entrada e seu novo vizinho na mesma leitura da playlist.
 */
internal class PlaylistEntryMove private constructor(
    private val videos: List<Video>,
    private val from: Int,
    private val before: Int,
    private val hasMore: Boolean,
) {
    data class Keys(val moved: String, val successor: String?)

    // Quando se solta no fim da parte carregada, falta ler o primeiro item da próxima página.
    val required = maxOf(from, before) + 1

    /** A ordem até as duas posições precisa coincidir. Nunca escolher a primeira cópia por padrão. */
    fun resolve(entries: Map<String, String>, moreOnServer: Boolean): Keys? {
        val end = before == videos.size && !hasMore
        if (end && (entries.size != videos.size || moreOnServer)) return null
        val count = if (end) videos.size else required
        if (entries.size < count) return null
        var moved: String? = null
        var successor: String? = null
        for ((index, entry) in entries.entries.withIndex()) {
            if (index == count) break
            if (index < videos.size && videos[index].id != entry.value) return null
            if (index == from) moved = entry.key
            if (index == before) successor = entry.key
        }
        return Keys(moved ?: return null, successor)
    }

    companion object {
        /** Só durante a confirmação. O caso comum continua usando as posições em cache. */
        fun ifRepeated(videos: List<Video>, from: Int, to: Int, hasMore: Boolean): PlaylistEntryMove? {
            if (from !in videos.indices || to !in videos.indices || from == to) return null
            val before = if (to < from) to else to + 1
            val moved = videos[from].id
            val successor = videos.getOrNull(before)?.id
            for (i in videos.indices) {
                val id = videos[i].id
                if ((i != from && id == moved) || (i != before && id == successor)) {
                    return PlaylistEntryMove(videos, from, before, hasMore)
                }
            }
            return null
        }
    }
}
