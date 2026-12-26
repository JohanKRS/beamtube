package ytslim.data

import kotlinx.serialization.Serializable

/** Regras do feed de Inscrições. Sem Android, para dar para testar no JVM. */
object FeedRules {
    /** Shorts nunca aparecem; lives e agendados só com o toggle das configurações ligado. */
    fun keep(video: Video, showLives: Boolean): Boolean =
        !video.isShorts && (showLives || (!video.isLive && !video.isUpcoming))

    /** Fora da tela por pelo menos isto (TV desligada, outro app), as Inscrições se atualizam ao voltar. */
    const val AWAY_REFRESH_MS = 10 * 60_000L

    fun refreshesAfterAway(awayMs: Long): Boolean = awayMs >= AWAY_REFRESH_MS

    /** Na volta, sem rede (a TV recém-ligada ainda achando o Wi-Fi), tenta de novo depois de 2, 4, 8 e 16 s. */
    const val AWAY_RETRIES = 4
    const val RETRY_FIRST_MS = 2_000L
}

/** Um vídeo com a data (estimada) em que ele entrou no feed. */
@Serializable
data class Timed(val video: Video, val atMs: Long)

/**
 * Lê o tempo relativo que o YouTube escreve nos vídeos ("3 hours ago", "há 3 horas",
 * "hace 3 días", "Streamed 2 days ago"), em inglês, português e espanhol, os idiomas do app (o
 * motor pede as listas no idioma do app). O motor não entrega a data de publicação como número.
 */
object RelativeTime {
    private const val DAY = 86_400_000L
    private val UNITS: List<Pair<List<String>, Long>> = listOf(
        listOf("second", "segundo") to 1_000L,
        listOf("minute", "minuto", "min") to 60_000L,
        listOf("hour", "hora") to 3_600_000L,
        listOf("day", "dia", "día") to DAY,
        listOf("week", "semana") to 7 * DAY,
        listOf("month", "mês", "mes") to 30 * DAY,
        listOf("year", "ano", "año") to 365 * DAY,
    )
    private val NUMBER_AND_WORD = Regex("""(\d+)[\s\u00A0\u202F]*([^\d\s\u00A0\u202F•·,.]+)""")

    /** A forma curta da TV em inglês desde dezembro de 2026: "4d ago", "3w ago", "1mo ago", "2y ago". */
    private val SHORT = Regex("""(?<![\d.,])(\d+)[\s\u00A0\u202F]*(s|m|min|h|hr|d|w|wk|mo|y|yr)[\s\u00A0\u202F]+ago(?!\p{L})""")
    private val SHORT_UNITS = mapOf(
        "s" to 1_000L, "m" to 60_000L, "min" to 60_000L, "h" to 3_600_000L, "hr" to 3_600_000L,
        "d" to DAY, "w" to 7 * DAY, "wk" to 7 * DAY, "mo" to 30 * DAY, "y" to 365 * DAY, "yr" to 365 * DAY,
    )

    /** Quantos milissegundos atrás, ou null se o texto não tiver um tempo relativo. */
    fun agoMs(text: String?): Long? {
        if (text.isNullOrBlank() || !hasDigit(text)) return null
        val lower = text.lowercase()
        SHORT.find(lower)?.destructured?.let { (number, unit) -> return number.toLong() * SHORT_UNITS.getValue(unit) }
        for (match in NUMBER_AND_WORD.findAll(lower)) {
            val (number, word) = match.destructured
            val unit = UNITS.firstOrNull { (keys, _) -> keys.any { word.startsWith(it) } } ?: continue
            return number.toLong() * unit.second
        }
        return null
    }
}

private fun hasDigit(text: String): Boolean {
    for (i in 0 until text.length) {
        if (text[i] in '0'..'9') return true
    }
    return false
}

/** Junta o feed dos canais com os vídeos novos das playlists inscritas. */
object FeedMerge {
    /**
     * Estima a data de cada vídeo do feed, que já vem do mais novo para o mais antigo.
     * Sem data legível, o vídeo herda a do anterior; a ordem do YouTube nunca é trocada.
     */
    fun estimate(feed: List<Video>, nowMs: Long, startAtMs: Long = nowMs): List<Timed> {
        var last = startAtMs
        return feed.map { video ->
            val ago = RelativeTime.agoMs(video.published) ?: RelativeTime.agoMs(video.info)
            val at = ago?.let { (nowMs - it).coerceAtMost(last) } ?: last
            last = at
            Timed(video, at)
        }
    }

