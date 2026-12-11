package ytslim.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard

/**
 * As miniaturas da linha do tempo (o "storyboard" do YouTube), para o preview ao arrastar a barra:
 * folhas JPEG com [cols] x [rows] quadros, um a cada [intervalMs] do vídeo. O motor lê a
 * especificação junto com os formatos do vídeo; o app só escolhe o quadro e baixa a folha.
 *
 * Numa live ([live], pedido do Johan em 2026-12-11) as folhas são outras (`storyboard_live`, de 3 x 3)
 * e vão pelo número do trecho do vídeo, não pelo tempo: um quadro por trecho (o "sq" que o YouTube
 * põe no endereço de cada pedaço da live), e a folha M guarda os trechos M x 9 a M x 9 + 8. O tempo
 * não serve porque a barra de uma live só mostra a janela que dá para voltar, que anda com o vídeo;
 * o player acha o trecho de cada ponto da barra no manifest da live ([ytslim.player.LiveSegments]).
 */
class Storyboard(
    val cols: Int,
    val rows: Int,
    val intervalMs: Long,
    val live: Boolean = false,
    /** O tamanho de um quadro como o YouTube escreve na especificação (0 = não disse). */
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    private val sheetUrl: (Int) -> String,
) {
    /** Um quadro: a folha e a coluna e a linha dentro dela. */
    data class Frame(val sheet: Int, val col: Int, val row: Int)

    private val perSheet = cols * rows

    fun frameAt(positionMs: Long): Frame {
        if (intervalMs <= 0) return Frame(0, 0, 0)
        val index = (positionMs.coerceAtLeast(0) / intervalMs).toInt()
        val inSheet = index % perSheet
        return Frame(index / perSheet, inSheet % cols, inSheet / cols)
    }

    /** Live: o quadro do trecho [segment] (o "sq" do YouTube). */
    fun frameOfSegment(segment: Long): Frame {
        val s = segment.coerceAtLeast(0)
        val inSheet = (s % perSheet).toInt()
        return Frame((s / perSheet).toInt(), inSheet % cols, inSheet / cols)
    }

    /**
     * Live: a folha [sheet] ainda pode ganhar quadros, porque o último trecho dela está a menos de uma
     * folha do ponto ao vivo ([edgeSegment]). O YouTube faz a miniatura um pouco depois do trecho; uma
     * folha baixada nessa hora pode vir sem os últimos quadros.
     */
    fun isOpen(sheet: Int, edgeSegment: Long): Boolean = (sheet + 1L) * perSheet - 1 > edgeSegment - perSheet

    /** Quantas folhas um vídeo de [durationMs] tem (0 = não se sabe a duração). */
    fun sheetCount(durationMs: Long): Int =
        if (durationMs <= 0 || intervalMs <= 0) 0 else ((durationMs - 1) / (intervalMs * perSheet) + 1).toInt()

    fun url(sheet: Int): String = sheetUrl(sheet)

    companion object {
        /**
         * [live]: a especificação de uma live não tem o tempo de cada quadro (o motor deduz do tamanho
         * dos trechos, e pode não saber); os quadros vão pelo número do trecho ([frameOfSegment]).
         */
        fun from(source: MediaItemStoryboard?, live: Boolean = false): Storyboard? = runCatching {
            // getGroupSize antes de getGroupUrl: o motor guarda o tamanho escolhido nessa chamada.
            val size = source?.groupSize ?: return null
            if (size.colCount <= 0 || size.rowCount <= 0) return null
            if (!live && size.durationEachMS <= 0) return null
            Storyboard(
                cols = size.colCount,
                rows = size.rowCount,
                intervalMs = size.durationEachMS.toLong().coerceAtLeast(0),
                live = live,
                frameWidth = size.width.coerceAtLeast(0),
                frameHeight = size.height.coerceAtLeast(0),
            ) { source.getGroupUrl(it) }
        }.getOrNull()
    }
}
