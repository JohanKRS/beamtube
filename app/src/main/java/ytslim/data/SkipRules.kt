package ytslim.data

/** Um trecho do gráfico de "mais repetidos" do YouTube. [intensity] vai de 0 a 1. */
data class HeatSegment(val startMs: Long, val durationMs: Long, val intensity: Float)

/**
 * Sugestões de "Pular para a frente". Um vale no gráfico de "mais repetidos" do YouTube
 * pode ser um patrocínio ou uma introdução. A pessoa escolhe se quer pular o trecho.
 *
 * Calibrado em 2026-11-02 com 25 vídeos de canais com patrocínio (Veritasium, Kurzgesagt,
 * Wendover, Johnny Harris…), comparando com os trechos marcados no SponsorBlock: perto do começo
 * do patrocínio, o pulo cai no fim dele em 33 de 45 casos. No meio do conteúdo normal, quase
 * nunca há vale (o pulo de pico em pico, que a regra antiga também usava, pulava em 9 de 10).
 */
object SkipRules {
    /** Não vale a pena pular menos que isso. */
    const val MIN_JUMP_MS = 5_000L

    /** Um vale começa abaixo desta fração da mediana do vídeo… */
    private const val VALLEY = 0.3f

    /** …e acaba quando a audiência volta à mediana. */
    private const val RECOVERED = 1.0f

    /** Um vale que começa até aqui à frente também conta (o avanço veio logo antes dele). */
    const val LOOKAHEAD_MS = 20_000L

    /** Vales mais curtos são ruído; mais longos não são um trecho para pular. */
    const val MIN_VALLEY_MS = 15_000L
    const val MAX_VALLEY_MS = 300_000L

    /** Um trecho que o público pula, já calculado a partir do gráfico de "mais repetidos". */
    class Span(val startMs: Long, val endMs: Long)

    /**
     * O fim do trecho em que a posição está (ou que começa logo à frente), ou null se não há o que
     * pular aqui. Vale do começo do trecho até o fim dele, mesmo onde a audiência já subiu um pouco
     * antes de voltar à mediana: avançar no meio do patrocínio também pula o resto dele.
     */
    fun valleyEnd(segments: List<HeatSegment>, positionMs: Long): Long? =
        valleyEndOf(spans(segments), positionMs)

    /** Versão sobre os trechos já calculados ([spans]), para não reordenar o gráfico a cada pulo. */
    fun valleyEndOf(spans: List<Span>, positionMs: Long): Long? {
        val span = spans.firstOrNull { positionMs < it.endMs } ?: return null
        if (span.startMs > positionMs + LOOKAHEAD_MS) return null
        return span.endMs.takeIf { it >= positionMs + MIN_JUMP_MS }
    }

    /** O avanço comum até [to] continua disponível. Só sugerir se ainda há trecho útil depois dele. */
    fun suggestion(spans: List<Span>, from: Long, to: Long, durationMs: Long): Long? {
        if (from < 0 || to < from || to >= durationMs) return null
        val end = valleyEndOf(spans, from) ?: return null
        return end.takeIf { it < durationMs && it - to >= MIN_JUMP_MS }
    }

    /** Os vales: de onde a audiência despenca até onde ela volta à mediana. */
    fun spans(segments: List<HeatSegment>): List<Span> {
        // Sem uma intensidade válida até um único ponto poderia prender a busca do fim do vale.
        if (segments.size < 5 || segments.any { it.intensity !in 0f..1f || it.startMs < 0 }) return emptyList()
        val median = median(segments)
        if (median <= 0f) return emptyList()
        val low = median * VALLEY
        val back = median * RECOVERED
        val spans = ArrayList<Span>()
        var i = 0
        while (i < segments.size) {
            if (segments[i].intensity >= low) {
                i++
                continue
            }
            var end = i
            while (end < segments.size && segments[end].intensity < back) end++
            // O vale vai até o fim do vídeo: pular seria só encerrar o vídeo.
            if (end >= segments.size) break
            val length = segments[end].startMs - segments[i].startMs
            if (length in MIN_VALLEY_MS..MAX_VALLEY_MS) spans += Span(segments[i].startMs, segments[end].startMs)
            i = end
        }
        return spans
    }

    private fun median(segments: List<HeatSegment>): Float {
        val values = FloatArray(segments.size) { segments[it].intensity }
        values.sort()
        return values[values.size / 2]
    }
}
