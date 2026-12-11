package ytslim.data

import java.text.Normalizer

/**
 * As regras dos videoclipes da aba Music (pedido do Johan, 2026-12-03: "uma nova página no
 * aplicativo para música", e logo depois "eu quero para videoclipes [...] filtrar faixas que não
 * tenham vídeo, porque isso aí é principalmente para tocar na TV"). Não é um substituto do YouTube
 * Music: é para ver clipes, um atrás do outro.
 *
 * Aqui só o que dá para decidir pelo título, pelo canal e pela duração. Se o vídeo tem imagem de
 * verdade (e não uma foto parada com o som), quem confere é a rádio, pelas três imagens que o
 * YouTube tira de cada vídeo.
 */
object MusicRules {
    /** Mais curto que isso não é um clipe (vinhetas, trechos). */
    const val MIN_MS = 60_000L

    /** Mais longo que isso é show inteiro, álbum ou coletânea, não um clipe. */
    const val MAX_MS = 10 * 60_000L

    /**
     * Faixas sem vídeo ou versões mexidas, pelo título (sem acentos e sem maiúsculas, [fold]): o
     * áudio oficial (uma capa parada), as letras, os "visualizers", o karaokê, as versões
     * aceleradas ou lentas e os álbuns inteiros.
     */
    private val NOT_A_CLIP = listOf(
        "official audio", "audio oficial", "audio only", "(audio)", "[audio]", "(audio ", "[audio ",
        "lyric", "letra)", "(letra", "[letra", "- letra", "legendado", "visualizer", "visualiser",
        "karaoke", "slowed", "s l o w e d", "sped up", "nightcore", "8d audio", "reverb",
        "full album", "album completo", "greatest hits", "grandes sucessos", "1 hour", "1 hora",
    )

    /** Sinais de que o vídeo é um clipe ou uma apresentação filmada, para achar clipes no Histórico. */
    private val CLIP_WORDS = listOf(
        "official video", "official music video", "music video", "videoclipe", "videoclip", "video oficial",
        "clipe", "(video)", "[video]", "(mv)", "[mv]", " m/v", "ao vivo", "en vivo", "(live", "[live",
        "live at ", "live in ", "performance video",
        // 2026-12-11: as variações mais comuns que faltavam ("Official HD Video", "(Official)", "Clip officiel").
        "official hd video", "official 4k video", "(official)", "[official]", "clip oficial", "clip officiel", "(clip)",
    )

    /** Sem acentos e em minúsculas, com a pontuação no lugar. */
    internal fun fold(text: String): String {
        val len = text.length
        if (len == 0) return ""
        var ascii = true
        for (i in 0 until len) {
            if (text[i].code >= 0x80) {
                ascii = false
                break
            }
        }
        if (ascii) {
            var upper = false
            for (i in 0 until len) {
                if (text[i] in 'A'..'Z') {
                    upper = true
                    break
                }
            }
            if (!upper) return text
            val chars = CharArray(len)
            for (i in 0 until len) {
                val c = text[i]
                chars[i] = if (c in 'A'..'Z') (c.code + 32).toChar() else c
            }
            return String(chars)
        }
        val norm = Normalizer.normalize(text, Normalizer.Form.NFD)
        val out = StringBuilder(norm.length)
        for (i in 0 until norm.length) {
            val ch = norm[i]
            if (Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) continue
            out.append(if (ch in 'A'..'Z') (ch.code + 32).toChar() else ch.lowercaseChar())
        }
        return out.toString()
    }

    /** O título ou o canal dizem que não é um clipe (áudio, letra, versão mexida), ou a duração não é de um. */
    fun ruledOut(video: Video): Boolean {
        if (ruledOutMeta(video)) return true
        val title = fold(video.title)
        return isNotClipTitle(title)
    }

    internal fun ruledOutMeta(video: Video): Boolean {
        if (video.isShorts || video.isLive || video.isUpcoming || video.playlistId != null) return true
        if (video.durationMs in 1 until MIN_MS || video.durationMs > MAX_MS) return true
        return video.channelName?.endsWith(" - Topic") == true
    }

    internal fun isNotClipTitle(foldedTitle: String): Boolean = NOT_A_CLIP.any { it in foldedTitle }

    internal fun hasClipKeyword(foldedTitle: String): Boolean = CLIP_WORDS.any { it in foldedTitle }

    /**
     * Um clipe do Histórico da conta, para o histórico da aba Music ([MusicShelf]): o título diz que é
     * um clipe ou uma apresentação filmada, ou o canal é um VEVO. Sem pedido nenhum à rede (o
     * Histórico já está no aparelho), então só os que o título deixa claro.
     */
    fun looksLikeClip(video: Video): Boolean {
        if (video.durationMs <= 0 || ruledOutMeta(video)) return false
        val title = fold(video.title)
        if (isNotClipTitle(title)) return false
        if (video.channelName?.contains("VEVO") == true) return true
        return hasClipKeyword(title)
    }
}