    /**
     * Enquanto o feed tem mais páginas, um vídeo de playlist mais antigo que o fim da página
     * espera a próxima, para não aparecer fora de ordem.
     */
    fun merge(feed: List<Timed>, extras: List<Timed>, feedComplete: Boolean): List<Video> {
        if (extras.isEmpty()) return feed.map { it.video }
        val cutoff = if (feedComplete) Long.MIN_VALUE else feed.lastOrNull()?.atMs ?: Long.MIN_VALUE
        val ids = feed.mapTo(HashSet(feed.size * 2)) { it.video.id }
        val shown = extras.filter { it.atMs >= cutoff && ids.add(it.video.id) }
        if (shown.isEmpty()) return feed.map { it.video }
        // estimate já entrega o feed em ordem. Ordena apenas o complemento. Nos empates,
        // primeiro os vídeos do feed, depois os das playlists na ordem em que chegaram.
        val ordered = shown.sortedByDescending { it.atMs }
        return buildList(feed.size + ordered.size) {
            var extra = 0
            for (item in feed) {
                while (extra < ordered.size && ordered[extra].atMs > item.atMs) add(ordered[extra++].video)
                add(item.video)
            }
            while (extra < ordered.size) add(ordered[extra++].video)
        }
    }
}

/**
 * A contagem e a grade das Inscrições leem os mesmos dados. O indicador de paginação muda
 * sem trocar as listas. Aproveita também a parte já filtrada quando chega mais uma página.
 */
internal class SubscriptionVideos {
    private var previous = emptyList<Timed>()
    private var previousExtras = emptyList<Timed>()
    private var previousFilters: ContentFilters? = null
    private var lives = false
    private var complete = false
    private var kept = emptyList<Timed>()
    private var keptExtras = emptyList<Timed>()
    private var videos = emptyList<Video>()

    @Synchronized
    fun shown(
        feed: List<Timed>, extras: List<Timed>, showLives: Boolean, filters: ContentFilters, feedComplete: Boolean,
    ): List<Video> {
        val same = lives == showLives && previousFilters == filters
        if (same && previous === feed && previousExtras === extras && complete == feedComplete) return videos
        if (!same || previous !== feed) {
            val appended = same && previous.size <= feed.size && previous.indices.all { feed[it] === previous[it] }
            val incoming = if (appended) feed.subList(previous.size, feed.size) else feed
            val allowed = incoming.filter { FeedRules.keep(it.video, showLives) && !TopicRules.isBlocked(it.video, filters) }
            kept = if (appended && kept.isNotEmpty()) kept + allowed else allowed
        }
        if (!same || previousExtras !== extras) {
            // Só as playlists respeitam também os tópicos excluídos. isExcluded já verifica o canal.
            keptExtras = extras.filter { FeedRules.keep(it.video, showLives) && !TopicRules.isExcluded(it.video, filters) }
        }
        videos = FeedMerge.merge(kept, keptExtras, feedComplete)
        previous = feed
        previousExtras = extras
        previousFilters = filters
        lives = showLives
        complete = feedComplete
        return videos
    }
}

/**
 * Os filtros da busca aplicados a vídeos que já vieram do YouTube (a Explore): data, duração e
 * ordem. O YouTube não filtra essas listas, então o app olha cada vídeo: a duração, o tempo
 * relativo ("3 days ago") e as visualizações da linha do vídeo.
 */
object FeedFilter {
    fun apply(videos: List<Video>, filters: SearchFilters, nowMs: Long): List<Video> {
        if (filters.isDefault) return videos
        return sort(videos.filter(matcher(filters, nowMs)), filters.sort)
    }

    /** Se um vídeo passa pela data e pela duração de [filters] (a ordem fica com [sort]). */
    fun matcher(filters: SearchFilters, nowMs: Long): (Video) -> Boolean {
        val cutoff = filters.beforeYear?.let(::startOfYearMs)
        return matches@{ video ->
            if (!filters.duration.matches(video.durationMs)) return@matches false
            if (filters.date == UploadDate.ANY && cutoff == null) return@matches true
            val ago = agoMs(video) ?: return@matches false
            // "3 days ago" quer dizer de 3 a 4 dias: o tempo lido é o mínimo da idade do vídeo.
            val dateOk = filters.date.maxAgeMs?.let { ago < it } ?: true
            dateOk && (cutoff == null || nowMs - ago < cutoff)
        }
    }

