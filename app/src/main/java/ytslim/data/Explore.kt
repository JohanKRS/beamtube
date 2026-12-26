package ytslim.data

import android.util.Log
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ln
import kotlin.random.Random

/** Um canal que um canal inscrito destaca na própria página ("Featured channels"). */
@Serializable
data class FeaturedChannel(val id: String, val name: String, val handle: String? = null, val photo: String? = null)

/** O que a página de um canal inscrito destaca, e quando ela foi lida. */
@Serializable
data class FeaturedSource(val name: String, val handle: String? = null, val scannedAt: Long, val featured: List<FeaturedChannel>)

/** Um canal que pode aparecer na Explore e quantos canais inscritos o destacam. */
data class Candidate(val channel: FeaturedChannel, val weight: Int)

/** Os vídeos de um canal sorteado: os recentes (a aba de vídeos) e os das prateleiras da página dele. */
@Serializable
data class ChannelVideos(val channel: FeaturedChannel, val recent: List<Video>, val older: List<Video>)

/**
 * A Explore (pedido do Johan, 2026-11-02): vídeos dos canais que os canais inscritos destacam,
 * misturando recentes e mais antigos, e um sorteio diferente a cada atualização. As regras puras
 * ficam aqui (testadas sem rede); a busca e o cache em [ExploreRepository].
 */
object ExploreRules {
    const val CHANNELS_PER_DRAW = 10
    const val RECENT_PER_CHANNEL = 2
    const val OLDER_PER_CHANNEL = 2

    /** Os recentes saem dos primeiros desta quantidade da aba de vídeos. */
    const val RECENT_WINDOW = 12

    /** Vídeo assistido até aqui (%) não volta na Explore. */
    const val WATCHED = 90

    /** A página de um canal inscrito é lida de novo depois disso. */
    const val RESCAN_AFTER_MS = 30L * 24 * 60 * 60 * 1000

    /** Os canais dos últimos sorteios (uns 4) ficam de fora do próximo, se der. */
    const val REMEMBER_CHANNELS = 40

    /**
     * Canal-irmão do mesmo criador (tradução, segundo canal, podcast), que não é descoberta:
     * "Veritasium em Português" e "2veritasium" de Veritasium, "Dinge Erklärt – Kurzgesagt" de
     * "Kurzgesagt – In a Nutshell", "Mentour Now!" de "Mentour Pilot". Vale só para o par: outro
     * canal inscrito que destaque o mesmo canal ainda conta.
     */
    fun isSibling(sourceName: String, sourceHandle: String?, featured: FeaturedChannel): Boolean =
        isSibling(
            source = compact(sourceName),
            sourceAt = compact(sourceHandle.orEmpty()),
            sourceFirst = firstBrandWord(sourceName),
            featured = featured,
        )

    private fun isSibling(source: String, sourceAt: String, sourceFirst: String?, featured: FeaturedChannel): Boolean {
        val name = compact(featured.name)
        val handle = compact(featured.handle.orEmpty())
        if (source.length >= 3 && (source in name || source in handle)) return true
        if (sourceAt.length >= 3 && (sourceAt in name || sourceAt in handle)) return true
        if (name.length >= 4 && name in source) return true
        // A primeira palavra do nome, se for marca ("Kurzgesagt", "Mentour"), e não um artigo.
        val first = sourceFirst ?: return false
        return first in words(featured.name)
    }

    /**
     * Os candidatos de todos os canais inscritos lidos: sem os já inscritos, os bloqueados e os
     * irmãos de quem destacou. O peso é quantos canais inscritos destacam o canal.
     */
    fun candidates(sources: Collection<FeaturedSource>, subscribed: Set<String>, blocked: Set<String>): List<Candidate> {
        val weights = LinkedHashMap<String, Int>()
        val channels = HashMap<String, FeaturedChannel>()
        val seenInSource = HashSet<String>()
        for (source in sources) {
            if (source.featured.isEmpty()) continue
            val sourceCompact = compact(source.name)
            val sourceAt = compact(source.handle.orEmpty())
            val sourceFirst = firstBrandWord(source.name)
            seenInSource.clear()
            for (featured in source.featured) {
                val id = featured.id
                if (id in subscribed || id in blocked) continue
                if (!seenInSource.add(id)) continue
                if (isSibling(sourceCompact, sourceAt, sourceFirst, featured)) continue
                weights[id] = (weights[id] ?: 0) + 1
                channels.getOrPut(id) { featured }
            }
        }
        return weights.map { (id, weight) -> Candidate(channels.getValue(id), weight) }
    }

