package ytslim.player

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.exoplayer.hls.HlsManifest
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageResult
import coil3.request.SuccessResult
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import ytslim.R
import ytslim.data.Storyboard

/**
 * O preview ao arrastar a barra numa live (pedido do Johan, 2026-12-11): a miniatura vem da folha do
 * trecho daquele ponto, e o tempo diz quanto ele está atrás do ao vivo.
 */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
class LivePreviewTest {
    @get:Rule val stream = pendingStream()

    private lateinit var activity: PlayerActivity
    private lateinit var playerView: PlayerView

    /** Os pedidos de folhas que chegaram ao carregador de imagens: o endereço e se podiam ir para os caches. */
    private val requested = mutableListOf<Pair<String, Boolean>>()

    // Uma hora de janela, 720 trechos de 5 s a partir do 2856341 (o fim da barra é o trecho 2857060).
    private val firstSq = 2_856_341L
    private val board = Storyboard(cols = 3, rows = 3, intervalMs = 0, live = true, frameWidth = 159, frameHeight = 90) {
        "https://i.ytimg.com/sb/x/storyboard_live_90_3x3_b1/M$it.jpg?rs=abc"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Toda folha chega na hora: 3 x 3 quadros de 159 x 90.
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).components {
                add(
                    Interceptor { chain ->
                        val request = chain.request
                        // Só as folhas do preview (a miniatura do vídeo, da tela de carregando, também passa aqui).
                        if ("/sb/" in request.data.toString()) requested += request.data.toString() to (request.memoryCachePolicy == CachePolicy.ENABLED)
                        SuccessResult(Bitmap.createBitmap(477, 270, Bitmap.Config.ARGB_8888).asImage(), request, DataSource.NETWORK) as ImageResult
                    },
                )
            }.build(),
        )
        activity = Robolectric.buildActivity(PlayerActivity::class.java, PlayerActivity.intent(context, "abc", "A live")).setup().get()
        playerView = activity.findViewById(R.id.player_view)
        playerView.player = LiveVideo(manifest())
        playerView.showController()
        settle()
        PlayerActivity::class.java.getDeclaredField("storyboard").apply { isAccessible = true }.set(activity, board)
    }

    @After
    fun tearDown() = SingletonImageLoader.reset()

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun manifest(): HlsManifest {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:5")
            appendLine("#EXT-X-MEDIA-SEQUENCE:$firstSq")
            for (i in 0 until 720) {
                appendLine("#EXTINF:5.0,")
                appendLine("https://rr1---sn-abc.googlevideo.com/videoplayback/id/x.1/itag/94/source/yt_live_broadcast/sq/${firstSq + i}/file/seg.ts")
            }
        }
        val uri = Uri.parse("https://manifest.googlevideo.com/api/manifest/hls_playlist/index.m3u8")
        val media = HlsPlaylistParser().parse(uri, text.byteInputStream()) as HlsMediaPlaylist
        val multivariant = HlsMultivariantPlaylist.createSingleVariantMultivariantPlaylist(uri.toString())
        return HlsManifest::class.java
            .getDeclaredConstructor(HlsMultivariantPlaylist::class.java, HlsMediaPlaylist::class.java)
            .apply { isAccessible = true }
            .newInstance(multivariant, media)
    }

    private fun scrubTo(positionMs: Long) {
        PlayerActivity::class.java.getDeclaredMethod("showPreview", Long::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .invoke(activity, positionMs)
        settle()
    }

    private fun previewFrame() = PlayerActivity::class.java.getDeclaredField("previewFrame").apply { isAccessible = true }.get(activity)

    private fun sheet(n: Long) = "https://i.ytimg.com/sb/x/storyboard_live_90_3x3_b1/M$n.jpg?rs=abc"

    @Test
    fun theThumbnailComesFromTheSheetOfThatSegment() {
        // Meia hora atrás do ao vivo: o trecho 2856701, na folha 317411 (2856701 = 317411 x 9 + 2).
        scrubTo(1_800_000)
        assertEquals(board.frameOfSegment(firstSq + 360), previewFrame())
        assertEquals(Storyboard.Frame(sheet = 317_411, col = 2, row = 0), previewFrame())
        assertEquals(View.VISIBLE, playerView.findViewById<ImageView>(R.id.player_preview_image).visibility)
        assertTrue(playerView.findViewById<ImageView>(R.id.player_preview_image).drawable != null)
        // A folha do ponto e a seguinte (a barra andou para a direita), com os caches.
        assertEquals(listOf(sheet(317_411) to true, sheet(317_412) to true), requested)
    }

    @Test
    fun theTimeSaysHowFarBehindTheLiveEdge() {
        scrubTo(1_800_000)
        assertEquals("−30:00", playerView.findViewById<TextView>(R.id.player_preview_time).text.toString())
        scrubTo(3_595_000)
        assertEquals("−00:05", playerView.findViewById<TextView>(R.id.player_preview_time).text.toString())
    }

    @Test
    fun goingBackLoadsThePreviousSheet() {
        scrubTo(1_800_000)
        requested.clear()
        // 2 minutos antes: trecho 2856677, folha 317408; a barra andou para a esquerda.
        scrubTo(1_680_000)
        assertEquals(listOf(sheet(317_408) to true, sheet(317_407) to true), requested)
    }

    @Test
    fun theSheetAtTheLiveEdgeIsAskedAgainLaterWithNewFrames() {
        // O último trecho (2857060, folha 317451): a folha ainda cresce, sem os caches.
        scrubTo(3_599_000)
        assertEquals(listOf(sheet(317_451) to false), requested)
        requested.clear()
        // Logo depois ela não é pedida de novo; só a anterior (a barra andou para a esquerda), que também cresce.
        scrubTo(3_598_000)
        assertEquals(listOf(sheet(317_450) to false), requested)
        requested.clear()
        // 15 s depois ela é pedida de novo.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(16))
        scrubTo(3_599_000)
        assertEquals(listOf(sheet(317_451) to false), requested)
    }

    /** Uma live de uma hora de janela, tocando perto do ao vivo, com o manifest HLS do YouTube. */
    private class LiveVideo(private val manifest: HlsManifest) : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_SET_VIDEO_SURFACE).build())
            .setPlaylist(
                listOf(
                    MediaItemData.Builder("live")
                        .setDurationUs(3_600_000_000)
                        .setIsSeekable(true)
                        .setIsDynamic(true)
                        .setManifest(manifest)
                        .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(10_000).build())
                        .setWindowStartTimeMs(System.currentTimeMillis() - 3_600_000)
                        .setElapsedRealtimeEpochOffsetMs(0)
                        .build(),
                ),
            )
            .setContentPositionMs(3_590_000)
            .setPlaybackState(Player.STATE_READY)
            .build()
    }
}
