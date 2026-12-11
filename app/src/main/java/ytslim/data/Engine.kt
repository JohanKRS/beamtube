package ytslim.data

import android.content.Context
import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.ServiceManager
import com.liskovsoft.mediaserviceinterfaces.SignInService
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ponto único de acesso ao motor (MediaServiceCore).
 *
 * O resto do app não conversa com o motor diretamente: usa os repositórios deste pacote,
 * que convertem os tipos do motor nos nossos modelos e isolam o acesso bloqueante fora da tela.
 */
object Engine {
    /** Precisa rodar antes de qualquer chamada ao motor: ele pega o Context daqui. */
    fun init(context: Context) {
        GlobalPreferences.instance(context.applicationContext)
        // Liga o serviço de login já aqui: ele recupera a conta salva numa thread própria, e assim
        // ela está pronta antes de a primeira tela perguntar se há login (ver AuthRepository.isSigned).
        signIn
        // Como no SmartTube: erros do RxJava que chegam depois de um cancelamento não derrubam o app.
        RxHelper.setupGlobalErrorHandler()
    }

    val service: ServiceManager get() = YouTubeServiceManager.instance()
    val signIn: SignInService get() = service.signInService
    val content: ContentService get() = service.contentService
    val mediaItems: MediaItemService get() = service.mediaItemService
}

/** Roda uma chamada bloqueante do motor fora da thread principal. */
internal suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

/**
 * O que uma lista do motor devolveu, ou um erro se veio null. O motor devolve null quando o YouTube
 * não respondeu direito (conexão recusada, erro HTTP, resposta que não deu para ler). Pelos
 * `*Observe` do motor, o `RxHelper` transformava esse null em erro; chamando direto, sem isto ele
 * viraria uma lista vazia: as Inscrições e as Recomendações trocariam a lista guardada por nenhuma
 * (e gravariam a vazia por cima), e a volta da TV não tentaria de novo.
 */
internal fun <T : Any> T?.orFail(what: String): T = this ?: throw IllegalStateException("YouTube didn't send $what")
