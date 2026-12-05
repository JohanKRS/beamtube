package ytslim.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import coil3.SingletonImageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.toBitmap
import ytslim.R
import ytslim.data.Video
import ytslim.ui.formatDuration
import ytslim.ui.spacedDotsForViews

/**
 * A fileira "Up next" do player da TV (1.0.21, pedido do Johan, 2026-12-02; o que entra nela:
 * [ytslim.data.ShelfVideos]). Fica no fim da ilha dos controles, embaixo dos botões.
 *
 * Com os controles abertos aparece só o começo dela ([peek]: o nome e a beirada das miniaturas), no
 * lugar da margem de baixo; o resto fica para fora da tela. Descer da linha dos botões a abre
 * ([enter]): ela sobe inteira, com os títulos, e o foco anda pelos cards. O [PlayerActivity] cuida
 * das teclas, de esconder os botões e do tempo para tudo sumir.
 *
 * São Views, como o resto dos controles, e não o Compose da tela do fim: a fileira aparece com o
 * vídeo tocando, e subir o Compose ali custaria quadros numa TV fraca.
 *
 * A lista é longa ([ytslim.data.ShelfVideos.MAX]; pedido do Johan: "ir carregando mais e mais
 * vídeos", "com lazy load"), mas só existem os cards em volta do foco ([mountAround]): andando, os
 * da frente são montados e os que ficaram para trás saem, com a miniatura e o pedido dela. Cada
 * card tem o lugar fixo na faixa (a margem esquerda), então montar e desmontar não mexe nos outros,
 * e a fileira pesa o mesmo com 18 vídeos ou com 120.
 */
internal class PlayerShelf(private val context: Context) {
    private val res = context.resources
    private val side = res.getDimensionPixelSize(R.dimen.player_bar_side)
    private val cardWidth = res.getDimensionPixelSize(R.dimen.player_shelf_card_width)
    private val cardHeight = res.getDimensionPixelSize(R.dimen.player_shelf_card_height)
    private val gap = res.getDimensionPixelSize(R.dimen.player_shelf_gap)

    /** A altura com os controles abertos, e a da fileira inteira. */
    val peek = res.getDimensionPixelSize(R.dimen.player_shelf_peek)
    val full = res.getDimensionPixelSize(R.dimen.player_shelf_height)

    private val semibold = ResourcesCompat.getFont(context, R.font.outfit_semibold)
    private val medium = ResourcesCompat.getFont(context, R.font.outfit_medium)

    private class Card(val video: Video, val root: View, val image: ImageView) {
        var request: Disposable? = null
        var asked = false
    }

    private var videos: List<Video> = emptyList()

    /** Os cards montados, pela posição na lista. */
    private val cards = HashMap<Int, Card>()

    /** Miniaturas postas à mão ([setThumbnail]). */
    private val fixed = HashMap<Int, Bitmap>()

    /** A faixa com os cards, da largura da lista inteira; anda de lado com o foco ([scrollTo]). */
    private val strip = FrameLayout(context).apply { clipChildren = false }

