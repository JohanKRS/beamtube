package ytslim.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * As listas da biblioteca (playlists e Histórico) guardadas no aparelho (pedido do Johan,
 * 2026-11-03): abrem na hora com o que apareceu da última vez, e a lista da conta chega por trás.
 */
object ListCache {
    /** Mais velha que isso, a lista guardada não aparece. */
    const val MAX_AGE_MS = 14L * 24 * 60 * 60 * 1000

    /** Quantos vídeos de cada lista ficam guardados (o começo dela). */
    const val MAX_VIDEOS = 300

    @Serializable
    data class Saved(val savedAt: Long, val title: String? = null, val videos: List<Video> = emptyList())

    /** A lista das Recomendações (os outros nomes são playlists e o Histórico). */
    const val RECOMMENDED = "recommended"

    /** A pasta, dentro da de cada usuário ([Users]). */
    const val DIR = "lists"

    private const val MAX_MEM = 8
    private val SAFE_KEY = Regex("[^A-Za-z0-9_-]")
    private val dir: File get() = Users.file(DIR)
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val clearLock = Mutex()
    private val mem = object : LinkedHashMap<String, Saved>(MAX_MEM + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Saved>?) = size > MAX_MEM
    }

    // A extensão para ConcurrentMap preserva uma única trava por arquivo também no Android 6.
    private fun lockFor(file: File): Mutex = locks.getOrPut(file.absolutePath) { Mutex() }

    /** A lista [key] guardada, se houver uma com menos de [MAX_AGE_MS]. */
    suspend fun read(key: String, nowMs: Long = System.currentTimeMillis()): Saved? {
        val target = file(key)
        val path = target.absolutePath
        synchronized(mem) { mem[path] }?.let { cached ->
            return cached.takeIf { nowMs - it.savedAt in 0..MAX_AGE_MS && it.videos.isNotEmpty() }
        }
        return lockFor(target).withLock {
            synchronized(mem) { mem[path] }?.let { cached ->
                return@withLock cached.takeIf { nowMs - it.savedAt in 0..MAX_AGE_MS && it.videos.isNotEmpty() }
            }
            io {
                if (!target.exists()) return@io null
                val raw = runCatching { target.readJson(Saved.serializer()) }.getOrNull() ?: return@io null
                val repaired = repair(raw)
                synchronized(mem) { mem[path] = repaired }
                repaired.takeIf { nowMs - it.savedAt in 0..MAX_AGE_MS && it.videos.isNotEmpty() }
            }
        }
    }

    suspend fun save(key: String, title: String?, videos: List<Video>, nowMs: Long = System.currentTimeMillis()) {
        val targetDir = dir
        val target = file(key, targetDir)
        val saved = repair(Saved(nowMs, title, videos.take(MAX_VIDEOS)))
        lockFor(target).withLock {
            synchronized(mem) { mem[target.absolutePath] = saved }
            runCatching {
                io {
                    target.writeJson(Saved.serializer(), saved)
                }
            }
        }
    }

    /** Apaga as listas guardadas do usuário aberto. */
    suspend fun clear() = clearLock.withLock {
        val targetDir = dir
        val prefix = targetDir.absolutePath
        synchronized(mem) { mem.keys.removeAll { it.startsWith(prefix) } }
        io { targetDir.deleteRecursively() }
    }

    /** Esquece o cache em memória (troca de usuário ou arquivos apagados no Sign out). */
    fun forget() = synchronized(mem) { mem.clear() }

    /** Listas guardadas antes da correção dos Recomendados podem estar sem channelName. */
    private fun repair(saved: Saved): Saved {
        var changed = false
        val fixed = saved.videos.map { v ->
            val name = Handles.resolveChannelName(v.channelName, v.info)
            val info = Handles.strip(v.info)
            if (name == v.channelName && info == v.info) {
                v
            } else {
                changed = true
                v.copy(channelName = name, info = info)
            }
        }
        return if (changed) saved.copy(videos = fixed) else saved
    }

    private fun file(key: String, dir: File = this.dir) = File(dir, key.replace(SAFE_KEY, "_") + ".json")
}
