package ytslim.data

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Inscrição em playlists (o YouTube não tem). Decisão do Johan: a lista de inscrições são as
 * playlists de outros canais salvas na conta, para ser a mesma em todos os aparelhos.
 * Inscrever = salvar na biblioteca; cancelar = tirar da biblioteca.
 */
object PlaylistSubscriptions {
    /** Qualquer vídeo serve: a lista de "salvar em" traz só as playlists do próprio usuário. */
    private const val PROBE_VIDEO = "jNQXAC9IVRw"

    /** Páginas lidas por playlist. Playlists muito grandes em ordem "mais antigos primeiro" passam disso. */
    private const val MAX_PAGES = 10
    private const val PARALLEL = 4
    private const val OWN_MAX_AGE_MS = 60_000L

    private val ownLock = Any()
    private var lastOwn: Pair<Long, Set<String>>? = null
    private var ownInFlight: Pair<Int, Deferred<Set<String>?>>? = null
    private var ownGeneration = 0

    /** O que já estava em cada playlist inscrita, de cada usuário ([Users]). */
    private val ledgers = HashMap<String, LedgerStore>()
    private val ledger: LedgerStore
        get() {
            val file = Users.file("playlist_ledger.json")
            return synchronized(ledgers) { ledgers.getOrPut(file.absolutePath) { LedgerStore(file) } }
        }

    /** Outro usuário abriu: os IDs das playlists próprias eram da conta anterior. */
    fun forgetOwn() = synchronized(ownLock) {
        ownGeneration++
        lastOwn = null
        ownInFlight = null
    }

    /** IDs das playlists do próprio usuário (com Assistir mais tarde). null se não deu para saber. */
    suspend fun ownPlaylistIds(maxAgeMs: Long = OWN_MAX_AGE_MS): Set<String>? {
        val now = System.currentTimeMillis()
        val deferred = synchronized(ownLock) {
            if (maxAgeMs > 0) {
                lastOwn?.let { (at, ids) -> if (now - at < maxAgeMs) return ids }
                ownInFlight?.second?.takeIf { !it.isCompleted }?.let { return@synchronized it }
            }
            val gen = ownGeneration
            AppScope.async(Dispatchers.IO) {
                try {
                    val ids = runCatching {
                        Engine.mediaItems.getPlaylistsInfo(PROBE_VIDEO).orEmpty().mapNotNullTo(HashSet()) { it.playlistId }
                    }.getOrNull()?.takeIf { it.isNotEmpty() }
                    if (ids != null) {
                        synchronized(ownLock) {
                            if (ownGeneration == gen) lastOwn = System.currentTimeMillis() to ids
                        }
                    }
                    ids
                } finally {
                    synchronized(ownLock) {
                        if (ownInFlight?.first == gen) ownInFlight = null
                    }
                }
            }.also { ownInFlight = gen to it }
        }
        return deferred.await()
    }

    /** Playlist de outro canal? Mixes ("RD…") e listas embutidas (WL, LL) ficam de fora. */
    fun isForeign(playlistId: String?, own: Set<String>): Boolean =
        playlistId != null && playlistId.length >= 5 && !playlistId.startsWith("RD") && playlistId !in own

    /** As playlists inscritas: as de outros canais que estão salvas na conta. */
    suspend fun subscribed(): List<Playlist> = coroutineScope {
        val ownDeferred = async { ownPlaylistIds() }
        val allDeferred = async { LibraryRepository.playlists(maxAgeMs = LibraryRepository.PLAYLISTS_MAX_AGE_MS) }
        val own = ownDeferred.await() ?: return@coroutineScope emptyList()
        allDeferred.await().filter { isForeign(it.playlistId, own) }
    }

    sealed interface Status {
        /** Playlist do próprio usuário, ou não deu para saber: sem botão de inscrição. */
        data object NotApplicable : Status
        data class Foreign(val subscribed: Boolean) : Status
    }

    suspend fun status(playlistId: String?): Status = status(playlistId, ownPlaylistIds())

    internal suspend fun status(playlistId: String?, own: Set<String>?): Status {
        val ownIds = own ?: return Status.NotApplicable
        if (!isForeign(playlistId, ownIds)) return Status.NotApplicable
        val saved = LibraryRepository.playlists(maxAgeMs = LibraryRepository.PLAYLISTS_MAX_AGE_MS).any { it.playlistId == playlistId }
        return Status.Foreign(saved)
    }

    suspend fun subscribe(playlist: Playlist) {
        val id = requireNotNull(playlist.playlistId)
        io { EngineDirect.savePlaylist(id) }
        LibraryRepository.forgetPlaylists()
        // O que já está na playlist agora não é "novo".
        fetchAll(playlist)?.let { videos -> ledger.record(id, videos.map { it.id }, System.currentTimeMillis()) }
    }

    suspend fun unsubscribe(playlistId: String) {
        // O motor, se não conseguir tirar uma playlist alheia da biblioteca, tenta APAGAR a playlist
        // como se fosse do usuário. Por isso só seguimos com a lista de playlists próprias em mãos.
        val own = checkNotNull(ownPlaylistIds()) { "Couldn't check your playlists" }
        check(isForeign(playlistId, own)) { "This is your own playlist" }
        io { Engine.mediaItems.removePlaylist(playlistId) }
        LibraryRepository.forgetPlaylists()
    }

    /**
     * Vídeos que entraram nas playlists inscritas depois da inscrição, sem os de canais
     * inscritos (esses já vêm pelo feed dos canais).
     */
    suspend fun newVideos(subscribedChannels: Set<String>): List<Timed> = coroutineScope {
        val gate = Semaphore(PARALLEL)
        subscribed().map { playlist ->
            async { gate.withPermit { newIn(playlist, subscribedChannels) } }
        }.awaitAll().flatten()
    }

    private suspend fun newIn(playlist: Playlist, subscribedChannels: Set<String>): List<Timed> {
        val id = playlist.playlistId ?: return emptyList()
        // Se a leitura falhar no meio, não atualiza: senão a parte que faltou viraria "nova" depois.
        val videos = fetchAll(playlist) ?: return emptyList()
        val fresh = Ledger.newSince(ledger.record(id, videos.map { it.id }, System.currentTimeMillis()))
        return videos
            .filter { it.id in fresh && (it.channelId == null || it.channelId !in subscribedChannels) }
            .map { Timed(it.copy(fromPlaylist = playlist.title), fresh.getValue(it.id)) }
    }

    private suspend fun fetchAll(playlist: Playlist): List<Video>? = runCatching {
        var page = LibraryRepository.playlistVideos(playlist)
        val videos = page.videos.toMutableList()
        repeat(MAX_PAGES - 1) {
            if (!page.hasMore) return@runCatching videos
            page = LibraryRepository.more(page)
            videos += page.videos
        }
        videos
    }.getOrNull()
}
