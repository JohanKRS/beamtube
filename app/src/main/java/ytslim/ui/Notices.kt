package ytslim.ui

import android.content.res.Resources
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ytslim.R
import ytslim.data.Channel
import ytslim.data.Handles
import ytslim.data.SavedVideos
import ytslim.data.TopicRules
import ytslim.data.Video
import ytslim.data.VideoActions
import ytslim.data.ViewCount

/**
 * Um aviso curto em cima da tela (a pílula de vidro), como "Saved to Watch later". Com [action], a
 * pílula ganha um botão (o "Undo") e fica [Notices.UNDO_MS] na tela. [long]: um texto mais
 * comprido, que fica [Notices.LONG_MS].
 */
@Immutable
data class Notice(val text: String, val id: Long, val action: NoticeAction? = null, val long: Boolean = false)

/** O botão da pílula: [label] e o que ele faz. */
@Immutable
class NoticeAction(val label: String, val run: () -> Unit)

object Notices {
    /**
     * Quanto tempo dá para desfazer (pedido do Johan, 2026-11-03): a pílula com "Undo" fica esse
     * tempo na tela, e a conta só muda quando ele passa ([PendingEdit]).
     */
    const val UNDO_MS = 5_000L

    /** Quanto tempo um aviso sem botão fica na tela. */
    const val SHOW_MS = 2_600L

    /** Um aviso de duas frases (o do bloquear), para dar tempo de ler. */
    const val LONG_MS = 5_000L

    private val _current = MutableStateFlow<Notice?>(null)
    val current: StateFlow<Notice?> = _current.asStateFlow()

    fun show(text: String, action: NoticeAction? = null, long: Boolean = false) {
        _current.value = Notice(text, System.nanoTime(), action, long)
    }

    /** Some com o aviso [id], se ele ainda for o da tela. */
    fun dismiss(id: Long) {
        if (_current.value?.id == id) _current.value = null
    }
}

/**
 * Toque longo na miniatura (OK longo na TV): põe ou tira o vídeo da playlist do botão Save. O
 * marcador e o aviso mudam na hora; a conta é atualizada logo depois (ver [SavedVideos.toggle]).
 */
fun toggleSaved(res: Resources, video: Video) {
    val saved = SavedVideos.toggle(video.id) { error ->
        Notices.show(res.getString(R.string.action_failed, error.message ?: error.javaClass.simpleName))
    }
    val name = SavedVideos.target.value.title ?: res.getString(R.string.watch_later)
    Notices.show(res.getString(if (saved) R.string.player_saved_to else R.string.player_removed_from, name))
}

/**
 * O aviso do bloquear: o bloqueio vale neste aparelho, e o aviso diz o que aconteceu na conta do
 * YouTube (o "Don't recommend channel", ver [ytslim.data.ChannelFeedback]).
 */
fun blockNotice(res: Resources, outcome: ChannelViewModel.BlockOutcome) {
    val text = when (outcome) {
        ChannelViewModel.BlockOutcome.BLOCKED_AND_ACCOUNT -> R.string.channel_blocked_account_notice
        ChannelViewModel.BlockOutcome.BLOCKED_HERE -> R.string.channel_blocked_notice
        ChannelViewModel.BlockOutcome.UNBLOCKED -> R.string.channel_unblocked_notice
        ChannelViewModel.BlockOutcome.UNBLOCKED_ACCOUNT_STAYS -> R.string.channel_unblocked_account_notice
    }
    Notices.show(res.getString(text), long = outcome != ChannelViewModel.BlockOutcome.UNBLOCKED)
}

/** O nome do canal do vídeo (do campo próprio ou, quando falta, do começo da linha [Video.info]). */
fun channelNameOf(video: Video): String? = Handles.resolveChannelName(video.channelName, video.info)

