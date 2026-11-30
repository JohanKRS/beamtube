package ytslim.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Um pedido à rede feito uma vez por chave e guardado por alguns minutos (os últimos [KEPT]). O
 * menu do toque longo pede assim que abre ([prefetch]): enquanto a pessoa escolhe, a resposta
 * chega, e o que ela escolher abre sem esperar a rede.
 */
internal class Prefetched<T : Any>(private val load: suspend (String) -> T) {
    private class Entry<V>(val at: Long, val value: Deferred<V>)

    private val entries = object : LinkedHashMap<String, Entry<T>>(KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry<T>>?) = size > KEPT
    }

    /** Começa a pedir [key], por trás (no máximo uma vez enquanto a resposta vale). */
    fun prefetch(key: String) {
        entry(key)
    }

    /** A resposta de [key]: a já pedida, ou uma nova. Falhou: a próxima vez pede de novo. */
    suspend fun get(key: String): T {
        val entry = entry(key)
        return try {
            entry.value.await()
        } catch (e: Throwable) {
            synchronized(entries) { if (entries[key] === entry) entries.remove(key) }
            throw e
        }
    }

    private fun entry(key: String): Entry<T> {
        val now = System.currentTimeMillis()
        return synchronized(entries) {
            // Um pedido que falhou também conta como cancelado: pede de novo.
            entries[key]?.takeIf { now - it.at < MAX_AGE_MS && !it.value.isCancelled }
                ?: Entry(now, AppScope.async(Dispatchers.IO) { load(key) }).also { entries[key] = it }
        }
    }

    private companion object {
        const val KEPT = 8
        const val MAX_AGE_MS = 10 * 60_000L
    }
}

/**
 * A página de um vídeo no YouTube (o "watch next": o canal e os vídeos que o YouTube põe ao lado).
 * Serve aos relacionados e ao "Go to channel" dos cards que vêm sem o canal (as Recomendações).
 *
 * O player não usa: ele quer a avaliação e a inscrição do momento ([VideoActions.state]).
 */
internal val WatchPages = Prefetched<MediaItemMetadata> { videoId ->
    Engine.mediaItems.getMetadata(videoId) ?: error("no video page")
}

/** A busca do YouTube pelo título de um vídeo: a primeira página, só vídeos. */
internal val TitleSearches = Prefetched { title -> SearchRepository.search(title, SearchFilters(type = ResultType.VIDEO)) }

/**
 * Os vídeos relacionados a um vídeo, no menu do toque longo (pedido do Johan, 2026-11-29).
 *
 * Só a lista que o YouTube põe ao lado do vídeo não basta: ela mistura o assunto do vídeo com o
 * que faz sucesso e, com a conta, com o gosto da pessoa (xadrez e carros ao lado de uma aula de
 * redes neurais). O Johan quer "os vídeos sobre aquele tema" (2026-11-29, testando a 1.0.15). Então
 * a tela junta duas fontes:
 * - a busca do YouTube pelo título do vídeo, que é o assunto dele, e que dá as páginas seguintes;
 * - da lista ao lado, só os vídeos com palavras do título em comum ([blend]): os da mesma série e
 *   os do mesmo assunto, sem o resto.
 */
object RelatedVideos {
    /**
     * O menu do toque longo abriu: a página do vídeo começa a vir (os relacionados e o canal) e,
     * com os relacionados no menu ([related]), a busca pelo título.
     */
    fun prefetch(video: Video, related: Boolean = true) {
        WatchPages.prefetch(video.id)
        if (related && video.title.isNotBlank()) TitleSearches.prefetch(video.title)
    }

    /**
     * A primeira página. Sem a busca (ela falhou), fica a lista do YouTube como veio, para a tela
     * não ficar vazia; sem as duas, o erro.
     */
    suspend fun first(videoId: String, title: String): VideoPage = coroutineScope {
        val watch = async { runCatching { WatchPages.get(videoId) } }
        val search = async { if (title.isBlank()) null else runCatching { TitleSearches.get(title) } }
        val page = watch.await()
        val groups = page.getOrNull()?.suggestions.orEmpty().filterNotNull()
        val beside = groups.flatMap { group -> group.mediaItems.orEmpty().mapNotNull { it?.toVideo() } }
        val found = search.await()?.getOrNull()
        if (found == null) {
            page.getOrThrow()
            return@coroutineScope VideoPage(beside, next = groups.firstOrNull { it.nextPageKey != null })
        }
        val results = found.items.mapNotNull { (it as? SearchItem.VideoItem)?.video }
        VideoPage(blend(videoId, title, beside, results), next = found.next)
    }

