package ytslim.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A rádio de clipes da aba Music (2026-12-03): o que entra, em que ordem, e quando ela recomeça. */
class MusicRadioTest {
    private fun video(id: String, title: String, channel: String = "Canal", seconds: Int = 200) = Video(
        id = id, title = title, channelName = channel, channelId = null, thumbnailUrl = null, info = null,
        published = null, durationMs = seconds * 1000L, isLive = false, isUpcoming = false, isShorts = false,
        percentWatched = 0, playlistId = null, playlistIndex = 0,
    )

    /** A rádio de mentira: [radios] por clipe de partida, [pages] por continuação, e os de imagem parada. */
    private class FakeSource(
        val radios: Map<String, RadioPage>,
        val pages: Map<String, RadioPage> = emptyMap(),
        val stills: Set<String> = emptySet(),
    ) : RadioSource {
        val asked = ArrayList<String>()
        val checked = ArrayList<String>()

        override suspend fun radio(videoId: String): RadioPage {
            asked += "radio:$videoId"
            return radios[videoId] ?: RadioPage(emptyList(), null)
        }

        override suspend fun more(continuation: String): RadioPage {
            asked += "more:$continuation"
            return pages[continuation] ?: RadioPage(emptyList(), null)
        }

        override suspend fun isStill(videoId: String): Boolean {
            checked += videoId
            return videoId in stills
        }
    }

    private val seed = video("seed", "Tim Maia - Azul da Cor do Mar", "Tim Maia")

    private fun MusicRadio.take(count: Int): List<String> = runBlocking { List(count) { next()?.id } }.filterNotNull()

    @Test
    fun leavesOutAudioLyricsTopicChannelsAndLengthsThatAreNotClips() {
        val list = listOf(
            seed,
            video("audio", "Jorge Ben - Chove Chuva (Áudio Oficial)", "Jorge Ben"),
            video("lyric", "Hyldon - Na Rua, Na Chuva - Lyric Video", "Hyldon"),
            video("topic", "Belchior - Divina Comédia Humana", "Belchior - Topic"),
            video("long", "Djavan - Ao Vivo Completo", "Djavan", seconds = 3600),
            video("clip", "Raul Seixas - Maluco Beleza (Videoclipe Oficial)", "Raul Seixas"),
        )
        val radio = MusicRadio(seed, FakeSource(mapOf("seed" to RadioPage(list, null))))
        assertEquals(listOf("clip"), radio.take(5))
    }

    @Test
    fun theSameSongFromAnotherChannelPlaysOnce() {
        val list = listOf(
            video("a", "Raul Seixas - Gita (Videoclipe Oficial)", "Raul Seixas"),
            video("b", "Gita - Raul Seixas", "Fã do Raul"),
            video("c", "Raul Seixas - GITA [HD]", "Outro canal"),
            video("d", "Djavan - Oceano (Clipe Oficial)", "DjavanOficial"),
        )
        val radio = MusicRadio(seed, FakeSource(mapOf("seed" to RadioPage(list, null))))
        assertEquals(listOf("a", "d"), radio.take(5).filter { it != "b" })
        assertFalse("c" in radio.take(5))
    }

    @Test
    fun anArtistComesBackOnlyAfterFiveOthers() {
        val artists = listOf("Raul Seixas", "Djavan", "Cazuza", "Belchior", "Erasmo Carlos", "Zé Ramalho", "Gal Costa")
        val list = listOf(video("raul2", "Raul Seixas - Gita", "Raul Seixas")) +
            artists.mapIndexed { i, artist -> video("x$i", "$artist - Música $i", artist) }
        val radio = MusicRadio(seed, FakeSource(mapOf("seed" to RadioPage(list, null))))
        val order = radio.take(8)
        // "Gita" toca primeiro; a outra do Raul (x0), logo depois na rádio, espera cinco outros artistas.
        assertEquals(listOf("raul2", "x1", "x2", "x3", "x4", "x5", "x0"), order.take(7))
    }

    @Test
    fun theOfficialClipGoesFirstWhenThereIsAChoice() {
        val list = listOf(
            video("fan", "Cazuza - Exagerado", "Fã Clube"),
            video("official", "Djavan - Oceano (Clipe Oficial)", "DjavanOficial"),
        )
        val radio = MusicRadio(seed, FakeSource(mapOf("seed" to RadioPage(list, null))))
        assertEquals(listOf("official", "fan"), radio.take(2))
    }

    @Test
    fun stillImagesAreCheckedOnlyWhenPickedAndLeftOut() {
        val list = (1..20).map { video("v$it", "Artista $it - Música $it", "Artista $it") }
        val source = FakeSource(mapOf("seed" to RadioPage(list, null)), stills = setOf("v1", "v3"))
        val radio = MusicRadio(seed, source)
        assertEquals(listOf("v2", "v4"), radio.take(2))
        // Só os escolhidos são conferidos (três imagens cada), não a rádio inteira.
        assertEquals(listOf("v1", "v2", "v3", "v4"), source.checked)
    }

    @Test
    fun whenTheContinuationRepeatsTheRadioStartsAgainFromAClipOfTheFirstOne() {
        val first = (1..10).map { video("a$it", "Artista $it - Música $it", "Artista $it") }
        val repeated = RadioPage(first.take(6), "more2")
        val fromA1 = (1..10).map { video("b$it", "Banda $it - Canção $it", "Banda $it") }
        val source = FakeSource(
            radios = mapOf("seed" to RadioPage(first, "more1"), "a1" to RadioPage(fromA1, null)),
            pages = mapOf("more1" to repeated),
        )
        val radio = MusicRadio(seed, source)
        val played = radio.take(14)
        assertEquals(14, played.size)
        // A continuação só repetiu: a rádio recomeça do primeiro clipe que tocou, não do começo.
        assertEquals(listOf("radio:seed", "more:more1", "radio:a1"), source.asked.take(3))
        // Nada repetido.
        assertEquals(played.size, played.toSet().size)
    }

