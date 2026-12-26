package ytslim.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import ytslim.R
import ytslim.data.AppIcon
import ytslim.data.BlockedChannel
import ytslim.data.SettingsRepository
import ytslim.data.User
import androidx.compose.ui.semantics.getOrNull
import ytslim.data.Users
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.activity.ComponentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.performSemanticsAction
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ytslim.data.ChannelPhotos
import ytslim.data.Playlist
import ytslim.data.SearchFilters
import ytslim.data.SearchDuration
import ytslim.data.FeedFilter
import ytslim.data.SuggestedTopic
import ytslim.data.Video
import ytslim.ui.mobile.MobileUi
import ytslim.ui.tv.TvLayout
import ytslim.ui.tv.TvLayouts
import ytslim.ui.tv.TvUi
import androidx.compose.ui.test.performScrollToNode
import java.io.File

/**
 * Fotos das telas, para comparar o visual sem o aparelho (Robolectric com os gráficos nativos).
 * Só roda com `-Pytslim.screenshots=<pasta>`: a pasta tem `videos.json` (id, title, channel,
 * channelId, published, views), `thumbs/<id>.jpg` e `avatars/<channelId>.jpg`, e as fotos saem
 * em `<pasta>/out/`.
 */
@OptIn(ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenShots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val dir = File(System.getProperty("ytslim.screenshots").orEmpty())

    private val videos: List<Video> by lazy {
        val durations = listOf(754_000L, 1_312_000L, 498_000L, 2_105_000L, 917_000L, 1_843_000L, 365_000L, 3_620_000L)
        // O texto de baixo vem pronto do YouTube, no idioma do app; aqui, à mão nos três idiomas.
        val language = org.robolectric.RuntimeEnvironment.getApplication()
            .resources.configuration.locales[0].language
        val (ages, viewsWord) = when (language) {
            "pt" -> listOf("há 2 horas", "há 9 horas", "há 1 dia", "há 2 dias", "há 4 dias", "há 6 dias", "há 1 semana", "há 2 semanas") to "visualizações"
            "es" -> listOf("hace 2 horas", "hace 9 horas", "hace 1 día", "hace 2 días", "hace 4 días", "hace 6 días", "hace 1 semana", "hace 2 semanas") to "vistas"
            else -> listOf("2 hours ago", "9 hours ago", "1 day ago", "2 days ago", "4 days ago", "6 days ago", "1 week ago", "2 weeks ago") to "views"
        }
        Json.parseToJsonElement(File(dir, "videos.json").readText()).jsonArray.mapIndexed { i, e ->
            val o = e.jsonObject
            val channel = o["channel"]!!.jsonPrimitive.content.removeSuffix(" – In a Nutshell")
            val views = o["views"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
            Video(
                id = o["id"]!!.jsonPrimitive.content,
                title = o["title"]!!.jsonPrimitive.content.removeSuffix(" - Computerphile"),
                channelName = channel,
                channelId = o["channelId"]!!.jsonPrimitive.content,
                thumbnailUrl = "thumb:" + o["id"]!!.jsonPrimitive.content,
                info = "$channel • ${compact(views)} $viewsWord • ${ages[i % ages.size]}",
                published = ages[i % ages.size],
                durationMs = durations[i % durations.size],
                isLive = false,
                isUpcoming = false,
                isShorts = false,
                percentWatched = if (i % 5 == 2) 35 else if (i % 7 == 3) 100 else 0,
                playlistId = null,
                playlistIndex = i,
            )
        }.let { list ->
            // Os canais misturados, como no feed.
            list.withIndex().sortedBy { (i, _) -> (i % 4) * 100 + i / 4 }.map { it.value }
        }
    }

    /** Os clipes da aba Music (2026-12-03): os de music.json, com a duração e as visualizações de verdade. */
    private val clips: List<Video> by lazy {
        Json.parseToJsonElement(File(dir, "music.json").readText()).jsonArray.mapIndexed { i, e ->
            val o = e.jsonObject
            val id = o["id"]!!.jsonPrimitive.content
            val channel = o["channel"]!!.jsonPrimitive.content
            val views = o["views"]!!.jsonPrimitive.content.toLong()
            val age = listOf("12 years ago", "9 years ago", "15 years ago", "7 years ago", "5 years ago")[i % 5]
            Video(
                id = id,
                title = o["title"]!!.jsonPrimitive.content,
                channelName = channel,
                channelId = "UCmusic$i",
                thumbnailUrl = "thumb:$id",
                info = "$channel • ${compact(views)} views • $age",
                published = age,
                durationMs = o["sec"]!!.jsonPrimitive.content.toLong() * 1000,
                isLive = false,
                isUpcoming = false,
                isShorts = false,
                percentWatched = if (i % 3 == 0) 100 else 0,
                playlistId = null,
                playlistIndex = i,
            )
        }
    }

    private fun compact(n: Long): String = when {
        n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0).replace(".0M", "M")
        n >= 1_000 -> "${n / 1_000}K"
        else -> n.toString()
    }

    /**
     * A linha nova da TV (dezembro de 2026, ver [ytslim.data.Handles.bullets]): o canal, só o número
     * das visualizações e a data, separados por um espaço duro entre espaços, sem o "•". Com um nome
     * comprido (o do Kurzgesagt inteiro) e uma colaboração ("3Blue1Brown and Stand-up Maths"). O nome
     * do canal sai como o app o acha ao ler o card: com o autor (Explore, Inscrições) ou só pela linha
     * (Recomendados, onde o autor vem nulo).
     */
    private fun tvLine(author: Boolean): List<Video> {
        val pt = org.robolectric.RuntimeEnvironment.getApplication().resources.configuration.locales[0].language == "pt"
        val ages = if (pt) listOf("há 2 horas", "há 9 horas", "há 1 dia", "há 2 dias", "há 4 dias", "há 6 dias", "há 1 semana", "há 2 semanas")
        else listOf("2h ago", "9h ago", "1d ago", "2d ago", "4d ago", "6d ago", "1w ago", "2w ago")
        val views = Json.parseToJsonElement(File(dir, "videos.json").readText()).jsonArray
            .associate { it.jsonObject["id"]!!.jsonPrimitive.content to (it.jsonObject["views"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L) }
        return videos.mapIndexed { i, v ->
            val name = when (v.channelName) {
                "Kurzgesagt" -> "Kurzgesagt – In a Nutshell"
                "3Blue1Brown" -> "3Blue1Brown and Stand-up Maths"
                else -> v.channelName.orEmpty()
            }
            val n = views[v.id] ?: 0L
            val count = if (!pt) compact(n) else when {
                n >= 1_000_000 -> "%.1f mi".format(java.util.Locale.US, n / 1_000_000.0).replace(".0 mi", " mi").replace('.', ',')
                n >= 1_000 -> "${n / 1_000} mil"
                else -> n.toString()
            }
            val info = "$name  \u00A0  $count  \u00A0  ${ages[i % ages.size]}"
            val first = if (author) name.substringBefore(" and ") + " • @" + name.filter { it.isLetterOrDigit() }.lowercase() else null
            v.copy(channelName = ytslim.data.Handles.resolveChannelName(first, ytslim.data.Handles.strip(info)), info = ytslim.data.Handles.strip(info), published = null)
        }
    }

    /** Antes e depois da linha nova: Explore da TV (como na foto do Johan), Recomendados do celular e o player da TV. */
    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvLineExplorePortuguese() = shot("linha-tv-explore-pt") {
        TvUi.Theme {
            TvUi.Home(HomeTab.EXPLORE, {}, {}) {
                Column {
                    TvUi.ExploreHeader(exploreChannels, exploreFilterChoices(SearchFilters()), onFilters = {}, onOpenChannel = {})
                    Spacer(Modifier.height(14.dp))
                    TvUi.VideoGrid(feed(tvLine(author = true).drop(6)), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvLineSubscriptions() = shot("linha-tv-subscriptions") {
        TvUi.Theme {
            TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) {
                TvUi.VideoGrid(feed(tvLine(author = true)), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
            }
        }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun tvLinePhoneRecommendedPortuguese() = shot("linha-celular-recomendados-pt") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.RECOMMENDED, {}, {}) { MobileUi.VideoGrid(feed(tvLine(author = false)), "", {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun tvLinePhoneRecommended() = shot("linha-celular-recomendados") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.RECOMMENDED, {}, {}) { MobileUi.VideoGrid(feed(tvLine(author = false)), "", {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tvLineTabletRecommended() = shot("linha-tablet-recomendados") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.RECOMMENDED, {}, {}) { MobileUi.VideoGrid(feed(tvLine(author = false)), "", {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvLinePlayerPortuguese() = playerShot("linha-player-tv-pt", tv = true, tvLine = true)

    private val playlists: List<Playlist> by lazy {
        val v = videos
        listOf(
            Playlist("VLWL", null, "WL", "Watch later", "712 videos", "thumb:" + v[0].id),
            Playlist("VLPL1", null, "PL1", "Sleep", "48 videos", "thumb:" + v[5].id),
            Playlist("VLPL2", null, "PL2", "Engineering deep dives", "Real Engineering • 31 videos", "thumb:" + v[9].id),
            Playlist("VLPL3", null, "PL3", "Essence of linear algebra", "3Blue1Brown • 16 videos", "thumb:" + v[14].id),
            Playlist("VLPL4", null, "PL4", "Cooking", "22 videos", "thumb:" + v[20].id),
        )
    }

    private val previews = AsyncImagePreviewHandler { request ->
        val data = request.data.toString()
        val file = when {
            data.startsWith("thumb:") -> File(dir, "thumbs/${data.removePrefix("thumb:")}.jpg")
            data.startsWith("avatar:") -> File(dir, "avatars/${data.removePrefix("avatar:")}.jpg")
            else -> null
        }
        file?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImage() } ?: Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF2C2D31.toInt()) }.asImage()
    }

    private fun shot(name: String, action: () -> Unit = {}, content: @Composable () -> Unit) {
        // Fotos dos canais "inscritos" (as dos cards): todas menos uma, para aparecer também a inicial.
        ChannelPhotos.putAll(videos.mapNotNull { it.channelId }.distinct().drop(1).associateWith { "avatar:$it" })
        compose.setContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalAsyncImagePreviewHandler provides previews) {
                content()
            }
        }
        compose.waitForIdle()
        action()
        compose.waitForIdle()
        // O captureToImage espera um quadro do sistema que o Robolectric não manda: desenha a tela direto.
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        view.draw(canvas)
        drawOtherWindows(canvas, view)
        val out = File(dir, "out").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * Os menus e os diálogos abertos (o menu da foto, por exemplo) ficam em janelas próprias: desenha
     * cada uma no lugar dela, com o escurecido do diálogo por baixo.
     */
    private fun drawOtherWindows(canvas: android.graphics.Canvas, main: android.view.View) {
        val global = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null)
        @Suppress("UNCHECKED_CAST")
        val roots = global.javaClass.getDeclaredField("mViews").apply { isAccessible = true }.get(global) as List<android.view.View>
        roots.filter { it !== main && it.isAttachedToWindow && it.width > 0 }.forEach { root ->
            val params = root.layoutParams as? android.view.WindowManager.LayoutParams ?: return@forEach
            if (params.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                canvas.drawColor(Color.Black.copy(alpha = params.dimAmount).let { android.graphics.Color.argb(it.alpha, it.red, it.green, it.blue) })
            }
            val place = android.graphics.Rect()
            android.view.Gravity.apply(
                params.gravity.takeIf { it != 0 } ?: android.view.Gravity.CENTER,
                root.width, root.height, android.graphics.Rect(0, 0, main.width, main.height),
                params.x, params.y, place, main.layoutDirection,
            )
            canvas.save()
            canvas.translate(place.left.toFloat(), place.top.toFloat())
            root.draw(canvas)
            canvas.restore()
        }
    }

    private fun feed(list: List<Video> = videos) = VideoListContent(list, hasMore = true, loadingMore = false)

    /** O fundo é o padrão do aparelho da foto, como o App escolhe na abertura ([Background.default]). */
    @Before
    fun deviceTones() {
        Backgrounds.reset(tv = isTvShot())
    }

    private fun isTvShot(): Boolean {
        val mode = org.robolectric.RuntimeEnvironment.getApplication().resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_TYPE_MASK
        return mode == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    }

    /** As fotos mostram uma conta aberta, com a foto dela no alto, como o app fica quase sempre. */
    @Before
    fun signedIn() {
        openUser(0)
    }

    /**
     * A cor de destaque e o tom do fundo ([Look]) e o layout da TV ([TvLayouts]) são globais: cada
     * foto termina no padrão.
     */
    @After
    fun resetAccent() {
        Look.accent = Accent.DEFAULT
        Backgrounds.reset(tv = false)
        TvLayouts.select(TvLayout.TOP_TABS)
        Users.show(null, emptyList())
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneAccent() {
        Look.accent = Accent.TEAL
        phoneExploreShot("phone-accent-teal")
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvAccent() {
        Look.accent = Accent.VIOLET
        tvExploreShot("tv-accent-violet")
    }

    /**
     * O vermelho (1.0.22, pedido do Johan): o vermelho do YouTube só nas marcas finas, os tópicos
     * escolhidos e o Next num rosa claro, para o texto escuro se ler, e o logotipo prateado.
     */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsRed() {
        Look.accent = Accent.RED
        shot("tv-topics-red") { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneTopicsRed() {
        Look.accent = Accent.RED
        shot("phone-topics-red") { MobileUi.Theme { MobileUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneAccent() {
        Look.accent = Accent.RED
        playerShot("player-phone-accent-red")
    }

    // ---- As paletas de duas cores (1.0.24, pedido do Johan), ao lado do vermelho de hoje ----

    private fun paletteTv(accent: Accent, tag: String) {
        Look.accent = accent
        shot("palette-$tag-tv") {
            TvUi.Theme { TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = true, onFocusTaken = {}) } }
        }
    }

    private fun paletteTopics(accent: Accent, tag: String) {
        Look.accent = accent
        shot("palette-$tag-tv-topics") { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }
    }

    private fun palettePhone(accent: Accent, tag: String) {
        Look.accent = accent
        phoneExploreShot("palette-$tag-phone", open = true, filters = SearchFilters(duration = ytslim.data.SearchDuration.OVER_20))
    }

    private fun palettePlayer(accent: Accent, tag: String) {
        Look.accent = accent
        playerShot("palette-$tag-player-tv", tv = true, captions = true, quality = true)
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteRedTv() = paletteTv(Accent.RED, "red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteSilverRedTv() = paletteTv(Accent.SILVER_RED, "silver-red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteWhiteRedTv() = paletteTv(Accent.WHITE_RED, "white-red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteRedTopics() = paletteTopics(Accent.RED, "red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteSilverRedTopics() = paletteTopics(Accent.SILVER_RED, "silver-red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteWhiteRedTopics() = paletteTopics(Accent.WHITE_RED, "white-red")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun paletteRedPhone() = palettePhone(Accent.RED, "red")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun paletteSilverRedPhone() = palettePhone(Accent.SILVER_RED, "silver-red")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun paletteWhiteRedPhone() = palettePhone(Accent.WHITE_RED, "white-red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteRedPlayer() = palettePlayer(Accent.RED, "red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteSilverRedPlayer() = palettePlayer(Accent.SILVER_RED, "silver-red")
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun paletteWhiteRedPlayer() = palettePlayer(Accent.WHITE_RED, "white-red")

    /**
     * As de duas cores nas Inscrições do celular (1.0.25, pedidos do Johan): o ícone dos canais
     * inscritos vermelho e, na barra de baixo, o ícone branco com o indicador vermelho.
     */
    private fun palettePhoneSubscriptions(accent: Accent, tag: String) {
        Look.accent = accent
        shot("palette-$tag-phone-subscriptions") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
        }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun paletteSilverRedPhoneSubscriptions() = palettePhoneSubscriptions(Accent.SILVER_RED, "silver-red")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun paletteWhiteRedPhoneSubscriptions() = palettePhoneSubscriptions(Accent.WHITE_RED, "white-red")

    /**
     * Os ícones ao lado do nome da página no celular, em cada cor (2026-12-13, pedido do Johan: "também
     * na cor do tema"): o filtro parado, o filtro com algo mudado (a fileira fechada) e os canais
     * inscritos.
     */
    private fun toolShot(accent: Accent, what: String) {
        Look.accent = accent
        val tag = "tool-${accent.name.lowercase().replace('_', '-')}-$what"
        when (what) {
            "explore" -> phoneExploreShot(tag)
            "explore-changed" -> phoneExploreShot(tag, filters = SearchFilters(duration = ytslim.data.SearchDuration.OVER_20))
            else -> shot(tag) { MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } } }
        }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolAmberExplore() = toolShot(Accent.AMBER, "explore")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolAmberExploreChanged() = toolShot(Accent.AMBER, "explore-changed")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolAmberSubscriptions() = toolShot(Accent.AMBER, "subscriptions")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolBlueExplore() = toolShot(Accent.BLUE, "explore")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolBlueExploreChanged() = toolShot(Accent.BLUE, "explore-changed")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolBlueSubscriptions() = toolShot(Accent.BLUE, "subscriptions")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolRedExplore() = toolShot(Accent.RED, "explore")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolRedExploreChanged() = toolShot(Accent.RED, "explore-changed")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolRedSubscriptions() = toolShot(Accent.RED, "subscriptions")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolSilverExplore() = toolShot(Accent.SILVER, "explore")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolSilverExploreChanged() = toolShot(Accent.SILVER, "explore-changed")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolSilverSubscriptions() = toolShot(Accent.SILVER, "subscriptions")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolWhiteRedExplore() = toolShot(Accent.WHITE_RED, "explore")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolWhiteRedExploreChanged() = toolShot(Accent.WHITE_RED, "explore-changed")
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun toolWhiteRedSubscriptions() = toolShot(Accent.WHITE_RED, "subscriptions")

    /** As cores de destaque nos Ajustes do celular: as de duas cores numa fileira embaixo, em duas metades. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettingsAccent() {
        Look.accent = Accent.SILVER_RED
        shot("phone-settings-accent", action = { compose.onNode(hasScrollAction()).performScrollToKey("accent") }) {
            MobileUi.Theme {
                MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
            }
        }
    }

    /** A marca como o Android a desenha: o ícone de cada cor (no recorte redondo) e o banner da TV. */
    @Test
    @Config(qualifiers = "w1060dp-h1200dp-xhdpi")
    fun brand() = shot("brand") {
        val banners = listOf(
            R.drawable.tv_banner_night, R.drawable.tv_banner_green, R.drawable.tv_banner_teal, R.drawable.tv_banner_blue,
            R.drawable.tv_banner_violet, R.drawable.tv_banner_red, R.drawable.tv_banner_black, R.drawable.tv_banner_plum,
            R.drawable.tv_banner_mustard, R.drawable.tv_banner_vivid, R.drawable.tv_banner_silver, R.drawable.tv_banner_silver_red, R.drawable.tv_banner_white,
            R.drawable.tv_banner_graphite,
        )
        Column(Modifier.fillMaxSize().background(Color(0xFF202124)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // Catorze cores desde a 1.0.23: duas linhas de ícones e quatro banners por linha.
            AppIcon.entries.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { AppIconPreview(it, 64.dp) }
                }
            }
            banners.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { Image(painterResource(it), contentDescription = null, modifier = Modifier.size(240.dp, 135.dp).clip(RoundedCornerShape(10.dp))) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_launcher_monochrome), contentDescription = null, modifier = Modifier.size(108.dp))
                Image(painterResource(R.drawable.ic_notification), contentDescription = null, modifier = Modifier.size(48.dp))
            }
            // O logotipo desenhado pelo app (a barra de cima da TV, o login e o trilho do tablet).
            Row(
                Modifier.background(Look.Ground).padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(72.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Wordmark(40.sp)
                Wordmark(22.sp)
                BeamGlyph(Modifier.size(width = 40.dp, height = 30.dp))
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSubscriptions() = shot("phone-subscriptions") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneExplore() = phoneExploreShot("phone-explore")

    /** Os filtros da Explore abertos pelo botão ao lado do nome (1.0.8), na barra de cima. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneExploreFilters() = phoneExploreShot("phone-explore-filters", open = true, filters = SearchFilters(date = ytslim.data.UploadDate.WEEK))

    /** Fechados com um filtro mudado: o botão fica na cor de destaque. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneExploreFiltered() = phoneExploreShot("phone-explore-filtered", filters = SearchFilters(date = ytslim.data.UploadDate.WEEK))

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletExploreFilters() = phoneExploreShot("tablet-explore-filters", open = true)

    private fun phoneExploreShot(name: String, open: Boolean = false, filters: SearchFilters = SearchFilters()) = shot(name) {
        val bar = androidx.compose.runtime.remember { ExploreFilterBar().apply { this.open = open; this.filters = filters } }
        CompositionLocalProvider(LocalExploreFilterBar provides bar) {
            MobileUi.Theme {
                MobileUi.Home(HomeTab.EXPLORE, {}, {}) {
                    MobileUi.VideoGrid(feed(videos.drop(6)), "", {}, {}, {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phonePlaylists() = shot("phone-playlists") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.PLAYLISTS, {}, {}) { MobileUi.PlaylistGrid(playlists, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneHistory() = shot("phone-history") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.HISTORY, {}, {}) {
                MobileUi.VideoRows(feed(videos.drop(3)), {}, {}, {}, showSaved = true, header = null, onRemove = {})
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneWatchLater() = shot("phone-watch-later") {
        MobileUi.Theme {
            MobileUi.DetailFrame("Watch later", navigation = { MobileUi.BackButton {} }) {
                MobileUi.VideoRows(
                    feed(videos.drop(8)), {}, {}, {}, showSaved = false, header = null, onRemove = {},
                    onMove = { _, _ -> }, onDrop = {}, onMoveToTop = {},
                )
            }
        }
    }

    /** Deslizando o segundo vídeo para a direita (leva ao topo), com o dedo ainda na tela. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneWatchLaterToTop() = watchLaterShot("phone-watch-later-to-top") {
        compose.onAllNodes(hasClickAction() and hasAnyChild(hasText(videos[9].title)), useUnmergedTree = true).onFirst().performTouchInput {
            down(centerLeft + androidx.compose.ui.geometry.Offset(40f, 0f))
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(width * 0.03f, 0f)) }
        }
    }

    /** Deslizando o segundo vídeo além do ponto em que soltar leva ao topo: a faixa acende (1.0.22). */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneWatchLaterToTopArmed() = watchLaterShot("phone-watch-later-to-top-armed") {
        compose.onAllNodes(hasClickAction() and hasAnyChild(hasText(videos[9].title)), useUnmergedTree = true).onFirst().performTouchInput {
            down(centerLeft + androidx.compose.ui.geometry.Offset(40f, 0f))
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(width * 0.055f, 0f)) }
        }
    }

    /** Logo depois de soltar o segundo vídeo além do ponto: ele já está no topo, aceso (1.0.22). */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneWatchLaterRaised() = watchLaterShot("phone-watch-later-raised") {
        compose.mainClock.autoAdvance = false
        compose.onAllNodes(hasClickAction() and hasAnyChild(hasText(videos[9].title)), useUnmergedTree = true).onFirst().performTouchInput {
            down(centerLeft + androidx.compose.ui.geometry.Offset(40f, 0f))
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(width * 0.055f, 0f)) }
            up()
        }
        // A saída para a direita (160 ms), a lista indo ao topo e metade do tempo aceso.
        repeat(30) { compose.mainClock.advanceTimeBy(20) }
    }

    /** Segurando o terceiro vídeo e arrastando para baixo, com o dedo ainda na tela. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneWatchLaterLifted() = watchLaterShot("phone-watch-later-lifted") {
        compose.onAllNodes(hasClickAction() and hasAnyChild(hasText(videos[10].title)), useUnmergedTree = true).onFirst().performTouchInput {
            down(centerLeft + androidx.compose.ui.geometry.Offset(60f, 0f))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(6) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * 0.06f)) }
        }
    }

    private fun watchLaterShot(name: String, action: () -> Unit) = shot(name, action) {
        val list = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(videos.drop(8)) }
        MobileUi.Theme {
            MobileUi.DetailFrame("Watch later", navigation = { MobileUi.BackButton {} }) {
                MobileUi.VideoRows(
                    feed(list.value), {}, {}, {}, showSaved = false, header = null, onRemove = {},
                    onMove = { from, to -> list.value = list.value.toMutableList().apply { add(to, removeAt(from)) } },
                    onDrop = {}, onMoveToTop = { video -> list.value = listOf(video) + list.value.filter { it.id != video.id } },
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSubscribedPlaylist() = shot("phone-playlist-subscribe") {
        MobileUi.Theme {
            MobileUi.DetailFrame("Essence of linear algebra", navigation = { MobileUi.BackButton {} }) {
                MobileUi.VideoRows(
                    feed((videos.filter { it.channelName == "3Blue1Brown" } + videos.take(6)).distinctBy { it.id }), {}, {}, {}, showSaved = true,
                    header = { MobileUi.SubscribeHeader(Subscription.Shown(subscribed = true)) {} },
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h1480dp-xhdpi")
    fun tabletPortrait() = shot("tablet-portrait") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletLandscape() = shot("tablet-landscape") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSubscriptions() = tvSubscriptionsShot("tv-subscriptions")

    private fun tvSubscriptionsShot(name: String) = shot(name) {
        TvUi.Theme {
            TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) {
                TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
            }
        }
    }

    /** A tela do fim do vídeo ([ytslim.player.EndScreen]) por cima do último quadro. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvEndScreen() = endScreenShot("tv-end-screen", tv = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun phoneEndScreen() = endScreenShot("player-phone-end-screen", tv = false)

    private fun endScreenShot(name: String, tv: Boolean) {
        val end = ytslim.player.EndScreen(org.robolectric.RuntimeEnvironment.getApplication(), tv, onPlay = {}, onBack = {})
        end.show(videos.filter { !it.isShorts && !it.isLive }.drop(2).take(ytslim.data.UpNext.MAX), playNext = false, poster = null)
        // O fundo é a miniatura do vídeo que acabou, desfocada (1.0.8).
        end.showPoster(BitmapFactory.decodeFile(File(dir, "thumbs/${videos[1].id}.jpg").path))
        shot(name) { end.Content() }
    }

    /** As abas da TV numa linha só, com os nomes mais compridos (espanhol e português). */
    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    fun tvSubscriptionsSpanish() = tvSubscriptionsShot("tv-subscriptions-es")

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvSubscriptionsPortuguese() = tvSubscriptionsShot("tv-subscriptions-pt")

    /** Com a letra maior da Acessibilidade, as abas continuam numa linha só (a letra delas diminui). */
    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi", fontScale = 1.3f)
    fun tvSubscriptionsLargeText() = tvSubscriptionsShot("tv-subscriptions-es-large")

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi", fontScale = 2f)
    fun tvSubscriptionsLargestText() = tvSubscriptionsShot("tv-subscriptions-pt-largest")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvExplore() = tvExploreShot("tv-explore")

    /** A Explore com a linha antiga do YouTube ("1,8 mil visualizações"): desde a 1.0.27, só o número, como nas outras abas. */
    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvExplorePortuguese() = tvExploreShot("tv-explore-pt")

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneExplorePortuguese() = phoneExploreShot("phone-explore-pt")

    /** A foto de um canal da linha de cima com o foco: o nome aparece ao lado (1.0.24). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvExploreChannelFocused() = tvExploreShot("tv-explore-channel-focused", focus = 2)

    /** Os canais da Explore de mentira: os dos vídeos da grade, na ordem dela, e mais alguns sorteados. */
    private val exploreChannels: List<ytslim.data.Channel> by lazy {
        val onScreen = videos.drop(6).mapNotNull { v -> v.channelId?.let { it to v.channelName.orEmpty() } }.distinct()
        val more = listOf("Steve Mould", "Tom Scott", "Real Engineering", "Stand-up Maths", "Practical Engineering", "Applied Science")
            .map { name -> "UC" + name.filter { it.isLetterOrDigit() }.take(22) to name }
        // Os de fora da grade não têm foto nas fotos baixadas: ficam com a inicial, como um canal sem foto.
        onScreen.map { (id, name) -> ytslim.data.Channel(id, name, null, "avatar:$id") } + more.map { (id, name) -> ytslim.data.Channel(id, name, null, null) }
    }

    private fun tvExploreShot(name: String, focus: Int? = null) = shot(name, action = {
        if (focus != null) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            compose.onNode(androidx.compose.ui.test.hasContentDescription(exploreChannels[focus].title) and hasClickAction()).requestFocus()
        }
    }) {
        TvUi.Theme {
            TvUi.Home(HomeTab.EXPLORE, {}, {}) {
                Column {
                    // Como na Explore (TvUi.Explore): as fotos dos canais e os filtros à direita.
                    TvUi.ExploreHeader(exploreChannels, exploreFilterChoices(SearchFilters()), onFilters = {}, onOpenChannel = {})
                    Spacer(Modifier.height(14.dp))
                    TvUi.VideoGrid(feed(videos.drop(6)), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
                }
            }
        }
    }

    /** A aba Music antes de buscar: os clipes do histórico ([musicShelf]), até a última linha inteira. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneMusic() = shot("phone-music") {
        MobileUi.Theme { MobileUi.Home(HomeTab.MUSIC, {}, {}) { MobileUi.Music(musicShelf(), {}, {}) } }
    }

    /** Uma busca na Music: só os vídeos que podem ser clipes ([ytslim.data.MusicRules.ruledOut]). */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneMusicResults() = shot("phone-music-results") {
        MobileUi.Theme { MobileUi.Home(HomeTab.MUSIC, {}, {}) { MobileUi.Music(musicResults(), {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletMusic() = shot("tablet-music") {
        MobileUi.Theme { MobileUi.Home(HomeTab.MUSIC, {}, {}) { MobileUi.Music(musicShelf(), {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvMusic() = shot("tv-music") {
        TvUi.Theme { TvUi.Home(HomeTab.MUSIC, {}, {}) { TvUi.Music(musicShelf(), {}, {}) } }
    }

    /** O fim do histórico da Music na TV: a 12ª linha, a última inteira (48 clipes em quatro colunas). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvMusicEnd() = shot("tv-music-end", action = { scrollMusicToEnd(columns = 3) }) {
        TvUi.Theme { TvUi.Home(HomeTab.MUSIC, {}, {}) { TvUi.Music(musicShelf(), {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletMusicEnd() = shot("tablet-music-end", action = { scrollMusicToEnd(columns = 5) }) {
        MobileUi.Theme { MobileUi.Home(HomeTab.MUSIC, {}, {}) { MobileUi.Music(musicShelf(), {}, {}) } }
    }

    /** O tablet em pé (três colunas, 48 clipes). */
    @Test
    @Config(qualifiers = "w924dp-h1480dp-port-xhdpi")
    fun tabletPortraitMusic() = shot("tablet-portrait-music") {
        MobileUi.Theme { MobileUi.Home(HomeTab.MUSIC, {}, {}) { MobileUi.Music(musicShelf(), {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvMusicResults() = shot("tv-music-results") {
        TvUi.Theme { TvUi.Home(HomeTab.MUSIC, {}, {}) { TvUi.Music(musicResults(), {}, {}) } }
    }

    /**
     * O histórico da Music (2026-12-11): os clipes que a rádio tocou neste aparelho, do mais novo para
     * o mais velho, juntos com o Histórico da conta (os vídeos de sempre, que não são clipes e ficam
     * de fora). A grade corta no fim da última linha inteira.
     */
    private fun musicShelf(): MusicViewModel {
        val plays = clips.filter { !ytslim.data.MusicRules.ruledOut(it) }
            .mapIndexed { i, clip -> ytslim.data.MusicHistory.Play(clip, atMs = 1_000_000L - i) }
        val shelf = ytslim.data.MusicShelf.merge(plays, account = videos, ytslim.data.ContentFilters())
        return MusicViewModel(MusicViewModel.Shelf(shelf), null)
    }

    /** Rola a grade da Music (com [columns] colunas) até o último clipe, para ver a última linha inteira. */
    private fun scrollMusicToEnd(columns: Int) {
        val shown = ytslim.data.MusicShelf.fullRows(musicShelf().shelf.value.fromHistory.orEmpty(), columns)
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction()).onLast().performScrollToIndex(shown.size - 1)
    }

    private fun musicResults(): MusicViewModel {
        val found = clips.filter { !ytslim.data.MusicRules.ruledOut(it) }.sortedBy { if ("Raul" in it.title || "Tim" in it.title) 0 else 1 }
        return MusicViewModel(MusicViewModel.Shelf(emptyList()), UiState.Ready(MusicViewModel.Results("mpb anos 70", found, hasMore = true, loadingMore = false)))
    }

    /** A página de um canal (Veritasium), com a inscrição e as abas Vídeos e Playlists. */
    private fun channel(subscribed: Boolean) = Triple(
        "Veritasium",
        UiState.Ready(ChannelViewModel.Content(feed((videos.filter { it.channelName == "Veritasium" } + videos.drop(8)).distinctBy { it.id }), playlists.drop(1))),
        Subscription.Shown(subscribed = subscribed),
    )

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvChannel() = shot("tv-channel") {
        val (title, state, subscription) = channel(subscribed = true)
        TvUi.Theme { TvUi.ChannelPage(title, state, false, subscription, {}, {}, {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvChannelSubscribe() = shot("tv-channel-subscribe") {
        val (title, state, subscription) = channel(subscribed = false)
        TvUi.Theme { TvUi.ChannelPage(title, state, false, subscription, {}, {}, {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneChannel() = shot("phone-channel") {
        val (title, state, subscription) = channel(subscribed = false)
        MobileUi.Theme { MobileUi.ChannelPage(title, state, false, subscription, {}, {}, {}, null, {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneChannelSubscribed() = shot("phone-channel-subscribed") {
        val (title, state, subscription) = channel(subscribed = true)
        MobileUi.Theme { MobileUi.ChannelPage(title, state, false, subscription, {}, {}, {}, null, {}, {}, {}, {}) }
    }

    /** O canal recém-bloqueado, com o aviso que diz o que aconteceu na conta (1.0.3). */
    private fun blockedNotice(sent: Boolean): Notice {
        val res = org.robolectric.RuntimeEnvironment.getApplication().resources
        val id = if (sent) R.string.channel_blocked_account_notice else R.string.channel_blocked_notice
        return Notice(res.getString(id), 1L, long = true)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvChannelBlocked() = shot("tv-channel-blocked") {
        val (title, state, subscription) = channel(subscribed = false)
        TvUi.Theme {
            TvUi.ChannelPage(title, state, true, subscription, {}, {}, {}, {}, {}, {})
            TvUi.NoticePill(blockedNotice(sent = true))
        }
    }

    /**
     * O foco no bloquear do canal (2026-12-11, conferindo o foco que não se distinguia do ligado): o
     * ícone com o foco, com o canal livre e com ele bloqueado.
     */
    private fun tvChannelBlockFocusShot(name: String, blocked: Boolean) = shot(name, action = {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNode(androidx.compose.ui.test.hasContentDescription(if (blocked) "Unblock channel" else "Block channel") and hasClickAction()).requestFocus()
    }) {
        val (title, state, subscription) = channel(subscribed = true)
        TvUi.Theme { TvUi.ChannelPage(title, state, blocked, subscription, {}, {}, {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvChannelBlockFocused() = tvChannelBlockFocusShot("tv-channel-block-focused", blocked = false)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvChannelBlockedFocused() = tvChannelBlockFocusShot("tv-channel-blocked-focused", blocked = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneChannelBlocked() = shot("phone-channel-blocked") {
        val (title, state, subscription) = channel(subscribed = false)
        MobileUi.Theme {
            MobileUi.ChannelPage(title, state, true, subscription, {}, {}, {}, null, {}, {}, {}, {})
            MobileUi.NoticePill(blockedNotice(sent = true))
        }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneChannelBlockedLaterPortuguese() = shot("phone-channel-blocked-later-pt") {
        val (title, state, subscription) = channel(subscribed = false)
        MobileUi.Theme {
            MobileUi.ChannelPage(title, state, true, subscription, {}, {}, {}, null, {}, {}, {}, {})
            MobileUi.NoticePill(blockedNotice(sent = false))
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvPlaylists() = shot("tv-playlists") {
        TvUi.Theme {
            TvUi.Home(HomeTab.PLAYLISTS, {}, {}) { TvUi.PlaylistGrid(playlists, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettings() = shot("phone-settings") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h2200dp-xxhdpi")
    fun phoneSettingsLong() = shot("phone-settings-long") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
        }
    }

    /** O ícone do app e as cores de destaque (1.0.22): dez ícones em duas fileiras, nas colunas das cores. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettingsColors() = shot("phone-settings-colors", action = {
        compose.onNode(hasScrollAction()).performScrollToKey("icon")
    }) {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSearch() = shot("phone-search") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.SEARCH, {}, {}) {
                Column {
                    MobileUi.FilterRow(searchFilterChoices(SearchFilters()), onChange = {})
                    val items = listOf<ytslim.data.SearchItem>(
                        ytslim.data.SearchItem.ChannelItem(ytslim.data.Channel(videos[2].channelId!!, "Veritasium", "17.2M subscribers", "avatar:" + videos[2].channelId)),
                    ) + videos.take(5).map { ytslim.data.SearchItem.VideoItem(it) } +
                        ytslim.data.SearchItem.PlaylistItem(playlists[3])
                    MobileUi.SearchResults(SearchViewModel.Results("veritasium", items, true, false), {}, {}, {}, {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneLoading() = shot("phone-loading") {
        MobileUi.Theme {
            MobileUi.Home(HomeTab.RECOMMENDED, {}, {}) {
                MobileUi.Loadable<Unit>(UiState.Loading, {}, placeholder = { MobileUi.VideoGridSkeleton() }) {}
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvLoading() = shot("tv-loading") {
        TvUi.Theme {
            TvUi.Home(HomeTab.EXPLORE, {}, {}) { TvUi.GridSkeleton() }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvFocused() = shot("tv-focused") {
        TvUi.Theme {
            TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) {
                TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = true, onFocusTaken = {})
            }
        }
    }

    /**
     * Tirar um vídeo do Watch later na TV pelo menu do OK longo (pedido do Johan, 2026-11-29), na
     * 4ª fileira: com o menu aberto e logo depois de tirar.
     */
    private fun tvRemoveShot(name: String, remove: Boolean) = shot(name, action = {
        val key = { code: Int ->
            compose.runOnUiThread {
                compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code))
                compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code))
            }
            compose.waitForIdle()
        }
        compose.onNode(androidx.compose.ui.test.hasContentDescription(videos[0].title) and hasClickAction()).requestFocus().assertIsFocused()
        compose.waitForIdle()
        repeat(3) { key(android.view.KeyEvent.KEYCODE_DPAD_DOWN) }
        key(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNode(androidx.compose.ui.test.hasContentDescription(videos[13].title) and hasClickAction()).assertIsFocused()
        compose.mainClock.advanceTimeBy(1_000)
        val ok = android.view.KeyEvent.KEYCODE_DPAD_CENTER
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, ok)) }
        compose.mainClock.advanceTimeBy(ytslim.ui.tv.OkHold.HOLD_MS + 100)
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, ok)) }
        compose.waitForIdle()
        if (remove) {
            compose.onNode(hasText("Remove from this playlist")).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.waitForIdle()
            // A grade anima a troca de lugar dos cards: a foto sai com eles já parados.
            compose.mainClock.advanceTimeBy(1_000)
        }
    }) {
        val list = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(videos) }
        TvUi.Theme {
            Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 26.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.tv.material3.Text("Watch later", style = androidx.tv.material3.MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.size(24.dp))
                    androidx.tv.material3.OutlinedButton(onClick = {}) { androidx.tv.material3.Text("Reorder") }
                }
                Spacer(Modifier.height(24.dp))
                TvUi.VideoGrid(
                    feed(list.value), "", {}, {}, null, takeFocus = true, onFocusTaken = {}, showSaved = false,
                    onRemove = { gone -> list.value = list.value.filterNot { it.id == gone.id } },
                    removeLabel = "Remove from this playlist",
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvRemoveMenu() = tvRemoveShot("tv-remove-menu", remove = false)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvRemoveAfter() = tvRemoveShot("tv-remove-after", remove = true)

    /**
     * O toque longo num vídeo (1.0.15, pedido do Johan): segurando o dedo no segundo vídeo das
     * Inscrições, o menu abre ali, com salvar, o canal e os relacionados; na 1.0.18, com o vídeo
     * em cima e o Share. Até a 1.0.14, segurar salvava direto no Watch later, com o aviso embaixo.
     */
    private fun phoneHoldShot(name: String, x: Float = 0.62f) = shot(name, action = {
        compose.onAllNodes(hasClickAction() and hasAnyChild(hasText(videos[1].title)), useUnmergedTree = true).onFirst().performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width * x, height * 0.3f))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.mainClock.advanceTimeBy(400)
    }) {
        CompositionLocalProvider(LocalOpenRelated provides {}) {
            MobileUi.Theme {
                Box(Modifier.fillMaxSize()) {
                    MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) }
                    MobileUi.NoticePill(Notices.current.collectAsState().value)
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneHold() = phoneHoldShot("phone-hold")

    /**
     * O menu abre centralizado onde o dedo está, a 12 dp das bordas (pedido do Johan, 2026-11-30:
     * "se ele estiver no centro, ele aparecer flutuando no centro"): segurando no meio do card,
     * perto da borda esquerda e no tablet, num card do meio.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneHoldCenter() = phoneHoldShot("phone-hold-center", x = 0.5f)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneHoldLeft() = phoneHoldShot("phone-hold-left", x = 0.08f)

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneHoldPortuguese() = phoneHoldShot("phone-hold-pt")

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun phoneHoldSpanish() = phoneHoldShot("phone-hold-es")

    /** O mesmo menu no tablet deitado, com o "Share" no fim (1.0.18). */
    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletHold() = phoneHoldShot("tablet-hold")

    /** Com a letra grande (130%) num celular estreito, em português: os textos quebram em vez de cortar. */
    @Test
    @Config(qualifiers = "pt-w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    fun phoneHoldLargeText() = phoneHoldShot("phone-hold-large-text-pt")

    /** Deitado e com a letra grande, o menu é mais alto que a tela: rola, com a folga em cima e embaixo (1.0.20). */
    @Test
    @Config(qualifiers = "pt-w800dp-h360dp-land-xxhdpi", fontScale = 1.3f)
    fun phoneLandscapeHoldLargeText() = phoneHoldShot("phone-land-hold-large-text-pt")

    /** Nas suas playlists, segurar e soltar sem arrastar abre o menu (sem o salvar: lá, tirar é deslizar). */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneWatchLaterHold() = shot("phone-watch-later-hold", action = {
        compose.onAllNodes(hasClickAction() and hasAnyChild(hasText(videos[10].title)), useUnmergedTree = true).onFirst().performTouchInput {
            down(centerLeft + androidx.compose.ui.geometry.Offset(width * 0.3f, 0f))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.mainClock.advanceTimeBy(400)
    }) {
        CompositionLocalProvider(LocalOpenRelated provides {}) {
            MobileUi.Theme {
                MobileUi.DetailFrame("Watch later", navigation = { MobileUi.BackButton {} }) {
                    MobileUi.VideoRows(
                        feed(videos.drop(8)), {}, {}, {}, showSaved = false, header = null, onRemove = {},
                        onMove = { _, _ -> }, onDrop = {}, onMoveToTop = {},
                    )
                }
            }
        }
    }

    /** O vídeo de onde se veio nos relacionados: o "But what is a neural network?", do 3Blue1Brown. */
    private val relatedFrom: Video get() = videos.first { it.id == "aircAruvnKk" }

    /** Os relacionados de [relatedFrom]: os do mesmo canal primeiro, como o YouTube costuma mandar. */
    private val related: List<Video>
        get() = (videos.filter { it.channelName == "3Blue1Brown" } + videos).filter { it.id != relatedFrom.id }.distinctBy { it.id }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneRelated() = shot("phone-related") {
        MobileUi.Theme {
            MobileUi.RelatedPage(relatedFrom.title, UiState.Ready(feed(related)), SearchFilters(), {}, {}, {}, {}, {}, {})
        }
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun phoneRelatedLoadingSpanish() = shot("phone-related-loading-es") {
        MobileUi.Theme {
            MobileUi.RelatedPage(relatedFrom.title, UiState.Loading, SearchFilters(), {}, {}, {}, {}, {}, {})
        }
    }

    /** Os filtros dos relacionados (pedido do Johan, 2026-11-30): "Over 20 minutes" escolhido. */
    private val longOnes = SearchFilters(duration = SearchDuration.OVER_20)

    private val longRelated: List<Video> get() = FeedFilter.apply(related, longOnes, System.currentTimeMillis())

    /** A fileira dos filtros aberta pelo botão ao lado do nome, como na Explore. */
    private fun phoneRelatedFiltersShot(name: String, open: Boolean = true) = shot(name) {
        MobileUi.Theme {
            MobileUi.RelatedPage(relatedFrom.title, UiState.Ready(feed(longRelated)), longOnes, {}, {}, {}, {}, {}, {}, filtersOpen = open)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneRelatedFilters() = phoneRelatedFiltersShot("phone-related-filters")

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneRelatedFiltersPortuguese() = phoneRelatedFiltersShot("phone-related-filters-pt")

    /** Fechada, com um filtro mudado: o botão fica na cor de destaque. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneRelatedFiltersClosed() = phoneRelatedFiltersShot("phone-related-filters-closed", open = false)

    /** Tocar no chip da duração abre a lista dos valores. */
    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun phoneRelatedDurationMenuSpanish() = shot("phone-related-duration-menu-es", action = {
        compose.onNode(hasText("Más de 20 minutos") and hasClickAction()).performClick()
        compose.mainClock.advanceTimeBy(400)
    }) {
        MobileUi.Theme {
            MobileUi.RelatedPage(relatedFrom.title, UiState.Ready(feed(longRelated)), longOnes, {}, {}, {}, {}, {}, {}, filtersOpen = true)
        }
    }

    /** O OK longo no segundo vídeo das Inscrições, na TV: o menu com salvar, o canal e os relacionados. */
    private fun tvHoldShot(name: String) = shot(name, action = {
        compose.onNode(androidx.compose.ui.test.hasContentDescription(videos[1].title) and hasClickAction()).requestFocus().assertIsFocused()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        val ok = android.view.KeyEvent.KEYCODE_DPAD_CENTER
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, ok)) }
        compose.mainClock.advanceTimeBy(ytslim.ui.tv.OkHold.HOLD_MS + 100)
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, ok)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
    }) {
        CompositionLocalProvider(LocalOpenRelated provides {}) {
            TvUi.Theme {
                TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) {
                    TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = true, onFocusTaken = {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvHold() = tvHoldShot("tv-hold")

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvHoldPortuguese() = tvHoldShot("tv-hold-pt")

    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    fun tvHoldSpanish() = tvHoldShot("tv-hold-es")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvRelated() = shot("tv-related", action = {
        // Uma tecla põe o Compose no modo de teclado, para o foco aparecer (ele já está no primeiro vídeo).
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.mainClock.advanceTimeBy(1_000)
    }) {
        TvUi.Theme {
            TvUi.RelatedPage(relatedFrom.title, UiState.Ready(feed(related)), SearchFilters(), {}, {}, {}, {}, {})
        }
    }

    /** Na TV, os botões da Explore entre o título e a grade: "cima" do primeiro vídeo, "direita" e OK na duração. */
    private fun tvRelatedFiltersShot(name: String, openMenu: Boolean) = shot(name, action = {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        compose.mainClock.advanceTimeBy(300)
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.mainClock.advanceTimeBy(300)
        if (openMenu) {
            val ok = android.view.KeyEvent.KEYCODE_DPAD_CENTER
            compose.runOnUiThread { compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, ok)) }
            compose.runOnUiThread { compose.activity.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, ok)) }
            compose.waitForIdle()
        }
        compose.mainClock.advanceTimeBy(1_000)
    }) {
        TvUi.Theme {
            TvUi.RelatedPage(relatedFrom.title, UiState.Ready(feed(longRelated)), longOnes, {}, {}, {}, {}, {})
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvRelatedFilters() = tvRelatedFiltersShot("tv-related-filters", openMenu = false)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvRelatedDurationMenu() = tvRelatedFiltersShot("tv-related-duration-menu", openMenu = true)

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvRelatedFiltersPortuguese() = tvRelatedFiltersShot("tv-related-filters-pt", openMenu = false)

    /** A tela de tópicos de uma instalação nova, com algumas sugestões já marcadas ([picks] falso: nenhuma). */
    private fun topicsVm(lessStep: Boolean, picks: Boolean = true): TopicsViewModel {
        val vm = TopicsViewModel()
        repeat(100) {
            if (vm.state.value.loaded) return@repeat
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        if (!picks) return vm
        listOf(SuggestedTopic.DOCUMENTARIES, SuggestedTopic.HISTORY, SuggestedTopic.SCIENCE, SuggestedTopic.SPACE, SuggestedTopic.ENGINEERING, SuggestedTopic.SLEEP)
            .forEach(vm::toggle)
        if (lessStep) {
            vm.next()
            listOf(SuggestedTopic.POLITICS, SuggestedTopic.CELEBRITIES, SuggestedTopic.REACTIONS, SuggestedTopic.PRANKS).forEach(vm::toggle)
        }
        return vm
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneTopics() = shot("phone-topics") { MobileUi.Theme { MobileUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }

    /** Sem nada marcado: as sugestões precisam estar no mesmo lugar que na foto com algumas marcadas. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneTopicsNone() = shot("phone-topics-none") { MobileUi.Theme { MobileUi.Topics(topicsVm(lessStep = false, picks = false), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneTopicsLess() = shot("phone-topics-less") { MobileUi.Theme { MobileUi.Topics(topicsVm(lessStep = true), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneTopicsPortuguese() = shot("phone-topics-pt") { MobileUi.Theme { MobileUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsSpanish() = shot("tv-topics-es") { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTopics() = shot("tv-topics") { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsPortuguese() {
        val vm = topicsVm(lessStep = false)
        shot("tv-topics-pt", action = { compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) } }) {
            TvUi.Theme { TvUi.Topics(vm, firstRun = true) {} }
        }
    }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsLessPortuguese() {
        val vm = topicsVm(lessStep = true)
        shot("tv-topics-less-pt") { TvUi.Theme { TvUi.Topics(vm, firstRun = true) {} } }
    }

    /** Sem nada marcado: as sugestões precisam estar no mesmo lugar que na foto com algumas marcadas. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsNone() = shot("tv-topics-none") { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = false, picks = false), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsLess() = shot("tv-topics-less") { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = true), firstRun = true) {} } }

    /** O foco numa sugestão da primeira linha: o botão cresce e não pode sair cortado em cima. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTopicsFocused() = shot("tv-topics-focused", action = {
        // Uma tecla do controle põe o Compose no modo de teclado, onde os botões da TV aceitam o foco.
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNode(hasText("Video essays") and hasClickAction(), useUnmergedTree = false).requestFocus()
    }) { TvUi.Theme { TvUi.Topics(topicsVm(lessStep = false), firstRun = true) {} } }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneSubscriptionsPortuguese() = shot("phone-subscriptions-pt") {
        MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h2200dp-xxhdpi")
    fun phoneSettingsPortuguese() = shot("phone-settings-pt") {
        MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    /**
     * Configurações com dois canais bloqueados (1.0.3): um que o YouTube já aceitou na conta e um
     * que ainda está só no aparelho. A tela é alta para o grupo aparecer sem rolar.
     */
    private fun withBlocked(name: String, content: @Composable () -> Unit) {
        kotlinx.coroutines.runBlocking {
            SettingsRepository.block(BlockedChannel("UCblocked1", "Daily Drama Recap"))
            SettingsRepository.markOnAccount("UCblocked1")
            SettingsRepository.block(BlockedChannel("UCblocked2", "Loud Reactions"))
        }
        try {
            shot(name, content = content)
        } finally {
            kotlinx.coroutines.runBlocking {
                SettingsRepository.unblock("UCblocked1")
                SettingsRepository.unblock("UCblocked2")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h2200dp-xxhdpi")
    fun phoneSettingsBlocked() = withBlocked("phone-settings-blocked") {
        MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h2200dp-xxhdpi")
    fun phoneSettingsBlockedPortuguese() = withBlocked("phone-settings-blocked-pt") {
        MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w960dp-h2000dp-television-xhdpi")
    fun tvSettingsBlocked() = withBlocked("tv-settings-blocked") {
        TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
    }

    /**
     * O grupo do botão YouTube do controle (1.0.4) nos três estados: o serviço de Acessibilidade
     * desligado (com o foco na linha), ligado à espera do botão e pronto. A tela é alta para o grupo
     * aparecer sem rolar.
     */
    private fun remoteShot(name: String, on: Boolean, learned: Boolean, focus: String? = null) {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("remote_keys", android.content.Context.MODE_PRIVATE)
        val manager = org.robolectric.Shadows.shadowOf(app.getSystemService(android.view.accessibility.AccessibilityManager::class.java))
        if (on) {
            val info = android.accessibilityservice.AccessibilityServiceInfo()
            val resolve = android.content.pm.ResolveInfo().apply {
                serviceInfo = android.content.pm.ServiceInfo().apply {
                    packageName = app.packageName
                    this.name = ytslim.player.ScreenOffService::class.java.name
                }
            }
            org.robolectric.util.ReflectionHelpers.setField(info, "mResolveInfo", resolve)
            manager.setEnabledAccessibilityServiceList(listOf(info))
        }
        if (learned) prefs.edit().putStringSet("youtube_button", setOf("293")).commit()
        try {
            shot(name, action = {
                if (focus != null) {
                    compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                    compose.onNode(hasText(focus) and hasClickAction(), useUnmergedTree = false).requestFocus()
                }
            }) {
                TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
            }
        } finally {
            manager.setEnabledAccessibilityServiceList(emptyList())
            prefs.edit().clear().commit()
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h2600dp-television-xhdpi")
    fun tvSettingsRemoteOff() = remoteShot("tv-settings-remote-off", on = false, learned = false, focus = "Open Accessibility settings")

    @Test
    @Config(qualifiers = "es-w960dp-h2600dp-television-xhdpi")
    fun tvSettingsRemoteWaitingSpanish() = remoteShot("tv-settings-remote-waiting-es", on = true, learned = false)

    @Test
    @Config(qualifiers = "pt-w960dp-h2600dp-television-xhdpi")
    fun tvSettingsRemoteReadyPortuguese() = remoteShot("tv-settings-remote-ready-pt", on = true, learned = true)

    /**
     * O foco numa linha dos Ajustes da TV (1.0.6, achado do Johan: a última linha de cada grupo, ou a
     * única, tinha o foco diferente das outras, com um corte embaixo, nos cantos). A tela é alta para
     * os primeiros grupos aparecerem sem rolar.
     */
    private fun tvSettingsFocusShot(name: String, row: String) = shot(name, action = {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNode(hasText(row) and hasClickAction(), useUnmergedTree = false).requestFocus()
    }) {
        TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w960dp-h1000dp-television-xhdpi")
    fun tvSettingsFocusMiddle() = tvSettingsFocusShot("tv-settings-focus-middle", "Play a suggestion")

    @Test
    @Config(qualifiers = "w960dp-h1000dp-television-xhdpi")
    fun tvSettingsFocusLast() = tvSettingsFocusShot("tv-settings-focus-last", "Stay on the video")

    @Test
    @Config(qualifiers = "w960dp-h1000dp-television-xhdpi")
    fun tvSettingsFocusOnly() = tvSettingsFocusShot("tv-settings-focus-only", "Show live streams")

    /** A linha com o interruptor ligado e o foco nela (2026-12-11): o ligado continua à vista no fundo claro do foco. */
    @Test
    @Config(qualifiers = "w960dp-h1000dp-television-xhdpi")
    fun tvSettingsSwitchOnFocused() {
        kotlinx.coroutines.runBlocking { ytslim.data.SettingsRepository.setShowLives(true) }
        try {
            tvSettingsFocusShot("tv-settings-switch-on-focused", "Show live streams")
        } finally {
            kotlinx.coroutines.runBlocking { ytslim.data.SettingsRepository.setShowLives(false) }
        }
    }

    /**
     * OK na aba aberta (1.0.6, pedido do Johan): a lista sai e os cartões vazios ficam até a nova
     * chegar. [ok] falso: só o foco na aba, antes do OK.
     */
    private fun tvTabReloadShot(name: String, ok: Boolean) {
        val loading = androidx.compose.runtime.mutableStateOf(false)
        shot(name, action = {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            compose.onNode(hasText("Subscriptions") and hasClickAction(), useUnmergedTree = false).requestFocus()
            if (ok) compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        }) {
            TvUi.Theme {
                TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, onReload = { loading.value = true }) {
                    if (loading.value) TvUi.GridSkeleton() else TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTabFocused() = tvTabReloadShot("tv-tab-focused", ok = false)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTabReloading() = tvTabReloadShot("tv-tab-reloading", ok = true)

    /**
     * O menu lateral da TV (pedido do Johan, 2026-11-14): o layout do tablet deitado, escolhido nos
     * Ajustes. A aba muda com o foco, como no aparelho. [action] recebe o estado da aba.
     */
    private fun tvSideMenuShot(
        name: String,
        tab: HomeTab = HomeTab.SUBSCRIPTIONS,
        takeFocus: Boolean = false,
        action: () -> Unit = {},
    ) {
        TvLayouts.select(TvLayout.SIDE_MENU)
        val current = androidx.compose.runtime.mutableStateOf(tab)
        shot(name, action) {
            TvUi.Theme {
                TvUi.Home(current.value, onTab = { current.value = it }, onReload = {}) { shown ->
                    when (shown) {
                        HomeTab.SEARCH -> TvUi.Search(viewModel<SearchViewModel>(), {}, {}, {})
                        else -> TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = takeFocus, onFocusTaken = {})
                    }
                }
            }
        }
    }

    /** Uma tecla do controle põe o Compose no modo de teclado; depois o foco vai para o item do menu. */
    private fun focusSideItem(label: String) {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNode(androidx.compose.ui.test.hasContentDescription(label) and hasClickAction(), useUnmergedTree = false).requestFocus()
    }

    /** O grupo do layout nos Ajustes da TV, rolado até o nome dele ([title]) no alto, com o foco na [row]. */
    private fun focusLayoutRow(row: String, title: String = "Layout") {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
        list.performScrollToNode(hasText(title))
        // O nome do grupo pode parar no pé da tela, com a linha ainda fora dela.
        list.performScrollToNode(hasText(row) and hasClickAction())
        compose.waitForIdle()
        compose.onNode(hasText(row) and hasClickAction(), useUnmergedTree = false).requestFocus()
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSideMenu() = tvSideMenuShot("tv-side-menu")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSideMenuFocused() = tvSideMenuShot("tv-side-menu-focused", action = { focusSideItem("Explore") })

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSideMenuCardFocused() = tvSideMenuShot("tv-side-menu-card-focused", action = {
        // O foco no primeiro card, o que fica junto do menu: ele cresce e não pode sair cortado.
        compose.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        compose.onNode(androidx.compose.ui.test.hasContentDescription(videos.first().title) and hasClickAction()).requestFocus()
    })

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvSideMenuPortuguese() = tvSideMenuShot("tv-side-menu-pt")

    /** A escolha nos Ajustes com as abas em cima (o padrão). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsLayout() = shot("tv-settings-layout", action = { focusLayoutRow("Tabs on top") }) {
        TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
    }

    /** Settings > Captions: o idioma da legenda, que saiu do player (pedido do Johan depois da 1.0.9). */
    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsCaptionsPortuguese() = shot("tv-settings-captions-pt", action = { focusLayoutRow("Original", title = "Legendas") }) {
        TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsCaptions() = shot("tv-settings-captions", action = { focusLayoutRow("Original", title = "Captions") }) {
        TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneSettingsCaptionsPortuguese() = shot("phone-settings-captions-pt", action = {
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(hasText("Inglês"))
    }) {
        MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    /** Os endereços do manifesto, como o Android os devolve. */
    private val YOUTUBE_HOSTS = listOf("youtu.be", "m.youtube.com", "youtube.com", "www.youtube.com", "music.youtube.com")

    /**
     * O grupo "YouTube links" dos Ajustes do celular (pedido do Johan, 2026-11-29), entre as
     * legendas e os links de outros apps. O Robolectric não tem o serviço de verificação de
     * domínios: o estado vem de [YouTubeLinks.forTests].
     */
    private fun linksShot(name: String, status: YouTubeLinks.Status?) {
        YouTubeLinks.forTests = status
        try {
            shot(name, action = {
                compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToKey("captions")
            }) {
                MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
            }
        } finally {
            YouTubeLinks.forTests = null
        }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneSettingsLinksPortuguese() = linksShot(
        "phone-settings-links-pt",
        YouTubeLinks.status(allowed = true, hosts = YOUTUBE_HOSTS.associateWith { false }),
    )

    /** Tela estreita e letra maior (o S24 Ultra do Johan cortava o texto da linha em duas linhas). */
    @Test
    @Config(qualifiers = "pt-w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    fun phoneSettingsLinksNarrowPortuguese() = linksShot(
        "phone-settings-links-narrow-pt",
        YouTubeLinks.status(allowed = true, hosts = YOUTUBE_HOSTS.associateWith { false }),
    )

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettingsLinksSome() = linksShot(
        "phone-settings-links-some",
        YouTubeLinks.status(allowed = true, hosts = YOUTUBE_HOSTS.associateWith { it == "youtube.com" || it == "www.youtube.com" }),
    )

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun phoneSettingsLinksOnSpanish() = linksShot(
        "phone-settings-links-on-es",
        YouTubeLinks.status(allowed = true, hosts = YOUTUBE_HOSTS.associateWith { it != "music.youtube.com" }),
    )

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSettings() = shot("tv-settings") {
        TvUi.Theme {
            TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {})
        }
    }

    /** O mesmo percurso das setas no teste de navegação, com a altura real da tela de TV. */
    private fun tvSettingsSectionShot(name: String, presses: Int) = shot(name, action = {
        repeat(presses) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            compose.waitForIdle()
        }
    }) { TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsPortuguese() = tvSettingsSectionShot("tv-settings-pt", 0)

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsRemotePortuguese() = tvSettingsSectionShot("tv-settings-remote-pt", 7)

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsJumpPortuguese() = tvSettingsSectionShot("tv-settings-jump-pt", 9)

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsColorPortuguese() = tvSettingsSectionShot("tv-settings-color-pt", 12)

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvSignInFailedPortuguese() = shot("tv-sign-in-failed-pt") {
        TvUi.Theme {
            TvUi.SignInContent(SignInViewModel.State.Error(PageError.NETWORK), {}, {}, null)
        }
    }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvHistoryPortuguese() = shot("tv-history-pt") {
        TvUi.Theme {
            TvUi.Home(HomeTab.HISTORY, {}, {}) {
                TvUi.VideoGrid(feed(tvLine(author = true)), "", {}, {}, {}, takeFocus = true, onFocusTaken = {})
            }
        }
    }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvRecommendedPortuguese() = shot("tv-recommended-pt") {
        TvUi.Theme {
            TvUi.Home(HomeTab.RECOMMENDED, {}, {}) {
                TvUi.VideoGrid(feed(tvLine(author = false)), "", {}, {}, {}, takeFocus = true, onFocusTaken = {})
            }
        }
    }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvChannelPlaylistsPortuguese() = shot("tv-channel-playlists-pt") {
        val (title, state, subscription) = channel(subscribed = true)
        TvUi.Theme { TvUi.ChannelPage(title, state, false, subscription, {}, {}, {}, {}, {}, {}, initialTab = 1) }
    }

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun tvReorderPortuguese() = shot("tv-reorder-pt", action = {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
    }) {
        val held = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
        TvUi.Theme {
            Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 26.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.tv.material3.Text("Assistir mais tarde", style = androidx.tv.material3.MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.size(24.dp))
                    androidx.tv.material3.Button(onClick = {}) { androidx.tv.material3.Text("Pronto") }
                }
                androidx.tv.material3.Text(
                    androidx.compose.ui.res.stringResource(ytslim.R.string.reorder_hint_tv),
                    style = androidx.tv.material3.MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(24.dp))
                TvUi.ReorderList(videos, held, { held.value = null }, { _, _ -> }, {})
            }
        }
    }

    /** A busca da TV com o campo na largura toda do conteúdo (1.0.8). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearch() = shot("tv-search") {
        TvUi.Theme { TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(viewModel<SearchViewModel>(), {}, {}, {}) } }
    }

    /** A Busca vazia com as últimas buscas (1.0.22, pedido do Johan), para buscar de novo com um OK. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearchRecent() {
        val searches = listOf("sourdough starter", "linear algebra", "lofi beats", "bike chain repair", "tidal locking")
        kotlinx.coroutines.runBlocking { ytslim.data.RecentSearches.save(Users.slot, searches) }
        val vm = SearchViewModel()
        shot("tv-search-recent", action = { compose.waitUntil(5_000) { vm.recent.value.isNotEmpty() } }) {
            TvUi.Theme { TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(vm, {}, {}, {}) } }
        }
    }

    /**
     * A lupa da Busca à esquerda das Inscrições (pedido do Johan, 2026-11-29), com o foco nela: como
     * as outras abas, o foco abre a Busca.
     */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearchIconFocused() {
        val current = androidx.compose.runtime.mutableStateOf(HomeTab.SUBSCRIPTIONS)
        shot("tv-search-icon-focused", action = {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            compose.onNode(androidx.compose.ui.test.hasContentDescription("Search") and hasClickAction(), useUnmergedTree = false).requestFocus()
        }) {
            TvUi.Theme {
                TvUi.Home(current.value, onTab = { current.value = it }, onReload = {}) { shown ->
                    if (shown == HomeTab.SEARCH) {
                        TvUi.Search(viewModel<SearchViewModel>(), {}, {}, {})
                    } else {
                        TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
                    }
                }
            }
        }
    }

    /**
     * O teclado do app na Busca da TV (pedido do Johan, 2026-12-11): digitando "veritas", com as
     * sugestões e os resultados que vieram sozinhos (ou, sem [typed], as buscas recentes). [on]: o que
     * tem o foco (uma tecla, ou "card" para o primeiro vídeo).
     */
    private fun tvSearchKeysShot(name: String, typed: Boolean, on: String, side: Boolean = false) {
        TvLayouts.select(if (side) TvLayout.SIDE_MENU else TvLayout.TOP_TABS)
        val vm = if (typed) {
            val veritasium = videos.filter { it.channelName == "Veritasium" }
            val items = listOf<ytslim.data.SearchItem>(
                ytslim.data.SearchItem.ChannelItem(ytslim.data.Channel(veritasium[0].channelId!!, "Veritasium", "17.2M subscribers", "avatar:" + veritasium[0].channelId)),
            ) + (veritasium + videos.filter { it.channelName != "Veritasium" }).take(11).map { ytslim.data.SearchItem.VideoItem(it) }
            SearchViewModel(
                "veritas",
                listOf("veritasium", "veritasium speed of light", "veritasium blue led", "veritasium quantum"),
                SearchViewModel.Results("veritas", items, hasMore = true, loadingMore = false),
            )
        } else {
            val searches = listOf("sourdough starter", "linear algebra", "lofi beats", "bike chain repair", "tidal locking")
            kotlinx.coroutines.runBlocking { ytslim.data.RecentSearches.save(Users.slot, searches) }
            SearchViewModel()
        }
        try {
            shot(name, action = {
                if (!typed) compose.waitUntil(5_000) { vm.recent.value.isNotEmpty() }
                compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                if (on == "card") {
                    val duration = Regex("""\d+:\d\d""")
                    val card = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
                        .filter { node -> node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.any { duration.matches(it.text) } == true }
                        .minWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
                    compose.onNode(androidx.compose.ui.test.SemanticsMatcher("card") { it.id == card.id }).requestFocus()
                } else {
                    compose.onNode(hasText(on) and hasClickAction()).requestFocus()
                }
            }) {
                TvUi.Theme { TvUi.Home(HomeTab.SEARCH, {}, {}) { TvUi.Search(vm, {}, {}, {}) } }
            }
        } finally {
            TvLayouts.select(TvLayout.TOP_TABS)
        }
    }

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvSearchKeysPortuguese() = tvSearchKeysShot("tv-search-keys-pt", typed = true, on = "s")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearchKeysSideMenu() = tvSearchKeysShot("tv-search-keys-side-menu", typed = true, on = "s", side = true)

    /** A Music com o mesmo teclado da Busca (2026-12-11), antes de digitar: os clipes do Histórico ao lado. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvMusicKeys() = shot("tv-music-keys", action = {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNode(hasText("a") and hasClickAction()).requestFocus()
    }) {
        TvUi.Theme { TvUi.Home(HomeTab.MUSIC, {}, {}) { TvUi.Music(viewModel { MusicViewModel(MusicViewModel.Shelf(videos), null) }, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearchKeys() = tvSearchKeysShot("tv-search-keys", typed = true, on = "s")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearchKeysCard() = tvSearchKeysShot("tv-search-keys-card", typed = true, on = "card")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSearchKeysEmpty() = tvSearchKeysShot("tv-search-keys-empty", typed = false, on = "a")

    /** O mesmo no menu lateral, onde a lupa fica acima das Inscrições. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSideMenuSearchFocused() = tvSideMenuShot("tv-side-menu-search-focused", action = { focusSideItem("Search") })

    /** Os tópicos de ver mais e ver menos, um por um, na tela própria (1.0.8). */
    private fun withTopics(name: String, action: () -> Unit = {}, content: @Composable () -> Unit) {
        kotlinx.coroutines.runBlocking {
            SettingsRepository.setPreferredTopics(
                listOf(
                    ytslim.data.Topic("Science", listOf("physics", "math", "biology")),
                    ytslim.data.Topic("Cooking", listOf("recipe", "kitchen", "baking")),
                    ytslim.data.Topic("Documentaries", listOf("documentary", "history")),
                ),
            )
            SettingsRepository.setExcludedTopics(
                listOf(
                    ytslim.data.Topic("Celebrity gossip", listOf("gossip", "drama", "celebrity")),
                    ytslim.data.Topic("Pranks", listOf("prank", "pranks")),
                ),
            )
        }
        try {
            shot(name, action, content)
        } finally {
            kotlinx.coroutines.runBlocking {
                SettingsRepository.setPreferredTopics(emptyList())
                SettingsRepository.setExcludedTopics(emptyList())
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneTopicLists() = withTopics("phone-topic-lists") {
        MobileUi.Theme { MobileUi.TopicLists(viewModel<TopicListsViewModel>()) {} }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneTopicListsPortuguese() = withTopics("phone-topic-lists-pt") {
        MobileUi.Theme { MobileUi.TopicLists(viewModel<TopicListsViewModel>()) {} }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvTopicLists() = withTopics("tv-topic-lists") {
        TvUi.Theme { TvUi.TopicLists(viewModel<TopicListsViewModel>()) {} }
    }

    /**
     * A tela das playlists inscritas (1.0.9) com as de outros canais: o pedido à conta termina (sem
     * rede, vazio ou com erro) e a tela fica com estas.
     */
    @Composable
    private fun subscribedVm(): SubscribedPlaylistsViewModel {
        val vm = viewModel<SubscribedPlaylistsViewModel>()
        androidx.compose.runtime.LaunchedEffect(vm) {
            @Suppress("UNCHECKED_CAST")
            val state = SubscribedPlaylistsViewModel::class.java.getDeclaredField("_playlists").apply { isAccessible = true }
                .get(vm) as kotlinx.coroutines.flow.MutableStateFlow<UiState<List<SubscribedPlaylistsViewModel.SubscribedPlaylist>>>
            val shown = UiState.Ready(playlists.drop(2).take(2).map { SubscribedPlaylistsViewModel.SubscribedPlaylist(it) })
            // O que o pedido à conta trouxer depois (sem rede) é trocado por estas.
            state.collect { if (it != shown) state.value = shown }
        }
        return vm
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSubscribedPlaylists() = shot("phone-subscribed-playlists") {
        MobileUi.Theme { MobileUi.SubscribedPlaylists(subscribedVm(), {}, {}) }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneSubscribedPlaylistsPortuguese() = shot("phone-subscribed-playlists-pt") {
        MobileUi.Theme { MobileUi.SubscribedPlaylists(subscribedVm(), {}, {}) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSubscribedPlaylists() = shot("tv-subscribed-playlists") {
        TvUi.Theme { TvUi.SubscribedPlaylists(subscribedVm(), {}, {}) }
    }

    /** O grupo das playlists nos Ajustes (1.0.9): uma linha que leva à tela delas. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettingsPlaylists() = shot("phone-settings-playlists", action = {
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(hasText("Subscribed playlists"))
    }) {
        MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    /** O grupo dos tópicos nos Ajustes, com a linha que leva aos tópicos um por um e quantos há. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettingsTopics() = withTopics("phone-settings-topics", action = {
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(hasText("Choose from suggestions"))
    }) {
        MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsTopics() = withTopics("tv-settings-topics", action = {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        focusLayoutRow(app.getString(R.string.settings_topics_yours), title = app.getString(R.string.settings_topics))
    }) {
        TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
    }

    /** A cor do fundo nos Ajustes (1.0.8): o preto puro escolhido no celular. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSettingsBackground() {
        Backgrounds.select(Background.BLACK)
        shot("phone-settings-background", action = {
            compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(hasText("Background"))
        }) {
            MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSubscriptionsBlack() {
        Backgrounds.select(Background.BLACK)
        shot("phone-subscriptions-black") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSubscriptionsNearBlack() {
        Backgrounds.select(Background.NEAR_BLACK)
        shot("phone-subscriptions-near-black") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSettingsBackground() {
        Backgrounds.select(Background.GRAPHITE)
        shot("tv-settings-background", action = { focusLayoutRow("Graphite", title = "Background") }) {
            TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSubscriptionsBlack() {
        Backgrounds.select(Background.BLACK)
        tvSubscriptionsShot("tv-subscriptions-black")
    }

    /** Os vários usuários (pedido do Johan, 2026-11-14): três contas no aparelho. */
    private val family: List<User> by lazy {
        // As fotos ficam em avatars/user-johan.jpg e avatars/user-maria.jpg (sem elas, um quadro cinza).
        listOf(
            User(Users.LEGACY, name = "Johan", photo = "avatar:user-johan"),
            User("1", name = "Maria", photo = "avatar:user-maria"),
            User("2", name = "Lucas"),
        )
    }

    /** Abre o usuário [index] da [family], ou o convidado com null. */
    private fun openUser(index: Int?) = Users.show(index?.let { family[it] } ?: Users.guestUser, family)

    /** O nome da foto para a Acessibilidade, no idioma da foto de tela. */
    private fun photoLabel() = org.robolectric.RuntimeEnvironment.getApplication().getString(R.string.user_menu)

    private fun tapPhoto() {
        compose.onNode(androidx.compose.ui.test.hasContentDescription(photoLabel()) and hasClickAction()).performClick()
    }

    /** Uma tecla do controle põe o Compose no modo de teclado; depois o foco vai para a foto e OK abre o menu. */
    private fun focusPhoto(open: Boolean) {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        val photo = compose.onNode(androidx.compose.ui.test.hasContentDescription(photoLabel()) and hasClickAction())
        photo.requestFocus()
        if (open) {
            compose.waitForIdle()
            photo.performKeyInput { pressKey(Key.DirectionCenter) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneUsers() {
        openUser(0)
        shot("phone-users") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneUsersMenu() {
        openUser(0)
        shot("phone-users-menu", action = ::tapPhoto) {
            MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneUsersMenuPortuguese() {
        openUser(1)
        shot("phone-users-menu-pt", action = ::tapPhoto) {
            MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneUsersSettings() {
        openUser(0)
        shot("phone-users-settings") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SETTINGS, {}, {}) { MobileUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
        }
    }

    /** O convidado: só a busca (1.0.8), sem a barra de baixo nem o voltar. */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneGuest() {
        openUser(null)
        shot("phone-guest") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SEARCH, {}, {}) { MobileUi.Search(viewModel<SearchViewModel>(), {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneGuestMenu() {
        openUser(null)
        shot("phone-guest-menu", action = ::tapPhoto) {
            MobileUi.Theme { MobileUi.Home(HomeTab.SEARCH, {}, {}) { MobileUi.Search(viewModel<SearchViewModel>(), {}, {}, {}) } }
        }
    }

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletGuest() {
        openUser(null)
        shot("tablet-guest") {
            MobileUi.Theme { MobileUi.Home(HomeTab.SEARCH, {}, {}) { MobileUi.Search(viewModel<SearchViewModel>(), {}, {}, {}) } }
        }
    }

    // ---- Os canais inscritos e a aba Channels na página do canal (pedido do Johan, 2026-11-29) ----

    /** Os canais inscritos de mentira: os dos vídeos e mais alguns, com as fotos de `avatars/`. */
    private val subscribedChannels: List<ytslim.data.Channel> by lazy {
        val fromVideos = videos.mapNotNull { v -> v.channelId?.let { it to v.channelName.orEmpty() } }.distinct()
        val more = listOf(
            "Real Engineering", "Tom Scott", "Vsauce", "SmarterEveryDay", "Steve Mould", "Wendover Productions",
            "Half as Interesting", "Practical Engineering", "Stand-up Maths", "PBS Space Time", "MinutePhysics",
            "Jeff Geerling", "Technology Connections", "Ben Eater", "Sebastian Lague", "NileRed", "Applied Science",
            "Two Minute Papers", "Captain Disillusion", "Map Men", "Hank Green", "Linus Tech Tips", "Tasting History",
            "Adam Ragusea", "Kitchen Science Lab", "Mustard",
        ).map { name -> "UC" + name.filter { it.isLetterOrDigit() }.take(22) to name }
        sortedChannels((fromVideos + more).map { (id, name) ->
            val photo = "avatar:$id".takeIf { File(dir, "avatars/$id.jpg").isFile }
            ytslim.data.Channel(id, name, null, photo)
        })
    }

    /** Os canais que a página do Veritasium mostra. */
    private val featuredChannels: List<ytslim.data.Channel> by lazy {
        val names = listOf("3Blue1Brown", "Steve Mould", "Physics Girl", "SmarterEveryDay", "Real Engineering", "Tom Scott", "Primer", "MinutePhysics")
        names.map { name ->
            subscribedChannels.firstOrNull { it.title == name }
                ?: ("UC" + name.filter { it.isLetterOrDigit() }).let { ytslim.data.Channel(it, name, null, "avatar:$it") }
        }
    }

    private fun channelWithChannels(subscribed: Boolean) = Triple(
        "Veritasium",
        UiState.Ready(
            ChannelViewModel.Content(
                feed((videos.filter { it.channelName == "Veritasium" } + videos.drop(8)).distinctBy { it.id }),
                playlists.drop(1),
                featuredChannels,
            ),
        ),
        Subscription.Shown(subscribed = subscribed),
    )

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneSubscribedChannels() = shot("phone-subscribed-channels") {
        MobileUi.Theme { MobileUi.SubscribedChannelsPage(UiState.Ready(subscribedChannels), {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun phoneSubscribedChannelsSpanish() = shot("phone-subscribed-channels-es") {
        MobileUi.Theme { MobileUi.SubscribedChannelsPage(UiState.Ready(subscribedChannels), {}, {}, {}) }
    }

    @Test
    @Config(qualifiers = "w1480dp-h924dp-xhdpi")
    fun tabletSubscribedChannels() = shot("tablet-subscribed-channels") {
        MobileUi.Theme { MobileUi.SubscribedChannelsPage(UiState.Ready(subscribedChannels), {}, {}, {}) }
    }

    /** A lista na TV: o foco entra sozinho no primeiro canal (uma tecla põe o Compose no modo de teclado). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSubscribedChannels() = shot("tv-subscribed-channels", action = {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
    }) {
        TvUi.Theme { TvUi.SubscribedChannelsPage(UiState.Ready(subscribedChannels), {}, {}) }
    }

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvSubscribedChannelsPortuguese() = shot("tv-subscribed-channels-pt") {
        TvUi.Theme { TvUi.SubscribedChannelsPage(UiState.Ready(subscribedChannels), {}, {}) }
    }

    /** O menu da foto na TV, com a lista dos canais inscritos na primeira linha. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersMenuChannels() = tvUsersShot("tv-users-menu-channels", 0, HomeTab.SUBSCRIPTIONS, action = { focusPhoto(open = true) })

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneSubscriptionsChannelsButtonPortuguese() = shot("phone-subscriptions-channels-pt") {
        MobileUi.Theme { MobileUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { MobileUi.VideoGrid(feed(), "", {}, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneChannelChannels() = shot("phone-channel-channels") {
        val (title, state, subscription) = channelWithChannels(subscribed = true)
        MobileUi.Theme { MobileUi.ChannelPage(title, state, false, subscription, {}, {}, {}, null, {}, {}, {}, {}, initialTab = 2) }
    }

    /** As três abas e o botão de inscrição numa linha, nos textos mais compridos. */
    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-xxhdpi")
    fun phoneChannelChannelsPortuguese() = shot("phone-channel-channels-pt") {
        val (title, state, subscription) = channelWithChannels(subscribed = true)
        MobileUi.Theme { MobileUi.ChannelPage(title, state, false, subscription, {}, {}, {}, null, {}, {}, {}, {}, initialTab = 2) }
    }

    /**
     * Num celular mais estreito (1.0.25, achado do Johan): o "Inscrito" fica inteiro, numa linha, e as
     * abas rolam de lado se não couberem. Antes ele era espremido, com uma letra embaixo da outra.
     */
    @Test
    @Config(qualifiers = "pt-w360dp-h780dp-xxhdpi")
    fun phoneChannelChannelsPortugueseNarrow() = shot("phone-channel-channels-pt-narrow") {
        val (title, state, subscription) = channelWithChannels(subscribed = true)
        MobileUi.Theme { MobileUi.ChannelPage(title, state, false, subscription, {}, {}, {}, null, {}, {}, {}, {}, initialTab = 2) }
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun phoneChannelChannelsSpanish() = shot("phone-channel-channels-es") {
        val (title, state, subscription) = channelWithChannels(subscribed = false)
        MobileUi.Theme { MobileUi.ChannelPage(title, state, false, subscription, {}, {}, {}, null, {}, {}, {}, {}, initialTab = 2) }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvChannelChannels() = shot("tv-channel-channels") {
        val (title, state, subscription) = channelWithChannels(subscribed = true)
        TvUi.Theme { TvUi.ChannelPage(title, state, false, subscription, {}, {}, {}, {}, {}, {}, initialTab = 2) }
    }

    private fun tvUsersShot(name: String, user: Int?, tab: HomeTab, side: Boolean = false, action: () -> Unit = {}) {
        openUser(user)
        if (side) TvLayouts.select(TvLayout.SIDE_MENU)
        shot(name, action) {
            TvUi.Theme {
                TvUi.Home(tab, {}, {}) { shown ->
                    when {
                        shown == HomeTab.SEARCH -> TvUi.Search(viewModel<SearchViewModel>(), {}, {}, {})
                        else -> TvUi.VideoGrid(feed(videos), "", {}, {}, {}, takeFocus = false, onFocusTaken = {})
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsers() = tvUsersShot("tv-users", 0, HomeTab.SUBSCRIPTIONS)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersPhotoFocused() = tvUsersShot("tv-users-photo-focused", 0, HomeTab.SUBSCRIPTIONS, action = { focusPhoto(open = false) })

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersMenu() = tvUsersShot("tv-users-menu", 0, HomeTab.SUBSCRIPTIONS, action = { focusPhoto(open = true) })

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun tvUsersMenuPortuguese() = tvUsersShot("tv-users-menu-pt", 1, HomeTab.SUBSCRIPTIONS, action = { focusPhoto(open = true) })

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersSideMenu() = tvUsersShot("tv-users-side-menu", 0, HomeTab.SUBSCRIPTIONS, side = true, action = { focusPhoto(open = false) })

    /** O menu da foto aberto com o menu lateral: a foto fica no canto da barra do título. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersSideMenuOpen() = tvUsersShot("tv-users-side-menu-open", 0, HomeTab.SUBSCRIPTIONS, side = true, action = { focusPhoto(open = true) })

    /** O foco numa conta do menu da foto: a linha enche como nos outros menus da TV. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersMenuAccountFocused() = tvUsersShot("tv-users-menu-account-focused", 0, HomeTab.SUBSCRIPTIONS, action = {
        focusPhoto(open = true)
        compose.waitForIdle()
        compose.onNode(hasText("Maria")).requestFocus()
    })

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvUsersSettings() {
        openUser(0)
        shot("tv-users-settings") { TvUi.Theme { TvUi.Settings(viewModel<SettingsViewModel>(), {}, {}, {}, {}) } }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvGuest() = tvUsersShot("tv-guest", null, HomeTab.SEARCH)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvGuestSideMenu() = tvUsersShot("tv-guest-side-menu", null, HomeTab.SEARCH, side = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvGuestMenu() = tvUsersShot("tv-guest-menu", null, HomeTab.SEARCH, action = { focusPhoto(open = true) })

    /**
     * O player de verdade (PlayerActivity) com os controles abertos e uma miniatura no lugar do
     * vídeo. Sem login, a pílula de cima (like e dislike) aparece à mão.
     */
    /** Uma legenda automática como o YouTube manda (fmt=vtt): cada linha nova entra embaixo, a cada 2 s. */
    private val rollingCaptions = listOf(
        "WEBVTT", "",
        "00:00:00.000 --> 00:00:02.000 align:start position:0%", " ", "the grid has to balance supply and demand", "",
        "00:00:02.000 --> 00:00:04.000 align:start position:0%", "the grid has to balance supply and demand", "every second of every day", "",
        "00:00:04.000 --> 00:00:06.000 align:start position:0%", "every second of every day", "so when the sun goes down", "",
        "00:00:06.000 --> 00:00:08.000 align:start position:0%", "so when the sun goes down", "something else has to take over", "",
    ).joinToString("\n")

    private fun playerShot(
        name: String,
        tv: Boolean = false,
        jumped: Boolean = false,
        scrub: Boolean = false,
        captions: Boolean = false,
        hidden: Boolean = false,
        live: Boolean = false,
        channelFocused: Boolean = false,
        captionsAtMs: Long = 3_000,
        rolling: Boolean = false,
        /** "opening": o vídeo acabou de ser aberto (miniatura e círculo); "buffering": parou para carregar no meio. */
        loading: String? = null,
        /** O painel do modo dormir aberto (brilho, o que tocar depois, desligar ao terminar). */
        sleep: Boolean = false,
        /** O brilho do modo dormir já escolhido (1.0.4: os controles seguem, sem ficar abaixo de 10%). */
        brightness: Int = 100,
        /** O dedo arrastando para fechar, esta fração do caminho até onde soltar fecha ([ytslim.player.SwipeToClose]). */
        swipe: Float = 0f,
        /** TV, a fileira "Up next" (1.0.21): "peek" com os controles abertos, "open" depois de descer dos botões, "moved" dois cards à direita. */
        shelf: String? = null,
        /** TV, só a barra de tempo com a miniatura do ponto (1.0.21): as setas com os controles escondidos. */
        slim: Boolean = false,
        /** Um clipe da rádio da Music (2026-12-03): a fileira "Up next" com os próximos clipes. */
        music: Boolean = false,
        /** O painel da resolução aberto, com 1080p escolhido à mão. */
        quality: Boolean = false,
        /** O botão da barra de baixo com o foco do controle (TV), pelo id. */
        focus: Int? = null,
        /** O vídeo aberto de um card com a linha nova da TV ([tvLine]): a idade vem do card ([ytslim.data.Published.of]). */
        tvLine: Boolean = false,
        /** Arrastando a barra de uma live ([liveScrubShot]): "before" como era até a 1.0.26, "after" com a miniatura. */
        liveScrub: String? = null,
        /** Os botões ligados (like, legenda, resolução escolhida à mão, lua em uso), pelo id. */
        lit: List<Int> = emptyList(),
        /** Com um painel aberto ([quality] ou [sleep]), o foco do controle nesta opção (TV), contando da esquerda ou de cima. */
        panelFocus: Int? = null,
    ) {
        ytslim.player.SleepBrightness.set(brightness)
        // A rádio da Music: o botão de pular aparece no celular (nada vai à rede nas fotos).
        if (music) ytslim.data.PlayQueue.startRadio(clips[1])
        try {
            ytslim.player.withPendingStream {
                playerShotAt(name, tv, jumped, scrub, captions, hidden, live, channelFocused, captionsAtMs, rolling, loading, sleep, swipe, shelf, slim, music, quality, focus, tvLine, liveScrub, lit, panelFocus)
            }
        } finally {
            if (liveScrub != null) coil3.SingletonImageLoader.reset()
            ytslim.player.SleepBrightness.set(100)
            ytslim.data.PlayQueue.clear()
        }
    }

    private fun playerShotAt(
        name: String,
        tv: Boolean,
        jumped: Boolean,
        scrub: Boolean,
        captions: Boolean,
        hidden: Boolean,
        live: Boolean,
        channelFocused: Boolean,
        captionsAtMs: Long,
        rolling: Boolean,
        loading: String?,
        sleep: Boolean,
        swipe: Float,
        shelf: String?,
        slim: Boolean,
        music: Boolean,
        quality: Boolean,
        focus: Int?,
        tvLine: Boolean = false,
        liveScrub: String? = null,
        lit: List<Int> = emptyList(),
        panelFocus: Int? = null,
    ) {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        // O qualificador "television" não chega ao UiModeManager do Robolectric: sem isso o player
        // da TV sairia como o de toque (uma linha, botão de girar).
        if (tv) org.robolectric.Shadows.shadowOf(context.packageManager)
            .setSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK, true)
        val v = if (music) clips[1] else if (tvLine) tvLine(author = true)[1].let { it.copy(published = ytslim.data.Published.of(it)) } else videos[1]
        val intent = ytslim.player.PlayerActivity.intent(context, v.id, v.title, published = v.published)
        val screen = org.robolectric.Robolectric.buildActivity(ytslim.player.PlayerActivity::class.java, intent).setup()
        val activity = screen.get()
        val playerView = activity.findViewById<androidx.media3.ui.PlayerView>(ytslim.R.id.player_view)
        val thumb = BitmapFactory.decodeFile(File(dir, "thumbs/${v.id}.jpg").path)
        // A tela de carregando ([PlayerLoading]): nas fotos do vídeo tocando, o primeiro quadro já veio.
        val loadingView = activity.window.decorView.let { root ->
            fun find(view: android.view.View): ytslim.player.PlayerLoading? = when (view) {
                is ytslim.player.PlayerLoading -> view
                is android.view.ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
                else -> null
            }
            find(root)!!
        }
        when (loading) {
            // A miniatura do card (aqui não há rede para o carregador de imagens buscá-la).
            "opening" -> loadingView.showPoster(thumb)
            "buffering" -> {
                loadingView.stop()
                loadingView.setBusy(true)
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
            }
            else -> loadingView.stop()
        }
        if (loading != "opening") playerView.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_shutter)?.background =
            android.graphics.drawable.BitmapDrawable(activity.resources, thumb)
        playerView.findViewById<android.view.View>(ytslim.R.id.player_actions)?.visibility = android.view.View.VISIBLE
        playerView.findViewById<android.view.View>(ytslim.R.id.player_captions)?.visibility = android.view.View.VISIBLE
        playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_channel)?.apply { text = v.channelName; visibility = android.view.View.VISIBLE }
        playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_quality_button)?.apply { text = if (tv) "2160p" else "1080p"; visibility = android.view.View.VISIBLE }
        playerView.showController()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        // Os capítulos de 0e3GPea1Tyg (lidos em 2026-11-03), numa barra de 15:17 parada em 4:12.
        val bar = playerView.findViewById<ytslim.player.ChapterTimeBar>(androidx.media3.ui.R.id.exo_progress)
        if (music) {
            bar.setDuration(v.durationMs); bar.setPosition(72_000); bar.setBufferedPosition(130_000)
            playerView.findViewById<android.widget.TextView>(androidx.media3.ui.R.id.exo_position)?.text = "1:12"
            playerView.findViewById<android.widget.TextView>(androidx.media3.ui.R.id.exo_duration)?.text = "3:05"
            playerView.findViewById<android.view.View>(ytslim.R.id.player_chapter)?.visibility = android.view.View.GONE
            playerView.findViewById<android.view.View>(ytslim.R.id.player_captions)?.visibility = android.view.View.GONE
        } else {
            bar.setDuration(917_000); bar.setPosition(252_000); bar.setBufferedPosition(400_000)
            bar.setChapters(listOf(0L, 240_000L, 460_000L, 624_000L, 676_000L))
            playerView.findViewById<android.widget.TextView>(androidx.media3.ui.R.id.exo_position)?.text = "4:12"
            playerView.findViewById<android.widget.TextView>(androidx.media3.ui.R.id.exo_duration)?.text = "15:17"
            playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_chapter)?.apply {
                text = "Honeycomb"; visibility = if (scrub) android.view.View.GONE else android.view.View.VISIBLE
            }
        }
        if (shelf != null) {
            // A fileira como chega com a página do vídeo lida (aqui não há rede: os vídeos e as miniaturas das fotos).
            val row = activity.shelf!!
            val list = if (music) radioQueue(v) else videos.filter { it.id != v.id }.take(8)
            row.focusInTouchMode = true
            row.show(list)
            list.forEachIndexed { i, video ->
                BitmapFactory.decodeFile(File(dir, "thumbs/${video.id}.jpg").path)?.let { row.setThumbnail(i, shelfThumb(activity, it)) }
            }
            relayout(activity)
            if (shelf != "peek") {
                ytslim.player.PlayerActivity::class.java.getDeclaredMethod("openShelf").apply { isAccessible = true }.invoke(activity)
                relayout(activity)
            }
            // Dois cards para a direita: os primeiros saem pela borda esquerda da tela.
            if (shelf == "moved") repeat(2) { row.move(1) }
            // A fileira aparecendo, e subindo.
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        }
        if (slim) {
            ytslim.player.PlayerActivity::class.java.getDeclaredMethod("setSlim", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(activity, true)
        }
        if (scrub) {
            val preview = playerView.findViewById<android.view.View>(ytslim.R.id.player_preview)
            playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_preview_chapter).text = "Tug Of War"
            playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_preview_time).text = "8:12"
            preview.visibility = android.view.View.VISIBLE
            bar.setPosition(492_000)
            relayout(activity)
            // A miniatura do ponto, com os cantos de 10 dp que na TV e no celular a GPU corta ([roundedThumb]).
            playerView.findViewById<android.widget.ImageView>(ytslim.R.id.player_preview_image).apply {
                scaleType = android.widget.ImageView.ScaleType.FIT_XY
                setImageBitmap(roundedThumb(BitmapFactory.decodeFile(File(dir, "thumbs/${videos[4].id}.jpg").path), width, height, 10 * resources.displayMetrics.density))
            }
            ytslim.player.PlayerActivity::class.java.getDeclaredMethod("placePreview", Long::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(activity, 492_000L)
        }
        if (jumped) {
            ytslim.player.PlayerActivity::class.java
                .getDeclaredMethod("flash", String::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(activity, activity.getString(ytslim.R.string.player_jumped_ahead), ytslim.R.drawable.ic_skip_ahead, android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL)
            // O aviso some numa animação que o Robolectric termina na hora: segura ele na tela.
            (ytslim.player.PlayerActivity::class.java.getDeclaredField("seekBadge").apply { isAccessible = true }.get(activity) as android.view.View).apply {
                animate().cancel(); alpha = 1f; visibility = android.view.View.VISIBLE
            }
        }
        if (live) {
            // O que o renderLive faz numa live atrás do ponto ao vivo (aqui não há live tocando).
            playerView.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_position).visibility = android.view.View.GONE
            playerView.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_duration).visibility = android.view.View.GONE
            playerView.findViewById<android.view.View>(ytslim.R.id.player_chapter).visibility = android.view.View.GONE
            playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_live).apply {
                visibility = android.view.View.VISIBLE
                compoundDrawableTintList = android.content.res.ColorStateList.valueOf(context.getColor(ytslim.R.color.player_live))
            }
            bar.setChapters(emptyList())
        }
        if (liveScrub != null) liveScrubShot(activity, playerView, after = liveScrub == "after")
        if (channelFocused) {
            // O Robolectric fica no modo de toque, onde só o foco "de toque" pega: como o controle na TV.
            playerView.findViewById<android.view.View>(ytslim.R.id.player_channel).apply { isFocusableInTouchMode = true }.requestFocus()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        if (sleep) {
            playerView.findViewById<android.view.View>(ytslim.R.id.player_sleep).performClick()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        }
        if (quality) {
            // As resoluções como chegam do vídeo, com 1080p escolhido à mão (aqui não há vídeo tocando).
            ytslim.player.PlayerActivity::class.java
                .getDeclaredMethod("renderQuality", ytslim.player.PlaybackController.Quality::class.java)
                .apply { isAccessible = true }
                .invoke(activity, ytslim.player.PlaybackController.Quality(listOf(2160, 1440, 1080, 720, 480, 360), playing = 1080, manual = 1080))
            playerView.findViewById<android.view.View>(ytslim.R.id.player_quality_button).apply { isFocusableInTouchMode = true }.performClick()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        }
        if (hidden) {
            playerView.hideController()
            // O fade dos controles e a descida da legenda.
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2))
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
        }
        if (captions) {
            // O botão aceso, com a legenda ligada.
            ytslim.player.PlayerActivity::class.java
                .getDeclaredMethod("renderCaptions", ytslim.player.PlaybackController.Controls::class.java)
                .apply { isAccessible = true }
                .invoke(activity, ytslim.player.PlaybackController.Controls(captionsAvailable = true, captionsOn = true))
            // A legenda automática do YouTube como ela chega ([rollingCaptions]), em blocos ou ([rolling]) rolando.
            val parser = androidx.media3.extractor.text.webvtt.WebvttParser()
                .let { if (rolling) it else ytslim.player.BlockCaptionParser(it) }
            val timeline = mutableListOf<androidx.media3.extractor.text.CuesWithTiming>()
            parser.parse(rollingCaptions.toByteArray(), androidx.media3.extractor.text.SubtitleParser.OutputOptions.allCues()) { timeline += it }
            val cues = timeline.first { captionsAtMs * 1000 >= it.startTimeUs && captionsAtMs * 1000 < it.endTimeUs }.cues
            (ytslim.player.PlayerActivity::class.java.getDeclaredField("captionsView").apply { isAccessible = true }.get(activity) as androidx.media3.ui.SubtitleView)
                .setCues(ytslim.player.CaptionRules.centered(cues))
        }
        if (loading == "opening") {
            // Como o player abre: a barra no começo, sem o que só chega com o vídeo e a página dele.
            bar.setDuration(0); bar.setPosition(0); bar.setBufferedPosition(0); bar.setChapters(emptyList())
            playerView.findViewById<android.widget.TextView>(androidx.media3.ui.R.id.exo_position)?.text = "0:00"
            playerView.findViewById<android.widget.TextView>(androidx.media3.ui.R.id.exo_duration)?.text = "0:00"
            for (id in listOf(ytslim.R.id.player_chapter, ytslim.R.id.player_actions, ytslim.R.id.player_captions, ytslim.R.id.player_quality_button)) {
                playerView.findViewById<android.view.View>(id)?.visibility = android.view.View.GONE
            }
        }
        // Sem rede, o título às vezes some quando o carregamento falha no meio da foto: fixa ele.
        playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_title)?.text = v.title
        // A linha do canal como fica com a página do vídeo lida (o canal é o botão ao lado).
        playerView.findViewById<android.view.View>(ytslim.R.id.player_detail_dot)?.visibility = android.view.View.VISIBLE
        playerView.findViewById<android.widget.TextView>(ytslim.R.id.player_detail)?.text = v.published
        // Numa live o player não mostra há quanto tempo foi publicado.
        if (liveScrub != null) {
            playerView.findViewById<android.view.View>(ytslim.R.id.player_detail_dot)?.visibility = android.view.View.GONE
            playerView.findViewById<android.view.View>(ytslim.R.id.player_detail)?.visibility = android.view.View.GONE
        }
        if (panelFocus != null) {
            // Uma opção do painel aberto com o foco (as opções da resolução, ou as linhas do modo dormir).
            val panel = playerView.findViewById<android.view.ViewGroup>(if (quality) ytslim.R.id.player_quality_options else ytslim.R.id.player_sleep_panel)
            val options = ArrayList<android.view.View>().also { panel.addFocusables(it, android.view.View.FOCUS_DOWN, android.view.View.FOCUSABLES_ALL) }
            options[panelFocus].apply { isFocusableInTouchMode = true }.requestFocus()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
        }
        // Ligados como o PlayerActivity os deixa (setActive, renderQuality, renderSleep).
        lit.forEach { id -> playerView.findViewById<android.view.View>(id)?.isActivated = true }
        if (focus != null) {
            // Como o channelFocused: o Robolectric fica no modo de toque, onde só o foco "de toque" pega.
            // Sem vídeo carregado o Media3 deixa o tocar desligado, e um botão desligado não pega o foco.
            if (focus == androidx.media3.ui.R.id.exo_play_pause) playerView.findViewById<android.view.View>(focus).isEnabled = true
            playerView.findViewById<android.view.View>(focus).apply { isFocusableInTouchMode = true }.requestFocus()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
        }
        // O foco na barra, como fica com as setas (o Robolectric está no modo de toque).
        if (slim) bar.apply { isEnabled = true; isFocusable = true; isFocusableInTouchMode = true }.requestFocus()
        relayout(activity)
        if (swipe > 0f) {
            // Como o SwipeToClose deixa a tela do player com o dedo ainda arrastando (o vídeo parado).
            loadingView.stop()
            loadingView.showPoster(thumb)
            loadingView.drag(swipe)
            relayout(activity)
        }
        // Sem vídeo carregado, o Media3 deixa o play desligado e apagado: na tela ele fica aceso.
        playerView.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_play_pause)?.alpha = 1f
        val view = activity.window.decorView
        if (loading == "failed") {
            ytslim.player.simulatePlaybackFailure(activity)
            relayout(activity)
            check(view.findViewById<android.view.View>(ytslim.R.id.player_retry).isFocused)
        } else {
            check(view.findViewById<android.view.View>(ytslim.R.id.player_message)?.isShown != true)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val out = File(dir, "out").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (lit.isNotEmpty() || focus != null) {
            // Onde cada botão ficou, para recortar a comparação dos estados (foco e ligado).
            val spots = buttonSpots.mapNotNull { (key, id) ->
                val button = playerView.findViewById<android.view.View>(id)?.takeIf { it.isShown } ?: return@mapNotNull null
                val at = IntArray(2).also { button.getLocationInWindow(it) }
                "\"$key\": [${at[0]}, ${at[1]}, ${at[0] + button.width}, ${at[1] + button.height}]"
            }
            File(out, "$name.json").writeText(spots.joinToString(",\n", "{\n", "\n}\n"))
        }
        screen.close()
    }

    /**
     * Arrastando a barra de uma live (pedido do Johan, 2026-12-11), pelo caminho de verdade do player
     * (`showPreview`): uma live de uma hora de janela com o manifest HLS do YouTube, e o ponto 42:18
     * atrás do ao vivo. [after]: a folha 3 x 3 do storyboard da live chega pelo carregador de imagens,
     * com as miniaturas das fotos nos 9 quadros (o ponto cai no 8º). Antes (até a 1.0.26) a live não
     * tinha storyboard e o tempo era o desde o começo da janela: o mesmo player, sem ser live.
     */
    private fun liveScrubShot(activity: android.app.Activity, playerView: androidx.media3.ui.PlayerView, after: Boolean) {
        val firstSq = 2_856_341L
        val uri = android.net.Uri.parse("https://manifest.googlevideo.com/api/manifest/hls_playlist/index.m3u8")
        val playlist = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:5")
            appendLine("#EXT-X-MEDIA-SEQUENCE:$firstSq")
            for (i in 0 until 720) {
                appendLine("#EXTINF:5.0,")
                appendLine("https://rr1---sn-abc.googlevideo.com/videoplayback/id/x.1/itag/94/source/yt_live_broadcast/sq/${firstSq + i}/file/seg.ts")
            }
        }
        val media = androidx.media3.exoplayer.hls.playlist.HlsPlaylistParser().parse(uri, playlist.byteInputStream())
            as androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
        val manifest = androidx.media3.exoplayer.hls.HlsManifest::class.java
            .getDeclaredConstructor(androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist::class.java, androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist::class.java)
            .apply { isAccessible = true }
            .newInstance(androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist.createSingleVariantMultivariantPlaylist(uri.toString()), media)
        playerView.player = ScreenLive(manifest, live = after)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (after) {
            val sheet = Bitmap.createBitmap(477, 270, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(sheet)
            videos.take(8).plus(videos[4]).forEachIndexed { i, video ->
                val thumb = BitmapFactory.decodeFile(File(dir, "thumbs/${video.id}.jpg").path) ?: return@forEachIndexed
                val left = (i % 3) * 159
                val top = (i / 3) * 90
                canvas.drawBitmap(thumb, null, android.graphics.Rect(left, top, left + 159, top + 90), null)
            }
            coil3.SingletonImageLoader.setUnsafe(
                coil3.ImageLoader.Builder(activity).components {
                    add(
                        coil3.intercept.Interceptor { chain ->
                            if ("/sb/" in chain.request.data.toString()) {
                                coil3.request.SuccessResult(sheet.asImage(), chain.request, coil3.decode.DataSource.NETWORK)
                            } else {
                                chain.proceed()
                            }
                        },
                    )
                }.build(),
            )
            ytslim.player.PlayerActivity::class.java.getDeclaredField("storyboard").apply { isAccessible = true }.set(
                activity,
                ytslim.data.Storyboard(cols = 3, rows = 3, intervalMs = 0, live = true, frameWidth = 159, frameHeight = 90) {
                    "https://i.ytimg.com/sb/x/storyboard_live_90_3x3_b1/M$it.jpg"
                },
            )
        }
        // 42:18 atrás do ao vivo: o trecho 2856553, o 8º quadro (meio da última linha) da folha 317394.
        val position = 3_600_000L - 2_538_000L
        playerView.findViewById<ytslim.player.ChapterTimeBar>(androidx.media3.ui.R.id.exo_progress).setPosition(position)
        relayout(activity)
        ytslim.player.PlayerActivity::class.java.getDeclaredMethod("showPreview", Long::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .invoke(activity, position)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        relayout(activity)
        // Os cantos de 10 dp que no aparelho a GPU corta ([roundedThumb]), sobre o quadro que o player recortou.
        val image = playerView.findViewById<android.widget.ImageView>(ytslim.R.id.player_preview_image)
        if (image.visibility == android.view.View.VISIBLE && image.width > 0 && image.drawable != null) {
            val drawn = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
            image.draw(android.graphics.Canvas(drawn))
            image.scaleType = android.widget.ImageView.ScaleType.FIT_XY
            image.setImageBitmap(roundedThumb(drawn, image.width, image.height, 10 * activity.resources.displayMetrics.density))
        }
    }

    /** Uma live de uma hora de janela perto do ao vivo, com o manifest dela; [live] false = o mesmo vídeo, sem ser live. */
    private class ScreenLive(private val manifest: Any, private val live: Boolean) : androidx.media3.common.SimpleBasePlayer(android.os.Looper.getMainLooper()) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(
                androidx.media3.common.Player.Commands.Builder().addAllCommands()
                    .remove(androidx.media3.common.Player.COMMAND_SET_VIDEO_SURFACE).build(),
            )
            .setPlaylist(
                listOf(
                    MediaItemData.Builder("live")
                        .setDurationUs(3_600_000_000)
                        .setIsSeekable(true)
                        .setIsDynamic(live)
                        .setManifest(manifest)
                        .apply { if (live) setLiveConfiguration(androidx.media3.common.MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(10_000).build()) }
                        .build(),
                ),
            )
            .setContentPositionMs(3_590_000)
            .setPlaybackState(androidx.media3.common.Player.STATE_READY)
            .build()
    }
    private val buttonSpots = listOf(
        "play" to androidx.media3.ui.R.id.exo_play_pause,
        "like" to ytslim.R.id.player_like,
        "dislike" to ytslim.R.id.player_dislike,
        "captions" to ytslim.R.id.player_captions,
        "quality" to ytslim.R.id.player_quality_button,
        "moon" to ytslim.R.id.player_sleep,
        "channel" to ytslim.R.id.player_channel,
    )

    /** A miniatura de um card da fileira "Up next", do tamanho do card e com os cantos de 8 dp ([roundedThumb]). */
    private fun shelfThumb(activity: android.app.Activity, source: Bitmap): Bitmap {
        val res = activity.resources
        return roundedThumb(
            source,
            res.getDimensionPixelSize(ytslim.R.dimen.player_shelf_card_width),
            res.getDimensionPixelSize(ytslim.R.dimen.player_shelf_card_height),
            8 * res.displayMetrics.density,
        )
    }

    /**
     * [source] cortada para [width] x [height], com os cantos arredondados. No aparelho quem corta os
     * cantos das miniaturas do player é a GPU (clipToOutline, pelo fundo da vista); a foto é desenhada
     * sem ela, e as miniaturas sairiam de cantos retos, para fora da curva (achado do Johan, 2026-12-02).
     */
    private fun roundedThumb(source: Bitmap, width: Int, height: Int, radius: Float): Bitmap {
        val scale = maxOf(width / source.width.toFloat(), height / source.height.toFloat())
        val shader = android.graphics.BitmapShader(source, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP).apply {
            setLocalMatrix(android.graphics.Matrix().apply {
                setScale(scale, scale)
                postTranslate((width - source.width * scale) / 2f, (height - source.height * scale) / 2f)
            })
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            android.graphics.Canvas(it).drawRoundRect(
                0f, 0f, width.toFloat(), height.toFloat(), radius, radius,
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader },
            )
        }
    }

    /** Mede e arruma a tela de novo (o Robolectric não roda o quadro seguinte sozinho). */
    private fun relayout(activity: android.app.Activity) {
        activity.window.decorView.apply {
            measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY),
            )
            layout(left, top, right, bottom)
        }
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneLandscape() = playerShot("player-phone-landscape")

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneOpening() = playerShot("player-phone-opening", loading = "opening")

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneOpeningClean() = playerShot("player-phone-opening-clean", loading = "opening", hidden = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneBuffering() = playerShot("player-phone-buffering", loading = "buffering", hidden = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneSwiping() = playerShot("player-phone-swiping", hidden = true, swipe = 0.5f)

    /** Arrastado até onde soltar fecha (1.0.9): a miniatura desfocada cobre o vídeo, com a tela escura; soltando, vai ao preto e fecha. */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneSwipeClosing() = playerShot("player-phone-swipe-closing", hidden = true, swipe = 1f)

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun playerPhonePortraitOpening() = playerShot("player-phone-portrait-opening", loading = "opening")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvOpening() = playerShot("player-tv-opening", tv = true, loading = "opening")

    @Test
    @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-television-xhdpi")
    fun playerTvRetryPortuguese() = playerShot("player-tv-retry-pt", tv = true, loading = "failed")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvOpeningClean() = playerShot("player-tv-opening-clean", tv = true, loading = "opening", hidden = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun playerPhonePortrait() = playerShot("player-phone-portrait")

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneJumped() = playerShot("player-phone-jumped", jumped = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneScrub() = playerShot("player-phone-scrub", scrub = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvScrub() = playerShot("player-tv-scrub", tv = true, scrub = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTv() = playerShot("player-tv", tv = true)

    /** O brilho do modo dormir nos controles (1.0.4): em 25% e em 0% (o vídeo apaga, os controles ficam em 10%). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvDim25() = playerShot("player-tv-dim-25", tv = true, sleep = true, brightness = 25)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvDim0() = playerShot("player-tv-dim-0", tv = true, sleep = true, brightness = 0)

    /** As telas do app com o brilho do modo dormir em 25% (1.0.4); a camada vem da MainActivity. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun tvSubscriptionsDim25() {
        ytslim.player.SleepBrightness.set(25)
        try {
            shot("tv-subscriptions-dim-25", action = { ytslim.player.SleepBrightness.applyTo(compose.activity.window, 25, tv = true) }) {
                TvUi.Theme { TvUi.Home(HomeTab.SUBSCRIPTIONS, {}, {}) { TvUi.VideoGrid(feed(), "", {}, {}, {}, takeFocus = false, onFocusTaken = {}) } }
            }
        } finally {
            ytslim.player.SleepBrightness.set(100)
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvSleep() = playerShot("player-tv-sleep", tv = true, sleep = true)

    /** Os botões da barra de baixo, sem fundo (pedido do Johan, 2026-12-03): o foco só muda a cor do ícone. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvFocusPlay() = playerShot("player-tv-focus-play", tv = true, captions = true, focus = androidx.media3.ui.R.id.exo_play_pause)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvFocusCaptions() = playerShot("player-tv-focus-captions", tv = true, captions = true, focus = ytslim.R.id.player_captions)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvFocusQuality() = playerShot("player-tv-focus-quality", tv = true, captions = true, focus = ytslim.R.id.player_quality_button)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvFocusMoon() = playerShot("player-tv-focus-moon", tv = true, captions = true, focus = ytslim.R.id.player_sleep)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvFocusLike() = playerShot("player-tv-focus-like", tv = true, focus = ytslim.R.id.player_like)

    /**
     * Os botões da barra nos quatro estados (pedido do Johan, 2026-12-11: a legenda ligada não mudava
     * de cor com o foco): desligados e ligados, cada um com o foco. As fotos guardam onde ficou cada
     * botão (.json) para a comparação lado a lado.
     */
    private val allLit = listOf(ytslim.R.id.player_like, ytslim.R.id.player_captions, ytslim.R.id.player_quality_button, ytslim.R.id.player_sleep)

    private fun stateShot(name: String, on: Boolean, focus: Int) =
        playerShot("player-tv-state-$name", tv = true, captions = on, lit = if (on) allLit else emptyList(), focus = focus)

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffPlay() = stateShot("off-play", false, androidx.media3.ui.R.id.exo_play_pause)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffLike() = stateShot("off-like", false, ytslim.R.id.player_like)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffDislike() = stateShot("off-dislike", false, ytslim.R.id.player_dislike)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffCaptions() = stateShot("off-captions", false, ytslim.R.id.player_captions)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffQuality() = stateShot("off-quality", false, ytslim.R.id.player_quality_button)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffMoon() = stateShot("off-moon", false, ytslim.R.id.player_sleep)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOffChannel() = stateShot("off-channel", false, ytslim.R.id.player_channel)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOnPlay() = stateShot("on-play", true, androidx.media3.ui.R.id.exo_play_pause)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOnLike() = stateShot("on-like", true, ytslim.R.id.player_like)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOnCaptions() = stateShot("on-captions", true, ytslim.R.id.player_captions)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOnQuality() = stateShot("on-quality", true, ytslim.R.id.player_quality_button)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvStateOnMoon() = stateShot("on-moon", true, ytslim.R.id.player_sleep)

    /** O painel da resolução com 1080p escolhido: o foco na escolhida e numa outra (2026-12-11). */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvQualityFocusChosen() = playerShot("player-tv-quality-focus-chosen", tv = true, quality = true, panelFocus = 3)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvQualityFocusOther() = playerShot("player-tv-quality-focus-other", tv = true, quality = true, panelFocus = 1)

    /** As linhas do modo dormir com o foco na primeira (contorno na cor do tema, como os outros focos dos painéis). */
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvSleepRowFocus() = playerShot("player-tv-sleep-row-focus", tv = true, sleep = true, panelFocus = 0)

    /**
     * Os tons da barra nas outras cores de destaque (2026-12-13, pedido do Johan: o foco na cor do tema
     * e o ligado num tom mais forte dela): com tudo ligado e o foco na legenda (parado, ligado e ligado
     * com foco) e com tudo desligado e o foco nela (parado e foco).
     */
    private fun accentStateShot(accent: Accent, on: Boolean) {
        Look.accent = accent
        stateShot("${accent.name.lowercase().replace('_', '-')}-${if (on) "on" else "off"}-captions", on, ytslim.R.id.player_captions)
    }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentAmberOn() = accentStateShot(Accent.AMBER, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentAmberOff() = accentStateShot(Accent.AMBER, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentGreenOn() = accentStateShot(Accent.GREEN, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentGreenOff() = accentStateShot(Accent.GREEN, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentTealOn() = accentStateShot(Accent.TEAL, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentTealOff() = accentStateShot(Accent.TEAL, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentBlueOn() = accentStateShot(Accent.BLUE, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentBlueOff() = accentStateShot(Accent.BLUE, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentVioletOn() = accentStateShot(Accent.VIOLET, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentVioletOff() = accentStateShot(Accent.VIOLET, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentRedOn() = accentStateShot(Accent.RED, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentRedOff() = accentStateShot(Accent.RED, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentSilverOn() = accentStateShot(Accent.SILVER, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentSilverOff() = accentStateShot(Accent.SILVER, false)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentSilverRedOn() = accentStateShot(Accent.SILVER_RED, true)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun playerTvAccentSilverRedOff() = accentStateShot(Accent.SILVER_RED, false)

    /**
     * A resolução escolhida no vermelho (1.0.23, achado do Johan): no rosa claro da paleta nova, como
     * os tópicos escolhidos, e não mais no vermelho cheio com texto preto.
     */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvQualityRed() {
        Look.accent = Accent.RED
        playerShot("player-tv-quality-red", tv = true, quality = true)
    }

    /** O botão de legenda aceso, sem painel: o idioma vem de Settings > Captions. */
    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun playerTvCaptionsPortuguese() = playerShot("player-tv-captions-pt", tv = true, captions = true)

    @Test
    @Config(qualifiers = "pt-w411dp-h891dp-port-xxhdpi")
    fun playerPhoneCaptionsPortuguese() = playerShot("player-phone-captions-pt", captions = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneSleep() = playerShot("player-phone-sleep", sleep = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvChannelFocused() = playerShot("player-tv-channel-focused", tv = true, channelFocused = true)

    /** A fileira "Up next" (1.0.21): o começo dela embaixo dos botões, e aberta, com o foco no primeiro card. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvShelfPeek() = playerShot("player-tv-shelf-peek", tv = true, shelf = "peek")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvShelfOpen() = playerShot("player-tv-shelf-open", tv = true, shelf = "open")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvShelfMoved() = playerShot("player-tv-shelf-moved", tv = true, shelf = "moved")

    /** Um clipe da rádio da Music no celular: o botão de pular depois do tocar/pausar. */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneMusic() = playerShot("player-phone-music", music = true)

    /** Um clipe tocando pela rádio da Music: a fileira "Up next" mostra os próximos da rádio. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvMusicPeek() = playerShot("player-tv-music-peek", tv = true, shelf = "peek", music = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvMusicOpen() = playerShot("player-tv-music-open", tv = true, shelf = "open", music = true)

    /** Na rádio, o pular logo depois do tocar também na TV (1.0.30, pedido do Johan), com o foco nele. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvMusicNext() = playerShot("player-tv-music-next", tv = true, music = true, focus = ytslim.R.id.player_next)

    /**
     * A fila da rádio que começou em "Maluco Beleza" (a ordem da simulação de 2026-12-03 com a rádio
     * de verdade): os clipes que passam nas regras, sem o próprio.
     */
    private fun radioQueue(current: Video): List<Video> {
        val order = listOf("5P4-c2WvGeM", "MWh78SM5G7k", "FuZ0OdtK3P8", "BW9jLZKUafA", "Y73opo2RAPE", "RkkGVgOqPuM", "2Xc-Yll4xc0", "Rz1pkknd40Y", "45T6cK94GPQ")
        val byId = clips.associateBy { it.id }
        return order.mapNotNull { byId[it] }.filter { it.id != current.id && !ytslim.data.MusicRules.ruledOut(it) }
    }

    /** As setas com os controles escondidos (1.0.21): só a barra, a miniatura do ponto e o que OK e Voltar fazem. */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvScrubSlim() = playerShot("player-tv-scrub-slim", tv = true, scrub = true, slim = true)

    @Test
    @Config(qualifiers = "pt-w960dp-h540dp-land-television-xhdpi")
    fun playerTvScrubSlimPortuguese() = playerShot("player-tv-scrub-slim-pt", tv = true, scrub = true, slim = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvJumped() = playerShot("player-tv-jumped", tv = true, jumped = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneLive() = playerShot("player-phone-live", live = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvLive() = playerShot("player-tv-live", tv = true, live = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneLiveScrubBefore() = playerShot("player-phone-live-scrub-before", live = true, liveScrub = "before")

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneLiveScrub() = playerShot("player-phone-live-scrub", live = true, liveScrub = "after")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvLiveScrubBefore() = playerShot("player-tv-live-scrub-before", tv = true, live = true, liveScrub = "before")

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvLiveScrub() = playerShot("player-tv-live-scrub", tv = true, live = true, liveScrub = "after")

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneCaptions() = playerShot("player-phone-captions", captions = true)

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun playerPhoneCaptionsHidden() = playerShot("player-phone-captions-hidden", captions = true, hidden = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvCaptions() = playerShot("player-tv-captions", tv = true, captions = true)

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvCaptionsHidden() = playerShot("player-tv-captions-hidden", tv = true, captions = true, hidden = true)

    /** A mesma legenda em 1, 3, 5 e 7 s: rolando (como chega) e em blocos (como o app mostra). */
    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun playerTvCaptionsOverTime() = listOf(true, false).forEach { rolling ->
        listOf(1_000L, 3_000L, 5_000L, 7_000L).forEach { at ->
            playerShot(
                "player-tv-captions-${if (rolling) "rolling" else "blocks"}-${at / 1000}s",
                tv = true, captions = true, hidden = true, captionsAtMs = at, rolling = rolling,
            )
        }
    }
}
