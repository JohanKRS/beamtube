package ytslim.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.hls.HlsManifest
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist

/**
 * Numa live, o número do trecho do vídeo (o "sq" do YouTube) que toca num ponto da barra. As
 * miniaturas da live vão por esse número ([ytslim.data.Storyboard.frameOfSegment]).
 *
 * A barra de uma live mede a janela que dá para voltar, a partir do começo dela: o ponto 0 é o
 * primeiro trecho que o manifest ainda lista. O app toca a live pelo HLS do YouTube (e pelo DASH dele
 * quando não há HLS); nos dois, cada trecho da lista tem o começo dele na janela e o endereço, com o
 * "sq" dentro (`.../sq/2856341/...`). Sem o "sq" no endereço, vale a numeração do próprio manifest.
 */
@OptIn(UnstableApi::class)
internal object LiveSegments {
    private val SQ = Regex("""[/?&]sq[/=](\d+)""")

    /**
     * O trecho em [positionMs] da barra. [windowStartUs] é onde a janela começa no período do player
     * (`Timeline.Window.positionInFirstPeriodUs`), que só o DASH usa. null = o manifest não diz.
     */
    fun at(manifest: Any?, windowStartUs: Long, positionMs: Long): Long? = runCatching {
        when (manifest) {
            is HlsManifest -> hls(manifest.mediaPlaylist, positionMs)
            is DashManifest -> dash(manifest, windowStartUs, positionMs)
            else -> null
        }
    }.getOrNull()

    internal fun hls(playlist: HlsMediaPlaylist, positionMs: Long): Long? {
        val segments = playlist.segments
        if (segments.isEmpty()) return null
        val timeUs = positionMs.coerceAtLeast(0) * 1000
        // O último trecho que começa até o ponto (os começos contam a partir do topo da lista).
        var low = 0
        var high = segments.lastIndex
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (segments[mid].relativeStartTimeUs <= timeUs) low = mid else high = mid - 1
        }
        return sqOf(segments[low].url) ?: (playlist.mediaSequence + low)
    }

    internal fun dash(manifest: DashManifest, windowStartUs: Long, positionMs: Long): Long? {
        var timeUs = windowStartUs.coerceAtLeast(0) + positionMs.coerceAtLeast(0) * 1000
        val last = manifest.periodCount - 1
        for (i in 0..last) {
            val durationUs = manifest.getPeriodDurationUs(i)
            if (i < last && durationUs != C.TIME_UNSET && timeUs >= durationUs) {
                timeUs -= durationUs
                continue
            }
            val representation = manifest.getPeriod(i).adaptationSets
                .firstNotNullOfOrNull { set -> set.representations.firstOrNull { it.index != null } } ?: return null
            val index = representation.index ?: return null
            val number = index.getSegmentNum(timeUs, durationUs)
            val url = representation.baseUrls.firstOrNull()?.let { index.getSegmentUrl(number).resolveUriString(it.url) }
            return url?.let(::sqOf) ?: number
        }
        return null
    }

    internal fun sqOf(url: String): Long? = SQ.find(url)?.groupValues?.get(1)?.toLongOrNull()
}