    /**
     * Sorteia [count] canais, com mais chance para os destacados por mais canais inscritos
     * (Efraimidis–Spirakis). Os de [avoid] (os últimos sorteios) só entram se faltar canal.
     */
    fun draw(candidates: List<Candidate>, count: Int, avoid: Set<String>, random: Random): List<FeaturedChannel> {
        fun ranked(list: List<Candidate>) = list
            .map { it to ln(random.nextDouble().coerceAtLeast(Double.MIN_VALUE)) / it.weight }
            .sortedByDescending { it.second }
            .map { it.first.channel }
        val (fresh, recent) = candidates.partition { it.channel.id !in avoid }
        return (ranked(fresh) + ranked(recent)).take(count)
    }

    /**
     * Os vídeos que vão para a tela de um canal: [RECENT_PER_CHANNEL] dos recentes e
     * [OLDER_PER_CHANNEL] das prateleiras, sorteados; se um lado tiver poucos, o outro completa.
     * Alternados: recente, antigo, recente, antigo. Só entram os que passam por [keep] (os filtros
     * de data e duração da aba): o sorteio é feito entre eles.
     */
    fun pick(videos: ChannelVideos, filters: ContentFilters, random: Random, keep: (Video) -> Boolean = { true }): List<Video> {
        fun usable(list: List<Video>) = list.filter {
            !it.isShorts && !it.isLive && !it.isUpcoming && it.percentWatched < WATCHED && keep(it) && !TopicRules.isExcluded(it, filters)
        }
        val recentPool = usable(videos.recent.take(RECENT_WINDOW)).shuffled(random)
        val recentIds = videos.recent.mapTo(HashSet()) { it.id }
        val olderPool = usable(videos.older.filter { it.id !in recentIds }).distinctBy { it.id }.shuffled(random)
        val wanted = RECENT_PER_CHANNEL + OLDER_PER_CHANNEL
        val recent = recentPool.take(maxOf(RECENT_PER_CHANNEL, wanted - olderPool.size))
        val older = olderPool.take(wanted - recent.size)
        val out = ArrayList<Video>()
        for (i in 0 until maxOf(recent.size, older.size)) {
            recent.getOrNull(i)?.let(out::add)
            older.getOrNull(i)?.let(out::add)
        }
        return out
    }

    /**
     * Junta os canais em rodadas (o 1º vídeo de cada canal, depois o 2º…), para a tela não ter
     * quatro vídeos do mesmo canal seguidos. Um vídeo repetido fica na primeira posição.
     */
    fun mix(perChannel: List<List<Video>>, skip: Set<String> = emptySet()): List<Video> =
        buildList { mixInto(this, perChannel, HashSet(skip)) }

    private fun mixInto(out: MutableList<Video>, perChannel: List<List<Video>>, seen: MutableSet<String>) {
        for (i in 0 until (perChannel.maxOfOrNull { it.size } ?: 0)) {
            perChannel.forEach { list -> list.getOrNull(i)?.takeIf { seen.add(it.id) }?.let(out::add) }
        }
    }

    /**
     * A lista da tela: em cada sorteio, [pick] de cada canal e [mix] em rodadas, com a ordem dos
     * canais embaralhada; um vídeo que já apareceu num sorteio anterior não se repete. A semente
     * de cada sorteio fixa a escolha, então mudar um filtro refaz a lista sem ler nada de novo.
     */
    fun screen(draws: List<ExploreDraw>, filters: ContentFilters, keep: (Video) -> Boolean = { true }): List<Video> =
        screen(draws, filters, HashSet(), keep)

    internal fun screen(
        draws: List<ExploreDraw>,
        filters: ContentFilters,
        seen: MutableSet<String>,
        keep: (Video) -> Boolean,
    ): List<Video> = buildList {
        draws.forEach { draw ->
            val picks = draw.channels.mapIndexed { i, channel -> pick(channel, filters, Random(draw.seed + i + 1), keep) }
            mixInto(this, picks.shuffled(Random(draw.seed)), seen)
        }
    }

    /**
     * Os canais sorteados que têm vídeo na tela ([videos], o que [screen] escolheu depois dos
     * filtros), na ordem em que aparecem: a fileira de fotos ao lado dos filtros na TV (1.0.24, ideia
     * do Johan para o espaço vazio da linha). Um canal sem vídeo que passe nos filtros fica de fora.
     */
    fun onScreen(draws: List<ExploreDraw>, videos: List<Video>): List<FeaturedChannel> {
        if (draws.isEmpty() || videos.isEmpty()) return emptyList()
        val byId = HashMap<String, FeaturedChannel>()
        draws.forEach { draw -> draw.channels.forEach { item -> byId.getOrPut(item.channel.id) { item.channel } } }
        val seen = HashSet<String>()
        return videos.mapNotNull { v -> v.channelId?.takeIf { seen.add(it) }?.let(byId::get) }
    }

