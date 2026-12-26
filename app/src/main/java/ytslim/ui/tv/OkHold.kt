package ytslim.ui.tv

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * O OK longo do controle remoto, medido pelo app. O Compose for TV conta o toque longo na primeira
 * repetição da tecla, e o sistema só repete depois de 0,4 s a 0,5 s (ou mais, conforme a TV); o
 * Johan achou demorado (2026-11-03). Aqui, segurar o OK por [holdMs] já chama [onLongClick], com o
 * botão ainda apertado. Na TV, essa abertura é uma prévia sem foco. Só a soltura habilita
 * as opções. As marcas de tempo de um mesmo toque distinguem o gesto do atraso na fila.
 * Se a tecla já tinha sido solta antes do limite, cancela a prévia antes de abrir o vídeo.
 *
 * [onPress] liga e desliga o "apertado" do card (o encolher dele).
 */
class OkHold(
    private val scope: CoroutineScope,
    private val onPress: (Boolean) -> Unit,
    private val onClick: () -> Unit,
    private val onLongClick: () -> Unit,
    private val holdMs: Long = HOLD_MS,
    private val onLongRelease: (canceled: Boolean) -> Unit = {},
) {
    private var timer: Job? = null

    /** Viu o OK descer aqui e ainda não viu subir. */
    private var active = false

    private var keyStart = 0L
    private var repeated = false

    /** A primeira descida começa a contagem. Repetir não reinicia o prazo. */
    fun down(eventTime: Long = 0L) {
        reset()
        keyStart = eventTime
        repeated = false
        active = true
        onPress(true)
        timer = scope.launch {
            delay(holdMs)
            timer = null
            onPress(false)
            onLongClick()
        }
    }

    fun repeatedDown() {
        if (active) repeated = true
    }

    fun up(downTime: Long = 0L, eventTime: Long = 0L) {
        if (!active) return
        active = false
        val waiting = timer
        // Se o Android não identificou o par, continua valendo o cronômetro do app.
        // Há controles que enviam os dois eventos com a mesma hora, inclusive ao repetir.
        val paired = keyStart > 0 && downTime == keyStart && eventTime >= keyStart
        val longPress = when {
            !paired -> waiting == null
            eventTime == keyStart && repeated -> true
            else -> eventTime - keyStart >= holdMs
        }
        if (waiting != null) {
            waiting.cancel()
            timer = null
            onPress(false)
            if (longPress) onLongClick()
        }
        if (longPress) onLongRelease(false)
        else {
            if (waiting == null) onLongRelease(true)
            onClick()
        }
    }

    /** O foco saiu com o OK apertado: nem clique nem toque longo. */
    fun cancel() = reset()

    private fun reset() {
        if (!active) return
        active = false
        val waiting = timer ?: return onLongRelease(true)
        waiting.cancel()
        onPress(false)
        timer = null
    }

    companion object {
        /** Quanto segurar o OK para ser um OK longo. */
        const val HOLD_MS = 300L
    }
}