    @Test
    fun jumpingToAnUpcomingClipDropsTheOnesBeforeIt() = runBlocking {
        val list = (1..10).map { video("v$it", "Artista $it - Música $it", "Artista $it") }
        val radio = MusicRadio(seed, FakeSource(mapOf("seed" to RadioPage(list, null))))
        radio.prepare(4)
        assertEquals(listOf("v1", "v2", "v3", "v4"), radio.upcoming.map { it.id })
        assertTrue(radio.jumpTo(radio.upcoming[2]))
        assertEquals("v4", radio.next()?.id)
        assertFalse(radio.jumpTo(video("other", "Outro - Outra")))
    }

    @Test
    fun withoutNetworkTheRadioEnds() {
        val source = object : RadioSource {
            override suspend fun radio(videoId: String): RadioPage = error("offline")
            override suspend fun more(continuation: String): RadioPage = error("offline")
            override suspend fun isStill(videoId: String) = false
        }
        assertNull(runBlocking { MusicRadio(seed, source).next() })
    }

    @Test
    fun songKeysAndArtists() {
        assertEquals("gita", MusicRadio.songKey("Raul Seixas - Gita (Videoclipe Oficial)"))
        assertEquals("oceano", MusicRadio.songKey("Djavan – Oceano [HD]"))
        assertEquals("azul da cor do mar", MusicRadio.songKey("Azul da Cor do Mar"))
        assertEquals(setOf("djavan", "oceano"), MusicRadio.artists(video("x", "Djavan – Oceano (Clipe Oficial)", "DjavanOficial")))
        assertEquals(setOf("queen", "bohemian rhapsody"), MusicRadio.artists(video("x", "Queen – Bohemian Rhapsody", "Queen Official")))
        assertTrue(MusicRadio.isOfficial(video("x", "Cazuza - Exagerado", "Cazuza")))
        assertFalse(MusicRadio.isOfficial(video("x", "Cazuza - Exagerado", "Fã Clube")))
    }

    /** A resposta da rádio do YouTube Music, reduzida ao que o app lê (o formato de 2026-12-03). */
    @Test
    fun readsTheRadioOfYouTubeMusic() {
        val text = """
            {"contents":{"singleColumnMusicWatchNextResultsRenderer":{"tabbedRenderer":{"watchNextTabbedResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"musicQueueRenderer":{"content":{"playlistPanelRenderer":{
              "contents":[
                {"playlistPanelVideoRenderer":{"videoId":"45T6cK94GPQ","title":{"runs":[{"text":"Azul da Cor do Mar"}]},
                  "longBylineText":{"runs":[{"text":"Tim Maia","navigationEndpoint":{"browseEndpoint":{"browseId":"UCabc"}}},{"text":" • "},{"text":"22 mi de visualizações"}]},
                  "lengthText":{"runs":[{"text":"3:17"}]}}},
                {"automixPreviewVideoRenderer":{}},
                {"playlistPanelVideoRenderer":{"videoId":"OTFN-zCSLY4","title":{"runs":[{"text":"Maluco Beleza"}]},
                  "longBylineText":{"runs":[{"text":"Raul Seixas"}]},"lengthText":{"runs":[{"text":"1:02:05"}]}}}
              ],
              "continuations":[{"nextRadioContinuationData":{"continuation":"TOKEN1"}}]}}}}}}]}}}}}
        """
        val page = YouTubeMusicRadio.parse(text)
        assertEquals("TOKEN1", page.continuation)
        assertEquals(listOf("45T6cK94GPQ", "OTFN-zCSLY4"), page.videos.map { it.id })
        val first = page.videos[0]
        assertEquals("Tim Maia", first.channelName)
        assertEquals("UCabc", first.channelId)
        assertEquals("Tim Maia • 22 mi de visualizações", first.info)
        assertEquals(197_000L, first.durationMs)
        assertEquals(3_725_000L, page.videos[1].durationMs)
    }

    @Test
    fun stillImagesHaveFramesThatBarelyChange() {
        val cover = IntArray(120 * 90) { 100 }
        val coverAgain = IntArray(120 * 90) { if (it % 40 == 0) 160 else 101 }
        val clip = IntArray(120 * 90) { (it * 7) % 255 }
        assertTrue(YouTubeMusicRadio.difference(cover, coverAgain) < YouTubeMusicRadio.STILL_DIFF)
        assertTrue(YouTubeMusicRadio.difference(cover, clip) > YouTubeMusicRadio.STILL_DIFF)
        assertEquals(255, YouTubeMusicRadio.luma(0xFFFFFFFF.toInt()))
        assertEquals(0, YouTubeMusicRadio.luma(0xFF000000.toInt()))
    }

    @Test
    fun clipsFromTheHistory() {
        assertTrue(MusicRules.looksLikeClip(video("a", "Raul Seixas - Maluco Beleza (Videoclipe Oficial)")))
        assertTrue(MusicRules.looksLikeClip(video("b", "Any Song", "SomeArtistVEVO")))
        assertTrue(MusicRules.looksLikeClip(video("c", "Djavan - Eu Te Devoro | D Ao Vivo Maceió")))
        assertFalse(MusicRules.looksLikeClip(video("d", "Tim Maia – Ela Partiu (Official Audio)")))
        assertFalse(MusicRules.looksLikeClip(video("e", "The Egg - A Short Story")))
    }
}
