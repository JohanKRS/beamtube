package ytslim.ui.tv

import android.app.ActivityManager
import android.content.Context
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ytslim.ui.HomeTab

/**
 * Só para a aba vizinha mais provável, depois do download das miniaturas. Compartilha o cache
 * do Coil com o AsyncImage. Não segura bitmaps, não abre outra tela e nunca vai à rede.
 */
internal class TvTabPreview(private val context: Context) {
    private val lowRam = context.getSystemService(ActivityManager::class.java)?.let {
        it.isLowRamDevice || it.memoryClass <= 128
    } ?: true
    private val decoder = Mutex()

    suspend fun observe(which: HomeTab, urls: List<String>, current: Flow<Pair<HomeTab, Int>>) {
        current.collectLatest { (selected, width) ->
            if (nextToPrepare(selected) != which) return@collectLatest
            val count = previewCount(width, lowRam)
            if (count == 0) return@collectLatest
            // A aba que acabou de aparecer e os toques seguidos no controle têm preferência.
            delay(300)
            withContext(Dispatchers.IO) {
                val loader = SingletonImageLoader.get(context)
                for (url in urls.take(count)) {
                    if (url.isBlank()) continue
                    decoder.withLock {
                        loader.execute(
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(width, (width * 9 + 8) / 16)
                                .scale(Scale.FILL)
                                .precision(Precision.INEXACT)
                                .networkCachePolicy(CachePolicy.DISABLED)
                                .build(),
                        )
                    }
                }
            }
        }
    }
}

/** Só as vizinhas com miniaturas já baixadas por TabWarmup. */
internal fun nextToPrepare(tab: HomeTab): HomeTab? = when (tab) {
    HomeTab.SUBSCRIPTIONS -> HomeTab.RECOMMENDED
    HomeTab.RECOMMENDED, HomeTab.MUSIC -> HomeTab.EXPLORE
    HomeTab.EXPLORE -> HomeTab.RECOMMENDED
    HomeTab.PLAYLISTS -> HomeTab.HISTORY
    else -> null
}

/** Estimativa em RGBA para limitar o trabalho adiantado. Em 4K pode não caber nem uma. */
internal fun previewCount(width: Int, lowRam: Boolean): Int {
    if (width !in 1..2048) return 0
    val bytes = width * ((width * 9 + 8) / 16) * 4
    val budget = if (lowRam) 768 * 1024 else 2 * 1024 * 1024
    return minOf(if (lowRam) 2 else 4, budget / bytes)
}
