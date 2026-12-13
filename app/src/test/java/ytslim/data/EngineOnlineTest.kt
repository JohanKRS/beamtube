package ytslim.data

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.mediaserviceinterfaces.data.SearchOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

/**
 * Valida o motor contra o YouTube de verdade, sem login (o que dá para checar fora do aparelho).
 *
 * Roda só com: ./gradlew :app:testAppDebugUnitTest -Pytslim.online=true --tests '*EngineOnlineTest*'
 */
@RunWith(RobolectricTestRunner::class)
class EngineOnlineTest {

    @Before
    fun setUp() {
        assumeTrue("teste online desligado", System.getProperty("ytslim.online") == "true")
        // O motor em debug loga o corpo de toda resposta (inclusive JS de vários MB): silencia.
        quietLoggers.forEach { it.level = java.util.logging.Level.WARNING }
        Engine.init(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun signInCodeIsIssued() {
        val code = try {
            withMainLooper { AuthRepository.signIn().first() }
        } finally {
            printEngineWarnings()
        }
        println("[online] código de login: $code")
        assertTrue(code is AuthRepository.SignInEvent.Code && code.code.isNotBlank())
    }

    /**
     * Passa por todos os clientes do YouTube que o motor conhece. Aqui no JVM não existe o V8,
     * então os clientes que precisam decifrar URLs falham; no aparelho eles funcionam.
     * O que importa: algum cliente entrega formatos DASH, o MPD do motor passa no parser do
     * Media3 e a faixa original continua marcada depois do parser.
     */
    @Test
    fun multiAudioVideoHasOriginalTrackInManifest() = checkVideo(MULTI_AUDIO_VIDEO, expectOriginal = true)

    @Test
    fun regularVideoBuildsManifest() = checkVideo(REGULAR_VIDEO, expectOriginal = false)

    @Test
    fun publicPlaylistOpensByIdAndPages() = withMainLooper {
        val found = Engine.content.getSearch("lofi hip hop", SearchOptions.TYPE_PLAYLIST).orEmpty()
            .flatMap { it.mediaItems.orEmpty() }
        found.take(5).forEach { println("[online] busca: tipo=${it.type} playlist=${it.playlistId} canal=${it.channelId} ${it.title}") }
        val playlistItem = found.firstOrNull { it.playlistId != null || it.channelId?.startsWith("VL") == true }
        assertNotNull("busca sem playlists", playlistItem)
        val playlistId = playlistItem!!.playlistId ?: playlistItem.channelId!!.removePrefix("VL")
        println("[online] playlist: ${playlistItem.title} ($playlistId)")

        // É assim que uma inscrição em playlist vai abrir a playlist: só pelo id.
        val page = LibraryRepository.playlistVideos(
            Playlist(browseId = "VL$playlistId", params = null, playlistId = playlistId, title = "", info = null, thumbnailUrl = null),
        )
        println("[online] vídeos na primeira página: ${page.videos.size}, tem mais: ${page.hasMore}")
        page.videos.take(3).forEach { println("[online]   ${it.id} | ${it.title} | canal=${it.channelId} ${it.channelName}") }
        assertTrue(page.videos.isNotEmpty())
        assertTrue("vídeos sem canal", page.videos.any { it.channelId != null })
        if (page.hasMore) {
            val more = LibraryRepository.more(page)
            println("[online] segunda página: ${more.videos.size}")
        }
    }

    /** A busca com filtros, as sugestões e a página do canal (achado pela própria busca). */
    @Test
    fun searchFiltersSuggestionsAndChannelPage() = withMainLooper {
        val mixed = SearchRepository.search("3blue1brown", SearchFilters())
        println("[online] busca: ${mixed.items.size} itens, tem mais: ${mixed.hasMore}")
        mixed.items.take(6).forEach { println("[online]   $it".take(160)) }
        assertTrue(mixed.items.any { it is SearchItem.VideoItem })
        assertTrue(mixed.hasMore)
        val more = SearchRepository.more(mixed)
        println("[online] segunda página: ${more.items.size}")
        assertTrue(more.items.isNotEmpty())

        assertTrue("playlist lida como vídeo", mixed.items.filterIsInstance<SearchItem.VideoItem>().none { it.video.durationMs == 0L })

        // Duração + tipo + data: a tabela do motor não tem essa combinação.
        val long = SearchRepository.search(
            "linear algebra",
            SearchFilters(date = UploadDate.YEAR, duration = SearchDuration.OVER_20, type = ResultType.VIDEO, sort = SortBy.VIEWS),
        )
        val videos = long.items.filterIsInstance<SearchItem.VideoItem>().map { it.video }
        println("[online] filtrada: ${long.items.size} itens; minutos: ${videos.take(8).map { it.durationMs / 60_000 }}; ${videos.take(4).map { it.info }}")
        assertTrue(videos.isNotEmpty())
        assertTrue("tipo ignorado", long.items.all { it is SearchItem.VideoItem })
        assertTrue("filtro de duração ignorado", videos.filter { it.durationMs > 0 }.all { it.durationMs >= 20 * 60_000 })

        val suggestions = SearchRepository.suggestions("kotlin corou")
        println("[online] sugestões: $suggestions")
        assertTrue(suggestions.isNotEmpty())

        val channels = SearchRepository.search("3blue1brown", SearchFilters(type = ResultType.CHANNEL))
            .items.filterIsInstance<SearchItem.ChannelItem>()
        println("[online] canais: ${channels.take(3).map { it.channel.id + " " + it.channel.title }}")
        val channel = channels.first().channel
        val page = ChannelRepository.channel(channel.id)
        println("[online] canal ${channel.title}: ${page.videos.videos.size} vídeos, tem mais: ${page.videos.hasMore}, " +
            "playlists: ${page.playlists.take(5).map { it.title }}")
        assertTrue(page.videos.videos.isNotEmpty())
        assertTrue(page.videos.videos.none { it.isShorts })
    }

    /**
     * A Explore com páginas de canal reais: o que um canal destaca (sem os irmãos) e os vídeos
     * recentes e das prateleiras de um canal destacado, só os do próprio canal.
     */
    @Test
    fun exploreReadsFeaturedChannelsAndTheirVideos() = withMainLooper {
        val source = ExploreRepository.sourceOf(Channel(THREE_BLUE_ONE_BROWN, "3Blue1Brown", null, null))
        println("[online] 3Blue1Brown (${source.handle}) destaca: ${source.featured.joinToString { it.name + " " + it.handle }}")
        assertTrue(source.featured.any { it.name == "Mathologer" })
        assertTrue("o próprio canal entrou", source.featured.none { it.id == THREE_BLUE_ONE_BROWN })

        val veritasium = ExploreRepository.sourceOf(Channel(VERITASIUM, "Veritasium", null, null))
        val kept = veritasium.featured.filterNot { ExploreRules.isSibling(veritasium.name, veritasium.handle, it) }
        println("[online] Veritasium destaca: ${veritasium.featured.size}; sem os irmãos: ${kept.joinToString { it.name }}")
        assertTrue(kept.none { it.name.contains("Veritasium", ignoreCase = true) })

        val featured = source.featured.firstOrNull { it.name == "Mathologer" } ?: source.featured.first()
        val videos = ExploreRepository.videosOf(featured)
        println("[online] ${featured.name}: ${videos.recent.size} recentes, ${videos.older.size} das prateleiras")
        videos.older.take(4).forEach { println("[online]   ${it.title.take(60)} | ${it.channelName} | ${it.info}") }
        assertTrue(videos.recent.isNotEmpty())
        assertTrue((videos.recent + videos.older).all { it.channelId == featured.id })
        // Os filtros da aba (data, duração, mais vistos) leem a idade, a duração e as visualizações de cada vídeo.
        val all = videos.recent + videos.older
        val dated = all.count { (RelativeTime.agoMs(it.published) ?: RelativeTime.agoMs(it.info)) != null }
        val timed = all.count { it.durationMs > 0 }
        val viewed = all.count { ViewCount.parse(it.info) != null }
        println("[online] de ${all.size}: $dated com data, $timed com duração, $viewed com visualizações")
        all.take(3).forEach { println("[online]   ${it.title.take(40)} | published=${it.published} | info=${it.info} | ${it.durationMs} ms") }
        assertTrue("faltou a data dos vídeos do canal", dated >= all.size * 3 / 4)
        assertTrue("faltou a duração dos vídeos do canal", timed >= all.size * 3 / 4)
        val picked = ExploreRules.pick(videos, ContentFilters(), kotlin.random.Random(1))
        println("[online] sorteados: ${picked.joinToString { it.title.take(40) }}")
        assertTrue(picked.size == ExploreRules.RECENT_PER_CHANNEL + ExploreRules.OLDER_PER_CHANNEL)
    }

    private fun checkVideo(videoId: String, expectOriginal: Boolean) {
        var manifests = 0
        var originalSurvived = false
        var needsV8 = 0
        for (i in 0 until CLIENTS_TO_TRY) {
            // Sem V8 nenhum cliente passa; não adianta esperar os 12.
            if (needsV8 >= 2 && manifests == 0) break
            val attempt = runCatching { Engine.mediaItems.getFormatInfo(videoId) }
            if (attempt.exceptionOrNull()?.message?.contains("J2V8") == true) needsV8++
            val info = attempt.getOrNull()
            val client = info?.clientInfo?.clientName
            when {
                info == null -> println("[online] $videoId: erro (${attempt.exceptionOrNull()?.message?.take(90)})")
                info.isUnplayable -> println("[online] $videoId [$client]: indisponível (${info.playabilityReason})")
                else -> {
                    val stream = PlaybackRepository.pickStream(info)
                    val labels = info.adaptiveFormats.orEmpty().filter { it.mimeType?.startsWith("audio/") == true }
                        .mapNotNull { it.language }.distinct()
                    println("[online] $videoId [$client]: ${stream?.let { it::class.simpleName } ?: "nada tocável (sabr=${info.containsSabrFormats()})"}, áudio=$labels")
                    // O preview ao arrastar a barra: a primeira folha do storyboard, se o cliente mandou.
                    val board = Storyboard.from(runCatching { info.createStoryboard() }.getOrNull())
                    println("[online]     storyboard: ${board?.let { "${it.cols}x${it.rows} a cada ${it.intervalMs} ms, ${it.url(0)}" } ?: "nenhum"}")
                    if (stream is Stream.DashManifest) {
                        manifests++
                        val manifest = DashManifestParser().parse(Uri.EMPTY, stream.xml.inputStream())
                        val sets = manifest.getPeriod(0).adaptationSets
                        val video = sets.filter { it.type == C.TRACK_TYPE_VIDEO }
                        val audioLanguages = sets.filter { it.type == C.TRACK_TYPE_AUDIO }
                            .map { it.representations.first().format.language }
                        video.forEach { set ->
                            println("[online]     vídeo ${set.representations.first().format.codecs}: " +
                                set.representations.map { it.format.height }.distinct().sortedDescending())
                        }
                        println("[online]     áudio no Media3: $audioLanguages")
                        val index = AudioRules.pickOriginalGroup(audioLanguages)
                        if (index != null) {
                            originalSurvived = true
                            println("[online]     escolhido: ${audioLanguages[index]}")
                        }
                    }
                }
            }
            Engine.service.switchNextClientNow()
        }
        printEngineWarnings()
        // O V8 (j2v8) só tem binários para Android: aqui no JVM nenhum cliente passa da decifragem.
        assumeTrue("precisa do V8, só roda no aparelho", manifests > 0 || needsV8 == 0)
        assertTrue("nenhum cliente entregou formatos DASH", manifests > 0)
        if (expectOriginal) assertTrue("a faixa original não chegou ao Media3", originalSurvived)
    }

    /**
     * Os relacionados do menu do toque longo (1.0.15; do mesmo assunto desde a 1.0.16): a lista ao
     * lado do vídeo, a busca por assunto, o que fica depois das regras ([RelatedVideos.keep]) e a
     * página seguinte pela continuação da busca.
     */
    @Test
    fun relatedVideosOfAVideoAndTheNextPage() = withMainLooper {
        val m = WatchPages.get(RELATED_VIDEO)
        val title = m.title.orEmpty()
        println("[online] vídeo: $title")
        val beside = m.suggestions.orEmpty().filterNotNull().flatMap { it.mediaItems.orEmpty().filterNotNull() }
        println("[online] ao lado: ${beside.size} itens")
        beside.forEach { println("[online]   ao lado: ${it.videoId} playlist=${it.playlistId} ${it.title}") }
        val first = RelatedVideos.first(RELATED_VIDEO, title)
        val kept = RelatedVideos.keep(RELATED_VIDEO, listOf(first.videos), ContentFilters())
        println("[online] relacionados: ${first.videos.size} na página, ${kept.size} na tela, tem mais: ${first.hasMore}")
        kept.forEach { println("[online]   ${it.id} | ${it.title} | ${it.channelName}") }
        assertTrue("poucos relacionados: ${kept.size}", kept.size >= 10)
        assertTrue("o próprio vídeo na lista", kept.none { it.id == RELATED_VIDEO })
        // O assunto pode vir dos capítulos e da descrição, inclusive sem repetir o título.
        val words = TitleWords.of(title) + TitleWords.of(first.topic?.query.orEmpty())
        val onTopic = kept.count { video -> TitleWords.of(video.title).any { it in words } }
        assertTrue("fora do assunto: ${kept.size - onTopic} de ${kept.size}", onTopic * 10 >= kept.size * 8)
        assertTrue("sem a página seguinte", first.hasMore)
        val more = RelatedVideos.more(first)
        val all = RelatedVideos.keep(RELATED_VIDEO, listOf(first.videos, more.videos), ContentFilters())
        println("[online] segunda página: ${more.videos.size} na página, ${all.size - kept.size} novos na tela, tem mais: ${more.hasMore}")
        all.drop(kept.size).take(8).forEach { println("[online]   ${it.id} | ${it.title} | ${it.channelName}") }
        assertTrue("a segunda página não trouxe nada novo", all.size > kept.size)
        // O menu pede antes: a segunda vez vem da memória, sem rede.
        val started = System.nanoTime()
        RelatedVideos.first(RELATED_VIDEO, title)
        println("[online] de novo: ${(System.nanoTime() - started) / 1_000_000} ms")
    }

    /**
     * Os relacionados com filtros (1.0.17, pedido do Johan): mais de 20 minutos e deste ano. A busca
     * por assunto vem filtrada pelo YouTube, a lista ao lado é filtrada pelo app, e a página
     * seguinte segue os mesmos filtros. "Newest" põe a primeira página em ordem de data.
     */
    @Test
    fun relatedVideosWithFilters() = withMainLooper {
        val title = WatchPages.get(RELATED_VIDEO).title.orEmpty()
        val filters = SearchFilters(duration = SearchDuration.OVER_20, date = UploadDate.YEAR)
        val first = RelatedVideos.first(RELATED_VIDEO, title, filters)
        val kept = RelatedVideos.keep(RELATED_VIDEO, listOf(first.videos), ContentFilters())
        println("[online] filtrados: ${kept.size} na tela, tem mais: ${first.hasMore}")
        kept.forEach { println("[online]   ${it.id} | ${it.durationMs / 60_000} min | ${it.info} | ${it.title}") }
        val keep = FeedFilter.matcher(filters, System.currentTimeMillis())
        assertTrue("poucos relacionados com os filtros: ${kept.size}", kept.size >= 4)
        assertTrue("algum fora dos filtros", kept.all(keep))
        val more = RelatedVideos.more(first, filters)
        println("[online] segunda página filtrada: ${more.videos.size}")
        assertTrue("a segunda página saiu dos filtros", more.videos.all(keep))

        val newest = RelatedVideos.first(RELATED_VIDEO, title, SearchFilters(sort = SortBy.DATE)).videos
        val ages = newest.map { RelativeTime.agoMs(it.info) ?: Long.MAX_VALUE }
        println("[online] mais novos primeiro: ${newest.take(8).map { it.info?.substringAfterLast("• ") }}")
        assertTrue("fora da ordem de data", ages.zipWithNext().all { (a, b) -> a <= b })
    }

    /**
     * O "Newest" da busca (1.0.17): o YouTube devolve a busca com "Upload date" na ordem da
     * relevância, e o app ordena cada página pela data ([SearchOrder]).
     */
    @Test
    fun searchNewestFirst() = withMainLooper {
        val filters = SearchFilters(sort = SortBy.DATE)
        val page = SearchRepository.search("neural network", filters)
        val videos = SearchOrder.ordered(page.items, filters.sort).mapNotNull { (it as? SearchItem.VideoItem)?.video }
        println("[online] busca, mais novos primeiro: ${videos.take(10).map { it.info?.substringAfterLast("• ") }}")
        val ages = videos.filter { !it.isLive && !it.isUpcoming }.map { RelativeTime.agoMs(it.info) ?: Long.MAX_VALUE }
        assertTrue("poucos vídeos: ${videos.size}", videos.size >= 5)
        assertTrue("fora da ordem de data", ages.zipWithNext().all { (a, b) -> a <= b })
    }

    /**
     * Os Observables do motor entregam o resultado na thread principal. No Robolectric o looper
     * principal só anda quando alguém manda, então o teste roda o bloco em outra thread e vai
     * girando o looper até terminar.
     */
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    private fun <T> withMainLooper(timeoutMs: Long = 120_000, block: suspend () -> T): T {
        val job = kotlinx.coroutines.GlobalScope.async(kotlinx.coroutines.Dispatchers.IO) { block() }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!job.isCompleted) {
            check(System.currentTimeMillis() < deadline) { "tempo esgotado" }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        return runBlocking { job.await() }
    }

    private fun printEngineWarnings() {
        ShadowLog.getLogs().filter { it.type >= android.util.Log.WARN }.takeLast(15).forEach {
            println("[motor] ${it.tag}: ${it.msg?.take(200)} ${it.throwable?.toString()?.take(200) ?: ""}")
        }
    }

    /** O resumo vai para app/build/online-report.txt (a saída padrão fica cheia de log do motor). */
    private fun println(line: String) {
        report.appendText(line + "\n")
    }

    private companion object {
        val report = java.io.File("build/online-report.txt")
        // Referência forte: o java.util.logging esquece a configuração de loggers sem referência.
        val quietLoggers = listOf("okhttp3.OkHttpClient", "okhttp3").map { java.util.logging.Logger.getLogger(it) }

        // MrBeast publica com várias faixas de áudio (original em inglês + dublagens).
        const val MULTI_AUDIO_VIDEO = "0e3GPea1Tyg"
        const val REGULAR_VIDEO = "jNQXAC9IVRw"
        // 3Blue1Brown, "But what is a neural network?".
        const val RELATED_VIDEO = "aircAruvnKk"
        const val CLIENTS_TO_TRY = 12
        const val THREE_BLUE_ONE_BROWN = "UCYO_jab_esuFRV4b17AJtAw"
        const val VERITASIUM = "UCHnyfMqiRRG1u-2MsSQLbXA"
    }
}
