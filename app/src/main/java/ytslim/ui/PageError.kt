package ytslim.ui

import androidx.annotation.StringRes
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import ytslim.R

/** A interface traduz a causa no idioma atual, sem exibir URLs ou detalhes internos da conexão. */
enum class PageError(@get:StringRes val text: Int) {
    UNAVAILABLE(R.string.error_generic),
    NETWORK(R.string.error_network),
    TIMEOUT(R.string.error_timeout),
    SIGN_IN(R.string.sign_in_error),
    SUBSCRIPTIONS(R.string.error_subscriptions),
}

internal fun Throwable.pageError(fallback: PageError = PageError.UNAVAILABLE): PageError {
    // A camada de rede pode encapsular a causa em exceções de outros tipos.
    for (error in generateSequence(this) { it.cause }.take(8)) {
        when (error) {
            is SocketTimeoutException -> return PageError.TIMEOUT
            is SocketException, is UnknownHostException -> return PageError.NETWORK
        }
    }
    return fallback
}