    /** As próximas, pela continuação da busca (ou da lista do YouTube, quando a busca falhou). */
    suspend fun more(page: VideoPage): VideoPage = LibraryRepository.more(page)

    /**
     * Junta a lista ao lado do vídeo ([beside]) e a busca pelo título ([found]), um de cada, a
     * partir da lista ao lado (o próximo da série costuma ser o primeiro dela). Da lista ao lado
     * só ficam os vídeos com palavras do título em comum: duas, quando o título tem quatro ou mais
     * palavras que contam; uma, nos títulos curtos. Um título sem palavra que conte (só emojis, só
     * outra escrita) deixa a lista ao lado inteira. Das duas saem as cópias do vídeo (dublagens e
     * reenvios com o mesmo título dentro, "[Hindi Dub] …").
     */
    internal fun blend(videoId: String, title: String, beside: List<Video>, found: List<Video>): List<Video> {
        val words = TitleWords.of(title)
        val need = if (words.size >= 4) 2 else 1
        val same = TopicRules.normalize(title).takeIf { it.length >= MIN_COPY_LENGTH }
        fun copy(video: Video) = same != null && video.id != videoId && TopicRules.normalize(video.title).contains(same)
        val near = beside.filter { video ->
            !copy(video) && (words.isEmpty() || TitleWords.of(video.title).count { it in words } >= need)
        }
        val topic = found.filterNot(::copy)
        val out = ArrayList<Video>(near.size + topic.size)
        for (i in 0 until maxOf(near.size, topic.size)) {
            near.getOrNull(i)?.let(out::add)
            topic.getOrNull(i)?.let(out::add)
        }
        return out
    }

    /**
     * O que entra na tela: sem o próprio vídeo, sem repetidos, sem mixes e playlists (listas, não
     * um vídeo), sem Shorts nem lives (que só aparecem na busca), sem canais bloqueados e sem os
     * tópicos de "see less", como nas Recomendações. A ordem é a de [blend], sem subir os tópicos
     * de "see more": aqui o que vale é o vídeo de onde se veio.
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

    /** Um título mais curto que isso aparece dentro de outros sem ser cópia ("Intro", "Vlog 12"). */
    private const val MIN_COPY_LENGTH = 16
}

/**
 * As palavras que contam num título, para ver se dois vídeos falam do mesmo assunto: sem maiúsculas
 * nem acentos ([TopicRules.normalize]), com três letras ou mais, sem números soltos e sem as
 * palavras que aparecem em qualquer título (em inglês, português e espanhol). O plural vira
 * singular do jeito mais simples ("networks" e "network" contam igual).
 */
internal object TitleWords {
    fun of(title: String): Set<String> =
        TopicRules.normalize(title).split(' ').asSequence()
            .filter { it.length >= 3 && it !in COMMON && !it.all(Char::isDigit) }
            .map { if (it.length > 4 && it.endsWith('s')) it.dropLast(1) else it }
            .toSet()

    private val COMMON = setOf(
        // inglês
        "the", "and", "for", "with", "you", "your", "this", "that", "what", "how", "why", "when", "who", "are", "was",
        "were", "from", "have", "has", "had", "not", "but", "all", "can", "will", "just", "about", "into", "than", "then",
        "them", "they", "our", "out", "its", "his", "her", "she", "him", "one", "two", "new", "get", "got", "make",
        "made", "more", "most", "very", "like", "over", "after", "before", "here", "there", "video", "videos", "part",
        "full", "official", "episode", "best", "ever", "every", "first", "last", "time", "day", "days", "year", "years",
        "minute", "minutes", "hour", "hours", "now", "today", "really", "actually", "which", "where", "did", "does",
        "don", "isn", "explained",
        // português
        "que", "com", "para", "por", "uma", "umas", "uns", "dos", "das", "nos", "nas", "nao", "sim", "mais", "como",
        "seu", "sua", "meu", "minha", "isso", "esse", "essa", "este", "esta", "foi", "ser", "ter", "tem", "sao", "voce",
        "ele", "ela", "eles", "elas", "mas", "sem", "muito", "pra", "pro", "aqui", "agora", "quando", "onde", "porque",
        "parte", "episodio", "melhor", "primeiro", "primeira", "dia", "dias", "ano", "anos", "hoje",
        // espanhol
        "del", "los", "las", "con", "unos", "eso", "esto", "pero", "muy", "tiene", "son", "fue", "usted", "ustedes",
        "ahora", "cuando", "donde", "mejor", "hoy",
    )
}
