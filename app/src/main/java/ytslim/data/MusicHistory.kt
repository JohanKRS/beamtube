package ytslim.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * Os clipes que a rádio da aba Music tocou neste aparelho, do mais novo para o mais velho (pedido do
 * Johan, 2026-12-11: o histórico da Music tem que trazer todos os últimos clipes vistos, uns 40 ou
 * 50). O Histórico da conta não diz o que é música, e o título de muitos clipes não diz "clipe"
 * ("Tim Maia - Azul da Cor do Mar"): o que a rádio tocou já foi conferido como clipe por ela.
 *
 * Guardados na pasta do usuário ([Users]), sem prazo, até [MAX_KEPT]. O convidado não guarda nada,
 * e somem no Sign out.
 */
object MusicHistory {
    const val FILE = "music-history.json"

    /** Uma margem acima dos 50 da página, para os de canais bloqueados depois. */
    const val MAX_KEPT = 120

    @Serializable
    data class Play(val video: Video, val atMs: Long)

    private val serializer = ListSerializer(Play.serializer())
    private val mutex = Mutex()
    private var loadedSlot: String? = null

    private val _plays = MutableStateFlow<List<Play>?>(null)

    /** Do mais novo para o mais velho; null até a primeira leitura do arquivo do usuário aberto ([load]). */
    val plays: StateFlow<List<Play>?> = _plays.asStateFlow()

    /** Lê o arquivo do usuário aberto, se ainda não leu. */
    suspend fun load() {
        mutex.withLock { loadedLocked() }
    }

    /** [video] tocou agora (o primeiro quadro apareceu): vai para o começo, sem repetir. */
    suspend fun record(video: Video, nowMs: Long = System.currentTimeMillis()) {
        if (Users.isGuest) return
        mutex.withLock {
            val list = listOf(Play(video, nowMs)) + loadedLocked().filter { it.video.id != video.id }
            val kept = list.take(MAX_KEPT)
            _plays.value = kept
            val target = Users.file(FILE)
            runCatching { io { target.parentFile?.mkdirs(); target.writeJson(serializer, kept) } }
        }
    }

    /** Outro usuário abriu: os clipes dele vêm do arquivo dele. */
    fun forget() {
        loadedSlot = null
        _plays.value = null
    }

    /** Só para os testes: começa sem nada lido. */
    internal fun reset() = forget()

    private suspend fun loadedLocked(): List<Play> {
        val slot = Users.slot
        _plays.value?.takeIf { loadedSlot == slot }?.let { return it }
        val list = if (Users.isGuest) emptyList() else io { read(Users.file(FILE, slot)) }
        loadedSlot = slot
        _plays.value = list
        return list
    }

    private fun read(file: File): List<Play> =
        if (!file.exists()) emptyList() else runCatching { file.readJson(serializer) }.getOrDefault(emptyList())
            .distinctBy { it.video.id }
            .sortedByDescending { it.atMs }
            .take(MAX_KEPT)
}
