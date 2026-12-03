package ytslim.player

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.Window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * O brilho escolhido no modo dormir do player (100, 50, 25, 10 ou 0%; na TV, de 10 em 10), guardado só na memória: vale
 * para os próximos vídeos até o app fechar (0.5.6), e o app aberto de novo começa claro.
 *
 * Desde a 1.0.4 (pedido do Johan, vendo vídeos de noite com o brilho em 10%: voltar para a lista
 * ofuscava) o brilho vale também para as telas do app e para os controles do player, numa camada
 * preta por cima da janela inteira. As telas nunca ficam abaixo de [screensMin]: com o vídeo em 0%,
 * o resto fica em 10% (na TV, 20%), para continuar dando para ler e navegar.
 */
object SleepBrightness {
    /** As opções do painel de dormir no celular e no tablet, em %. */
    val LEVELS = listOf(100, 50, 25, 10, 0)

    /**
     * As da TV, de 10 em 10 (1.0.21, pedido do Johan, 2026-12-02): lá o brilho é uma linha em que
     * esquerda e direita mudam o valor ([SleepRows]), e cabem quantos degraus forem; nos trilhos do
     * toque, onze opções não caberiam. Do mais claro ao mais escuro (1.0.23, pedido do Johan): a
     * direita escurece e a esquerda clareia.
     */
    val TV_LEVELS = (100 downTo 0 step 10).toList()

    /** O brilho mínimo das telas e dos controles no celular e no tablet. */
    const val SCREENS_MIN = 10

    /**
     * O mínimo na TV (1.0.23, pedido do Johan): com o vídeo em 10% ou 0%, as telas e os controles
     * ficam em 20%, porque de longe 10% mal dava para ler.
     */
    const val TV_SCREENS_MIN = 20

    fun screensMin(tv: Boolean): Int = if (tv) TV_SCREENS_MIN else SCREENS_MIN

    private val _level = MutableStateFlow(100)
    val level: StateFlow<Int> = _level.asStateFlow()

    fun set(level: Int) {
        _level.value = level.coerceIn(0, 100)
    }

    /** O brilho das telas e dos controles do player quando o vídeo está em [level]. */
    fun screens(level: Int, tv: Boolean): Int = if (level >= 100) 100 else level.coerceAtLeast(screensMin(tv))

    /** A opacidade da camada preta por cima da janela inteira (telas e controles). */
    fun windowDim(level: Int, tv: Boolean): Float = 1f - screens(level, tv) / 100f

    /**
     * A opacidade da camada que escurece só o vídeo, por baixo dos controles: o que falta, depois
     * da camada da janela, para o vídeo ficar em [level]. Com 0%, ela é preta e o vídeo some.
     */
    fun videoDim(level: Int, tv: Boolean): Float = 1f - level.coerceIn(0, 100).toFloat() / screens(level, tv)

    /**
     * A camada só do vídeo fica na tela em todo brilho abaixo de 100%, mesmo quando não escurece nada
     * ([videoDim] zero, de 50% a 10%): a faixa clara no pé do vídeo (achado do Johan na TV, 1.0.8 e
     * 1.0.9). O vídeo é uma camada (SurfaceView) por baixo da janela, e o Android só junta a janela
     * por cima dele onde alguma view desenha; no resto, a janela vale como vazia e nem é mostrada,
     * com a camada preta junto. Por cima do vídeo ficava só a legenda, que não chega ao pé da tela (a
     * margem de baixo dela e a subida acima da barra): ali o vídeo aparecia com o brilho normal. A
     * anotação muda a cada layout, então dependia de os controles estarem na tela: no primeiro vídeo,
     * com o brilho escolhido no painel, a barra de baixo cobria o pé; nos seguintes, os controles não
     * abrem sozinhos com o brilho baixo. Na tela, esta camada cobre o vídeo inteiro.
     */
    fun coversVideo(level: Int): Boolean = level < 100

    /** Põe a camada preta da janela, por cima de tudo o que ela desenha (sem pegar toques nem teclas). */
    fun applyTo(window: Window, level: Int, tv: Boolean) {
        val alpha = windowDim(level, tv)
        window.decorView.foreground = if (alpha > 0f) Dim(Color.argb((alpha * 255).roundToInt(), 0, 0, 0)) else null
    }

    /**
     * A camada preta: pinta tudo o que a janela desenha, sem depender dos limites dela (1.0.8): o
     * player abre já com o brilho escolhido, e os limites são medidos antes de a janela chegar ao
     * tamanho final. Não era isso que deixava a faixa clara no pé do vídeo ([coversVideo]).
     */
    internal class Dim(val color: Int) : Drawable() {
        override fun draw(canvas: Canvas) = canvas.drawColor(color)

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
