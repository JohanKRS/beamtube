package ytslim.data

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.youtubeapi.formatbuilders.mpdbuilder.YouTubeMPDBuilder

/** O mesmo gerador de createMpdStream do motor, só com áudio e vídeo. */
@OptIn(UnstableApi::class)
internal object MpdRules {
    /**
     * O player carrega a legenda escolhida à parte. Montar no XML mais de cem traduções, cada uma
     * com a URL inteira, para depois removê-las com regex, atrasava o primeiro quadro. Só o gerador
     * vê a lista vazia. A seleção de idioma e as alternativas continuam com a lista original.
     */
    fun parse(info: MediaItemFormatInfo): DashManifest? {
        val tracks = object : MediaItemFormatInfo by info {
            override fun getSubtitles(): List<MediaSubtitle> = emptyList()
        }
        return YouTubeMPDBuilder.from(tracks).build()?.use { DashManifestParser().parse(Uri.EMPTY, it) }
    }
}