    /**
     * Só os vídeos do próprio canal (as prateleiras também mostram participações em outros
     * canais), já com o id e o nome do canal, que a página do canal não manda em cada vídeo.
     * "3Blue1Brown and PolyaMath" é do 3Blue1Brown; "Numberphile and 3Blue1Brown", não.
     */
    fun ownVideos(channel: FeaturedChannel, videos: List<Video>): List<Video> {
        val name = TopicRules.normalize(channel.name)
        return videos
            .filter { v ->
                val cn = v.channelName
                cn.isNullOrBlank() || cn.equals(channel.name, ignoreCase = true) || TopicRules.normalize(cn).startsWith(name)
            }
            .map { it.copy(channelId = it.channelId ?: channel.id, channelName = it.channelName ?: channel.name) }
    }

    /** O @ de um canal pelo que mais aparece nos autores dos vídeos dele ("Veritasium • @veritasium"). */
    fun handleOf(authors: List<String?>): String? = authors
        .flatMap { it.orEmpty().split('•').map(String::trim) }
        .filter { it.startsWith("@") }
        .groupingBy { it }.eachCount()
        .maxByOrNull { it.value }?.key

    private fun compact(text: String) = TopicRules.normalize(text).replace(" ", "")

    private fun words(text: String) = TopicRules.normalize(text).split(' ').filter { it.isNotEmpty() }

    private fun firstBrandWord(text: String): String? = words(text).firstOrNull()?.takeIf { it.length >= 4 }
}

/** O cache da Explore no aparelho: o que cada canal inscrito destaca e os canais dos últimos sorteios. */
@Serializable
data class ExploreCache(
    val sources: Map<String, FeaturedSource> = emptyMap(),
    val recent: List<String> = emptyList(),
)

/**
 * Um sorteio da Explore: os vídeos de cada canal sorteado (a escolha do que vai para a tela é de
 * [ExploreRules.screen], com [seed]), os ids de todos os sorteados e se ainda há canais.
 */
@Serializable
class ExploreDraw(val channels: List<ChannelVideos>, val ids: List<String>, val hasMore: Boolean, val seed: Long) {
    /** Os mesmos canais com outra semente: outra escolha de vídeos de cada um, em outra ordem. */
    fun reshuffled(random: Random = Random.Default) = ExploreDraw(channels, ids, hasMore, random.nextLong())
}

/** O sorteio guardado para a próxima abertura da Explore ([ExploreRepository.next]). */
@Serializable
private class SavedDraw(val savedAt: Long, val draw: ExploreDraw)

/**
 * A busca da Explore. Lê a página dos canais inscritos (um pedido por canal, guardado por
 * [ExploreRules.RESCAN_AFTER_MS] num arquivo do app), sorteia os canais destacados e lê a página
 * de cada canal sorteado, que traz os vídeos recentes e as prateleiras com os mais antigos.
 */
object ExploreRepository {
    private const val TAG = "BeamTube"
    /** Canais inscritos lidos de uma vez antes do primeiro sorteio (até [FIRST_BATCHES] vezes, até ter [MIN_CANDIDATES]). */
    private const val FIRST_SCAN = 12
    private const val FIRST_BATCHES = 3
    private const val MIN_CANDIDATES = 30
    private const val SAVE_EVERY = 24
    private const val PARALLEL = 4
    private const val BACKGROUND_PARALLEL = 2

    /** Na pasta de cada usuário ([Users]): os canais destacados vêm das inscrições da conta. */
    private val file: File get() = Users.file("explore.json")
    /** Os últimos canais sorteados ficam num arquivo minúsculo para não regravar o explore.json inteiro a cada sorteio. */
    private val recentFile: File get() = Users.file("explore-recent.json")
    private val recentSerializer = ListSerializer(String.serializer())
    private val mutex = Mutex()
    private val recentMutex = Mutex()
    private var cache: ExploreCache? = null
    private var recentCache: List<String>? = null
    private val scanning = AtomicBoolean(false)

    /** Outro usuário abriu: o cache dele vem do arquivo dele. */
    fun forget() {
        cache = null
        recentCache = null
    }

