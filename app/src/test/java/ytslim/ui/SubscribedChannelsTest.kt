package ytslim.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ytslim.data.Channel

class SubscribedChannelsTest {
    private fun channel(name: String) = Channel("UC$name", name, null, null)

    @Test
    fun channelsComeInAlphabeticalOrderIgnoringCaseAndAccents() {
        val names = listOf("veritasium", "Ármin", "3Blue1Brown", "Ben Eater", "Álvaro", "CGP Grey", "Numberphile")
        assertEquals(
            listOf("3Blue1Brown", "Álvaro", "Ármin", "Ben Eater", "CGP Grey", "Numberphile", "veritasium"),
            sortedChannels(names.map(::channel)).map { it.title },
        )
    }

    @Test
    fun theChannelPhotoIsAskedInTheSizeOfTheTile() {
        assertEquals(
            "https://yt3.ggpht.com/abc=s176-c-k-c0x00ffffff-no-rj",
            channelPhoto("https://yt3.ggpht.com/abc=s88-c-k-c0x00ffffff-no-rj", 176),
        )
        assertEquals("https://yt3.ggpht.com/abc=s176", channelPhoto("https://yt3.ggpht.com/abc=s88", 176))
        // Uma foto sem o tamanho no endereço fica como veio.
        assertEquals("https://example.com/photo.jpg", channelPhoto("https://example.com/photo.jpg", 176))
    }
}
