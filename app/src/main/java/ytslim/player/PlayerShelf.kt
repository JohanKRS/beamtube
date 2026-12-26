package ytslim.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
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

/** A intenção de navegar pelo player, sem trabalho ao só ajustar o volume ou pausar a mídia. */
internal fun KeyEvent.requestsShelf(): Boolean = action == KeyEvent.ACTION_DOWN && repeatCount == 0 && when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> true
    else -> false
}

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
    private val stride = cardWidth + gap
    private var targetOffset = 0

    /** A altura com os controles abertos, e a da fileira inteira. */
    val peek = res.getDimensionPixelSize(R.dimen.player_shelf_peek)
    val full = res.getDimensionPixelSize(R.dimen.player_shelf_height)

    private val semibold = ResourcesCompat.getFont(context, R.font.outfit_semibold)
    private val medium = ResourcesCompat.getFont(context, R.font.outfit_medium)
    private val titleColor = ContextCompat.getColor(context, R.color.player_icon)
    private val secondaryColor = ContextCompat.getColor(context, R.color.player_text_secondary)
    private val badgePadH = dp(4)
    private val badgePadV = dp(1)
    private val badgeMargin = dp(5)
    private val titleTop = dp(6)
    private val channelTop = dp(2)

    private class Card(
        var video: Video,
        val root: View,
        val image: ImageView,
        val badge: TextView,
        val title: TextView,
        val channel: TextView,
    ) {
        var request: Disposable? = null
        var asked = false
    }

    private var videos: List<Video> = emptyList()

    /** Os cards montados, pela posição na lista. */
    private val cards = HashMap<Int, Card>()

    /** Pool de views recicladas para evitar inflar/descartar 6 Views por card ao rolar. */
    private val pool = ArrayDeque<Card>()

    /** Miniaturas postas à mão ([setThumbnail]). */
    private val fixed = HashMap<Int, Bitmap>()

    /** A faixa com os cards, da largura da lista inteira; anda de lado com o foco ([scrollTo]). */
    private val strip = FrameLayout(context).apply { clipChildren = false }

    private val label = TextView(context).apply {
        setText(R.string.end_title)
        setTextColor(secondaryColor)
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
                addView(strip, FrameLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
            },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f),
        )
    }

    /**
     * O que entra na ilha: da altura de [peek] ou de [full]. O lugar fica reservado mesmo sem vídeos
     * (vazio), para os controles não mudarem de altura quando eles chegam.
     */
    val view = FrameLayout(context).apply {
        clipChildren = false
        addView(content, FrameLayout.LayoutParams(MATCH_PARENT, full))
        addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (available && right - left != oldRight - oldLeft) updateWindow(animate = false)
        }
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

    /** Quantas vezes novos Views de card foram alocados (para conferência de reciclagem nos testes). */
    internal var createdCards = 0
        private set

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
        updateWindow(animate = false)
        content.visibility = View.VISIBLE
        if (view.isLaidOut) {
            content.alpha = 0f
            content.animate().alpha(1f).setDuration(FADE_MS).start()
        }
    }

    /** Sem fileira (o vídeo mudou). */
    fun clear() {
        strip.animate().cancel()
        strip.removeAllViews()
        cards.values.forEach(::recycle)
        cards.clear()
        fixed.clear()
        videos = emptyList()
        strip.translationX = 0f
        targetOffset = 0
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
        updateWindow(animate = false)
        cards.values.forEach { focusable(it, true) }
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
        if (!open || videos.isEmpty()) return false
        val to = (index + delta).coerceIn(0, videos.lastIndex)
        if (to == index) return false
        index = to
        updateWindow(animate = true)
        cards[to]?.root?.requestFocus()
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
     * Fechada, só monta e pede as miniaturas que aparecem na tela. Aberta, adianta dois
     * passos nos dois sentidos. A janela acompanha a faixa, inclusive perto do último vídeo:
     * ali o foco anda sem deslocá-la, e os cards à esquerda continuam à vista.
     */
    private fun updateWindow(animate: Boolean) {
        val viewport = view.width.takeIf { it > 0 } ?: res.displayMetrics.widthPixels
        val end = (strip.layoutParams.width - viewport).coerceAtLeast(0)
        val offset = (index * stride).coerceAtMost(end)
        if (animate && offset == targetOffset) return
        targetOffset = offset
        val extra = if (open) PRELOAD else 0
        val from = ((offset - side + gap) / stride - extra).coerceIn(0, index)
        val to = ((offset + viewport - side - 1) / stride + extra).coerceIn(index, videos.lastIndex)
        mountAround(from, to)
        scrollTo(offset, animate)
        for (i in from..to) cards[i]?.let(::load)
    }

    /** Uma folga de [KEEP] evita recriar cards no vai e vem. Recicla antes de montar o que falta. */
    private fun mountAround(from: Int, to: Int) {
        val minKeep = from - KEEP
        val maxKeep = to + KEEP
        val it = cards.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (entry.key < minKeep || entry.key > maxKeep) {
                val card = entry.value
                it.remove()
                strip.removeView(card.root)
                recycle(card)
            }
        }
        for (i in from..to) {
            if (cards.containsKey(i)) continue
            val video = videos[i]
            val card = pool.removeLastOrNull()?.also { bind(it, video) } ?: createCard(video)
            focusable(card, open)
            fixed[i]?.let {
                card.asked = true
                card.image.setImageBitmap(it)
            }
            cards[i] = card
            val left = side + i * stride
            val params = (card.root.layoutParams as? FrameLayout.LayoutParams)?.apply {
                width = cardWidth
                height = WRAP_CONTENT
                leftMargin = left
            } ?: FrameLayout.LayoutParams(cardWidth, WRAP_CONTENT).apply { leftMargin = left }
            strip.addView(card.root, params)
        }
    }

    private fun recycle(card: Card) {
        card.request?.dispose()
        card.request = null
        card.asked = false
        card.image.setImageDrawable(null)
        card.root.isFocusable = false
        if (focusInTouchMode) card.root.isFocusableInTouchMode = false
        if (pool.size < MAX_POOL) pool.addLast(card)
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

    /** Com a seta segurada, a animação nunca fica mais de um passo atrás do foco. */
    private fun scrollTo(offset: Int, animate: Boolean) {
        val target = -offset.toFloat()
        strip.animate().cancel()
        if (!animate || !view.isLaidOut || strip.translationX == target) {
            strip.translationX = target
            return
        }
        strip.translationX = strip.translationX.coerceIn(target - stride, target + stride)
        strip.animate().translationX(target).setDuration(SCROLL_MS).start()
    }

    private fun load(card: Card) {
        if (card.asked) return
        card.asked = true
        val video = card.video
        val url = video.thumbnailUrl?.takeIf { it.isNotBlank() } ?: return
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(cardWidth, cardHeight)
            .target(
                onError = { if (card.video === video) card.asked = false },
                onSuccess = { image -> if (card.video === video) card.image.setImageBitmap(image.toBitmap()) },
            )
            .build()
        card.request = SingletonImageLoader.get(context).enqueue(request)
    }

    private fun createCard(video: Video): Card {
        createdCards++
        val image = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val badge = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = semibold
            fontFeatureSettings = "tnum"
            setBackgroundResource(R.drawable.player_shelf_badge_bg)
            setPadding(badgePadH, badgePadV, badgePadH, badgePadV)
        }
        val thumb = FrameLayout(context).apply {
            setBackgroundResource(R.drawable.player_shelf_thumb_bg)
            clipToOutline = true
            foreground = ContextCompat.getDrawable(context, R.drawable.player_shelf_focus)
            isDuplicateParentStateEnabled = true
            addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(
                badge,
                FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
                    rightMargin = badgeMargin
                    bottomMargin = badgeMargin
                },
            )
        }
        // O canal vem logo embaixo do título, de uma linha ou de duas, como nos cards das listas
        // (pedido do Johan, 2026-12-02: a segunda linha vazia deixava um buraco antes do canal).
        val title = TextView(context).apply {
            setTextColor(titleColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = semibold
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val channel = TextView(context).apply {
            setTextColor(secondaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = medium
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            isFocusable = false
            addView(thumb, LinearLayout.LayoutParams(MATCH_PARENT, cardHeight))
            addView(title, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = titleTop })
            addView(channel, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = channelTop })
        }
        return Card(video, root, image, badge, title, channel).also { bind(it, video) }
    }

    private fun bind(card: Card, video: Video) {
        card.video = video
        card.asked = false
        card.request = null
        card.image.setImageDrawable(null)
        card.root.contentDescription = video.title
        if (video.durationMs > 0) {
            card.badge.text = formatDuration(video.durationMs)
            card.badge.visibility = View.VISIBLE
        } else {
            card.badge.visibility = View.GONE
        }
        card.title.text = video.title
        val ch = video.channelName?.takeIf { it.isNotBlank() }
            ?: video.info?.takeIf { it.isNotBlank() }?.let(ytslim.data.ViewCount::numberOnly)
            ?: ""
        card.channel.text = spacedDotsForViews(ch)
    }

    private fun dp(value: Int): Int = (value * res.displayMetrics.density).toInt()

    private companion object {
        const val PRELOAD = 2
        const val KEEP = 1
        const val MAX_POOL = 20
        const val SCROLL_MS = 140L
        const val FADE_MS = 150L
    }
}
