package ytslim.ui.tv

import android.graphics.Bitmap
import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ytslim.data.Video
import ytslim.ui.ListEdits
import ytslim.ui.VideoListContent

/** O trabalho antecipado pode esperar. Os cartões visíveis precisam das suas imagens durante a prévia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
@OptIn(DelicateCoilApi::class)
class TvPlaylistThumbnailsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun key(code: Int, count: Int = 1) {
        compose.runOnUiThread {
            repeat(count) {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
        }
        compose.waitForIdle()
    }

    // A composição e o ciclo de vida do Android usam relógios de teste diferentes.
    private fun allowPrefetch() {
        compose.mainClock.advanceTimeBy(600)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
    }

    private fun waitFor(condition: () -> Boolean) {
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            condition()
        }
    }

    @Test
    fun pickingCancelsTheQueueButKeepsVisibleImagesAndDroppingResumesIt() {
        val visible = ConcurrentHashMap.newKeySet<String>()
        val active = AtomicInteger()
        val started = CopyOnWriteArrayList<Pair<Int, Boolean>>()
        val image = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).asImage()
        val loader = ImageLoader.Builder(compose.activity.applicationContext).components {
            add(
                Interceptor { chain ->
                    val request = chain.request
                    if (request.memoryCachePolicy == CachePolicy.DISABLED) {
                        val id = request.data.toString().substringAfterLast('/').toInt()
                        started += id to (Looper.myLooper() == Looper.getMainLooper())
                        active.incrementAndGet()
                        try { awaitCancellation() } finally { active.decrementAndGet() }
                    }
                    visible.add(request.data.toString())
                    SuccessResult(image, request, DataSource.MEMORY) as ImageResult
                },
            )
        }.build()
        val source = (1..120).map { n ->
            Video("id$n", "Video $n", "Channel", "c", "file:///preview/$n", null, null, 120_000,
                false, false, false, 0, "p", n)
        }
        var videos by mutableStateOf(source)
        var attached by mutableStateOf(true)
        val order = TvPlaylistOrder { move -> videos = ListEdits.moved(videos, move.from, move.to) }
        SingletonImageLoader.setUnsafe(loader)
        try {
            compose.setContent {
                TvUi.Theme {
                    if (attached) TvUi.VideoGrid(
                        VideoListContent(videos, false, false), "", {}, { error("opened") }, null,
                        takeFocus = true, onFocusTaken = {}, showSaved = false, order = order,
                    )
                }
            }
            allowPrefetch()
            waitFor { active.get() == 4 }
            assertEquals((13..16).map { it to false }, started.toList())
            assertTrue("file:///preview/49" !in visible)

            key(KeyEvent.KEYCODE_DPAD_CENTER)
            waitFor { active.get() == 0 }
            key(KeyEvent.KEYCODE_DPAD_DOWN, 12)
            compose.onNodeWithContentDescription("Video 1").assertIsSelected().assertIsFocused()
            allowPrefetch()
            waitFor { "file:///preview/49" in visible }
            assertEquals((13..16).map { it to false }, started.toList())
            assertEquals(0, active.get())

            key(KeyEvent.KEYCODE_DPAD_CENTER)
            allowPrefetch()
            waitFor { active.get() == 4 }
            assertEquals(((13..16) + (57..60)).map { it to false }, started.toList())
            assertEquals("id1", videos[48].id)
        } finally {
            try {
                compose.runOnIdle { attached = false }
                compose.waitForIdle()
                waitFor { active.get() == 0 }
            } finally {
                loader.shutdown()
                SingletonImageLoader.reset()
            }
        }
    }
}
