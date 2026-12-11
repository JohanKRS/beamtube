package ytslim.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Normalizer

/**
 * A rádio de clipes da aba Music (pedido do Johan, 2026-12-03): a partir de um clipe, uma sequência
 * sem fim de clipes parecidos (gêneros, cantores, bandas), só com vídeo.
 *
 * A ordem vem da rádio do YouTube Music ([RadioSource], 50 músicas por pedido, artistas variados).
 * Em cima dela:
 * - as regras do título, do canal e da duração ([MusicRules.ruledOut]) e os canais bloqueados;
 * - nada repetido: nem o mesmo vídeo, nem a mesma música num upload de outro canal ([songKey]);
 * - pelo menos [SPACING] clipes entre dois do mesmo artista ([artists]); entre os que podem tocar,
 *   o clipe oficial ou ao vivo vai na frente;
 * - imagem parada fica de fora ([RadioSource.isStill]), conferida só na hora de escolher;
 * - quando a rádio começa a repetir, ela recomeça a partir de um clipe que já tocou, dos que vieram
 *   na primeira rádio (perto do clipe escolhido, para não fugir do gênero).
 *
 * Simulado com a rádio de verdade (2026-12-03): de Tim Maia, 30 clipes com 3 pedidos.
 *
 * Os pedidos à rede passam por um [Mutex]: a escolha do próximo e o preparo da fila (a fileira
 * "Up next" da TV) não correm juntos.
 */
