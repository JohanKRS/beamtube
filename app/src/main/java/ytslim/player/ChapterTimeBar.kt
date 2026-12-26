package ytslim.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.util.AttributeSet
import android.view.KeyEvent
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.TimeBar
import ytslim.R
import ytslim.data.SkipRules
import ytslim.ui.Accent
import ytslim.ui.Look
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.abs

/**
 * A barra de tempo do player com os capítulos: uma fresta na barra onde cada um começa, como no
 * YouTube (pedido do Johan, 2026-11-03). O resto é o DefaultTimeBar do Media3; a fresta é um
 * recorte feito antes de ele desenhar, e some quando o círculo da posição passa por ela.
 *
 * As medidas da barra (altura e o círculo arrastado, que define a margem dos lados) vêm dos mesmos
 * dimens do player_controls.xml, para a fresta cair no lugar certo.
 *
 * Pelo controle remoto (1.0.4, pedido do Johan), esquerda e direita só andam com o círculo e a
 * miniatura: o vídeo vai para o ponto escolhido só com OK. Sair da barra (descer, subir, voltar ou
 * os controles sumirem) desiste, e o vídeo continua de onde estava. No DefaultTimeBar, o ponto
 * valia sozinho 1 s depois da última tecla, e também ao sair da barra. O toque continua o dele.
 *
 * Desde a 1.0.21 (propostas aceitas pelo Johan, 2026-12-02): segurar a seta acelera
 * ([ScrubRules.stepMs]), e com o foco a barra engrossa (de player_bar_height para
 * player_bar_height_focused), para o foco não ser só o círculo um pouco maior.
 */
@UnstableApi
class ChapterTimeBar(context: Context, attrs: AttributeSet?) : DefaultTimeBar(context, attrs) {
    private var starts = LongArray(0)
    private var length = C.TIME_UNSET
    private var shown = 0L
    private var scrubbing = false
    private var scrubAt = 0L

    private val barHeight = resources.getDimensionPixelSize(R.dimen.player_bar_height)
    private val focusedHeight = resources.getDimensionPixelSize(R.dimen.player_bar_height_focused)

    /** O mesmo cálculo do DefaultTimeBar: metade do maior círculo, arredondada para cima. */
    val inset = (resources.getDimensionPixelSize(R.dimen.player_scrubber_dragged) + 1) / 2
    private val gap = resources.getDimension(R.dimen.player_chapter_gap)
    private val jumpPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val jumpColor = context.getColor(
        when (Look.accent) {
            Accent.TEAL, Accent.GREEN, Accent.BLUE -> R.color.player_jump_gold
            else -> R.color.player_jump
        },
    )

    /** A bolinha branca é uma oferta. Só outra pressão da direita leva a prévia até ela. */
    internal var jumpTargetMs: Long? = null
        private set
    internal var jumpSelected = false
        private set
    internal var skipSpans: List<SkipRules.Span> = emptyList()
        set(value) {
            if (field == value) return
            if (jumpTargetMs != null || jumpSelected) cancelKeyScrub()
            field = value
            invalidate()
        }

    /** Chamado quando a posição mostrada muda (o PlayerControlView atualiza enquanto os controles estão na tela). */
    var onPosition: ((Long) -> Unit)? = null

    /** Os ouvintes da barra (os do DefaultTimeBar são privados): o arrastar pelas teclas avisa estes. */
    private val listeners = CopyOnWriteArraySet<TimeBar.OnScrubListener>()

    /** O arrastar pelo controle remoto está aberto (até o OK ou sair da barra). */
    var keyScrubbing = false
        private set
    /** A tela pode centralizar o cancelamento do controle e do gesto no mesmo callback. */
    var systemBack = false
    private var keyIncrement = C.TIME_UNSET