    /**
     * Um sorteio novo de canais, sem os que já estão na tela ([shown]), com os vídeos de cada um.
     * Lança um erro se não deu para ler as inscrições (sem login ou sem rede).
     */
    suspend fun draw(shown: Set<String> = emptySet(), random: Random = Random.Default): ExploreDraw =
        withContext(Dispatchers.Default) {
            val subscribed = FeedRepository.subscribedChannels() ?: error("Couldn't read your subscriptions.")
            val ids = subscribed.mapTo(HashSet()) { it.id }
            val filters = SettingsRepository.current().filters
            suspend fun candidates() = ExploreRules.candidates(load().sources.filterKeys { it in ids }.values, ids, filters.blockedIds)

            // A primeira vez: lê alguns canais inscritos já, até ter o que sortear; o resto vai depois.
            var candidates = candidates()
            repeat(FIRST_BATCHES) {
                if (candidates.size >= MIN_CANDIDATES) return@repeat
                val sources = load().sources
                val unread = subscribed.filter { it.id !in sources }
                if (unread.isEmpty()) return@repeat
                scan(unread.shuffled(random).take(FIRST_SCAN), PARALLEL)
                candidates = candidates()
            }
            scanRestLater(stale(subscribed))

            val chosen = ExploreRules.draw(candidates, ExploreRules.CHANNELS_PER_DRAW, loadRecent().toSet() + shown, random)
                .filter { it.id !in shown }
            ChannelPhotos.putAll(chosen.mapNotNull { c -> c.photo?.let { c.id to it } }.toMap())
            val gate = Semaphore(PARALLEL)
            val videos = coroutineScope {
                chosen.map { channel ->
                    async {
                        gate.withPermit {
                            runCatching { videosOf(channel) }.onFailure { Log.w(TAG, "explore: no videos from ${channel.id}", it) }.getOrNull()
                        }
                    }
                }.awaitAll()
            }.filterNotNull()
            remember(chosen.map { it.id })
            val hasMore = candidates.size > shown.size + chosen.size
            Log.i(TAG, "explore: ${subscribed.size} subscriptions, ${load().sources.count { it.key in ids }} read, " +
                "${candidates.size} candidates, ${chosen.size} drawn, ${videos.size} with videos, ${videos.sumOf { it.recent.size + it.older.size }} videos")
            ExploreDraw(videos, chosen.map { it.id }, hasMore, random.nextLong())
        }

    /**
     * Lê em segundo plano as páginas dos canais inscritos que faltam ou ficaram velhas, para a
     * Explore abrir mais rápido. O feed chama depois de ler as inscrições.
     */
    fun prepare() {
        AppScope.launch(Dispatchers.Default) {
            val subscribed = FeedRepository.subscribedChannels() ?: return@launch
            scanRestLater(stale(subscribed))
        }
    }

    private suspend fun stale(subscribed: List<Channel>): List<Channel> {
        val sources = load().sources
        val limit = System.currentTimeMillis() - ExploreRules.RESCAN_AFTER_MS
        return subscribed.filter { (sources[it.id]?.scannedAt ?: 0) < limit }
    }

    /** O que a página de um canal mostra: os destaques e os vídeos (recentes e das prateleiras). */
    private suspend fun page(channelId: String): List<MediaGroup> = io { EngineDirect.channel(channelId) }

    internal suspend fun videosOf(channel: FeaturedChannel): ChannelVideos = withContext(Dispatchers.Default) {
        val groups = page(channel.id)
        val videoGroups = groups.map { g -> g.mediaItems.orEmpty().mapNotNull { it.toVideo() }.filterNot { it.isShorts } to g }
            .filter { it.first.isNotEmpty() }
        // A aba de vídeos é a paginada (as prateleiras não seguem), como na página do canal.
        val recentGroup = videoGroups.firstOrNull { it.second.nextPageKey != null } ?: videoGroups.firstOrNull()
        val recent = recentGroup?.first.orEmpty()
        val older = videoGroups.filter { it !== recentGroup }.flatMap { it.first }
        ChannelVideos(channel, ExploreRules.ownVideos(channel, recent), ExploreRules.ownVideos(channel, older))
    }

    /** Lê a página de cada canal inscrito em [channels] e guarda o que ele destaca, de [SAVE_EVERY] em [SAVE_EVERY]. */
    private suspend fun scan(channels: List<Channel>, parallel: Int) {
        val gate = Semaphore(parallel)
        channels.chunked(SAVE_EVERY).forEach { chunk ->
            val read = coroutineScope {
                chunk.map { channel ->
                    async {
                        gate.withPermit {
                            runCatching { channel.id to sourceOf(channel) }
                                .onFailure { Log.w(TAG, "explore: couldn't read ${channel.id}", it) }
                                .getOrNull()
                        }
                    }
                }.awaitAll()
            }.filterNotNull()
            if (read.isNotEmpty()) save { it.copy(sources = it.sources + read) }
        }
    }

