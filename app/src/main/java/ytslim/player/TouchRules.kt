package ytslim.player

/**
 * Toques no vídeo (celular e tablet), como no app do YouTube: dois toques do lado esquerdo voltam
 * 10 s, do lado direito avançam 10 s, e no meio pausam ou tocam. Um toque só mostra ou esconde os
 * controles.
 */
internal object TouchRules {
    enum class Zone { BACK, PLAY_PAUSE, FORWARD }

    const val SEEK_STEP_MS = 10_000L

    /** Depois de um pulo, um toque só do mesmo lado ainda soma mais 10 s por este tempo. */
    const val STREAK_MS = 800L

    /** Os lados ocupam 35% da largura cada; o meio, o resto. */
    fun zone(x: Float, width: Int): Zone = when {
        width <= 0 -> Zone.PLAY_PAUSE
        x < width * 0.35f -> Zone.BACK
        x > width * 0.65f -> Zone.FORWARD
        else -> Zone.PLAY_PAUSE
    }

    /** Para onde o pulo leva, sem sair do vídeo. [durationMs] <= 0 quando ainda não se sabe. */
    fun seekTarget(positionMs: Long, durationMs: Long, zone: Zone): Long {
        val step = if (zone == Zone.BACK) -SEEK_STEP_MS else SEEK_STEP_MS
        val end = if (durationMs > 0) durationMs else Long.MAX_VALUE
        return (positionMs + step).coerceIn(0, end)
    }
}

/**
 * A barra de tempo pelo controle remoto da TV: um toque na seta anda [TouchRules.SEEK_STEP_MS], e
 * segurar a seta acelera (1.0.21, proposta aceita pelo Johan em 2026-12-02). Até a 1.0.20 cada
 * repetição andava os mesmos 10 s: atravessar um vídeo de uma hora pedia de 20 a 40 s com a seta
 * apertada.
 */
internal object ScrubRules {
    /** Os passos, do toque ao mais largo, e há quanto tempo a seta precisa estar apertada para cada um. */
    private val STEPS = longArrayOf(TouchRules.SEEK_STEP_MS, 30_000L, 60_000L, 120_000L)
    private val HELD_FOR = longArrayOf(0L, 1_000L, 2_500L, 4_500L)

    /** O vídeo precisa ter pelo menos isto vezes o passo: 2 min só em vídeos de uma hora ou mais. */
    private const val STEPS_IN_VIDEO = 30

    /**
     * Quanto anda a seta apertada há [heldMs] (0 = um toque) num vídeo de [durationMs]: 10 s no
     * primeiro segundo, depois 30 s, 1 min e 2 min. Num vídeo curto o passo cresce menos (até 30 s a
     * partir de 15 min, 1 min a partir de meia hora), para o ponto não atravessar o vídeo num piscar.
     */
    fun stepMs(heldMs: Long, durationMs: Long): Long {
        var step = STEPS[0]
        for (i in 1 until STEPS.size) {
            if (heldMs >= HELD_FOR[i] && durationMs >= STEPS[i] * STEPS_IN_VIDEO) step = STEPS[i]
        }
        return step
    }
}
