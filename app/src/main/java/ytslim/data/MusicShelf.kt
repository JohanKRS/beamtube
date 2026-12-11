package ytslim.data

/**
 * Os clipes do histórico da aba Music (pedido do Johan, 2026-12-11: "os últimos 40 ou 50, o que
 * couber fechando uma linha completa"), juntando duas listas:
 * - os clipes que a rádio tocou neste aparelho ([MusicHistory]), com a hora;
 * - o Histórico da conta, na ordem do YouTube (também tem o que foi visto em outros aparelhos), sem
 *   hora e sem dizer o que é música: dele entram os que a rádio tocou e os que parecem clipe
 *   ([isClip]), pelo título ou pelo canal.
 *
 * A ordem é a do Histórico da conta; um clipe que só a rádio sabe (o Histórico ainda não chegou
 * nele, ou está pausado) entra pela hora em que tocou, entre os da conta que a rádio também tocou.
 */
object MusicShelf {
    /** O máximo da página; a tela corta no fim da última linha inteira ([fullRows]). */
    const val LIMIT = 50

    /**
     * @param plays os da rádio, do mais novo para o mais velho.
     * @param account o Histórico da conta, do mais novo para o mais velho.
     */
    fun merge(plays: List<MusicHistory.Play>, account: List<Video>, filters: ContentFilters, limit: Int = LIMIT): List<Video> {
        val played = HashMap<String, MusicHistory.Play>(plays.size * 2)
        for (play in plays) played.putIfAbsent(play.video.id, play)
        val channels = knownChannels(plays, account)

        class Entry(val video: Video, val atMs: Long)
        val entries = ArrayList<Entry>()
        val seen = HashSet<String>()
        // A hora de um vídeo da conta é a do último (acima dele) que a rádio também tocou: a conta
        // manda na ordem, e a hora nunca sobe descendo a lista.
        var at = Long.MAX_VALUE
        for (video in account) {
            if (!seen.add(video.id)) continue
            val play = played[video.id]
            if (play != null) at = minOf(at, play.atMs)
            if (play != null || isClip(video, channels)) entries += Entry(video, at)
        }
        for (play in plays) {
            if (seen.add(play.video.id)) entries += Entry(play.video, play.atMs)
        }
        // sortedByDescending é estável: na mesma hora, a ordem da conta fica.
        return entries.sortedByDescending { it.atMs }
            .asSequence()
            .map { it.video }
            .filterNot { TopicRules.isBlocked(it, filters) }
            .take(limit)
            .toList()
    }

    /**
     * Um vídeo do Histórico da conta que parece clipe: o título diz (ou é de um VEVO,
     * [MusicRules.looksLikeClip]) ou o canal é de clipes ([knownChannels]). Áudio, letra, Shorts e
     * o que não tem duração de clipe ficam de fora ([MusicRules.ruledOut]).
     *
     * Só "Artista - Música" no canal do Artista não basta: os cortes de podcast também vêm assim
     * ("Fulano fala de X - Cortes do Flow").
     */
    internal fun isClip(video: Video, knownChannels: Set<String>): Boolean {
        if (video.durationMs <= 0 || MusicRules.ruledOutMeta(video)) return false
        val title = MusicRules.fold(video.title)
        if (MusicRules.isNotClipTitle(title)) return false
        if (video.channelId != null && video.channelId in knownChannels) return true
        if (video.channelName?.contains("VEVO") == true) return true
        return MusicRules.hasClipKeyword(title)
    }

    /**
     * Canais de clipes: os dos que a rádio tocou e os de artista com um clipe no Histórico
     * ("Coldplay - Yellow (Official Video)" no canal Coldplay, o artista na frente). Um programa com
     * uma apresentação "ao vivo" não entra: o canal não é o do artista ("Fulano ao vivo - Cortes do
     * Flow" tem o canal no fim).
     */
    private fun knownChannels(plays: List<MusicHistory.Play>, account: List<Video>): Set<String> {
        val channels = HashSet<String>()
        plays.mapNotNullTo(channels) { it.video.channelId }
        for (video in account) {
            val id = video.channelId ?: continue
            if (id !in channels && MusicRules.looksLikeClip(video) && MusicRadio.isArtistChannel(video, first = true)) channels += id
        }
        return channels
    }

    /**
     * Os que a grade mostra com [columns] colunas: até [limit], sempre terminando numa linha
     * inteira (48 com 3, 4 ou 6 colunas; 50 com 1, 2 ou 5). Menos clipes que uma linha aparecem
     * todos. [columns] 0: a grade ainda não mediu, vão até [limit].
     */
    fun <T> fullRows(items: List<T>, columns: Int, limit: Int = LIMIT): List<T> {
        if (columns <= 0) return if (items.size > limit) items.take(limit) else items
        val cap = maxOf(columns, limit / columns * columns)
        val count = minOf(items.size, cap)
        val full = if (count >= columns) count - count % columns else count
        return if (full == items.size) items else items.take(full)
    }
}