class MusicRadio internal constructor(
    val seed: Video,
    private val source: RadioSource,
    private val loadFilters: suspend () -> ContentFilters = { ContentFilters() },
) {
    /** Os canais bloqueados e os tópicos de "see less", lidos no primeiro pedido. */
    private var filters = ContentFilters()
    private val ids = HashSet<String>()
    private val songs = HashSet<String>()
    private val pool = ArrayList<Video>()
    private val ready = ArrayDeque<Video>()
    private val played = ArrayList<Video>()
    private val seeds = HashSet<String>()
    private val artistCache = HashMap<String, Set<String>>()
    private val officialCache = HashMap<String, Boolean>()
    private var anchor: List<String> = emptyList()
    private var nextAnchor = ArrayList<String>()
    private var continuation: String? = null
    private var started = false
    private val lock = Mutex()
    private val queueLock = Any()

    init {
        ids += seed.id
        songs += songKey(seed.title)
        seeds += seed.id
        played += seed
    }

    /** Os próximos já escolhidos e conferidos, na ordem em que vão tocar (sem ir à rede). */
    val upcoming: List<Video> get() = synchronized(queueLock) { ready.toList() }

    /** O próximo clipe (null se a rádio secou ou a rede falhou de vez). */
    suspend fun next(): Video? {
        popReady()?.let { return it }
        prepare(1)
        return popReady()
    }

    private fun popReady(): Video? = synchronized(queueLock) {
        val video = ready.removeFirstOrNull() ?: return null
        played += video
        video
    }

    /**
     * Pula para [video], que está em [upcoming] (escolhido na fileira "Up next"): os de antes dele
     * saem da fila, e a rádio segue a partir dele.
     */
    fun jumpTo(video: Video): Boolean = synchronized(queueLock) {
        val index = ready.indexOfFirst { it.id == video.id }
        if (index < 0) return false
        repeat(index + 1) { ready.removeFirst() }
        played += video
        true
    }

    /** [videoId], se ele é o clipe escolhido ou um dos que a rádio já mandou tocar. */
    fun playedClip(videoId: String): Video? = synchronized(queueLock) { played.lastOrNull { it.id == videoId } }

    /** Deixa pelo menos [count] clipes escolhidos e conferidos na fila. */
    suspend fun prepare(count: Int) = lock.withLock {
        var tries = 0
        while (synchronized(queueLock) { ready.size } < count && tries++ < MAX_PICKS) {
            val video = pick() ?: break
            synchronized(queueLock) { ready += video }
        }
    }

    /** Escolhe e confere o próximo; os de imagem parada são descartados e a escolha segue. */
    private suspend fun pick(): Video? {
        repeat(MAX_STILL_CHECKS) {
            if (pool.size < LOW_POOL) refill()
            val video = withContext(Dispatchers.Default) { choose() } ?: return null
            if (!source.isStill(video.id)) return video
        }
        return null
    }

    private fun cachedArtists(video: Video): Set<String> = artistCache.getOrPut(video.id) { artists(video) }

    private fun cachedOfficial(video: Video): Boolean = officialCache.getOrPut(video.id) { isOfficial(video) }

    /**
     * Tira do [pool] o próximo a tocar: o primeiro cujo artista não tocou nos últimos [SPACING];
     * entre os primeiros [LOOK_AHEAD] que podem, o clipe oficial ou ao vivo vai na frente. Se todos
     * repetem artista, vai o primeiro mesmo.
     */
    internal fun choose(): Video? {
        if (pool.isEmpty()) return null
        val recent = HashSet<String>()
        synchronized(queueLock) {
            var remaining = SPACING
            for (i in ready.lastIndex downTo 0) {
                if (remaining-- <= 0) break
                recent.addAll(cachedArtists(ready[i]))
            }
            for (i in played.lastIndex downTo 0) {
                if (remaining-- <= 0) break
                recent.addAll(cachedArtists(played[i]))
            }
        }
        var firstFree = -1
        var freeSeen = 0
        for (i in pool.indices) {
            val video = pool[i]
            if (cachedArtists(video).any { it in recent }) continue
            if (firstFree < 0) firstFree = i
            if (freeSeen < LOOK_AHEAD && cachedOfficial(video)) return pool.removeAt(i)
            freeSeen++
            if (freeSeen >= LOOK_AHEAD) break
        }
        return pool.removeAt(if (firstFree >= 0) firstFree else 0)
    }

    /**
     * Mais músicas: a continuação da rádio atual e, se ela trouxer poucas novas (a continuação
     * repete muito), uma rádio nova a partir de um clipe da primeira rádio, os que já tocaram antes.
     * Quando a primeira rádio acaba, a lista passa a ser a da segunda, e assim por diante.
     */
    private suspend fun refill() {
        if (!started) {
            started = true
            filters = runCatching { loadFilters() }.getOrDefault(ContentFilters())
            val page = load { source.radio(seed.id) }
            continuation = page.continuation
            anchor = page.videos.map { it.id }.filter { it != seed.id }
            withContext(Dispatchers.Default) { add(page.videos) }
            return
        }
        var added = 0
        continuation?.let { token ->
            val page = load { source.more(token) }
            continuation = page.continuation
            added = withContext(Dispatchers.Default) { add(page.videos) }
        }
        if (added >= ENOUGH_NEW) return
        val playedIds = synchronized(queueLock) { played.mapTo(HashSet()) { it.id } }
        var candidates = anchor.filter { it !in seeds }.sortedBy { if (it in playedIds) 0 else 1 }
        if (candidates.isEmpty()) {
            anchor = nextAnchor
            nextAnchor = ArrayList()
            candidates = anchor.filter { it !in seeds }
        }
        val from = candidates.firstOrNull() ?: return
        seeds += from
        val page = load { source.radio(from) }
        continuation = page.continuation
        page.videos.mapTo(nextAnchor) { it.id }
        withContext(Dispatchers.Default) { add(page.videos) }
    }

    private suspend fun load(request: suspend () -> RadioPage): RadioPage =
        runCatching { request() }.getOrDefault(RadioPage(emptyList(), null))

    /** Põe no [pool] o que é novo e pode ser clipe; devolve quantos entraram. */
    private fun add(videos: List<Video>): Int {
        var count = 0
        for (video in videos) {
            if (!ids.add(video.id)) continue
            if (MusicRules.ruledOut(video) || TopicRules.isBlocked(video, filters)) continue
            if (!songs.add(songKey(video.title))) continue
            pool += video
            count++
        }
        return count
    }

    internal companion object {
        /** Clipes entre dois do mesmo artista. */
        const val SPACING = 5

        /** Abaixo disso, a fila pede mais músicas à rádio. */
        const val LOW_POOL = 8

        /** Uma continuação com menos músicas novas que isso já está repetindo. */
        const val ENOUGH_NEW = 5

        /** Entre quantos dos próximos o clipe oficial pode passar na frente. */
        const val LOOK_AHEAD = 6

        /** Imagens paradas seguidas antes de desistir de uma escolha (sem rede, todas falhariam). */
        const val MAX_STILL_CHECKS = 25

        const val MAX_PICKS = 40

        /** Sem acentos, em minúsculas, só letras e números. */
        fun words(text: String): List<String> =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFKD)
                .replace(MARKS, "")
                .replace(NOT_WORD, " ")
                .split(' ')
                .filter { it.isNotEmpty() }

        /**
         * O nome da música, para não tocar a mesma em outro upload: sem o que está entre
         * parênteses e colchetes e, em "Artista - Música", só a música.
         */
        fun songKey(title: String): String {
            val bare = title.replace(BRACKETS, "").substringBefore('|')
            val parts = bare.split(ARTIST_DASH, limit = 2)
            return words(parts.getOrElse(1) { parts[0] }).joinToString(" ")
        }

        /** Os artistas de um vídeo: as duas pontas de "Artista - Música" e o canal, sem "Official" nem "VEVO". */
        fun artists(video: Video): Set<String> {
            val bare = video.title.replace(BRACKETS, "").substringBefore('|')
            val parts = bare.split(TITLE_PARTS).filter { it.isNotBlank() }
            val names = HashSet<String>()
            if (parts.size > 1) parts.take(2).mapTo(names) { clean(it) }
            video.channelName?.let { names += clean(it) }
            names -= ""
            return names
        }

        /** O canal é do próprio artista (o nome dele está no título), ou o título diz clipe ou ao vivo. */
        fun isOfficial(video: Video): Boolean = MusicRules.looksLikeClip(video) || isArtistChannel(video)

        /**
         * O nome do canal (sem "Official" nem "VEVO") é uma das pontas de "Artista - Música" do título.
         * [first]: só a primeira ponta, a do artista ("Coldplay - Yellow" no canal Coldplay, e não
         * "Fulano ao vivo - Cortes do Flow" no canal Cortes do Flow).
         */
        fun isArtistChannel(video: Video, first: Boolean = false): Boolean {
            val channel = video.channelName?.let(::clean).orEmpty()
            if (channel.isEmpty()) return false
            val bare = video.title.replace(BRACKETS, "").substringBefore('|')
            val parts = bare.split(TITLE_PARTS)
            if (first) return parts.size > 1 && clean(parts[0]) == channel
            return parts.take(2).any { clean(it) == channel }
        }

        private fun clean(name: String): String = words(name.replace(CHANNEL_NOISE, " ")).joinToString(" ")

        private val MARKS = Regex("\\p{Mn}+")
        private val NOT_WORD = Regex("[^a-z0-9 ]+")
        private val BRACKETS = Regex("\\(.*?\\)|\\[.*?]")
        private val ARTIST_DASH = Regex("\\s[-–—:]\\s")
        private val TITLE_PARTS = Regex("\\s[-–—_]\\s|\\s{3,}")
        private val CHANNEL_NOISE = Regex("(?i)\\s*-\\s*topic$|vevo$|official$|oficial$|\\bofficial\\b|\\boficial\\b|\\bcanal\\b")
    }
}

/** Uma página da rádio: as músicas e a continuação (null quando acabou). */
class RadioPage(val videos: List<Video>, val continuation: String?)

/** De onde vem a rádio. Na prática, [YouTubeMusicRadio]; nos testes, uma lista pronta. */
interface RadioSource {
    suspend fun radio(videoId: String): RadioPage

    suspend fun more(continuation: String): RadioPage

    /** O vídeo é uma imagem parada com o som (capa de álbum)? Na dúvida (sem rede), false. */
    suspend fun isStill(videoId: String): Boolean
}