/** O canal de um vídeo, para abrir a página dele. null quando o YouTube não manda o ID. */
fun channelOf(video: Video): Channel? =
    video.channelId?.takeIf { it.isNotBlank() }?.let { Channel(it, channelNameOf(video).orEmpty(), info = null, thumbnailUrl = null) }

/**
 * Abre o canal de um vídeo. Quando o card veio sem o ID do canal (as Recomendações vêm assim), ele
 * é procurado antes na página do vídeo: o "Go to channel" aparece sempre (pedido do Johan, 2026-11-13).
 */
fun CoroutineScope.openChannelOf(video: Video, res: Resources, onOpenChannel: (Channel) -> Unit) {
    channelOf(video)?.let { return onOpenChannel(it) }
    launch {
        val found = VideoActions.channel(video.id)
            ?: return@launch Notices.show(res.getString(R.string.channel_not_found))
        // O nome do card, quando há: é o que a pessoa viu.
        onOpenChannel(found.copy(title = channelNameOf(video) ?: found.title))
    }
}

/**
 * O resto da linha do YouTube depois do nome do canal: "Bench Notes • 12K views • 2 hours ago"
 * vira "12K views · 2 hours ago" (o nome do canal aparece à parte, com o avatar).
 */
fun metaAfterChannel(info: String?, channelName: String?, published: String?): String? {
    val parts = Handles.parts(info)
    val channel = channelName?.let(Handles::clean)?.ifEmpty { null }
    val rest = parts.filterIndexed { index, part ->
        if (channel == null) return@filterIndexed true
        if (part.equals(channel, ignoreCase = true)) return@filterIndexed false
        // Colaboração na linha do YouTube ("3Blue1Brown and PolyaMath • 500K views"): o canal já
        // aparece na primeira linha do card, então o pedaço inicial sai da segunda.
        if (index == 0 && parts.size >= 2) {
            // A primeira parte quase sempre é o nome exato, já resolvido acima.
            val normChannel = TopicRules.normalize(channel).ifEmpty { null }
            val collab = if (normChannel != null) {
                val normPart = TopicRules.normalize(part)
                normPart == normChannel || normPart.startsWith("$normChannel ")
            } else {
                part.startsWith("$channel ", ignoreCase = true)
            }
            if (collab) return@filterIndexed false
        }
        true
    }
    return rest.joinToString(" · ").ifEmpty { published?.takeIf { it.isNotBlank() } }
}

/**
 * A Outfit tem o espaço e o "·" estreitos, e "12K views · 2 hours ago" saía com o ponto apertado
 * entre as palavras. Aqui o ponto e os espaços em volta dele ganham um pouco de ar. Vale para toda
 * linha de detalhes das listas (vídeos, playlists e canais).
 */
fun spacedDots(raw: String): AnnotatedString {
    // O YouTube separa com "•" (as playlists chegam assim), às vezes cercado por marcas bidi: um ponto só no app inteiro.
    // As visualizações só com o número em toda lista (1.0.27), como a TV escreve desde dezembro de 2026.
    val text = ViewCount.numberOnly(Handles.bullets(Handles.clean(raw))).replace(" • ", DOT)
    val first = text.indexOf(DOT)
    if (first < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var at = first
        while (at >= 0) {
            addStyle(DOT_SPAN, at, at + DOT.length)
            at = text.indexOf(DOT, at + DOT.length)
        }
    }
}

private const val DOT = " · "
private val DOT_SPAN = SpanStyle(letterSpacing = TextUnit(0.1f, TextUnitType.Em))

/**
 * O mesmo respiro do [spacedDots] para um TextView (o player): os espaços em volta de cada "·"
 * ficam com o dobro da largura.
 */
fun spacedDotsForViews(text: String): CharSequence {
    if ('·' !in text) return text
    return android.text.SpannableString(text).apply {
        text.forEachIndexed { i, c ->
            if (c == ' ' && (text.getOrNull(i - 1) == '·' || text.getOrNull(i + 1) == '·')) {
                setSpan(android.text.style.ScaleXSpan(2f), i, i + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
}
