package ytslim.player

import android.view.View
import kotlin.math.roundToInt

/**
 * A legenda não fica atrás da barra de baixo (pedido do Johan, 2026-11-03). Com os controles
 * abertos ela sobe só o que cobriria da barra (o nome do capítulo e a ilha), e fica acima dela com a
 * mesma margem pequena que tem da borda da tela quando os controles estão fechados (o padding de
 * baixo da legenda, player_captions_bottom). Quando a legenda já termina acima da barra, como no
 * celular em pé com o vídeo no meio, ela não se mexe.
 */
internal class CaptionLift(
    private val captions: View,
    private val bar: List<View>,
) {
    private var open = false

    init {
        val relayout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> if (open) follow(animate = false) }
        bar.forEach { it.addOnLayoutChangeListener(relayout) }
        captions.addOnLayoutChangeListener(relayout)
    }

    /** Os controles abriram ou fecharam. */
    fun setOpen(open: Boolean) {
        this.open = open
        follow(animate = true)
        // Os controles acabaram de aparecer: a barra ainda pode não ter medida.
        if (open) captions.post { if (this.open) follow(animate = false) }
    }

    /** Quanto a legenda sobe agora (em px, para cima): zero com os controles fechados. */
    fun lift(): Int = if (open) overlap() else 0

    private fun follow(animate: Boolean) {
        val target = -lift().toFloat()
        captions.animate().cancel()
        if (animate && captions.isLaidOut) {
            captions.animate().translationY(target).setDuration(DURATION_MS).withEndAction(::relayoutWindow).start()
        } else if (captions.translationY != target) {
            captions.translationY = target
            captions.post(::relayoutWindow)
        }
    }

    /**
     * Uma passada de layout com a legenda já parada. O vídeo fica numa camada por baixo da janela,
     * e é no layout que o Android anota que partes da janela por cima dele têm algo desenhado; o
     * resto ele nem mostra. A subida e a descida são só um deslocamento (sem layout), então, ao
     * fechar os controles, a anotação ficava a do meio da descida: a faixa de baixo valia como
     * vazia e a legenda que descia para lá sumia (achado do Johan na TV, 2026-11-04).
     */
    private fun relayoutWindow() = captions.requestLayout()

    /** O quanto a área da legenda (sem contar a subida) passa do topo da barra. */
    private fun overlap(): Int {
        val parent = captions.parent as? View ?: return 0
        var barTop = Float.POSITIVE_INFINITY
        for (i in bar.indices) {
            val v = bar[i]
            if (v.height > 0 && visible(v)) {
                val t = top(v)
                if (t < barTop) barTop = t
            }
        }
        if (barTop == Float.POSITIVE_INFINITY) return 0
        val captionsBottom = top(parent) + captions.bottom
        return (captionsBottom - barTop).roundToInt().coerceAtLeast(0)
    }

    private fun visible(view: View): Boolean {
        var current: View? = view
        while (current != null) {
            if (current.visibility != View.VISIBLE) return false
            current = current.parent as? View
        }
        return true
    }

    /** O topo da view na raiz da tela, com as subidas (translationY) de quem está acima dela. */
    private fun top(view: View): Float {
        var sum = 0f
        var current: View? = view
        while (current != null) {
            sum += current.top + current.translationY
            current = current.parent as? View
        }
        return sum
    }

    private companion object {
        const val DURATION_MS = 180L
    }
}
