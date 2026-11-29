package ytslim.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.text.Collator
import ytslim.data.Channel

/**
 * PROTÓTIPO (2026-11-29, para o Johan escolher): por onde se chega à lista dos canais inscritos.
 * [TITLE]: um ícone ao lado do nome "Subscriptions" na barra de cima (celular e tablet; na TV, o
 * menu da foto). [USER_MENU]: um item no menu da foto, em todos os aparelhos. [SETTINGS]: uma
 * linha nos Ajustes, como as playlists inscritas. Depois da escolha, fica só a escolhida.
 */
internal enum class ChannelsEntry { TITLE, USER_MENU, SETTINGS }

internal object ChannelsPrototype {
    var entry by mutableStateOf(ChannelsEntry.TITLE)
}

/** Abre a lista dos canais inscritos (a navegação vem do AppRoot). */
val LocalOpenSubscribedChannels = staticCompositionLocalOf<() -> Unit> { {} }

/** Os canais em ordem alfabética, sem diferença de maiúsculas nem de acentos. */
fun sortedChannels(channels: List<Channel>): List<Channel> {
    val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
    return channels.sortedWith { a, b -> collator.compare(a.title, b.title) }
}

private val PhotoSize = Regex("=s\\d+(?=-|$)")

/** A foto de um canal ([url], do YouTube, "…=s88-c-k…") pedida com [px] de lado. */
fun channelPhoto(url: String?, px: Int): String? = url?.let { PhotoSize.replaceFirst(it, "=s$px") }
