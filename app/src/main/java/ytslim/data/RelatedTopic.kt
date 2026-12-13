package ytslim.data

/**
 * O assunto vem da página do vídeo escolhido. Os cards do YouTube não trazem a descrição de cada
 * candidato, então usamos também a ordem da busca por assunto e a presença nas duas fontes.
 */
internal class RelatedTopic private constructor(
    val query: String,
    private val otherChapter: String?,
    private val weights: Map<String, Int>,
    private val phrases: Set<Pair<String, String>>,
    private val titleKeys: Set<String>,
) {
    /**
     * Aceita um vizinho sem nenhuma palavra do título original quando há evidência no conteúdo.
     * Um resultado da busca por assunto pode usar sinônimos. Entre empates vale a ordem do YouTube.
     */
    fun rank(beside: List<Video>, found: List<Video>): List<Video> {
        val recommendations = beside.mapTo(HashSet()) { it.id }
        val search = found.mapTo(HashSet()) { it.id }
        return (found + beside).asSequence().distinctBy { it.id }.mapNotNull { video ->
            val keys = words(video.title).map { it.key }
            val matches = keys.toSet()
            val hits = matches.mapNotNull(weights::get).sortedDescending()
            val phrase = keys.zipWithNext().any { it in phrases }
            val fromSearch = video.id in search
            val both = fromSearch && video.id in recommendations
            if (!fromSearch && !phrase && hits.size < 2 && (hits.firstOrNull() ?: 0) < STRONG) return@mapNotNull null

            // Limitar tanto a repetição quanto a vantagem de um título muito longo.
            val content = hits.take(4).sum() + (if (phrase) 6 else 0)
            val title = matches.count { it in titleKeys }.coerceAtMost(2)
            val score = content + title + (if (both) 5 else 0)
            video to score
        }.sortedByDescending { it.second }.map { it.first }.toList()
    }

    private data class Word(val text: String, val key: String)

    companion object {
        private const val STRONG = 5

        /** Sem metadados úteis, preserva a busca pelo título e a regra antiga dos vizinhos. */
        fun from(title: String, description: String?, chapters: List<String>, beside: List<Video>): RelatedTopic? {
            val heading = words(title).mapTo(HashSet()) { it.key }
            val sections = chapters.take(32).mapNotNull { clean(it.take(160)) }
            // A própria descrição costuma listar os capítulos com o horário. Uma linha
            // repetida ali não é uma segunda fonte de evidência para aquele assunto.
            val chapterLines = sections.toHashSet()
            val body = description.orEmpty().take(3_000).lineSequence()
                .mapNotNull(::clean).filterNot { it in chapterLines }.take(10).toList()
            if (sections.isEmpty() && body.isEmpty()) return null

            val chapterWords = sections.flatMap { it.distinctBy(Word::key) }.groupingBy { it.key }.eachCount()
            val descriptionWords = body.flatten().take(100).groupingBy { it.key }.eachCount()
            // Uma sugestão personalizada não introduz assunto novo. Só pode reforçar palavras
            // que já constam da descrição ou de um capítulo.
            val votes = beside.asSequence().distinctBy { it.id }.take(30)
                .flatMap { video -> words(video.title).map { it.key }.distinct().asSequence() }
                .groupingBy { it }.eachCount()
            val lines = sections + body
            val terms = lines.flatten().distinctBy(Word::key)
            val weights = mutableMapOf<String, Int>()
            for ((_, key) in terms) {
                val inChapters = chapterWords[key] ?: 0
                val inBody = descriptionWords[key] ?: 0
                if (inChapters + inBody == 0) continue
                // Mesmo se todos os capítulos citarem a resolução ou o formato, um termo
                // presente também em outra fonte pesa mais que a repetição na mesma lista.
                val score = (3 * inChapters).coerceAtMost(5) + 2 * inBody.coerceAtMost(2) +
                    (if (key in heading) 4 else 0) + 2 * (votes[key] ?: 0).coerceAtMost(2)
                weights[key] = score
            }

            // A consulta mantém as palavras originais (inclusive os plurais) e a ordem da
            // expressão mais bem sustentada, como "redes neurais" ou "event horizon".
            val pairs = lines.flatMap { it.zipWithNext() }.filter { (a, b) ->
                a.key != b.key && a.key in weights && b.key in weights
            }
            val best = pairs.maxByOrNull { (a, b) -> weights.getValue(a.key) + weights.getValue(b.key) } ?: return null
            val anchors = listOf(best.first, best.second)
            // Uma estreia pode ter capítulos detalhados antes de ter sugestões ou uma
            // descrição completa. Dois capítulos informativos já dão contexto próprio.
            val hasChapters = sections.count { it.size >= 2 } >= 2
            if (!hasChapters && heading.isNotEmpty() && anchors.none { weights.getValue(it.key) >= STRONG } &&
                anchors.none { it.key in votes || (descriptionWords[it.key] ?: 0) > 1 }
            ) return null
            val anchorKeys = anchors.map(Word::key)
            val extra = terms.filter { (weights[it.key] ?: 0) >= STRONG && it.key !in anchorKeys }
                .sortedByDescending { weights[it.key] }.take(2)
            val query = (anchors + extra).joinToString(" ") { it.text }
            val otherChapter = sections.firstOrNull { line ->
                line.size >= 2 && line.none { it.key in anchorKeys }
            }?.take(2)?.joinToString(" ") { it.text }
            return RelatedTopic(query, otherChapter, weights, pairs.mapTo(HashSet()) { it.first.key to it.second.key }, heading)
        }

        /**
         * Uma estreia ainda pode ter só o próprio vídeo na busca e nenhum vizinho. Tenta a
         * expressão central sem qualificadores ou reduz o título a poucos termos, sem a data
         * e o número do episódio. Nunca repetir a mesma consulta nem buscar uma palavra vazia.
         */
        fun broaderQuery(title: String, topic: RelatedTopic?): String? {
            val primary = TopicRules.normalize(topic?.query ?: title)
            val core = topic?.query?.split(' ')?.take(2)?.joinToString(" ")
            if (core != null && core != primary) return core
            topic?.otherChapter?.let { return it }
            val terms = words(title).filterNot { it.text in NEWS }.distinctBy(Word::key)
            if (topic != null && terms.none { it.key in topic.weights }) return null
            val shorter = terms.take(3).joinToString(" ") { it.text }
            if (shorter != primary && (terms.size >= 2 || shorter.length >= 5)) return shorter
            if (terms.size >= 3) return terms.take(2).joinToString(" ") { it.text }
            return null
        }

        private fun words(text: String): List<Word> = tokens(TopicRules.normalize(DATE.replace(text, " ")))

        private fun tokens(normalized: String): List<Word> {
            val parts = normalized.split(' ')
            return parts.mapIndexedNotNull { i, word ->
                if (word in FILLER || word.length > 32) return@mapIndexedNotNull null
                val key = if (word in SHORT) word else TitleWords.key(word) ?: return@mapIndexedNotNull null
                // Um número isolado não vale como assunto. Junto do nome distingue, por
                // exemplo, "Persona 3" de "Persona 5" e "GTX 1050" de "GTX 1080".
                val number = parts.getOrNull(i + 1)?.takeIf {
                    it.length in 1..4 && it.all(Char::isDigit) && it.toInt() !in 1900..2099
                }
                if (number == null) Word(word, key) else Word("$word $number", "$key $number")
            }
        }

        private fun clean(line: String): List<Word>? {
            if (line.isBlank() || LINK.containsMatchIn(line)) return null
            val normalized = TopicRules.normalize(TIMECODE.replace(DATE.replace(line, " "), " "))
            if (normalized.split(' ').any { it in PROMO }) return null
            return tokens(normalized).take(24).takeIf { it.isNotEmpty() }
        }

        private val LINK = Regex("""(?i)https?://|www\.|\S+@\S+|(?:^|\s)@\w|\b[\w-]+\.(com|net|org|be|io)\b""")
        private val TIMECODE = Regex("""\b(?:\d{1,2}:)?\d{1,2}:\d{2}\b""")
        private val DATE = Regex("""\b(?:\d{1,2}[-/]\d{1,2}[-/]\d{2,4}|\d{4}[-/]\d{1,2}[-/]\d{1,2})\b""")
        private val SHORT = setOf("ai", "ia", "vr", "tv", "ev", "3d", "4k")
        private val NEWS = setOf(
            "breaking", "latest", "news", "update", "released", "trailer", "urgente", "noticias", "ultima", "ultimas",
            "hora", "novo", "nova", "lancamento", "estreia", "oficial", "nueva", "nuevo", "estreno",
        )
        private val PROMO = setOf(
            "subscribe", "sponsor", "sponsored", "sponsorship", "discount", "coupon", "promo", "patreon", "merch",
            "inscreva", "inscrevase", "patrocinio", "patrocinado", "apoie", "cupom", "desconto", "publicidade",
            "suscribete", "patrocinador", "cupon", "descuento", "instagram", "tiktok", "twitter", "discord", "facebook",
        )
        private val FILLER = setOf(
            "intro", "outro", "introduction", "conclusion", "chapter", "chapters", "timestamps", "watch", "learn", "see", "check",
            "channel", "follow", "like", "share", "everything", "things", "going", "look", "show", "find", "link", "links",
            "introducao", "conclusao", "encerramento", "capitulo", "capitulos", "canal", "veja", "entenda", "vamos",
            "sobre", "neste", "nesse", "nesta", "nessa", "tambem", "tudo", "ainda", "fazer", "saber", "confira", "assistir",
            "introduccion", "inicio", "final", "todos", "todo", "esta", "este", "tambien", "ver", "desde",
            "vai", "acreditar", "aconteceu", "ninguem", "believe", "happened", "creer", "paso",
        )
    }
}
