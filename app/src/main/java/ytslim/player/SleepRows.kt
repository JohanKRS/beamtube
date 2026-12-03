package ytslim.player

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import ytslim.R

/**
 * O painel de dormir da TV em linhas (1.0.21, proposta aceita pelo Johan em 2026-12-02): cada
 * ajuste é uma linha "nome  ‹ valor ›". Cima e baixo trocam de linha, e esquerda e direita mudam o
 * valor na hora, sem OK. O brilho, que muda toda noite, fica na linha de baixo, a mais perto da lua.
 *
 * Até a 1.0.20 a TV usava a grade de opções do celular: andar até a opção e apertar OK em cada
 * linha, 6 toques para baixar o brilho. O celular e o tablet continuam com a grade, boa para o dedo.
 *
 * A lua continua só abrindo e fechando o painel, com o foco nela (1.0.8): cima na lua entra na linha
 * de baixo, e baixo nessa linha volta para a lua.
 */
internal class SleepRows(private val context: Context, private val panel: LinearLayout) {
    /** Uma opção de uma linha: o valor e como ele aparece. */
    class Option(val value: Any, val text: String)

    inner class Row(
        val view: LinearLayout,
        private val less: View,
        private val valueView: TextView,
        private val more: View,
        private val options: List<Option>,
        private val onChange: (Any) -> Unit,
    ) {
        private var at = 0

        val value: Any get() = options[at].value

        /** Mostra [value] (o que está valendo agora). */
        fun select(value: Any) {
            at = options.indexOfFirst { it.value == value }.coerceAtLeast(0)
            valueView.text = options[at].text
            // As setas apagadas nas pontas: dali não há mais para onde ir.
            less.alpha = if (at > 0) 1f else END_ALPHA
            more.alpha = if (at < options.lastIndex) 1f else END_ALPHA
        }

        /** Esquerda ou direita: o valor vizinho passa a valer na hora. */
        fun step(delta: Int) {
            val to = (at + delta).coerceIn(0, options.lastIndex)
            if (to == at) return
            select(options[to].value)
            onChange(options[to].value)
        }
    }

    private val rows = ArrayList<Row>()
    private val semibold = ResourcesCompat.getFont(context, R.font.outfit_semibold)
    private val medium = ResourcesCompat.getFont(context, R.font.outfit_medium)

    /** Mais uma linha, embaixo das outras. [options] vão da esquerda para a direita. */
    fun add(label: String, options: List<Option>, onChange: (Any) -> Unit): Row {
        fun arrow(text: String) = TextView(context).apply {
            this.text = text
            setTextColor(ContextCompat.getColor(context, R.color.player_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = medium
            gravity = Gravity.CENTER
        }
        val name = TextView(context).apply {
            text = label
            setTextColor(ContextCompat.getColor(context, R.color.player_text_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = medium
            maxLines = 1
        }
        val less = arrow("‹")
        val more = arrow("›")
        val value = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.player_icon))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = semibold
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            maxLines = 1
        }
        val view = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.player_sleep_row_bg)
            isFocusable = true
            setPadding(dp(12), 0, dp(6), 0)
            addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { rightMargin = dp(16) })
            addView(less, LinearLayout.LayoutParams(dp(22), MATCH_PARENT))
            addView(value, LinearLayout.LayoutParams(dp(VALUE_WIDTH_DP), WRAP_CONTENT))
            addView(more, LinearLayout.LayoutParams(dp(22), MATCH_PARENT))
        }
        panel.addView(view, LinearLayout.LayoutParams(dp(ROW_WIDTH_DP), dp(ROW_HEIGHT_DP)).apply { topMargin = dp(if (rows.isEmpty()) 10 else 2) })
        return Row(view, less, value, more, options, onChange).also { rows += it }
    }

    private fun shown(): List<Row> = rows.filter { it.view.visibility == View.VISIBLE }

    /**
     * Uma seta com o painel aberto. [moon] é o botão da lua. true se a seta ficou com o painel: cima
     * na lua entra na linha de baixo; nas linhas, cima e baixo trocam de linha (baixo na última volta
     * para a lua) e os lados mudam o valor.
     */
    fun key(keyCode: Int, moon: View): Boolean {
        val shown = shown()
        if (shown.isEmpty()) return false
        if (moon.isFocused) return keyCode == KeyEvent.KEYCODE_DPAD_UP && shown.last().view.requestFocus()
        val at = shown.indexOfFirst { it.view.isFocused }
        if (at < 0) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> shown[at].step(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> shown[at].step(1)
            KeyEvent.KEYCODE_DPAD_UP -> shown.getOrNull(at - 1)?.view?.requestFocus()
            KeyEvent.KEYCODE_DPAD_DOWN -> (shown.getOrNull(at + 1)?.view ?: moon).requestFocus()
            // OK numa linha não tem o que confirmar.
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Unit
            else -> return false
        }
        return true
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private companion object {
        const val ROW_WIDTH_DP = 280
        const val ROW_HEIGHT_DP = 40
        const val VALUE_WIDTH_DP = 76
        const val END_ALPHA = 0.25f
    }
}
