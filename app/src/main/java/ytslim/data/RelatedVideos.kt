package ytslim.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Um pedido à rede feito uma vez por chave e guardado por alguns minutos (os últimos [KEPT]). O
 * menu do toque longo pede assim que abre ([prefetch]): enquanto a pessoa escolhe, a resposta
 * chega, e o que ela escolher abre sem esperar a rede.
 */
internal class Prefetched<K : Any, T : Any>(private val load: suspend (K) -> T) {
    private class Entry<V>(val at: Long, val value: Deferred<V>)

    private val entries = object : LinkedHashMap<K, Entry<T>>(KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Entry<T>>?) = size > KEPT
    }

    /** Começa a pedir [key], por trás (no máximo uma vez enquanto a resposta vale). */
    fun prefetch(key: K) {
        entry(key)
    }

    /** A resposta de [key]: a já pedida, ou uma nova. Falhou: a próxima vez pede de novo. */
    suspend fun get(key: K): T {
        val entry = entry(key)
        return try {
            entry.value.await()
        } catch (e: Throwable) {
            synchronized(entries) { if (entries[key] === entry) entries.remove(key) }
            throw e
        }
    }

    private fun entry(key: K): Entry<T> {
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
internal val WatchPages = Prefetched<String, MediaItemMetadata> { videoId ->
    Engine.mediaItems.getMetadata(videoId) ?: error("no video page")
}

/** Uma busca pelo título de um vídeo, com os filtros da tela dos relacionados. */
internal data class TitleSearch(val title: String, val filters: SearchFilters)

/**
 * A busca do YouTube pelo título de um vídeo: a primeira página, só vídeos, com a data, a duração e
 * a ordem dos filtros (o YouTube filtra a busca, e o app ainda confere cada vídeo: ver
 * [RelatedVideos.firstPage]).
 */
internal val TitleSearches = Prefetched<TitleSearch, SearchPage> { (title, filters) ->
    SearchRepository.search(title, filters.copy(type = ResultType.VIDEO))
}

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
     * Os filtros da última tela de relacionados, de cada usuário (pedido do Johan, 2026-11-30:
     * duração, data e ordem, como na Explore). A próxima tela abre com eles, e o menu do toque
     * longo já pede a busca com eles; valem até o app fechar, como os da Explore.
     */
    private val lastFilters = ConcurrentHashMap<String, SearchFilters>()

    var filters: SearchFilters
        get() = lastFilters[Users.slot] ?: SearchFilters()
        set(value) {
            lastFilters[Users.slot] = value
        }

    /**
     * O menu do toque longo abriu: a página do vídeo começa a vir (os relacionados e o canal) e,
     * com os relacionados no menu ([related]), a busca pelo título, com os filtros da última vez.
     */
    fun prefetch(video: Video, related: Boolean = true) {
        WatchPages.prefetch(video.id)
        if (related && video.title.isNotBlank()) TitleSearches.prefetch(TitleSearch(video.title, filters))
    }

    /**
     * A primeira página, com os filtros [filters]. Sem a busca (ela falhou), fica a lista do
     * YouTube como veio (só com o que passa pelos filtros), para a tela não ficar vazia; sem as
     * duas, o erro.
     */
    suspend fun first(videoId: String, title: String, filters: SearchFilters = SearchFilters()): VideoPage = withContext(Dispatchers.Default) {
        val watch = async { runCatching { WatchPages.get(videoId) } }
        val search = async { if (title.isBlank()) null else runCatching { TitleSearches.get(TitleSearch(title, filters)) } }
        val page = watch.await()
        val groups = page.getOrNull()?.suggestions.orEmpty().filterNotNull()
        val beside = groups.flatMap { group -> group.mediaItems.orEmpty().mapNotNull { it?.toVideo() } }
        val found = search.await()?.getOrNull()
        val now = System.currentTimeMillis()
        if (found == null) {
            page.getOrThrow()
            return@withContext VideoPage(filtered(beside, filters, now), next = groups.firstOrNull { it.nextPageKey != null })
        }
        val results = found.items.mapNotNull { (it as? SearchItem.VideoItem)?.video }
        VideoPage(firstPage(videoId, title, beside, results, filters, now), next = found.next)
    }

    /** As próximas, pela continuação da busca (ou da lista do YouTube, quando a busca falhou), com os filtros da primeira. */
    suspend fun more(page: VideoPage, filters: SearchFilters = SearchFilters()): VideoPage {
        val next = LibraryRepository.more(page)
        if (filters.isDefault) return next
        val videos = withContext(Dispatchers.Default) { filtered(next.videos, filters, System.currentTimeMillis()) }
        return VideoPage(videos, next.next)
    }

    /**
     * A primeira página com os filtros: a lista ao lado e a busca juntas ([blend]), só com o que
     * passa pela data e pela duração, na ordem pedida.
     *
     * A busca já vem filtrada pelo YouTube, mas o app olha cada vídeo das duas, como na Explore
     * ([FeedFilter]): a lista ao lado não vem filtrada, o YouTube não sabe "30 minutos ou mais", e
     * o "Before <ano>" só mostra o que com certeza é anterior. Os dois trazem a duração e o "3
     * years ago" (conferido no YouTube de verdade em 2026-11-30).
     */
    internal fun firstPage(
        videoId: String,
        title: String,
        beside: List<Video>,
        found: List<Video>,
        filters: SearchFilters,
        nowMs: Long,
    ): List<Video> {
        if (filters.isDefault) return blend(videoId, title, beside, found)
        val keep = FeedFilter.matcher(filters, nowMs)
        return ordered(blend(videoId, title, beside.filter(keep), found.filter(keep)), filters.sort)
    }

    private fun filtered(videos: List<Video>, filters: SearchFilters, nowMs: Long): List<Video> =
        if (filters.isDefault) videos else ordered(videos.filter(FeedFilter.matcher(filters, nowMs)), filters.sort)

    /**
     * Na ordem pedida, uma página de cada vez: as que chegam entram abaixo, também em ordem, sem
     * mexer no que já está na tela. O YouTube ordena a busca por visualizações, mas não por data
     * (conferido em 2026-11-30: "Upload date" volta na ordem da relevância), então "Newest" é o app
     * que faz, pelo "3 days ago" de cada vídeo.
     */
    private fun ordered(videos: List<Video>, sort: SortBy): List<Video> =
        if (sort == SortBy.RELEVANCE) videos else FeedFilter.sort(videos, sort)

    /**
     * Junta a lista ao lado do vídeo ([beside]) e a busca pelo título ([found]), um de cada, a
     * partir da lista ao lado (o próximo da série costuma ser o primeiro dela). Da lista ao lado
     * só ficam os vídeos com palavras do título em comum: duas, quando o título tem quatro ou mais
     * palavras que contam; uma, nos títulos curtos. Um título sem palavra que conte (só emojis, só
     * outra escrita) deixa a lista ao lado inteira. Das duas saem as cópias do vídeo (dublagens e
     * reenvios com o mesmo título dentro, "[Hindi Dub] …").
     */
    internal fun blend(videoId: String, title: String, beside: List<Video>, found: List<Video>): List<Video> {
        val normTitle = TopicRules.normalize(title)
        val words = TitleWords.ofNormalized(normTitle)
        val need = if (words.size >= 4) 2 else 1
        val same = normTitle.takeIf { it.length >= MIN_COPY_LENGTH }
        val near = beside.filter { video ->
            val norm = TopicRules.normalize(video.title)
            val isCopy = same != null && video.id != videoId && norm.contains(same)
            !isCopy && (words.isEmpty() || TitleWords.ofNormalized(norm).count { it in words } >= need)
        }
        val topic = if (same == null) found else found.filter { video ->
            video.id == videoId || !TopicRules.normalize(video.title).contains(same)
        }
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
    fun of(title: String): Set<String> = ofNormalized(TopicRules.normalize(title))

    fun ofNormalized(normalized: String): Set<String> =
        normalized.split(' ').asSequence()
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
