package ytslim.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * As últimas buscas feitas na TV (1.0.22, pedido do Johan): digitar com o controle é o passo mais
 * lento, e a Busca vazia mostra estas para buscar de novo com um OK. Ficam no aparelho, na pasta do
 * usuário ([Users.dir]), e somem no Sign out. O convidado não guarda nenhuma. Só a TV usa.
 *
 * O arquivo tem uma busca por linha, da mais nova para a mais velha.
 */
object RecentSearches {
    const val FILE = "recent-searches.txt"
    const val MAX = 8

    /** Lê as buscas de [slot] (o usuário aberto quando a tela abriu). */
    suspend fun load(slot: String): List<String> = withContext(Dispatchers.IO) {
        if (Users.isGuest) return@withContext emptyList()
        runCatching { file(slot).takeIf { it.isFile }?.readLines().orEmpty() }.getOrDefault(emptyList())
            .map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX)
    }

    /** [query] no começo de [current], sem repetir (sem diferença de maiúsculas), até [MAX]. */
    fun added(current: List<String>, query: String): List<String> {
        val clean = query.replace('\n', ' ').trim()
        if (clean.isEmpty()) return current
        return (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(MAX)
    }

    suspend fun save(slot: String, searches: List<String>) = withContext(Dispatchers.IO) {
        if (Users.isGuest) return@withContext
        runCatching {
            val target = file(slot)
            if (searches.isEmpty()) {
                target.delete()
            } else {
                target.parentFile?.let { if (!it.exists()) it.mkdirs() }
                target.writeText(searches.joinToString("\n"))
            }
        }
    }

    private fun file(slot: String): File = Users.file(FILE, slot)
}
