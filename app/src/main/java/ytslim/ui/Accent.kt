package ytslim.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import ytslim.R
import kotlin.math.roundToLong

/**
 * A cor de destaque do BeamTube: a aba ativa, o progresso, o foco da TV, os botões ligados e a
 * barra do player. Escolhida em Settings, como a cor do ícone (pedido do Johan, 2026-11-03).
 *
 * Até a 1.0.21 eram as cores do ícone, na mesma ordem. Na 1.0.22 (pedido do Johan: "tem muita cor
 * parecida", o rosa, a ameixa e o vermelho, e dois amarelos) viraram sete cores bem separadas na
 * roda, todas claras o bastante para o texto escuro em cima: âmbar (a luz da fresta, o padrão até a 1.0.23),
 * verde, azul-petróleo, azul, violeta, o vermelho do YouTube e prata. Saíram a mostarda, a ameixa e o
 * rosa ("vivo"); quem estava nelas passa para a mais perto ([Accents]). O ícone do app ganhou o
 * verde, o azul e o violeta, e guarda as antigas ([ytslim.data.AppIcon]); o logotipo fica sempre
 * prateado ([Look.BrandGlow]).
 *
 * [glow] é a cor cheia, das marcas finas: a fresta da aba, o progresso, os vistos, os interruptores
 * e os links. [soft] é a versão clara, do foco (as linhas da TV, o contorno dos cards). [fill] é o
 * fundo do que fica marcado com texto escuro em cima (tópicos escolhidos, Next, Subscribe, mover
 * para o topo): igual a [glow] onde ela já é clara, e mais clara onde não é.
 *
 * O vermelho é a exceção (1.0.22, pedido do Johan: com ele "fica tudo vermelho", e o texto preto em
 * cima do vermelho cheio quase não se lê): o vermelho do YouTube fica só nas marcas, o foco é o creme
 * do texto, como no app do YouTube na TV, e o que fica marcado é um rosa claro. Assim todo texto
 * escuro em cima de [soft] ou [fill] tem contraste de pelo menos 7:1, em qualquer cor.
 *
 * [playerStyle] é o tema que o player (Views) aplica para os drawables dele usarem a mesma cor.
 *
 * As de duas cores (1.0.24, pedido do Johan: paletas que combinem com os ícones novos, "o prata com
 * vermelho, o grafite com branco e vermelho") têm as marcas em vermelho e o foco e o marcado em
 * prata ou em branco. O vermelho delas é o #F85149, com mais luz que o do YouTube (escolha do Johan,
 * 2026-12-03: o #FF0000 vibrava no fundo escuro, "radioativo de tanto contraste").
 *
 * [slit] é a fresta do logotipo e das abas da TV: na prata com vermelho ela é vermelha, como a
 * fresta dos ícones prata com vermelho e quase branco; na branca com vermelho ela é branca, como no
 * ícone grafite, em que só o "tube" é vermelho. No celular e no tablet a fresta das abas é sempre a
 * cor de destaque ([Look.TouchSlit], desde a 1.0.25). [duo] desenha a bolinha da escolha em duas metades ([fill] e [glow]), e nelas os ícones
 * pequenos parados são vermelhos e o toque fica branco ([Look.Tool], [Look.Pressed]).
 *
 * A branca com vermelho é o padrão desde a 1.0.24, junto com o ícone grafite (pedido do Johan: o
 * grafite com branco e vermelho como "padrão do projeto"); até então era o âmbar.
 */
enum class Accent(
    @StringRes val label: Int,
    val glow: Long,
    val soft: Long,
    val fill: Long,
    @StyleRes val playerStyle: Int,
    val slit: Long = glow,
    val duo: Boolean = false,
) {
    AMBER(R.string.accent_amber, 0xFFFFC861, 0xFFFFE3A3, 0xFFFFC861, R.style.PlayerAccent_Amber),
    GREEN(R.string.accent_green, 0xFF5FD38D, 0xFFB7EBCB, 0xFF5FD38D, R.style.PlayerAccent_Green),
    TEAL(R.string.accent_teal, 0xFF3BBFCE, 0xFF9DDFE6, 0xFF3BBFCE, R.style.PlayerAccent_Teal),
    BLUE(R.string.accent_blue, 0xFF7EA8FF, 0xFFC4D6FF, 0xFF7EA8FF, R.style.PlayerAccent_Blue),
    VIOLET(R.string.accent_violet, 0xFFB69CFF, 0xFFDCD0FF, 0xFFB69CFF, R.style.PlayerAccent_Violet),
    RED(R.string.accent_red, 0xFFFF0000, 0xFFF3EFE4, 0xFFFFB4AB, R.style.PlayerAccent_Red),
    SILVER(R.string.accent_silver, 0xFFBDC7DB, 0xFFDEE3ED, 0xFFBDC7DB, R.style.PlayerAccent_Silver),
    SILVER_RED(R.string.accent_silver_red, 0xFFF85149, 0xFFDEE3ED, 0xFFBDC7DB, R.style.PlayerAccent_SilverRed, duo = true),
    WHITE_RED(R.string.accent_white_red, 0xFFF85149, 0xFFF5F7FA, 0xFFE4E7EC, R.style.PlayerAccent_WhiteRed, slit = 0xFFF5F7FA, duo = true),
    ;

    /**
     * O ligado com o foco da TV (2026-12-11, pedido do Johan: a legenda ligada não mudava de cor com o
     * foco): [glow] clareada, 45% do caminho até o branco. Na TV o foco sozinho é o creme claro, e a
     * cor de destaque fica para o que está ligado; com os dois, este tom. O player tem o mesmo em
     * ?attr/beamAccentLift (values/accents.xml).
     */
    val lift: Long
        get() {
            fun channel(shift: Int): Long {
                val c = (glow shr shift) and 0xFF
                return (c + (255 - c) * LIFT).roundToLong() shl shift
            }
            return 0xFF000000L or channel(16) or channel(8) or channel(0)
        }

    companion object {
        val DEFAULT = WHITE_RED
        private const val LIFT = 0.45
    }
}

/** Guarda a cor escolhida no aparelho e a põe em [Look.accent] ao abrir o app. */
object Accents {
    private const val KEY = "accent"
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences("look", Context.MODE_PRIVATE)
        Look.accent = prefs.getString(KEY, null)?.let(::named) ?: Accent.DEFAULT
    }

    /** A cor guardada; as que saíram na 1.0.22 viram a mais perto. */
    internal fun named(name: String): Accent? = Accent.entries.firstOrNull { it.name == name } ?: RETIRED[name]

    private val RETIRED = mapOf("MUSTARD" to Accent.AMBER, "PLUM" to Accent.VIOLET, "VIVID" to Accent.VIOLET)

    fun select(accent: Accent) {
        Look.accent = accent
        if (::prefs.isInitialized) prefs.edit().putString(KEY, accent.name).apply()
    }
}
