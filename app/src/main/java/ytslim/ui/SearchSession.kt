package ytslim.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ytslim.data.SearchFilters
import ytslim.data.SearchPage
import ytslim.data.SearchRepository
import java.net.SocketTimeoutException

/**
 * Uma sessão por tela de Busca ou Music. A pausa do teclado, a busca e a paginação precisam
 * concordar sobre qual consulta está na tela. Uma resposta cancelada, mesmo que a rede termine
 * com erro, nunca pode publicar uma lista nem substituir a continuação de outra consulta.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SearchSession(
    private val scope: CoroutineScope,
    initial: String = "",
    private val search: suspend (String, SearchFilters) -> SearchPage = SearchRepository::search,
    private val more: suspend (SearchPage) -> SearchPage = SearchRepository::more,
    private val suggest: suspend (String) -> List<String> = SearchRepository::suggestions,
) {
    private val text = MutableStateFlow(initial)
    val query = text.asStateFlow()

    private val suggestFor = MutableStateFlow("")
    val suggestions: StateFlow<List<String>> = suggestFor.mapLatest { value ->
        if (value.isEmpty()) return@mapLatest emptyList()
        // A tecla seguinte cancela inclusive uma sugestão em trânsito, antes da nova pausa.
        delay(250)
        val words = runCatching { awaitNetwork(SUGGEST_MS) { suggest(value) } }.getOrDefault(emptyList())
        currentCoroutineContext().ensureActive()
        words.distinct()
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), emptyList())

    private enum class Request { NONE, LIVE, EXPLICIT, MORE }

    private var pause: Job? = null
    private var request: Job? = null
    private var active = Request.NONE
    private var liveShown: String? = null
    private var page: SearchPage? = null

    fun edit(value: String) {
        text.value = value
        suggestFor.value = value.trim()
    }

    fun clear() {
        pause?.cancel()
        request?.cancel()
        active = Request.NONE
        page = null
        liveShown = null
    }

    /** O teclado da TV preserva a lista anterior enquanto a nova é pedida. */
    fun type(value: String, shown: String?, onClear: () -> Unit, lookup: (String) -> Unit) {
        val input = value.trim()
        val same = input == text.value.trim()
        edit(value)
        if (input.length < MIN_CHARS) {
            clear()
            onClear()
            return
        }
        if (same) return
        pause?.cancel()
        if (active == Request.LIVE || active == Request.EXPLICIT) {
            request?.cancel()
            active = Request.NONE
        }
        if (input == shown) return
        pause = scope.launch {
            delay(PAUSE_MS)
            lookup(input)
        }
    }

    /** Ao entrar nos resultados, protege a lista que está sob o foco. */
    fun settle(hasResults: Boolean) {
        if (!hasResults) return
        pause?.cancel()
        if (active == Request.LIVE) {
            request?.cancel()
            active = Request.NONE
        }
    }

    /** Uma sugestão, busca recente ou confirmação. Devolve se ainda precisa ir à rede. */
    fun submit(input: String): Boolean {
        text.value = input
        suggestFor.value = ""
        pause?.cancel()
        if (liveShown != input) return true
        settle(hasResults = true)
        return false
    }

    fun <T> first(
        input: String,
        filters: SearchFilters,
        live: Boolean,
        prepare: suspend (SearchPage) -> T,
        publish: suspend (Result<T>) -> Unit,
    ) {
        request?.cancel()
        active = if (live) Request.LIVE else Request.EXPLICIT
        if (!live) {
            page = null
            liveShown = null
        }
        launchRequest {
            val result = runCatching {
                val first = awaitNetwork(PAGE_MS) { search(input, filters) }
                ensureActive()
                val ready = prepare(first)
                ensureActive()
                page = first
                liveShown = input.takeIf { live }
                ready
            }
            ensureActive()
            if (result.isFailure) {
                // A tela de erro oferece repetir o texto atual, sem a continuação de outra busca.
                page = null
                liveShown = null
            }
            active = Request.NONE
            publish(result)
        }
    }

    val canLoadMore: Boolean get() = active == Request.NONE && page?.hasMore == true

    fun <T> next(
        prepare: suspend (SearchPage) -> T,
        onError: () -> Unit = {},
        publish: suspend (T, Boolean) -> Unit,
    ) {
        val current = page ?: return
        if (!canLoadMore) return
        active = Request.MORE
        launchRequest {
            val next = runCatching { awaitNetwork(PAGE_MS) { more(current) } }.getOrElse {
                ensureActive()
                // Uma falha de rede não é o fim da lista. A nova tentativa usa a mesma continuação.
                active = Request.NONE
                onError()
                return@launchRequest
            }
            ensureActive()
            val ready = prepare(next)
            ensureActive()
            page = next
            active = Request.NONE
            publish(ready, next.hasMore)
        }
    }

    /**
     * Algumas chamadas síncronas do motor podem demorar a responder ao cancelamento. O trabalho
     * pertence ao ViewModel. O prazo limita a espera da interface, mesmo se a conexão ainda estiver
     * fechando. Só quem espera publica resultados e a saída sempre cancela o pedido em andamento.
     */
    private suspend fun <T> awaitNetwork(timeoutMs: Long, block: suspend () -> T): T {
        val pending = scope.async(start = CoroutineStart.LAZY) { runCatching { block() } }
        return try {
            val result = withTimeoutOrNull(timeoutMs) { pending.await() } ?: throw SocketTimeoutException()
            result.getOrThrow()
        } finally {
            pending.cancel()
        }
    }

    // Com Main.immediate, uma resposta já disponível pode iniciar outra página dentro de publish.
    // Guarde o Job antes de começar para que clear() sempre cancele a requisição mais recente.
    private fun launchRequest(block: suspend CoroutineScope.() -> Unit) {
        val job = scope.launch(start = CoroutineStart.LAZY, block = block)
        request = job
        job.start()
    }

    internal companion object {
        const val PAUSE_MS = 700L
        const val PAGE_MS = 15_000L
        const val SUGGEST_MS = 5_000L
        const val MIN_CHARS = 2
    }
}
