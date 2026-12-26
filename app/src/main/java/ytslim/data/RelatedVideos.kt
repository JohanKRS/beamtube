package ytslim.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Um pedido à rede feito uma vez por chave e guardado por alguns minutos (os últimos [KEPT]). O
 * menu do toque longo pede assim que abre ([prefetch]): enquanto a pessoa escolhe, a resposta
 * chega, e o que ela escolher abre sem esperar a rede.
 */
internal class Prefetched<K : Any, T : Any>(private val load: suspend (K) -> T) {
    private class Entry<V>(val at: Long, val value: Deferred<V>)

    // As sugestões do YouTube podem ser personalizadas. Um perfil não reutiliza as de outro.
    private val entries = object : LinkedHashMap<Pair<String, K>, Entry<T>>(KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, K>, Entry<T>>?) = size > KEPT
    }

    /** Começa a pedir [key], por trás (no máximo uma vez enquanto a resposta vale). */
    fun prefetch(key: K) {
        entry(Users.slot to key)
    }

    /** A resposta de [key]: a já pedida, ou uma nova. Falhou: a próxima vez pede de novo. */
    suspend fun get(key: K): T {
        val scoped = Users.slot to key
        val entry = entry(scoped)
        return try {
            entry.value.await()
        } catch (e: Throwable) {
            synchronized(entries) { if (entries[scoped] === entry && entry.value.isCancelled) entries.remove(scoped) }
            throw e
        }
    }

    private fun entry(key: Pair<String, K>): Entry<T> {
        val now = System.currentTimeMillis()
        return synchronized(entries) {
            // Um pedido que falhou também conta como cancelado: pede de novo.
            entries[key]?.takeIf { now - it.at < MAX_AGE_MS && !it.value.isCancelled }
                ?: Entry(now, AppScope.async(Dispatchers.IO) { load(key.second) }).also { entries[key] = it }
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

/** Uma busca pelo assunto ou pelo título, com os filtros da tela dos relacionados. */
internal data class TitleSearch(val title: String, val filters: SearchFilters)

/**
 * A busca do YouTube por texto: a primeira página, só vídeos, com a data, a duração e
 * a ordem dos filtros (o YouTube filtra a busca, e o app ainda confere cada vídeo: ver
 * [RelatedVideos.firstPage]).
 */
internal val TitleSearches = Prefetched<TitleSearch, SearchPage> { SearchRepository.forRelated(it) }

/**
 * Os vídeos relacionados a um vídeo, no menu do toque longo (pedido do Johan, 2026-11-29).
 *
 * A página que o menu abre já traz descrição, capítulos e os vídeos ao lado. Usamos os primeiros
 * para montar uma busca pelo assunto e conferir os últimos. Sem metadados suficientes, continuam
 * valendo a busca pelo título e a combinação original do player ([blend]).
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

    /** A continuação leva o assunto junto, inclusive se outra tela abrir por cima desta. */
    class Page internal constructor(
        internal val videoId: String,
        internal val results: VideoPage,
        internal val topic: RelatedTopic?,
        internal val original: String,
        internal val fromSearch: Boolean,
    ) {
        val videos: List<Video> get() = results.videos
        val hasMore: Boolean get() = results.hasMore
    }

    internal class Source(
        val videoId: String,
        val title: String,
        val beside: List<Video>,
        val topic: RelatedTopic?,
        val next: MediaGroup? = null,
        val failure: Exception? = null,
    ) {
        val query: String get() = topic?.query ?: title
    }

    // A página é lida por demanda pelo motor. Tanto a rede quanto a conversão podem falhar.
    // Uma página inválida não pode derrubar o app em segundo plano ao abrir o menu.
    private suspend fun source(videoId: String, cardTitle: String): Source = try {
        val metadata = WatchPages.get(videoId)
        val title = cardTitle.ifBlank { metadata.title.orEmpty() }
        val groups = metadata.suggestions.orEmpty().filterNotNull()
        val beside = groups.flatMap { group -> group.mediaItems.orEmpty().mapNotNull { it?.toVideo() } }
        val topic = RelatedTopic.from(
            title, metadata.description, metadata.chapters.orEmpty().mapNotNull { it?.title },
            candidates(videoId, title, beside),
        )
        Source(videoId, title, beside, topic, groups.firstOrNull { it.nextPageKey != null })
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        Source(videoId, cardTitle, emptyList(), null, failure = e)
    }

    /** Com o menu aberto, antecipa só a consulta principal, compartilhada com [first]. */
    fun prefetch(video: Video, related: Boolean = true) {
        if (!related) return WatchPages.prefetch(video.id)
        val slot = Users.slot
        val selected = filters
        AppScope.launch(Dispatchers.Default) {
            if (slot != Users.slot) return@launch
            val query = source(video.id, video.title).query
            if (query.isNotBlank() && slot == Users.slot) TitleSearches.prefetch(TitleSearch(query, selected))
        }
    }

    suspend fun first(
        videoId: String,
        title: String,
        filters: SearchFilters = SearchFilters(),
        contentFilters: ContentFilters = ContentFilters(),
    ): Page = withContext(Dispatchers.Default) {
        collect(source(videoId, title), filters, contentFilters, System.currentTimeMillis()) { TitleSearches.get(it) }
    }

    /**
     * Vídeos recém-publicados podem não ter vizinhos e a busca pode trazer só o próprio vídeo.
     * Conta o que sobraria na tela e, se preciso, faz no máximo mais uma consulta. Não depende
     * de o card ter uma data legível nem restringe candidatos à idade do original.
     */
    internal suspend fun collect(
        source: Source,
        filters: SearchFilters,
        contentFilters: ContentFilters,
        nowMs: Long,
        search: suspend (TitleSearch) -> SearchPage,
    ): Page {
        suspend fun find(query: String): SearchPage? {
            if (query.isBlank()) return null
            return try {
                search(TitleSearch(query, filters))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

        fun SearchPage?.videos() = this?.items.orEmpty().mapNotNull { (it as? SearchItem.VideoItem)?.video }
        fun combine(found: List<Video>) = firstPage(
            source.videoId, source.title, source.beside, found, filters, nowMs, source.topic,
        )
        val primary = find(source.query)
        val found = primary.videos()
        var results = combine(found)
        val count = keep(source.videoId, listOf(results), contentFilters).size
        val extra = if (count < MIN_RESULTS) {
            RelatedTopic.broaderQuery(source.title, source.topic)?.let { find(it) }
        } else null
        if (extra != null) results = combine(found + extra.videos())
        if (primary == null && extra == null) {
            source.failure?.let { throw it }
            // Sem uma busca nem assunto confiável, ainda há a lista nativa do YouTube.
            if (source.topic == null) results = filtered(candidates(source.videoId, source.title, source.beside), filters, nowMs)
        }
        val cursor = extra?.next ?: primary?.next
        val next = cursor ?: source.next?.takeIf { (primary == null && extra == null) || count < MIN_RESULTS }
        return Page(source.videoId, VideoPage(results, next), source.topic, source.title, fromSearch = cursor != null)
    }

    /** A ordenação só atua sobre a página que acabou de chegar. */
    suspend fun more(page: Page, filters: SearchFilters = SearchFilters()): Page {
        val next = nextPage(page, { SearchRepository.moreRelated(it) }, LibraryRepository::more)
        return withContext(Dispatchers.Default) {
            val videos = candidates(page.videoId, page.original, next.videos)
            val ranked = when {
                page.topic == null && !page.fromSearch -> blend(page.videoId, page.original, videos, emptyList())
                page.topic == null -> videos
                page.fromSearch -> page.topic.rank(emptyList(), videos)
                else -> page.topic.rank(videos, emptyList())
            }
            val results = VideoPage(filtered(ranked, filters, System.currentTimeMillis()), next.next)
            Page(page.videoId, results, page.topic, page.original, page.fromSearch)
        }
    }

    /** A continuação de uma busca não pode passar por continueGroup, que usaria a conta. */
    internal suspend fun nextPage(
        page: Page,
        search: suspend (String) -> VideoPage,
        beside: suspend (VideoPage) -> VideoPage,
    ): VideoPage {
        val group = page.results.next ?: return VideoPage(emptyList(), null)
        return if (page.fromSearch || group.type == MediaGroup.TYPE_SEARCH) {
            val cursor = group.nextPageKey ?: return VideoPage(emptyList(), null)
            search(cursor)
        } else beside(page.results)
    }

    private fun copyTitle(title: String) = TopicRules.normalize(title).takeIf { it.length >= MIN_COPY_LENGTH }

    private fun isCopy(title: String, original: String?) = original != null && TopicRules.normalize(title).contains(original)

    private fun candidates(videoId: String, title: String, videos: List<Video>): List<Video> {
        val original = copyTitle(title)
        return videos.filter {
            it.id != videoId && it.title.isNotBlank() && it.playlistId == null && !it.isShorts && !it.isLive && !it.isUpcoming &&
                !isCopy(it.title, original)
        }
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
        topic: RelatedTopic? = null,
    ): List<Video> {
        if (topic != null) {
            val keep = FeedFilter.matcher(filters, nowMs)
            val near = candidates(videoId, title, beside).filter(keep)
            val search = candidates(videoId, title, found).filter(keep)
            return ordered(topic.rank(near, search), filters.sort)
        }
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
     * tópicos de "see less", como nas Recomendações. Mantém a ordem de relevância ou a escolhida, sem subir os tópicos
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
    internal const val MIN_RESULTS = 4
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
        normalized.split(' ').mapNotNullTo(LinkedHashSet(), ::key)

    fun key(word: String): String? {
        if (word.length < 3 || word in COMMON || word.all(Char::isDigit)) return null
        return if (word.length > 4 && word.endsWith('s')) word.dropLast(1) else word
    }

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
