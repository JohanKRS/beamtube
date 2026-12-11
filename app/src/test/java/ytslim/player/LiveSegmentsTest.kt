package ytslim.player

import android.net.Uri
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * O trecho da live em cada ponto da barra ([LiveSegments]), em manifests como os do YouTube: a barra
 * começa no primeiro trecho que a lista ainda tem, e cada trecho tem o "sq" no endereço.
 */
@RunWith(RobolectricTestRunner::class)
class LiveSegmentsTest {

    private fun hlsPlaylist(firstSq: Long, count: Int, seconds: Double = 5.0, withSq: Boolean = true): HlsMediaPlaylist {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-VERSION:3")
            appendLine("#EXT-X-TARGETDURATION:5")
            appendLine("#EXT-X-MEDIA-SEQUENCE:$firstSq")
            for (i in 0 until count) {
                appendLine("#EXTINF:$seconds,")
                val sq = firstSq + i
                appendLine(
                    if (withSq) "https://rr1---sn-abc.googlevideo.com/videoplayback/id/x.1/itag/94/source/yt_live_broadcast/sq/$sq/goap/clen%3D1/file/seg.ts"
                    else "seg$sq.ts",
                )
            }
        }
        return HlsPlaylistParser().parse(Uri.parse("https://manifest.googlevideo.com/api/manifest/hls_playlist/index.m3u8"), text.byteInputStream()) as HlsMediaPlaylist
    }

    @Test
    fun hlsFindsTheSegmentOfEachPoint() {
        val playlist = hlsPlaylist(firstSq = 2_856_341, count = 720)
        assertEquals(2_856_341L, LiveSegments.hls(playlist, 0))
        assertEquals(2_856_341L, LiveSegments.hls(playlist, 4_999))
        assertEquals(2_856_342L, LiveSegments.hls(playlist, 5_000))
        // Meia hora depois do começo da janela (720 trechos de 5 s = uma hora).
        assertEquals(2_856_701L, LiveSegments.hls(playlist, 1_800_000))
        // O ponto ao vivo (o fim da barra) e além dele: o último trecho.
        assertEquals(2_857_060L, LiveSegments.hls(playlist, 3_600_000 - 1))
        assertEquals(2_857_060L, LiveSegments.hls(playlist, 10_000_000))
        assertEquals(2_856_341L, LiveSegments.hls(playlist, -5))
    }

    @Test
    fun hlsWithoutSqInTheAddressCountsFromTheMediaSequence() {
        val playlist = hlsPlaylist(firstSq = 500, count = 10, seconds = 2.0, withSq = false)
        assertEquals(500L, LiveSegments.hls(playlist, 0))
        assertEquals(503L, LiveSegments.hls(playlist, 7_000))
    }

    @Test
    fun theAddressSqWinsOverTheMediaSequence() {
        assertEquals(123L, LiveSegments.sqOf("https://x.googlevideo.com/videoplayback/sq/123/goap/a"))
        assertEquals(77L, LiveSegments.sqOf("https://x.googlevideo.com/videoplayback?id=a&sq=77&rn=2"))
        assertNull(LiveSegments.sqOf("https://x.googlevideo.com/videoplayback/squash/1"))
    }

    @Test
    fun dashFindsTheSegmentOfEachPoint() {
        // Como o manifest DASH das lives do YouTube: uma lista de trechos com o "sq" no endereço.
        val firstSq = 1_769_487
        val segments = (0 until 360).joinToString("\n") { """<SegmentURL media="sq/${firstSq + it}/goap/x"/>""" }
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
<MPD xmlns="urn:mpeg:DASH:schema:MPD:2011" type="dynamic" profiles="urn:mpeg:dash:profile:isoff-live:2011"
     availabilityStartTime="2026-12-11T00:00:00" minimumUpdatePeriod="PT5.000S" timeShiftBufferDepth="PT1800.000S" minBufferTime="PT1.500S">
  <Period start="PT0S" id="0">
    <AdaptationSet id="0" mimeType="audio/mp4" subsegmentAlignment="true">
      <Representation id="140" codecs="mp4a.40.2" bandwidth="144000" audioSamplingRate="48000">
        <BaseURL>https://rr1---sn-abc.googlevideo.com/videoplayback/id/x.1/itag/140/source/yt_live_broadcast/</BaseURL>
        <SegmentList presentationTimeOffset="0" startNumber="$firstSq" timescale="1000">
          <SegmentTimeline><S t="0" d="5000" r="359"/></SegmentTimeline>
          $segments
        </SegmentList>
      </Representation>
    </AdaptationSet>
  </Period>
</MPD>"""
        val manifest = DashManifestParser().parse(Uri.parse("https://manifest.googlevideo.com/api/manifest/dash/x"), xml.byteInputStream())
        assertEquals(firstSq.toLong(), LiveSegments.dash(manifest, 0, 0))
        assertEquals(firstSq + 1L, LiveSegments.dash(manifest, 0, 5_000))
        // A janela começando 10 trechos depois do começo do período.
        assertEquals(firstSq + 12L, LiveSegments.dash(manifest, 50_000_000, 12_000))
    }

    @Test
    fun noManifestNoSegment() {
        assertNull(LiveSegments.at(null, 0, 1_000))
        assertNull(LiveSegments.at("not a manifest", 0, 1_000))
    }
}