    /** Os canais inscritos que faltam ler (ou que ficaram velhos), sem segurar a tela; uma leitura por vez. */
    private fun scanRestLater(stale: List<Channel>) {
        if (stale.isEmpty() || !scanning.compareAndSet(false, true)) return
        AppScope.launch(Dispatchers.Default) {
            try {
                scan(stale, BACKGROUND_PARALLEL)
            } finally {
                scanning.set(false)
            }
        }
    }

    internal suspend fun sourceOf(channel: Channel): FeaturedSource = withContext(Dispatchers.Default) {
        val items = page(channel.id).flatMap { it.mediaItems.orEmpty() }
        val featured = items.mapNotNull { item ->
            if (item.videoId != null) return@mapNotNull null
            val found = (item.toSearchItem() as? SearchItem.ChannelItem)?.channel ?: return@mapNotNull null
            // Os itens das abas ("Videos", "Shorts") apontam para o próprio canal.
            if (found.id == channel.id || !found.id.startsWith("UC")) return@mapNotNull null
            FeaturedChannel(found.id, found.title, ExploreRules.handleOf(listOf(item.secondTitle?.toString())), found.thumbnailUrl)
        }.distinctBy { it.id }
        val handle = ExploreRules.handleOf(items.filter { it.videoId != null }.map { it.author })
        FeaturedSource(channel.title, handle, System.currentTimeMillis(), featured)
    }

    private suspend fun remember(channels: List<String>) = recentMutex.withLock {
        val current = loadRecentLocked()
        val updated = ((current - channels.toSet()) + channels).takeLast(ExploreRules.REMEMBER_CHANNELS)
        recentCache = updated
        io { runCatching { recentFile.writeJson(recentSerializer, updated) } }
    }

    /** Mais velho que isso, o sorteio guardado não aparece (o mesmo prazo das listas guardadas). */
    const val NEXT_MAX_AGE_MS = ListCache.MAX_AGE_MS

    /** O sorteio da próxima abertura, na pasta de cada usuário (sair da conta apaga). */
    const val NEXT_FILE = "explore-next.json"

    private fun nextFile(slot: String = Users.slot): File = Users.file(NEXT_FILE, slot)

    /**
     * O sorteio preparado para esta abertura ([prepareNext]), se houver um com menos de
     * [NEXT_MAX_AGE_MS]: a Explore abre na hora com ele (1.0.11, pedido do Johan), em vez de esperar a
     * leitura das páginas dos canais. Fica no arquivo até o próximo ficar pronto, então abrir de
     * novo antes disso mostra o mesmo.
     */
    suspend fun next(nowMs: Long = System.currentTimeMillis()): ExploreDraw? = io {
        runCatching { nextFile().readJson(SavedDraw.serializer()) }.getOrNull()
    }?.takeIf { nowMs - it.savedAt in 0..NEXT_MAX_AGE_MS && it.draw.channels.isNotEmpty() }?.draw

    /**
     * Sorteia por trás o que a próxima abertura da Explore mostra, sem os canais que estão na tela
     * ([shown]). Fica com o usuário que estava aberto no começo: se outro abrir no meio, nada é guardado.
     */
    suspend fun prepareNext(shown: Set<String>) {
        val slot = Users.slot
        val draw = draw(shown)
        if (Users.slot == slot) saveNext(draw, slot = slot)
    }

    internal suspend fun saveNext(draw: ExploreDraw, nowMs: Long = System.currentTimeMillis(), slot: String = Users.slot) {
        if (draw.channels.isEmpty()) return
        io { runCatching { nextFile(slot).writeJson(SavedDraw.serializer(), SavedDraw(nowMs, draw)) } }
    }

    private suspend fun load(): ExploreCache = mutex.withLock { loadLocked() }

    private suspend fun loadLocked(): ExploreCache = cache ?: io {
        runCatching { file.readJson(ExploreCache.serializer()) }.getOrNull() ?: ExploreCache()
    }.also { cache = it }

    private suspend fun loadRecent(): List<String> = recentMutex.withLock { loadRecentLocked() }

    private suspend fun loadRecentLocked(): List<String> = recentCache ?: (io {
        runCatching { recentFile.readJson(recentSerializer) }.getOrNull()
    } ?: load().recent).also { recentCache = it }

    private suspend fun save(change: (ExploreCache) -> ExploreCache) = mutex.withLock {
        val updated = change(loadLocked())
        cache = updated
        io { file.writeJson(ExploreCache.serializer(), updated) }
    }
}
