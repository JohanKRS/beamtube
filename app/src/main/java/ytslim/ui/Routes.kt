package ytslim.ui

import kotlinx.serialization.Serializable
import ytslim.data.Playlist

/** Entrar com uma conta. [adding]: mais uma conta, pelo menu da foto ou pelos Ajustes (dá para voltar). */
@Serializable
data class SignInRoute(val adding: Boolean)

/** Início: as abas de [HomeTab]. */
@Serializable
data object HomeRoute

/**
 * Os tópicos sugeridos, para ver mais e ver menos. [firstRun]: a tela do primeiro uso, depois do
 * login, que leva ao início; fora dela, aberta pelos Ajustes, volta para eles.
 */
@Serializable
data class TopicsRoute(val firstRun: Boolean)

/** Os tópicos de ver mais e ver menos, um por um, aberta pelos Ajustes (1.0.8). */
@Serializable
data object TopicListsRoute

/** As playlists inscritas, aberta pelos Ajustes (1.0.9). */
@Serializable
data object SubscribedPlaylistsRoute

/** Os canais inscritos (2026-11-29). */
@Serializable
data object SubscribedChannelsRoute

/**
 * Os Ajustes como página, na TV, abertos pelo menu da foto (1.0.23, pedido do Johan: a fileira de
 * abas de cima tinha itens demais). No celular e no tablet eles continuam uma aba ([HomeTab.SETTINGS]).
 */
@Serializable
data object SettingsRoute

@Serializable
data class PlaylistRoute(
    val browseId: String,
    val params: String?,
    val playlistId: String?,
    val title: String,
) {
    fun toPlaylist() = Playlist(browseId, params, playlistId, title, info = null, thumbnailUrl = null)

    companion object {
        fun from(p: Playlist) = PlaylistRoute(p.browseId, p.params, p.playlistId, p.title)

        /** Playlist aberta por link: só o ID; o título vem com a primeira página. */
        fun fromId(playlistId: String) = PlaylistRoute("VL$playlistId", null, playlistId, title = "")
    }
}

/** Página de um canal (da busca ou do player). */
@Serializable
data class ChannelRoute(val channelId: String, val title: String)

/** Os vídeos relacionados a um vídeo, pelo menu do toque longo (1.0.15). [title]: o do vídeo. */
@Serializable
data class RelatedRoute(val videoId: String, val title: String)

/** A Busca é uma aba, mas no celular ela abre pela lupa da barra de cima. */
enum class HomeTab { SUBSCRIPTIONS, RECOMMENDED, EXPLORE, MUSIC, SEARCH, PLAYLISTS, HISTORY, SETTINGS }

/** Uma página pedida de fora da navegação: link de playlist de outro app, ou o canal no player. */
sealed interface Link {
    data class Playlist(val id: String) : Link
    data class Channel(val id: String, val name: String) : Link
}
