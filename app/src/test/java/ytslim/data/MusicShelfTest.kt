package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O histórico da aba Music (pedido do Johan, 2026-12-11): "os últimos 40 ou 50, o que couber
 * fechando uma linha completa", juntando o que a rádio tocou neste aparelho com o Histórico da conta.
 */
class MusicShelfTest {
    private fun video(id: String, title: String, channel: String = "Canal", channelId: String? = "UC$channel", seconds: Int = 220) = Video(
        id = id, title = title, channelName = channel, channelId = channelId, thumbnailUrl = null, info = null,
        published = null, durationMs = seconds * 1000L, isLive = false, isUpcoming = false, isShorts = false,
        percentWatched = 0, playlistId = null, playlistIndex = 0,
    )

    private fun play(video: Video, atMs: Long) = MusicHistory.Play(video, atMs)

    private fun ids(videos: List<Video>) = videos.map { it.id }

    @Test
    fun whatTheRadioPlayedComesInEvenWithoutAClipTitle() {
        // "Tim Maia - Azul da Cor do Mar" não diz "clipe": antes, só o título decidia, e quase nada entrava.
        val tim = video("tim", "Tim Maia - Azul da Cor do Mar", channel = "Tim Maia")
        val shelf = MusicShelf.merge(listOf(play(tim, 1_000)), account = emptyList(), ContentFilters())
        assertEquals(listOf("tim"), ids(shelf))
    }

    @Test
    fun theAccountOrderWinsAndTheRadioOnlyOnesGoByTheirTime() {
        val a = video("a", "Banda A - Canção (Official Video)", channel = "Banda A")
        val b = video("b", "Artista B - Outra", channel = "Artista B")
        val c = video("c", "Artista C - Terceira", channel = "Artista C")
        val talk = video("talk", "Como funciona um motor", channel = "Ciência")
        // A rádio tocou b (t=300) e c (t=100); c ainda não apareceu no Histórico da conta.
        val plays = listOf(play(b, 300), play(c, 100))
        val account = listOf(a, talk, b)
        val shelf = MusicShelf.merge(plays, account, ContentFilters())
        // a está acima de b na conta (visto depois, talvez em outro aparelho); o vídeo de ciência fica fora.
        assertEquals(listOf("a", "b", "c"), ids(shelf))
    }

    @Test
    fun aRadioClipMissingFromTheAccountGoesBetweenTheRightOnes() {
        val newer = video("new", "X - Um", channel = "X")
        val older = video("old", "Y - Dois", channel = "Y")
        val middle = video("mid", "Z - Três", channel = "Z")
        val plays = listOf(play(newer, 900), play(middle, 500), play(older, 100))
        // O Histórico (pausado um tempo) tem só o mais novo e o mais velho.
        val shelf = MusicShelf.merge(plays, listOf(newer, older), ContentFilters())
        assertEquals(listOf("new", "mid", "old"), ids(shelf))
    }

    @Test
    fun aChannelWithClipsBringsItsOtherClips() {
        val radio = video("r", "Djavan - Flor de Lis", channel = "Djavan")
        val sameChannel = video("s", "Oceano", channel = "Djavan")
        val artist = video("o", "Coldplay - Yellow (Official Video)", channel = "Coldplay")
        val artistOther = video("p", "Fix You", channel = "Coldplay")
        val shelf = MusicShelf.merge(listOf(play(radio, 10)), listOf(sameChannel, artistOther, artist), ContentFilters())
        assertEquals(listOf("s", "p", "o", "r"), ids(shelf))
    }

    @Test
    fun podcastCutsWithTheChannelInTheTitleStayOut() {
        // "Fulano - Cortes do Flow" tem a forma de "Artista - Música" no canal do "artista".
        val cut = video("cut", "FULANO FALA DE X - Cortes do Flow", channel = "Cortes do Flow")
        val live = video("live", "Fulano AO VIVO no estúdio - Cortes do Flow", channel = "Cortes do Flow")
        val other = video("other", "Outro assunto - Cortes do Flow", channel = "Cortes do Flow")
        val shelf = MusicShelf.merge(emptyList(), listOf(cut, live, other), ContentFilters())
        // O "ao vivo" entra pelo título (como antes), mas não puxa o canal inteiro.
        assertEquals(listOf("live"), ids(shelf))
    }

    @Test
    fun audioLyricsAndBlockedChannelsStayOut() {
        val audio = video("au", "Banda - Música (Official Audio)", channel = "Banda")
        val lyric = video("ly", "Banda - Música (Lyrics)", channel = "Banda")
        val long = video("lo", "Banda - Show completo (Ao Vivo)", channel = "Banda", seconds = 3600)
        val blocked = video("bl", "Outra - Clipe (Official Video)", channel = "Bloqueada")
        val ok = video("ok", "Banda - Música (Official Video)", channel = "Banda")
        val filters = ContentFilters(blocked = listOf(BlockedChannel("UCBloqueada", "Bloqueada")))
        val shelf = MusicShelf.merge(emptyList(), listOf(audio, lyric, long, blocked, ok), filters)
        assertEquals(listOf("ok"), ids(shelf))
    }

    @Test
    fun upToTheLimitAndNoRepeats() {
        val plays = (1..80).map { play(video("v$it", "Artista $it - Música", channel = "Artista $it"), atMs = 1_000L - it) }
        val account = plays.take(10).map { it.video } + plays.take(10).map { it.video }
        val shelf = MusicShelf.merge(plays, account, ContentFilters())
        assertEquals(MusicShelf.LIMIT, shelf.size)
        assertEquals(shelf.size, shelf.map { it.id }.toSet().size)
        assertEquals("v1", shelf.first().id)
    }

    @Test
    fun fullRowsForEachDevice() {
        val fifty = (1..50).toList()
        assertEquals(48, MusicShelf.fullRows(fifty, columns = 4).size) // TV e tablet deitado
        assertEquals(48, MusicShelf.fullRows(fifty, columns = 3).size) // tablet em pé, celular deitado
        assertEquals(50, MusicShelf.fullRows(fifty, columns = 1).size) // celular em pé
        assertEquals(50, MusicShelf.fullRows(fifty, columns = 5).size) // tablet grande deitado
        assertEquals(48, MusicShelf.fullRows(fifty, columns = 6).size)
        // Antes da grade medir, até o limite.
        assertEquals(50, MusicShelf.fullRows((1..70).toList(), columns = 0).size)
    }

    @Test
    fun fewerClipsStillEndOnAFullRow() {
        assertEquals(28, MusicShelf.fullRows((1..30).toList(), columns = 4).size)
        assertEquals(listOf(1, 2, 3, 4), MusicShelf.fullRows((1..6).toList(), columns = 4))
        // Menos que uma linha: aparecem todos.
        assertEquals(3, MusicShelf.fullRows((1..3).toList(), columns = 4).size)
    }

    @Test
    fun theNewClipWordsCount() {
        assertTrue(MusicRules.looksLikeClip(video("1", "Artist - Song (Official HD Video)")))
        assertTrue(MusicRules.looksLikeClip(video("2", "Artista - Canción (Clip Oficial)")))
        assertFalse(MusicRules.looksLikeClip(video("3", "Artist - Song (Official Trailer)")))
    }
}
