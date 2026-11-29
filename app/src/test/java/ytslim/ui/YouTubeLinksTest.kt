package ytslim.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ytslim.ui.YouTubeLinks.State

class YouTubeLinksTest {
    private val hosts = listOf("youtu.be", "m.youtube.com", "youtube.com", "www.youtube.com", "music.youtube.com")

    @Test
    fun nothingChosenIsOff() {
        // O celular do Johan em 2026-11-29: os cinco endereços desmarcados.
        val status = YouTubeLinks.status(allowed = true, hosts = hosts.associateWith { false })
        assertEquals(State.OFF, status.state)
        assertEquals(listOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be"), status.missing)
    }

    @Test
    fun everythingButMusicIsOn() {
        // O YouTube Music é dono do music.youtube.com: ficar sem ele não tira o "On".
        val status = YouTubeLinks.status(allowed = true, hosts = hosts.associateWith { it != "music.youtube.com" })
        assertEquals(State.ON, status.state)
        assertEquals(emptyList<String>(), status.missing)
    }

    @Test
    fun someChosenListsTheRest() {
        val status = YouTubeLinks.status(allowed = true, hosts = hosts.associateWith { it == "youtube.com" || it == "www.youtube.com" })
        assertEquals(State.SOME, status.state)
        assertEquals(listOf("m.youtube.com", "youtu.be"), status.missing)
    }

    @Test
    fun supportedLinksOffIsOff() {
        // "Abrir links compatíveis" desligado: os endereços marcados não valem.
        val status = YouTubeLinks.status(allowed = false, hosts = hosts.associateWith { true })
        assertEquals(State.OFF, status.state)
    }

    @Test
    fun noHostsIsOff() {
        assertEquals(State.OFF, YouTubeLinks.status(allowed = true, hosts = emptyMap()).state)
    }

    @Test
    fun onlyMusicStillCounts() {
        val status = YouTubeLinks.status(allowed = true, hosts = mapOf("music.youtube.com" to true))
        assertEquals(State.ON, status.state)
    }
}
