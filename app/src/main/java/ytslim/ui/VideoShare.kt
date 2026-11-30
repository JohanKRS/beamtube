package ytslim.ui

import android.content.Context
import android.content.Intent
import ytslim.data.Video

/**
 * O "Share" do menu do toque longo (1.0.18, pedido do Johan, 2026-11-30, só no celular e no tablet):
 * abre o compartilhar do Android com o link do vídeo no YouTube, o mesmo formato curto que o app
 * do YouTube manda. Só o link vai no texto: o WhatsApp e os outros mostram o título pela prévia do
 * link. O título vai só como [Intent.EXTRA_TITLE], que aparece no alto da folha do Android; o
 * [Intent.EXTRA_SUBJECT] fica de fora porque o Mensagens do Google transforma o SMS em MMS com ele.
 */
object VideoShare {
    fun link(videoId: String): String = "https://youtu.be/$videoId"

    fun intent(video: Video): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, link(video.id))
            putExtra(Intent.EXTRA_TITLE, video.title)
        }
        return Intent.createChooser(send, null)
    }

    fun share(context: Context, video: Video) {
        context.startActivity(intent(video))
    }
}
