package ytslim.data

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.lang.reflect.Proxy

/** Exercita o gerador do motor e o parser do player juntos, sem rede. */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
class MpdRulesTest {
    private inline fun <reified T> stub(crossinline get: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            get(method.name)
        } as T

    private fun track(id: String, video: Boolean): MediaFormat = stub { field ->
        when (field) {
            "getITag" -> id
            "getUrl" -> "https://example.org/media?tag=$id&x=1"
            "getMimeType" -> if (video) "video/webm; codecs=\"vp9\"" else "audio/mp4; codecs=\"mp4a.40.2\""
            "getBitrate" -> if (video) "1500000" else "128000"
            "getWidth" -> if (video) 1920 else 0
            "getHeight" -> if (video) 1080 else 0
            "getLanguage" -> if (video) null else "ja"
            "getFps" -> "30"
            "getInit" -> "0-99"
            "getIndex" -> "100-199"
            "isDrc", "isOtf" -> false
            else -> null
        }
    }

    @Test
    fun dashKeepsAudioAndVideoWithoutEvenReadingTheSubtitleList() {
        val formats = listOf(track("248", true), track("140", false))
        val info = stub<MediaItemFormatInfo> { field ->
            when (field) {
                "containsDashFormats" -> true
                "getLengthSeconds" -> "420"
                "getAdaptiveFormats" -> formats
                "getSubtitles" -> error("The DASH builder must not request translations")
                "isLive" -> false
                else -> null
            }
        }
        val stream = PlaybackRepository.pickStream(info) as Stream.DashManifest
        val sets = stream.manifest.getPeriod(0).adaptationSets
        assertEquals(listOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO), sets.map { it.type })
        assertEquals(1080, sets.first().representations.single().format.height)
        assertEquals("ja", sets.last().representations.single().format.language)
        assertEquals(420_000L, stream.manifest.durationMs)
    }
}
