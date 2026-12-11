package ytslim.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.text.Collator
import ytslim.data.Channel

/**
 * Abre a lista dos canais inscritos (pedido do Johan, 2026-11-29; a navegação vem do AppRoot): no
 * celular e no tablet, pelo ícone ao lado do nome "Subscriptions"; na TV, pelo menu da foto.
 */
val LocalOpenSubscribedChannels = staticCompositionLocalOf<() -> Unit> { {} }

/** Abre os Ajustes como página ([SettingsRoute]): na TV, pelo menu da foto (1.0.23). */
val LocalOpenSettings = staticCompositionLocalOf<() -> Unit> { {} }

/** Os canais em ordem alfabética, sem diferença de maiúsculas nem de acentos. */
fun sortedChannels(channels: List<Channel>): List<Channel> {
    if (channels.size < 2) return channels
    val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
    return channels.map { it to collator.getCollationKey(it.title) }.sortedBy { it.second }.map { it.first }
}

private val PhotoSize = Regex("=s\\d+(?=-|$)")

/** A foto de um canal ([url], do YouTube, "…=s88-c-k…") pedida com [px] de lado. */
fun channelPhoto(url: String?, px: Int): String? = url?.let { PhotoSize.replaceFirst(it, "=s$px") }
