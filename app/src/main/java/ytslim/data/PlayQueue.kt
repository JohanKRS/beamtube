package ytslim.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A sequência de uma playlist: um vídeo aberto pela página da playlist é seguido pelos próximos da
 * lista quando acaba. Quantos ainda tocam ([left]) se escolhe só no player, no painel do modo
 * dormir; cada sequência começa com todos. Abrir um vídeo de qualquer outro lugar limpa a sequência.
 *
 * Um clipe aberto pela aba Music começa uma rádio ([startRadio], [MusicRadio]): a mesma sequência,
 * com o mesmo limite, mas sem fim.
 *
 * Usado só na thread da tela.
 */
object PlayQueue {
    /** [left] sem limite: toca até a playlist acabar. */
    const val ALL = -1

    /**
     * As opções do painel, da esquerda para a direita: da mais longa à mais curta, como o brilho, que
     * escurece para a direita (1.0.24, pedido do Johan; até a 1.0.23 iam de None a All).
     */
    val CHOICES = listOf(ALL, 5, 4, 3, 2, 1, 0)

    private val upcoming = ArrayDeque<Video>()
    private val seen = HashSet<String>()

    /** A última página lida da playlist, para buscar mais vídeos quando os da fila acabarem. */
    private var page: VideoPage? = null

    /** A rádio de clipes, quando a sequência veio da aba Music. */
    private var radio: MusicRadio? = null

    /** A sequência é a rádio da aba Music. */
    val isRadio: Boolean get() = radio != null

    private val _active = MutableStateFlow(false)
    /** O vídeo atual faz parte de uma sequência (veio da página de uma playlist)? */
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _left = MutableStateFlow(ALL)
    /** Quantos vídeos ainda tocam depois do atual ([ALL] = até a playlist acabar). */
    val left: StateFlow<Int> = _left.asStateFlow()

    /**
     * Começa uma sequência com os vídeos de [videos] que vêm depois de [videoId].
     * @param page a última página carregada da lista, para continuar além do que está na tela.
     */
    fun start(videos: List<Video>, videoId: String, page: VideoPage?) {
        clear()
        val from = videos.indexOfFirst { it.id == videoId }
        if (from < 0) return
        seen += videoId
        videos.drop(from + 1).filterTo(upcoming) { playable(it) && seen.add(it.id) }
        // Os de antes do atual também contam como vistos: páginas novas não os trazem de volta.
        videos.take(from).mapTo(seen) { it.id }
        this.page = page?.takeIf { it.hasMore }
        _active.value = true
    }

    /** Começa a rádio de clipes a partir de [seed] (a aba Music). */
    fun startRadio(seed: Video) {
        clear()
        radio = MusicRadio(seed, YouTubeMusicRadio) { SettingsRepository.current().filters }
        _active.value = true
    }

    fun clear() {
        upcoming.clear()
        seen.clear()
        page = null
        radio = null
        _active.value = false
        _left.value = ALL
    }

    /** Escolha do painel do player: [count] vídeos depois do atual, ou [ALL]. */
    fun setLeft(count: Int) {
        _left.value = count
    }

    /**
     * O próximo vídeo da sequência, ou null quando ela acabou (sem vídeos, ou o limite chegou a zero).
     *
     * @param counts false quando o vídeo anterior da sequência não tocou (apagado, privado): o
     * próximo toma o lugar dele sem gastar o limite.
     */
    suspend fun next(counts: Boolean = true): Video? {
        if (!_active.value) return null
        if (counts) {
            val left = _left.value
            if (left == 0) return null
            if (left != ALL) _left.value = left - 1
        }
        radio?.let { current ->
            val video = current.next()
            // Outra sequência começou (ou esta foi limpa) enquanto a rádio respondia.
            return if (radio === current) video else null
        }
        while (upcoming.isEmpty()) {
            val current = page ?: break
            val more = runCatching { LibraryRepository.more(current) }.getOrNull() ?: break
            // Outra sequência começou (ou esta foi limpa) enquanto a página carregava.
            if (page !== current) return null
            page = more.takeIf { it.hasMore }
            more.videos.filterTo(upcoming) { playable(it) && seen.add(it.id) }
        }
        return upcoming.removeFirstOrNull()
    }

    /**
     * O vídeo que [next] daria agora, sem avançar a sequência nem buscar páginas: para resolver o
     * próximo antes de o atual acabar. null se não há (ou o limite do painel chegou a zero).
     */
    fun peek(): Video? {
        if (!_active.value || _left.value == 0) return null
        radio?.let { return it.upcoming.firstOrNull() }
        return upcoming.firstOrNull()
    }

    /**
     * Na rádio, deixa [count] clipes escolhidos e conferidos (imagem parada fora) e devolve os
     * próximos, na ordem: a fileira "Up next" da TV e o próximo resolvido antes do fim. Fora da
     * rádio, null.
     */
    suspend fun radioUpcoming(count: Int): List<Video>? {
        val current = radio ?: return null
        current.prepare(count)
        return if (radio === current) current.upcoming else null
    }

    /**
     * Na rádio, pula para [video], um dos próximos (escolhido na fileira "Up next"): a rádio segue
     * a partir dele. false se ele não é da fila (aí ele toca sozinho, como antes).
     */
    fun jumpTo(video: Video): Boolean {
        val current = radio ?: return false
        if (!current.jumpTo(video)) return false
        val left = _left.value
        if (left != ALL && left > 0) _left.value = left - 1
        return true
    }

    /**
     * O clipe [videoId], se ele veio da rádio atual (o escolhido na Music ou um dos que ela tocou):
     * para o histórico da Music ([MusicHistory]). null fora da rádio.
     */
    fun radioClip(videoId: String): Video? = radio?.playedClip(videoId)

    /** Agendados ainda não têm o que tocar. */
    private fun playable(video: Video) = !video.isUpcoming
}