    private val label = TextView(context).apply {
        setText(R.string.end_title)
        setTextColor(ContextCompat.getColor(context, R.color.player_text_secondary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = semibold
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 1
    }

    /** A fileira, da largura da tela. Mais alta que [view] enquanto só o começo aparece: o resto sai por baixo. */
    private val content = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        visibility = View.INVISIBLE
        addView(
            label,
            LinearLayout.LayoutParams(WRAP_CONTENT, dp(18)).apply {
                leftMargin = side
                topMargin = dp(4)
                bottomMargin = dp(6)
            },
        )
        addView(
            FrameLayout(context).apply {
                clipChildren = false
                addView(strip, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
    }

    /**
     * O que entra na ilha: da altura de [peek] ou de [full]. O lugar fica reservado mesmo sem vídeos
     * (vazio), para os controles não mudarem de altura quando eles chegam.
     */
    val view = FrameLayout(context).apply {
        clipChildren = false
        addView(content, FrameLayout.LayoutParams(MATCH_PARENT, full))
    }

    /** O card com o foco (ou o que o terá ao abrir). */
    var index = 0
        private set

    /** A fileira está aberta, com o foco nela. */
    var open = false
        private set

    /** Os cards pegam o foco também no modo de toque (só nos testes: o Robolectric fica nele). */
    var focusInTouchMode = false

    /** Há vídeos para mostrar. */
    val available: Boolean get() = videos.isNotEmpty()

    val current: Video? get() = videos.getOrNull(index)

    /** Quantos cards existem agora (os em volta do foco, e não a lista inteira). */
    val mounted: Int get() = cards.size

    /**
     * Põe a fileira no fim da ilha, de borda a borda da tela: a ilha tem margens dos lados, e sem
     * o clipToPadding desligado ela cortava os cards nessas margens (achado do Johan na primeira
     * foto, 2026-12-02). Assim os cards saem pela borda direita e, andando, pela esquerda.
     */
    fun attach(island: LinearLayout) {
        island.clipToPadding = false
        island.addView(
            view,
            LinearLayout.LayoutParams(MATCH_PARENT, peek).apply {
                leftMargin = -island.paddingLeft
                rightMargin = -island.paddingRight
            },
        )
    }

    /** Os vídeos da fileira, fechada e no começo. Vazio = sem fileira. */
    fun show(videos: List<Video>) {
        clear()
        if (videos.isEmpty()) return
        this.videos = videos
        strip.layoutParams = strip.layoutParams.apply { width = 2 * side + videos.size * cardWidth + (videos.size - 1) * gap }
        mountAround(0)
        content.visibility = View.VISIBLE
        if (view.isLaidOut) {
            content.alpha = 0f
            content.animate().alpha(1f).setDuration(FADE_MS).start()
        }
        loadAround(0)
    }

    /** Sem fileira (o vídeo mudou). */
    fun clear() {
        cards.values.forEach { it.request?.dispose() }
        cards.clear()
        fixed.clear()
        videos = emptyList()
        strip.animate().cancel()
        strip.removeAllViews()
        strip.translationX = 0f
        index = 0
        open = false
        setHeight(peek)
        content.animate().cancel()
        content.alpha = 1f
        content.visibility = View.INVISIBLE
    }

    /** Abre a fileira com o foco no card de antes (o primeiro, da primeira vez). false sem vídeos. */
    fun enter(): Boolean {
        if (index !in videos.indices) return false
        open = true
        setHeight(full)
        mountAround(index)
        cards.values.forEach { focusable(it, true) }
        scrollTo(index, animate = false)
        cards[index]?.root?.requestFocus()
        return true
    }

    /** Fecha a fileira: volta a aparecer só o começo. Os cards não pegam o foco fechados. */
    fun leave() {
        if (!open) return
        open = false
        cards.values.forEach { focusable(it, false) }
        setHeight(peek)
    }

    /** Anda [delta] cards. false nas pontas. */
    fun move(delta: Int): Boolean {
        val to = (index + delta).coerceIn(0, videos.lastIndex)
        if (to == index || !open) return false
        index = to
        // O card que tinha o foco fica montado (está a um passo); só saem os que ficaram longe.
        mountAround(to)
        cards[to]?.root?.requestFocus()
        scrollTo(to, animate = true)
        loadAround(to)
        return true
    }

    /** Uma miniatura já baixada, no lugar da do YouTube (para as fotos de tela, sem rede). */
    fun setThumbnail(at: Int, bitmap: Bitmap) {
        if (at !in videos.indices) return
        fixed[at] = bitmap
        cards[at]?.let {
            it.asked = true
            it.image.setImageBitmap(bitmap)
        }
    }

    /**
     * Deixa montados os cards de [BEHIND] antes de [at] até [AHEAD] depois (os que aparecem na tela
     * e os que entram nela nos próximos toques), e desmonta os que ficaram a mais de [KEEP] disso:
     * a folga evita montar e desmontar o mesmo card num vai e vem.
     */
    private fun mountAround(at: Int) {
        for (i in (at - BEHIND).coerceAtLeast(0)..(at + AHEAD).coerceAtMost(videos.lastIndex)) {
            if (cards.containsKey(i)) continue
            val card = card(videos[i])
            focusable(card, open)
            fixed[i]?.let {
                card.asked = true
                card.image.setImageBitmap(it)
            }
            cards[i] = card
            strip.addView(card.root, FrameLayout.LayoutParams(cardWidth, WRAP_CONTENT).apply { leftMargin = side + i * (cardWidth + gap) })
        }
        val far = cards.keys.filter { it < at - BEHIND - KEEP || it > at + AHEAD + KEEP }
        for (i in far) {
            val card = cards.remove(i) ?: continue
            card.request?.dispose()
            strip.removeView(card.root)
        }
    }

    /** O foco só entra nos cards com a fileira aberta ([enter]): fechada, as setas não caem nela. */
    private fun focusable(card: Card, on: Boolean) {
        card.root.isFocusable = on
        if (focusInTouchMode) card.root.isFocusableInTouchMode = on
    }

    private fun setHeight(height: Int) {
        val params = view.layoutParams ?: return
        if (params.height == height) return
        view.layoutParams = params.apply { this.height = height }
    }

    /** O card [at] encostado na margem esquerda, sem deixar vazio depois do último. */
    private fun scrollTo(at: Int, animate: Boolean) {
        val viewport = view.width.takeIf { it > 0 } ?: res.displayMetrics.widthPixels
        val width = strip.layoutParams?.width ?: 0
        val target = -(at * (cardWidth + gap)).coerceAtMost((width - viewport).coerceAtLeast(0)).toFloat()
        strip.animate().cancel()
        if (animate && view.isLaidOut) strip.animate().translationX(target).setDuration(SCROLL_MS).start() else strip.translationX = target
    }

    /** Pede as miniaturas dos cards à vista a partir de [at] e de um de cada lado. */
    private fun loadAround(at: Int) {
        for (i in (at - 1).coerceAtLeast(0)..(at + ON_SCREEN).coerceAtMost(videos.lastIndex)) cards[i]?.let(::load)
    }

    private fun load(card: Card) {
        if (card.asked) return
        card.asked = true
        val url = card.video.thumbnailUrl?.takeIf { it.isNotBlank() } ?: return
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(cardWidth, cardHeight)
            .target(
                onError = { card.asked = false },
                onSuccess = { image -> card.image.setImageBitmap(image.toBitmap()) },
            )
            .build()
        card.request = SingletonImageLoader.get(context).enqueue(request)
    }

    private fun card(video: Video): Card {
        val image = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val thumb = FrameLayout(context).apply {
            setBackgroundResource(R.drawable.player_shelf_thumb_bg)
            clipToOutline = true
            foreground = ContextCompat.getDrawable(context, R.drawable.player_shelf_focus)
            isDuplicateParentStateEnabled = true
            addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            if (video.durationMs > 0) {
                val badge = TextView(context).apply {
                    text = formatDuration(video.durationMs)
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    typeface = semibold
                    fontFeatureSettings = "tnum"
                    setBackgroundResource(R.drawable.player_shelf_badge_bg)
                    setPadding(dp(4), dp(1), dp(4), dp(1))
                }
                addView(
                    badge,
                    FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
                        rightMargin = dp(5)
                        bottomMargin = dp(5)
                    },
                )
            }
        }
        // O canal vem logo embaixo do título, de uma linha ou de duas, como nos cards das listas
        // (pedido do Johan, 2026-12-02: a segunda linha vazia deixava um buraco antes do canal).
        val title = TextView(context).apply {
            text = video.title
            setTextColor(ContextCompat.getColor(context, R.color.player_icon))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = semibold
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val channel = TextView(context).apply {
            text = spacedDotsForViews(video.channelName?.takeIf { it.isNotBlank() } ?: video.info?.takeIf { it.isNotBlank() }?.let(ytslim.data.ViewCount::numberOnly) ?: "")
            setTextColor(ContextCompat.getColor(context, R.color.player_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = medium
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            contentDescription = video.title
            isFocusable = false
            addView(thumb, LinearLayout.LayoutParams(MATCH_PARENT, cardHeight))
            addView(title, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) })
            addView(channel, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) })
        }
        return Card(video, root, image)
    }

    private fun dp(value: Int): Int = (value * res.displayMetrics.density).toInt()

    private companion object {
        /** Cards inteiros à vista na TV, mais o que aparece pela metade. */
        const val ON_SCREEN = 6

        /** Quantos cards ficam montados atrás e à frente do foco, e a folga antes de desmontar. */
        const val BEHIND = 3
        const val AHEAD = 10
        const val KEEP = 3
        const val SCROLL_MS = 140L
        const val FADE_MS = 150L
    }
}
