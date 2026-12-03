package ytslim.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A rádio do YouTube Music de verdade; só roda com -Pytslim.online=true. Com o Robolectric para as
 * imagens (BitmapFactory) da conferência de imagem parada.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MusicRadioOnlineTest {
    private fun video(id: String, title: String, channel: String) = Video(
        id = id, title = title, channelName = channel, channelId = null, thumbnailUrl = null, info = null,
        published = null, durationMs = 200_000L, isLive = false, isUpcoming = false, isShorts = false,
        percentWatched = 0, playlistId = null, playlistIndex = 0,
    )

    @Test
    fun fromTimMaiaComeTwentyClipsWithoutRepeats() = runBlocking {
        assumeTrue(System.getProperty("ytslim.online") == "true")
        val radio = MusicRadio(video("45T6cK94GPQ", "Tim Maia - Azul da Cor do Mar", "Tim Maia"), YouTubeMusicRadio)
        val played = List(20) { radio.next() }.filterNotNull()
        played.forEachIndexed { i, v -> println("[online] ${i + 1} ${v.title} | ${v.info} | ${v.durationMs / 1000}s") }
        assertEquals(20, played.size)
        assertEquals(20, played.map { it.id }.toSet().size)
        assertTrue(played.none { MusicRules.ruledOut(it) })
    }

    @Test
    fun anOfficialAudioIsAStillImageAndAClipIsNot() = runBlocking {
        assumeTrue(System.getProperty("ytslim.online") == "true")
        // "Tim Maia – Ela Partiu (Official Audio)" e "Raul Seixas - Maluco Beleza (Videoclipe Oficial)".
        assertTrue(YouTubeMusicRadio.isStill("syqJAgTQdlU"))
        assertFalse(YouTubeMusicRadio.isStill("OTFN-zCSLY4"))
    }
}