    init {
        addListener(
            object : TimeBar.OnScrubListener {
                override fun onScrubStart(timeBar: TimeBar, position: Long) {
                    scrubbing = true
                    scrubAt = position
                }

                override fun onScrubMove(timeBar: TimeBar, position: Long) {
                    scrubAt = position
                }

                override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                    scrubbing = false
                }
            },
        )
    }

    override fun addListener(listener: TimeBar.OnScrubListener) {
        listeners.add(listener)
        super.addListener(listener)
    }

    override fun removeListener(listener: TimeBar.OnScrubListener) {
        listeners.remove(listener)
        super.removeListener(listener)
    }

    override fun setKeyTimeIncrement(time: Long) {
        keyIncrement = time
        super.setKeyTimeIncrement(time)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isEnabled || length <= 0) return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                // Segurada, a seta anda cada vez mais (o tempo apertada, e não a conta das repetições,
                // que muda de um controle para outro).
                val held = if (event.repeatCount > 0) (event.eventTime - event.downTime).coerceAtLeast(0) else 0
                val step = if (keyIncrement != C.TIME_UNSET) maxOf(keyIncrement, ScrubRules.stepMs(held, length)) else length / 20
                val from = if (keyScrubbing) scrubAt else shown
                val right = keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                // Segurar a tecla continua acelerando, sem aceitar a oferta por repetição.
                val tap = right && event.repeatCount == 0
                val jump = if (tap) jumpTargetMs else null
                val to = jump ?: (from + if (right) step else -step).coerceIn(0, length)
                // Parado numa ponta, a tecla segue para o foco (como no DefaultTimeBar), mas não no
                // meio de um arrastar: lá ela não faz nada, para não desistir sem querer.
                if (to == from) return keyScrubbing || super.onKeyDown(keyCode, event)
                if (!keyScrubbing) {
                    keyScrubbing = true
                    listeners.forEach { it.onScrubStart(this, from) }
                }
                jumpSelected = jump != null
                jumpTargetMs = if (tap && jump == null) SkipRules.suggestion(skipSpans, from, to, length) else null
                super.setPosition(to)
                listeners.forEach { it.onScrubMove(this, to) }
                invalidate()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (keyScrubbing) {
                    finishKeyScrub(canceled = false)
                    return true
                }
            }
            KeyEvent.KEYCODE_BACK -> {
                if (keyScrubbing && !systemBack) {
                    cancelKeyScrub()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    /** Desiste do ponto escolhido pelo controle remoto, se houver: o vídeo continua de onde estava. */
    fun cancelKeyScrub() {
        if (keyScrubbing) finishKeyScrub(canceled = true)
    }

    private fun finishKeyScrub(canceled: Boolean) {
        keyScrubbing = false
        jumpTargetMs = null
        jumpSelected = false
        val position = scrubAt
        if (canceled) super.setPosition(shown)
        listeners.forEach { it.onScrubStop(this, position, canceled) }
        invalidate()
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        if (!gainFocus) cancelKeyScrub()
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (!isVisible) cancelKeyScrub()
    }

    override fun onDetachedFromWindow() {
        cancelKeyScrub()
        super.onDetachedFromWindow()
    }

    /** Onde começa cada capítulo (o primeiro, no 0, não tem fresta). */
    fun setChapters(startsMs: List<Long>) {
        starts = startsMs.filter { it > 0 }.toLongArray()
        invalidate()
    }

    override fun setDuration(duration: Long) {
        if (keyScrubbing && (scrubAt > duration || (jumpTargetMs ?: -1L) >= duration)) cancelKeyScrub()
        length = duration
        super.setDuration(duration)
    }

    override fun setPosition(position: Long) {
        val changed = position != shown
        shown = position
        // No meio de um arrastar pelo controle, o círculo fica no ponto escolhido.
        if (!keyScrubbing) super.setPosition(position)
        if (changed) onPosition?.invoke(position)
    }

    /** O x (nesta view) de [positionMs] na barra. */
    fun xOf(positionMs: Long): Float {
        val left = paddingLeft + inset
        val width = (this.width - paddingRight - inset - left).coerceAtLeast(0)
        val duration = length
        if (duration <= 0) return left.toFloat()
        return left + width * (positionMs.coerceIn(0, duration).toFloat() / duration)
    }

    override fun onDraw(canvas: Canvas) {
        if (length <= 0 || width <= 0) return super.onDraw(canvas)
        val thick = isFocused && focusedHeight > barHeight
        if (starts.isEmpty() && skipSpans.isEmpty() && !thick) return super.onDraw(canvas)
        val middle = height / 2f
        val half = (if (thick) focusedHeight else barHeight) / 2f
        val barLeft = paddingLeft + inset
        val barWidth = (width - paddingRight - inset - barLeft).coerceAtLeast(0).toFloat()
        val invDuration = 1f / length
        val headPos = (if (scrubbing) scrubAt else shown).coerceIn(0, length)
        val head = barLeft + barWidth * (headPos * invDuration)
        canvas.save()
        if (starts.isNotEmpty()) {
            val halfGap = gap / 2f
            val top = middle - half
            val bottom = middle + half
            for (start in starts) {
                if (start >= length) continue
                val x = barLeft + barWidth * (start * invDuration)
                if (abs(x - head) < inset) continue
                clipOut(canvas, x - halfGap, top, x + halfGap, bottom)
            }
        }
        if (thick) {
            // A altura da barra do DefaultTimeBar é fixa: com o foco, ele desenha esticado para cima e
            // para baixo, menos na faixa do círculo, que é desenhada de novo sem esticar (redondo).
            val left = head - inset
            val right = head + inset
            canvas.save()
            clipOut(canvas, left, 0f, right, height.toFloat())
            canvas.scale(1f, focusedHeight.toFloat() / barHeight, 0f, middle)
            super.onDraw(canvas)
            canvas.restore()
            canvas.save()
            canvas.clipRect(left, 0f, right, height.toFloat())
            super.onDraw(canvas)
            canvas.restore()
        } else {
            super.onDraw(canvas)
        }
        // Ainda sob o recorte dos capítulos. Deixar o círculo do Media3 inteiro e distinguir
        // a parte já vista do trecho da que ainda falta, mesmo com a barra em foco.
        if (skipSpans.isNotEmpty()) {
            val radius = if (scrubbing || isFocused) inset.toFloat() else 6f * density
            clipOut(canvas, head - radius, 0f, head + radius, height.toFloat())
            for (span in skipSpans) {
                if (span.startMs < 0 || span.endMs >= length || span.startMs >= span.endMs) continue
                val left = barLeft + barWidth * (span.startMs * invDuration)
                val right = barLeft + barWidth * (span.endMs * invDuration)
                jumpPaint.color = jumpColor
                if (left < head) {
                    jumpPaint.alpha = 155
                    canvas.drawRect(left, middle - half, minOf(right, head), middle + half, jumpPaint)
                    jumpPaint.alpha = 255
                }
                if (right > head) canvas.drawRect(maxOf(left, head), middle - half, right, middle + half, jumpPaint)
            }
        }
        canvas.restore()
        // Fora dos recortes para a bolinha aparecer também sobre uma troca de capítulo.
        jumpTargetMs?.let { target ->
            val x = xOf(target)
            jumpPaint.color = Color.BLACK
            canvas.drawCircle(x, middle, 5.5f * density, jumpPaint)
            jumpPaint.color = Color.WHITE
            canvas.drawCircle(x, middle, 4f * density, jumpPaint)
        }
    }

    private fun clipOut(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        if (Build.VERSION.SDK_INT >= 26) {
            canvas.clipOutRect(left, top, right, bottom)
        } else {
            @Suppress("DEPRECATION")
            canvas.clipRect(left, top, right, bottom, Region.Op.DIFFERENCE)
        }
    }
}