    /** Mais novos ou mais vistos primeiro; as outras ordens deixam a lista como veio. */
    fun sort(videos: List<Video>, sort: SortBy): List<Video> = when (sort) {
        SortBy.DATE -> videos.map { it to (agoMs(it) ?: Long.MAX_VALUE) }.sortedBy { it.second }.map { it.first }
        SortBy.VIEWS -> videos.map { it to (ViewCount.parse(it.info) ?: -1L) }.sortedByDescending { it.second }.map { it.first }
        SortBy.RELEVANCE, SortBy.RATING -> videos
    }

    private fun agoMs(video: Video): Long? = RelativeTime.agoMs(video.published) ?: RelativeTime.agoMs(video.info)

    /** 1º de janeiro de [year], 0h, no fuso do aparelho. */
    fun startOfYearMs(year: Int): Long = java.util.Calendar.getInstance().run {
        clear()
        set(year, java.util.Calendar.JANUARY, 1, 0, 0, 0)
        timeInMillis
    }
}

/**
 * Lê as visualizações da linha do YouTube: "1.2M views", "12K views", "1,234 views",
 * "1,2 mi de visualizações", "12 mil visualizações".
 */
object ViewCount {
    private val VIEWS_WORDS = listOf("view", "visualiza", "exibi", "vista")
    private val NUMBER = Regex("""(\d+(?:[.,]\d+)*)[\s\u00A0\u202F]*(mil|mi|bi|mln|mld|bn|k|m|b)?(?![a-z])""")

    /** Só o número ("18K", "1,8 mil"), como a TV escreve as visualizações desde dezembro de 2026. */
    private val BARE = Regex("""\d+(?:[.,]\d+)*[\s\u00A0\u202F]*(mil|mi|bi|mln|mld|bn|k|m|b)?""")

    /** "1,8 mil visualizações", "1.2M views", "1,2 M de visualizaciones": o número e a palavra, numa parte da linha. */
    private val WITH_WORD = Regex(
        """(?<=^|[•·][ \u00A0]{0,2})(\d+(?:[.,]\d+)*(?:[ \u00A0\u202F]*(?:mil|mi|bi|mln|mld|bn|k|m|b))?)[ \u00A0\u202F]+""" +
            """(?:de[ \u00A0\u202F]+)?(?:views?|visualiza(?:ção|ções|ción|ciones)|exibi(?:ção|ções)|vistas?)(?=[ \u00A0]*(?:[•·]|$))""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Só o número das visualizações ("1,8 mil visualizações" vira "1,8 mil"), como a TV escreve
     * desde dezembro de 2026 (pedido do Johan, 1.0.27): as listas que ainda recebem a linha antiga
     * (Explore, páginas de canal, Busca) ficam iguais às outras. Para mostrar; a leitura ([parse])
     * entende as duas formas.
     */
    fun numberOnly(line: String): String =
        if (VIEWS_WORDS.none { line.contains(it, ignoreCase = true) }) line else WITH_WORD.replace(line, "$1")

    fun parse(text: String?): Long? {
        if (text.isNullOrBlank()) return null
        val digits = hasDigit(text)
        if (!digits && VIEWS_WORDS.none { text.contains(it, ignoreCase = true) }) return null
        val parts = Handles.parts(text.lowercase())
        // A parte com "views" e um número (o nome do canal também pode ter "view": "Review Lab").
        parts.filter { part -> VIEWS_WORDS.any { part.contains(it) } }.firstNotNullOfOrNull(::parsePart)?.let { return it }
        if (!digits) return null
        // Sem a palavra, a parte que é só um número; a primeira de três ou mais é o canal ou um selo ("4K • Canal • 18K • 4d ago").
        return parts.withIndex()
            .firstOrNull { (i, part) -> (i > 0 || parts.size < 3) && BARE.matches(part) }
            ?.let { parsePart(it.value) }
    }

    private fun parsePart(part: String): Long? {
        if (part.startsWith("no ") || part.startsWith("nenhuma") || part.startsWith("sin ")) return 0
        val match = NUMBER.find(part) ?: return null
        val (digits, suffix) = match.destructured
        val factor = when (suffix) {
            "k", "mil" -> 1_000.0
            "m", "mi", "mln" -> 1_000_000.0
            "b", "bi", "bn", "mld" -> 1_000_000_000.0
            else -> null
        }
        return if (factor == null) {
            // Sem sufixo, o ponto ou a vírgula separam milhares.
            digits.replace(".", "").replace(",", "").toLongOrNull()
        } else {
            // Com sufixo, separam decimais ("1.2M", "1,2 mi").
            digits.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * factor) }
        }
    }
}
