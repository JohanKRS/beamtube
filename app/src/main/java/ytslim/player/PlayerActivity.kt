package ytslim.player

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.util.Rational
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.TimeBar
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize
import coil3.toBitmap
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ytslim.MainActivity
import ytslim.R
import ytslim.isTv
import ytslim.data.AppScope
import ytslim.data.AuthRepository
import ytslim.data.Chapter
import ytslim.data.Chapters
import ytslim.data.EndAction
import ytslim.data.ExternalLinks
import ytslim.data.PlayQueue
import ytslim.data.PlaybackRepository
import ytslim.data.PlaybackResult
import ytslim.data.Published
import ytslim.data.Rating
import ytslim.data.SettingsRepository
import ytslim.data.ShelfVideos
import ytslim.data.SkipRules
import ytslim.data.Storyboard
import ytslim.data.UpNext
import ytslim.data.Video
import ytslim.data.VideoLinks
import ytslim.ui.AppLanguage
import ytslim.ui.spacedDotsForViews
import ytslim.ui.Look

/**
 * Tela do player, que é também a "página do vídeo": like/dislike e inscrição ficam nos
 * controles. Usa Views porque o PlayerView do Media3 já cuida do D-pad da TV e do toque.
 * O desenho é o da opção A (player_controls): pílula de ações em cima, ilha de vidro embaixo.
 *
 * O botão da lua abre o painel de dormir: escurecer o vídeo, quantos vídeos da playlist ainda
 * tocam e o que fazer quando eles acabarem (desligar a TV, pelo [ScreenOffService]).
 *
 * Na TV, o controle remoto ([tvKey], 1.0.21): com os controles escondidos, OK pausa na hora, os
 * lados escolhem um ponto só com a barra de tempo na tela e cima e baixo abrem os controles. Os
 * controles só somem pelo tempo ou pelo "voltar"; descer da linha dos botões abre a fileira
 * "Up next" ([PlayerShelf]).
 *
 * No celular e no tablet: toques no vídeo como no YouTube ([TouchRules]), e a tela gira conforme
 * o vídeo (deitada para vídeo horizontal, em pé para vertical), com um botão para girar à mão.
 * Com a tela desligada no meio do vídeo, ele continua tocando, só o som ([PlaybackService]); saindo
 * do app com o vídeo tocando, ele fica no mini player flutuante ([MiniPlayerRules]).
 */
@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {
    /** O idioma escolhido em Settings ([AppLanguage]). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        AppLanguage.applyTo(this)
    }

    // A tela de teste pode fornecer o próprio carregamento antes de onCreate, sem trocar
    // a fila do motor compartilhada por todos os vídeos.
    @set:androidx.annotation.VisibleForTesting
    internal var loadStream: suspend (String) -> PlaybackResult = PlaybackRepository::load

    private lateinit var controller: PlaybackController
    private lateinit var playerView: PlayerView
    private lateinit var titleView: TextView
    private lateinit var detailView: TextView
    private var failurePanel: View? = null
    private lateinit var actions: View
    private lateinit var likeButton: ImageButton
    private lateinit var dislikeButton: ImageButton
    private lateinit var channelButton: TextView
    private lateinit var detailDot: View
    private lateinit var playPauseButton: View
    private lateinit var captionsButton: ImageButton
    private lateinit var sleepButton: ImageButton
    private lateinit var rotateButton: ImageButton
    private lateinit var nextButton: ImageButton
    private lateinit var island: PlayerIsland
    private lateinit var captionsView: SubtitleView
    private lateinit var captionLift: CaptionLift
    private lateinit var seekBadge: TextView
    private var jumpButton: View? = null
    private val hideJump = Runnable { dismissJump() }
    private lateinit var sleepPanel: View
    private lateinit var qualityButton: TextView
    private lateinit var liveButton: TextView
    private lateinit var positionView: View
    private lateinit var durationView: View
    private lateinit var qualityPanel: View
    private lateinit var qualityRow: LinearLayout
    private lateinit var brightnessRow: LinearLayout
    private lateinit var queueRow: LinearLayout
    private lateinit var endRow: LinearLayout
    private lateinit var dimView: View
    private lateinit var loading: PlayerLoading
    private lateinit var timeBar: ChapterTimeBar
    private lateinit var chapterView: TextView
    private lateinit var islandView: View
    private lateinit var topView: View
    private lateinit var bottomView: View
    private lateinit var buttonRow: View
    private lateinit var scrubHint: TextView
    private lateinit var preview: View
    private lateinit var previewImage: ImageView
    private lateinit var previewChapter: TextView
    private lateinit var previewTime: TextView
    private lateinit var previewJump: TextView
    private var endScreen: EndScreen? = null
    private var exoControllerView: View? = null
    private var exoContentFrame: View? = null

    /** A tela inteira do player (a altura dela mede o arrastar do [SwipeToClose]). */
    private lateinit var screen: FrameLayout

    private var saveHistory = true
    private var external = false

    /** Há quanto tempo o vídeo pedido foi publicado, como o card escreve ([PlaybackController.publishedHint]). */
    private var published: String? = null

    /** A miniatura do vídeo pedido (a do card), para a tela de carregando ([PlayerLoading]). */
    private var thumbnail: String? = null

    /** O vídeo cuja miniatura a tela de carregando mostra (o próximo da sequência troca). */
    private var loadingVideo: String? = null

    /** Quando o card foi tocado (para o log do tempo até o primeiro quadro); 0 = agora. */
    private var requestedAtMs = 0L

    /** Brilho do vídeo no modo dormir, em %. Vale até fechar o app ([SleepBrightness]). */
    private var brightness = 100

    /** "When done: Turn off", guardado nas configurações. */
    private var turnOffWhenDone = false

    /** Desligar no fim é só da TV (no celular e no tablet a opção não existe). */
    private val canTurnOff by lazy { isTv() && ScreenOffService.supported }

    /** O fim atual já foi tratado (a tela só desliga uma vez por fim). */
    private var endHandled = false
    private var turnOffJob: Job? = null

    /** O painel aberto acima da barra de tempo (resolução ou modo dormir), se houver. */
    private var openPanel: View? = null

    /** Uma tecla que o player já atendeu ao apertar ([tvKey]): o resto dela (repetições e o soltar) não chega a mais ninguém. */
    private var swallowedKey: Int? = null

    /**
     * TV: só a barra de tempo na tela, enquanto as setas escolhem um ponto a partir dos controles
     * escondidos ([setSlim]).
     */
    private var slim = false

    /** TV: a fileira "Up next" (null no celular e no tablet) e o vídeo para o qual ela foi pedida. */
    internal var shelf: PlayerShelf? = null
        private set
    private var shelfVideo: String? = null
    private var shelfJob: Job? = null
    private var shelfSlide = 0

    private var sleepPanelBuilt = false

    /** TV: o painel de dormir em linhas ([SleepRows]); null no celular e no tablet, que usam a grade. */
    private var sleepRows: SleepRows? = null
    private var brightnessLine: SleepRows.Row? = null
    private var queueLine: SleepRows.Row? = null
    private var endLine: SleepRows.Row? = null

    /** As resoluções que o painel de qualidade mostra agora. */
    private var qualityHeights: List<Int> = emptyList()
    private var latestQuality = PlaybackController.Quality()

    private var showingLive = false
    private var showingAtLive: Boolean? = null
    private val liveTicking = MutableStateFlow(false)
    private val liveWindow = Timeline.Window()

    /** Os capítulos do vídeo atual (frestas na barra, o nome do atual e o do preview). */
    private var chapters: List<Chapter> = emptyList()

    /** A barra está sendo arrastada (com o dedo ou, na TV, com esquerda e direita). */
    private var scrubbing = false

    /** As miniaturas do preview do vídeo atual e as últimas folhas baixadas (no máximo [SHEETS_KEPT]). */
    private var storyboard: Storyboard? = null
    private val sheets = object : LinkedHashMap<Int, Bitmap>(SHEETS_KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Bitmap>?) = size > SHEETS_KEPT
    }
    private val sheetsLoading = HashSet<Int>()

    /** Live: as folhas guardadas que ainda podiam ganhar quadros quando chegaram, e quando chegaram ([Storyboard.isOpen]). */
    private val sheetsOpenAt = HashMap<Int, Long>()

    /** Folhas que o YouTube não entregou, e quando (a folha nova de uma live só sai depois de um tempo). */
    private val sheetsFailedAt = HashMap<Int, Long>()
    private val previewWindow = Timeline.Window()
    private var previewFrame: Storyboard.Frame? = null
    private var lastDrawnSheet: Bitmap? = null
    private var lastDrawnFrame: Storyboard.Frame? = null
    private var lastDrawnW = 0
    private var lastDrawnH = 0

    /** O ponto do último preview pedido, para refazer o lugar e o quadro depois do layout ([showPreview]). */
    private var previewAt = 0L

    /** Para que lado a barra andou por último (1 = para a frente): a folha vizinha que vale pedir antes. */
    private var previewStep = 1
    private var previewRedoPending = false
    private val previewMatrix = Matrix()
    private val previewSpot = IntArray(2)
    private var previewEdgePx = 0f
    private var previewGapPx = 0
    private val timeText = StringBuilder()
    private val timeFormat = java.util.Formatter(timeText, java.util.Locale.getDefault())

    /** Celular ou tablet (toques no vídeo, girar a tela, 1080p). */
    private val touch by lazy { !isTv() }

    /** O aparelho tem o mini player flutuante (picture-in-picture): celular e tablet, Android 8 em diante. */
    private val miniPlayerSupported by lazy {
        touch && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    /** O vídeo está no mini player agora. */
    private var floating = false

    /** O player abriu os ajustes de Acessibilidade (para o "When done: Turn off") e espera a volta. */
    private var inOwnSettings = false
    private val videoBounds = Rect()

    /** O sentido escolhido no botão de girar; vale até fechar o player. null = segue o vídeo. */
    private var chosenOrientation: Int? = null

    /** O player abriu com as animações dele ([useTransitions]); fechar usa as de fechar. */
    private var transitions = false

    /** Fechando por ter sido arrastado para baixo ([SwipeToClose]): a tela indo ao preto. */
    private var closingBySwipe = false

    /** Pulos seguidos com dois toques: o lado, até quando um toque só ainda soma, e o total. */
    private var streakZone: TouchRules.Zone? = null
    private var streakUntil = 0L
    private var streakSeconds = 0
    private var streakTap = false
    private var speedBeforeHold: Float? = null

    private val closePanelOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = closePanel()
    }

    /**
     * Na TV, "voltar" com os controles na tela só esconde os controles (1.0.8, pedido do Johan); com
     * eles escondidos, sai do vídeo. Um painel aberto fecha antes ([closePanelOnBack], que vem depois
     * e por isso é atendido primeiro).
     */
    private val hideControlsOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            // Voltar pelo sistema e pelo D-pad desistem da prévia sem confirmar um salto.
            // Com os controles inteiros, o primeiro Voltar só cancela o ponto na barra.
            val hide = slim || !timeBar.keyScrubbing
            timeBar.cancelKeyScrub()
            if (hide) playerView.hideController()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // A cor de destaque escolhida em Settings, para os drawables do player (values/accents.xml).
        theme.applyStyle(Look.accent.playerStyle, true)
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(EXTRA_BACK_TO_PLAYER, false)) {
            // O toque na notificação, com o player numa tarefa que não é a de cima: só traz ele para a frente.
            PlaybackService.bringPlayerToFront(this)
            finish()
            return
        }
        val target = resolveTarget(intent)
        if (target == null) {
            // Um link de playlist compartilhado vai para a página da playlist.
            playlistLink(intent)?.let { startActivity(MainActivity.playlistIntent(this, it)) }
                ?: Toast.makeText(this, R.string.link_not_a_video, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        // Um vídeo novo fecha o mini player do anterior: os dois não tocam juntos.
        floatingPlayer?.get()?.takeIf { it !== this }?.finish()
        external = target.external
        if (savedInstanceState == null) requestedAtMs = intent.getLongExtra(EXTRA_REQUESTED_AT, 0L)
        useTransitions()

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Um link de outro app não continua a sequência de uma playlist aberta antes.
        if (target.external && savedInstanceState == null) PlayQueue.clear()

        controller = PlaybackController(this, AppScope, QualityRules.top(tv = !touch), loadStream)
        // Recriada no meio de uma sequência, a tela volta ao vídeo que estava tocando.
        val videoId = savedInstanceState?.getString(KEY_VIDEO) ?: target.videoId
        val restored = savedInstanceState?.containsKey(KEY_VIDEO) == true
        val title = (if (restored) savedInstanceState?.getString(KEY_TITLE) else intent.getStringExtra(EXTRA_TITLE))
            ?.takeIf { it.isNotBlank() }
        published = if (restored) savedInstanceState?.getString(KEY_PUBLISHED) else intent.getStringExtra(EXTRA_PUBLISHED)
        thumbnail = (if (restored) savedInstanceState?.getString(KEY_THUMBNAIL) else intent.getStringExtra(EXTRA_THUMBNAIL))
            ?.takeIf { it.isNotBlank() }
        val startMs = savedInstanceState?.getLong(KEY_POSITION) ?: target.startMs
        // O tempo do card vale só para o vídeo pedido (recriada no meio da sequência, é outro).
        val resumeMs = if (restored) 0L else target.resumeMs
        // A leitura da posição, das preferências e do stream pode correr junto com a criação
        // das views. Os links externos ainda passam pela escolha do histórico primeiro.
        if (!target.external) start(videoId, startMs, saveHistory = true, title, resumeMs)
        setContentView(buildLayout(title))
        // Desde o primeiro instante, a miniatura do vídeo e o círculo: nunca a tela só preta
        // (pedido do Johan, 2026-11-13).
        loadingVideo = videoId
        loading.start(thumbnail ?: NowPlaying.artworkUrl(videoId))
        playerView.player = controller.player
        controller.player.addListener(PlayerScreenListener())
        bindButtons()
        if (touch) bindTouchGestures()
        if (miniPlayerSupported) bindMiniPlayer()
        bindScrubbing()
        // O brilho escolhido num vídeo vale para os próximos, até fechar o app (pedido do Johan, 2026-11-03).
        if (SleepBrightness.level.value < 100) setBrightness(SleepBrightness.level.value)
        onBackPressedDispatcher.addCallback(this, hideControlsOnBack)
        onBackPressedDispatcher.addCallback(this, closePanelOnBack)

        if (!target.external) {
            lifecycleScope.launch {
                turnOffWhenDone = canTurnOff && SettingsRepository.current().turnOffWhenDone
                renderSleep()
            }
        } else {
            lifecycleScope.launch {
                val settings = SettingsRepository.current()
                turnOffWhenDone = canTurnOff && settings.turnOffWhenDone
                renderSleep()
                // Link de outro app: o padrão é não ir para o histórico (configurável).
                when (settings.externalLinks) {
                    ExternalLinks.NO_HISTORY -> start(videoId, startMs, saveHistory = false, title, resumeMs)
                    ExternalLinks.SAVE_HISTORY -> start(videoId, startMs, saveHistory = true, title, resumeMs)
                    ExternalLinks.ASK -> ask { save -> start(videoId, startMs, save, title, resumeMs) }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { controller.state.collect(::render) }
                launch { controller.controls.collect(::renderControls) }
                launch { controller.ended.collect(::onEnded) }
                launch { controller.quality.collect(::renderQuality) }
                launch {
                    renderLive()
                    liveTicking.collectLatest { live ->
                        while (live) {
                            delay(LIVE_TICK_MS)
                            renderLive()
                        }
                    }
                }
                launch {
                    combine(PlayQueue.active, PlayQueue.left) { _, _ -> }.collect {
                        renderSleep()
                        renderNext()
                    }
                }
                launch {
                    controller.notices.collect { notice ->
                        if (notice != null) {
                            Toast.makeText(this@PlayerActivity, notice, Toast.LENGTH_LONG).show()
                            controller.noticeShown()
                        }
                    }
                }
            }
        }
    }

    private fun start(videoId: String, startMs: Long, saveHistory: Boolean, title: String?, resumeMs: Long) {
        this.saveHistory = saveHistory
        controller.open(videoId, startMs, saveHistory, title, published, resumeHintMs = resumeMs, requestedAtMs = requestedAtMs, thumbnail = thumbnail)
        requestedAtMs = 0L
    }

    private fun ask(onChoice: (saveHistory: Boolean) -> Unit) {
        val options = arrayOf(getString(R.string.ext_ask_no_history), getString(R.string.ext_ask_save_history))
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.ext_ask_title)
            .setItems(options) { _, which -> onChoice(which == 1) }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun render(state: PlaybackController.State) {
        when (state) {
            PlaybackController.State.Loading, is PlaybackController.State.Playing -> {
                // Também o próximo vídeo da sequência: título novo, sem os detalhes do anterior.
                if (failurePanel?.visibility == View.VISIBLE) {
                    failurePanel?.visibility = View.GONE
                    if (!touch) playerView.requestFocus()
                }
                val board = (state as? PlaybackController.State.Playing)?.info?.storyboard
                if (board !== storyboard) {
                    storyboard = board
                    sheets.clear()
                    sheetsLoading.clear()
                    sheetsOpenAt.clear()
                    sheetsFailedAt.clear()
                    lastDrawnSheet = null
                    lastDrawnFrame = null
                }
                showTitle()
                showDetail()
                // Outro vídeo (o próximo da sequência, ou um da fileira): a fileira dele ainda não foi pedida.
                if (shelfVideo != null && shelfVideo != controller.videoId) resetShelf()
            }
            is PlaybackController.State.Failed -> {
                val panel = failurePanel ?: layoutInflater.inflate(R.layout.player_failure, screen, false).also {
                    failurePanel = it
                    screen.addView(it)
                }
                loadingVideo = null
                playerView.hideController()
                panel.visibility = View.VISIBLE
                panel.findViewById<TextView>(R.id.player_message).text = state.message
                panel.findViewById<View>(R.id.player_retry).apply {
                    visibility = if (state.canRetry) View.VISIBLE else View.GONE
                    isActivated = touch
                    isFocusableInTouchMode = !touch
                    setOnClickListener { controller.retry() }
                    if (!touch && state.canRetry) requestFocus()
                }
            }
        }
        renderLoading()
    }

    /**
     * A miniatura e o círculo de carregando ([PlayerLoading]). Um vídeo novo (o pedido, ou o próximo
     * da sequência) começa com a miniatura dele; o círculo roda enquanto o vídeo é pedido ao YouTube
     * e enquanto o player carrega ([LoadingRules.busy]); com erro na tela, some tudo.
     */
    private fun renderLoading() {
        val state = controller.state.value
        val video = controller.videoId
        if (video != null && video != loadingVideo && state !is PlaybackController.State.Failed) {
            clearJump()
            loadingVideo = video
            loading.start(controller.thumbnailHint ?: NowPlaying.artworkUrl(video))
            return
        }
        if (state is PlaybackController.State.Failed) return loading.stop()
        loading.setBusy(
            LoadingRules.busy(
                requesting = state is PlaybackController.State.Loading,
                failed = false,
                playbackState = controller.player.playbackState,
            ),
        )
    }

    /**
     * O título do vídeo: o do stream; se ele vier sem (o cliente de TV do YouTube não manda), o do
     * card que abriu o vídeo (ou da sequência); e, nos links de outros apps, o da página do vídeo.
     */
    private fun showTitle() {
        val info = (controller.state.value as? PlaybackController.State.Playing)?.info
        val title = info?.title ?: controller.titleHint ?: controller.controls.value.page?.title
        val want = title ?: ""
        if (!TextUtils.equals(titleView.text, want)) titleView.text = title
    }

    /**
     * A linha embaixo do título: o canal (um botão, quando a página do vídeo chega) e o aviso de
     * "fora do histórico". Sem a página, o nome do canal vem do stream, como texto.
     */
    private fun showDetail() {
        val state = controller.state.value
        val page = controller.controls.value.page
        val channel = page?.channelName?.takeIf { page.channelId != null && it.isNotBlank() }
        channelButton.visibility = if (channel != null) View.VISIBLE else View.GONE
        channelButton.text = channel
        val info = (state as? PlaybackController.State.Playing)?.info
        val author = if (channel == null) info?.author else null
        // Há quanto tempo foi publicado, pequeno, como nos cards (pedido do Johan, 2026-11-13). Numa live, não.
        val age = if (info?.isLive == true) null else controller.publishedHint ?: ageOf(page?.published)
        val noHistory = if (!saveHistory) getString(R.string.player_no_history) else null
        val rest = listOfNotNull(author, age, noHistory).joinToString(" · ")
        // Depois do botão do canal, o pontinho é uma view à parte, longe do contorno do foco (1.0.21,
        // pedido do Johan: com o foco no canal, o contorno ficava a 1 px do pontinho).
        detailDot.visibility = if (channel != null && rest.isNotEmpty()) View.VISIBLE else View.GONE
        detailView.text = spacedDotsForViews(rest)
    }

    /** A data da página do vídeo ("Nov 10, 2025") como idade ("3 days ago"); a data mesma, se não der para ler. */
    private fun ageOf(date: String?): String? {
        date ?: return null
        val now = System.currentTimeMillis()
        val today = (now + java.util.TimeZone.getDefault().getOffset(now)) / DAY_MS
        val age = Published.age(date, today) ?: return date
        return when (age.span) {
            Published.Span.DAY -> if (age.count == 0) getString(R.string.published_today)
                else resources.getQuantityString(R.plurals.published_days, age.count, age.count)
            Published.Span.WEEK -> resources.getQuantityString(R.plurals.published_weeks, age.count, age.count)
            Published.Span.MONTH -> resources.getQuantityString(R.plurals.published_months, age.count, age.count)
            Published.Span.YEAR -> resources.getQuantityString(R.plurals.published_years, age.count, age.count)
        }
    }

    private fun renderControls(controls: PlaybackController.Controls) {
        showTitle()
        showDetail()
        val page = controls.page
        actions.visibility = if (page != null) View.VISIBLE else View.GONE
        if (page != null) {
            likeButton.setActive(page.rating == Rating.LIKED)
            dislikeButton.setActive(page.rating == Rating.DISLIKED)
        }
        renderSkipSpans(controls)
        if (controls.chapters != chapters) {
            chapters = controls.chapters
            timeBar.setChapters(chapters.map { it.startMs })
            showChapter(controller.player.currentPosition)
        }
        renderCaptions(controls)
    }

    private fun renderSkipSpans(controls: PlaybackController.Controls) {
        val spans = if (showingLive || PlayQueue.isRadio) emptyList() else controls.skipSpans
        if (timeBar.skipSpans != spans) {
            dismissJump()
            timeBar.skipSpans = spans
        }
    }

    /**
     * Botão de legenda: só liga e desliga (até a 1.0.9 abria um painel com os idiomas; o Johan
     * preferiu o idioma em Settings > Captions). Aceso com a legenda ligada.
     */
    private fun renderCaptions(controls: PlaybackController.Controls) {
        captionsButton.visibility = if (controls.captionsAvailable) View.VISIBLE else View.GONE
        captionsButton.setActive(controls.captionsOn)
        captionsButton.contentDescription =
            getString(if (controls.captionsOn) R.string.player_captions_off else R.string.player_captions)
    }

    private fun bindButtons() {
        likeButton.setOnClickListener { controller.rate(Rating.LIKED) }
        dislikeButton.setOnClickListener { controller.rate(Rating.DISLIKED) }
        channelButton.setOnClickListener {
            val page = controller.controls.value.page ?: return@setOnClickListener
            val channelId = page.channelId ?: return@setOnClickListener
            // Fecha antes de abrir o canal: sair assim não abre o mini player.
            finish()
            startActivity(MainActivity.channelIntent(this, channelId, page.channelName.orEmpty()))
        }
        captionsButton.setOnClickListener { controller.toggleCaptions() }
        sleepButton.setOnClickListener { togglePanel(sleepPanel) }
        rotateButton.setOnClickListener { rotate() }
        nextButton.setOnClickListener { skipToNext() }
        qualityButton.setOnClickListener { togglePanel(qualityPanel) }
        liveButton.setOnClickListener {
            controller.player.seekToDefaultPosition()
            renderLive()
        }
        // O painel some junto com os controles, e a legenda sobe e desce com eles. Na TV, a fileira
        // fecha e os controles voltam a ser os inteiros para a próxima vez.
        playerView.setControllerVisibilityListener(
            PlayerView.ControllerVisibilityListener { visibility ->
                if (visibility != View.VISIBLE) {
                    closePanel(focusButton = false)
                    closeShelf(animate = false, focusButtons = false)
                    setSlim(false)
                }
                captionLift.setOpen(visibility == View.VISIBLE)
                positionJumpButton()
                hideControlsOnBack.isEnabled = !touch && visibility == View.VISIBLE
            },
        )
        captionLift.setOpen(playerView.isControllerFullyVisible)
        hideControlsOnBack.isEnabled = !touch && playerView.isControllerFullyVisible
        // Na TV, a caixa da lua ou da resolução fecha quando o foco sai do botão dela para outro
        // lugar que não a própria caixa (1.0.23, pedido do Johan).
        if (!touch) {
            playerView.viewTreeObserver.addOnGlobalFocusChangeListener { _, now ->
                val panel = openPanel ?: return@addOnGlobalFocusChangeListener
                if (now == null || now == panelButton(panel) || panel.holds(now)) return@addOnGlobalFocusChangeListener
                closePanel(focusButton = false)
            }
        }
    }

    private fun panelButton(panel: View): View = if (panel == sleepPanel) sleepButton else qualityButton

    /** Se [view] está dentro desta view. */
    private fun View.holds(view: View): Boolean {
        var parent = view.parent
        while (parent != null) {
            if (parent === this) return true
            parent = parent.parent
        }
        return false
    }

    /**
     * Botão de resolução: mostra a que está tocando (âmbar quando escolhida à mão). O painel tem
     * "Auto" e as resoluções do vídeo; a escolha vale só para o vídeo atual e fica mesmo com a rede
     * oscilando (no Auto, o app desce e volta sozinho).
     */
    private fun renderQuality(quality: PlaybackController.Quality) {
        qualityButton.visibility = if (quality.heights.isEmpty()) View.GONE else View.VISIBLE
        qualityButton.text = quality.playing?.let { getString(R.string.player_quality_height, it) }
            ?: getString(R.string.player_quality_auto)
        // Escolhida à mão: na cor de destaque, como a legenda ligada (player_icon_tint).
        qualityButton.isActivated = quality.manual != null
        latestQuality = quality
        if (openPanel != qualityPanel) return
        if (quality.heights.isEmpty()) return closePanel(focusButton = false)
        renderQualityOptions(quality)
    }

    /** As opções só precisam de views com o painel aberto. O botão continua sempre atualizado. */
    private fun renderQualityOptions(quality: PlaybackController.Quality) {
        if (quality.heights != qualityHeights) {
            qualityHeights = quality.heights
            qualityRow.removeAllViews()
            qualityRow.addView(chip(getString(R.string.player_quality_auto), AUTO_QUALITY) { chooseQuality(null) })
            quality.heights.forEach { height ->
                qualityRow.addView(chip(getString(R.string.player_quality_height, height), height) { chooseQuality(height) })
            }
        }
        qualityRow.select(quality.manual ?: AUTO_QUALITY)
    }

    /**
     * Ao vivo (pedido do Johan, 2026-11-03): numa live o tempo e a duração ficam parados (a janela
     * que dá para voltar anda junto com o vídeo), então dão lugar ao botão LIVE. O ponto fica
     * vermelho no ponto ao vivo e cinza quando o vídeo está atrás dele; tocar volta para o ao vivo.
     * Roda a cada segundo enquanto a tela está aberta.
     */
    private fun renderLive() {
        val player = controller.player
        val live = player.isCurrentMediaItemLive
        if (live != showingLive) {
            showingLive = live
            renderSkipSpans(controller.controls.value)
            showingAtLive = null
            positionView.visibility = if (live) View.GONE else View.VISIBLE
            durationView.visibility = if (live) View.GONE else View.VISIBLE
            liveButton.visibility = if (live) View.VISIBLE else View.GONE
            liveTicking.value = live
        }
        if (!live) return
        val atLive = behindLiveMs(player) < LIVE_SLACK_MS
        if (atLive != showingAtLive) {
            showingAtLive = atLive
            liveButton.compoundDrawableTintList = ColorStateList.valueOf(color(if (atLive) R.color.player_live else R.color.player_text_secondary))
        }
    }

    /** Quanto o vídeo está atrás do ponto em que o player toca uma live (a folga que ele mantém do fim). */
    private fun behindLiveMs(player: Player): Long {
        val offset = player.currentLiveOffset
        if (offset == C.TIME_UNSET || player.currentTimeline.isEmpty) return 0
        val window = player.currentTimeline.getWindow(player.currentMediaItemIndex, liveWindow)
        val target = window.liveConfiguration?.targetOffsetMs?.takeIf { it != C.TIME_UNSET } ?: 0
        return offset - target
    }

    private fun chooseQuality(height: Int?) {
        controller.setQuality(height)
        closePanel()
    }

    /** As opções do painel de dormir. A lista de "Then play" só aparece numa sequência de playlist. */
    private fun buildSleepPanel() {
        sleepPanelBuilt = true
        if (!touch) return buildSleepRows()
        SleepBrightness.LEVELS.forEach { level ->
            brightnessRow.addView(chip(getString(R.string.player_brightness_level, level), level) { setBrightness(level) })
        }
        PlayQueue.CHOICES.forEach { count ->
            val label = when (count) {
                0 -> getString(R.string.player_then_play_none)
                PlayQueue.ALL -> getString(R.string.player_then_play_all)
                else -> count.toString()
            }
            queueRow.addView(chip(label, count) { PlayQueue.setLeft(count) })
        }
        endRow.addView(chip(getString(R.string.player_stay_on), false) { setTurnOff(false) })
        endRow.addView(chip(getString(R.string.player_turn_off), true) { setTurnOff(true) })
    }

    /**
     * Na TV, o painel de dormir são linhas "nome ‹ valor ›" ([SleepRows]) no lugar da grade: de cima
     * para baixo, "When done", "Then play" e o brilho, que fica mais perto da lua. Em cada linha, a
     * direita diminui: o brilho desde a 1.0.23 e, desde a 1.0.24, também os vídeos da playlist (All,
     * 5, 4… None; pedido do Johan: "que nem o percentual diminui para a direita").
     */
    private fun buildSleepRows() {
        listOf(brightnessRow, queueRow, endRow).forEach { (it.parent as View).visibility = View.GONE }
        val rows = SleepRows(this, sleepPanel as LinearLayout)
        endLine = rows.add(
            getString(R.string.player_when_done),
            listOf(SleepRows.Option(false, getString(R.string.player_stay_on)), SleepRows.Option(true, getString(R.string.player_turn_off))),
        ) { setTurnOff(it as Boolean) }
        queueLine = rows.add(
            getString(R.string.player_then_play),
            PlayQueue.CHOICES.map { count ->
                val label = when (count) {
                    0 -> getString(R.string.player_then_play_none)
                    PlayQueue.ALL -> getString(R.string.player_then_play_all)
                    else -> count.toString()
                }
                SleepRows.Option(count, label)
            },
        ) { PlayQueue.setLeft(it as Int) }
        brightnessLine = rows.add(
            getString(R.string.player_brightness),
            SleepBrightness.TV_LEVELS.map { SleepRows.Option(it, getString(R.string.player_brightness_level, it)) },
        ) { setBrightness(it as Int) }
        sleepRows = rows
    }

    private fun chip(text: String, value: Any, onClick: () -> Unit): TextView =
        TextView(this, null, 0, R.style.PlayerChip).apply {
            this.text = text
            tag = value
            isSingleLine = true
            // Peso 1: num trilho alargado por [sameWidth], as opções crescem por igual.
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, dp(34), 1f)
            setOnClickListener { onClick() }
        }

    /**
     * O botão de pular: só numa sequência com próximo (a rádio da Music, ou uma playlist com o limite
     * do "Then play" ainda não zerado). Pedido do Johan, 2026-12-03; na TV desde a 1.0.30 (pedido
     * dele: até a 1.0.29 era só no celular e no tablet, e na TV só a fileira "Up next" pulava).
     */
    private fun renderNext() {
        if (!::nextButton.isInitialized) return
        nextButton.visibility = if (PlayQueue.active.value && PlayQueue.left.value != 0) View.VISIBLE else View.GONE
    }

    /** O botão de pular: o próximo da sequência começa agora (o atual guarda onde parou). */
    private fun skipToNext() {
        controller.saveProgress()
        hideEndScreen()
        controller.skipToNext()
    }

    private fun renderSleep() {
        if (!::sleepPanel.isInitialized) return
        val limited = PlayQueue.active.value && PlayQueue.left.value != PlayQueue.ALL
        // A lua na cor de destaque só com o modo dormir em uso neste vídeo: o brilho baixo ou o limite
        // da playlist (1.0.24, pedido do Johan: ela ficava sempre acesa). O "When done: Turn off" fica
        // guardado e vale sempre, então não acende a lua; como a legenda, que só acende ligada.
        sleepButton.setActive(brightness < 100 || limited)
        // Evita criar e medir todas as opções ao abrir cada vídeo e a cada mudança da fila.
        if (openPanel != sleepPanel) return
        if (!sleepPanelBuilt) buildSleepPanel()
        if (!touch) {
            // TV: as linhas. "Then play" só numa sequência, e "When done" só com a ação de dormir do sistema.
            brightnessLine?.select(brightness)
            queueLine?.let {
                it.view.visibility = if (PlayQueue.active.value) View.VISIBLE else View.GONE
                it.select(PlayQueue.left.value)
            }
            endLine?.let {
                it.view.visibility = if (canTurnOff) View.VISIBLE else View.GONE
                it.select(turnOffWhenDone)
            }
            return
        }
        brightnessRow.select(brightness)
        // Cada linha está num grupo com o nome dela em cima: é o grupo que aparece ou some.
        (queueRow.parent as View).visibility = if (PlayQueue.active.value) View.VISIBLE else View.GONE
        queueRow.select(PlayQueue.left.value)
        // Só na TV, e só com a ação de dormir do sistema (Android 9 em diante).
        (endRow.parent as View).visibility = if (canTurnOff) View.VISIBLE else View.GONE
        endRow.select(turnOffWhenDone)
        sameWidth(brightnessRow, queueRow, endRow)
    }

    /** Os trilhos visíveis do painel ficam da largura do maior, como no desenho. */
    private fun sameWidth(vararg rows: LinearLayout) {
        val shown = rows.filter { (it.parent as View).visibility == View.VISIBLE }
        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        shown.forEach {
            it.minimumWidth = 0
            it.measure(unspecified, unspecified)
        }
        val width = shown.maxOfOrNull { it.measuredWidth } ?: return
        shown.forEach { it.minimumWidth = width }
    }

    /** Marca a opção de [value] na linha (as cores vêm de player_segment_bg e player_segment_text). */
    private fun LinearLayout.select(value: Any) {
        for (i in 0 until childCount) {
            val option = getChildAt(i)
            option.isActivated = option.tag == value
        }
    }

    /** Abre [panel] (fechando o outro) ou fecha, se ele já estiver aberto. */
    private fun togglePanel(panel: View) {
        dismissJump()
        if (openPanel == panel) return closePanel()
        closePanel(focusButton = false)
        openPanel = panel
        if (panel == sleepPanel) renderSleep() else renderQualityOptions(latestQuality)
        panel.visibility = View.VISIBLE
        closePanelOnBack.isEnabled = true
        // Com o painel aberto, os controles não somem sozinhos (no celular os toques não contam).
        updateTimeout()
        playerView.showController()
        // Na TV, o foco fica na lua: ela só abre e fecha a caixa (1.0.8, pedido do Johan; ir direto
        // para o brilho confundia, e o "cima" de costume levava ao canal, no alto). [SleepRows.key].
        val focus = when (panel) {
            sleepPanel -> if (touch) brightnessRow.findViewWithTag<View>(brightness) else sleepButton
            else -> qualityRow.findViewWithTag<View>(latestQuality.manual ?: AUTO_QUALITY)
        }
        focus?.requestFocus()
    }

    private fun closePanel(focusButton: Boolean = true) {
        val panel = openPanel ?: return
        panel.visibility = View.GONE
        openPanel = null
        closePanelOnBack.isEnabled = false
        updateTimeout()
        if (focusButton) {
            playerView.showController()
            panelButton(panel).requestFocus()
        }
    }

    /**
     * Em quanto tempo os controles somem sozinhos: nunca com um painel aberto; [SCRUB_TIMEOUT_MS] com
     * um ponto escolhido na barra pelo controle remoto, à espera do OK (até a 1.0.20 ele se perdia
     * em 4 s, sem aviso); [SHELF_TIMEOUT_MS] com a fileira aberta, que tem títulos para ler.
     */
    private fun updateTimeout() {
        val timeout = when {
            openPanel != null -> 0
            !touch && ::timeBar.isInitialized && timeBar.keyScrubbing -> SCRUB_TIMEOUT_MS
            shelf?.open == true -> SHELF_TIMEOUT_MS
            else -> CONTROLS_TIMEOUT_MS
        }
        // Mudar o tempo com os controles na tela recomeça a contagem.
        if (playerView.controllerShowTimeoutMs != timeout) playerView.controllerShowTimeoutMs = timeout
    }

    /**
     * Escurece o vídeo (a legenda junto), sem mexer no brilho da TV. Desde a 1.0.4 os controles e
     * as telas do app seguem o mesmo brilho, mas sem ficar abaixo de 10% (na TV, 20%; [SleepBrightness]): a
     * janela inteira ganha uma camada preta, e a do vídeo, por baixo dos controles, escurece o resto.
     */
    private fun setBrightness(level: Int) {
        brightness = level
        SleepBrightness.set(level)
        SleepBrightness.applyTo(window, level, tv = !touch)
        dimView.alpha = SleepBrightness.videoDim(level, tv = !touch)
        // Na tela sempre que há escurecimento, mesmo transparente (de 50% a 10% o vídeo escurece só
        // pela camada da janela). O vídeo fica numa camada por baixo da janela, e o Android só junta
        // a janela por cima dele onde alguma view desenha ([SleepBrightness.coversVideo]).
        dimView.visibility = if (SleepBrightness.coversVideo(level)) View.VISIBLE else View.GONE
        // Escurecido, os controles não acendem sozinhos na troca de vídeo nem no fim.
        playerView.controllerAutoShow = level == 100
        renderSleep()
    }

    private fun setTurnOff(on: Boolean) {
        turnOffWhenDone = on
        AppScope.launch { SettingsRepository.setTurnOffWhenDone(on) }
        renderSleep()
        if (on && !ScreenOffService.enabled) {
            // Uma vez só: o Android pede que o serviço seja ligado à mão.
            Toast.makeText(this, R.string.player_turn_off_setup, Toast.LENGTH_LONG).show()
            // Daqui a pessoa volta para o mesmo vídeo: o player não fecha ao sair da tela. Sem
            // nenhuma tela de ajustes, o aviso já diz onde ligar.
            inOwnSettings = true
            if (!ScreenOffService.openSettings(this)) inOwnSettings = false
        }
    }

    /**
     * O vídeo acabou sem próximo na sequência: a tela pode apagar e, com "Turn off", o aparelho
     * dorme depois de alguns segundos (qualquer botão cancela). Sem o modo dormir, vale o que foi
     * escolhido em Settings > When a video ends ([afterEnd]). Tocar de novo volta a manter a tela
     * acesa.
     */
    private fun onEnded(ended: Boolean) {
        keepScreenOn(!ended)
        if (!ended) {
            endHandled = false
            cancelTurnOff(announce = false)
            hideEndScreen()
            return
        }
        if (endHandled) return
        clearJump()
        endHandled = true
        if (!turnOffWhenDone || !canTurnOff) return afterEnd()
        if (!ScreenOffService.enabled) {
            Toast.makeText(this, R.string.player_turn_off_not_allowed, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.player_turning_off, Toast.LENGTH_LONG).show()
        turnOffJob = lifecycleScope.launch {
            delay(TURN_OFF_DELAY_MS)
            turnOffJob = null
            ScreenOffService.turnOff()
        }
    }

    /**
     * O fim sem o "Turn off" (1.0, pedido do Johan): a tela de sugestões, voltar para a tela de onde
     * o vídeo veio, tocar a primeira sugestão ou ficar parado ([EndAction], [UpNext]). Com um limite
     * no "Then play", fica parado, como sempre; na janelinha flutuante e depois de um erro, também.
     * O brilho baixo sozinho não impede a tela do fim (1.0.9).
     */
    private fun afterEnd() {
        val queueLimited = PlayQueue.active.value && PlayQueue.left.value != PlayQueue.ALL
        if (UpNext.sleeping(queueLimited, turnOff = false) || floating || isFinishing) return
        if (controller.state.value is PlaybackController.State.Failed) return
        lifecycleScope.launch {
            val settings = SettingsRepository.current()
            if (!controller.ended.value) return@launch
            when (settings.endAction) {
                EndAction.STAY -> Unit
                EndAction.BACK -> close()
                EndAction.SUGGESTIONS, EndAction.NEXT -> {
                    val videoId = controller.videoId ?: return@launch
                    val page = controller.controls.value.page
                    val suggestions = UpNext.pick(
                        currentId = videoId,
                        channelId = page?.channelId,
                        channelName = page?.channelName,
                        related = page?.related.orEmpty(),
                        after = UpNext.after(videoId),
                        filters = settings.filters,
                    )
                    closePanel(focusButton = false)
                    playerView.hideController()
                    playerView.useController = false
                    ensureEndScreen().show(suggestions, playNext = settings.endAction == EndAction.NEXT, poster = loading.posterUrl)
                }
            }
        }
    }

    /** A tela do fim só é criada quando o vídeo acaba: abrir um vídeo não sobe o Compose à toa. */
    private fun ensureEndScreen(): EndScreen = endScreen ?: EndScreen(this, tv = !touch, onPlay = ::playSuggestion, onBack = ::close).also {
        endScreen = it
        (screen as FrameLayout).addView(it.view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun hideEndScreen() {
        val end = endScreen ?: return
        if (!end.shown) return
        end.hide()
        playerView.useController = !floating
        playerView.requestFocus()
    }

    /** Uma sugestão da tela do fim: toca aqui mesmo, sozinha (fora da sequência de uma playlist). */
    private fun playSuggestion(video: Video) {
        hideEndScreen()
        PlayQueue.clear()
        published = Published.of(video)
        thumbnail = video.thumbnailUrl
        start(video.id, 0, saveHistory, video.title, video.resumeMs)
    }

    /** Volta para a tela de onde o vídeo foi aberto (ou para o app do link, numa tarefa só do player). */
    private fun close() {
        if (isTaskRoot) finishAndRemoveTask() else finish()
    }

    private fun cancelTurnOff(announce: Boolean) {
        val job = turnOffJob ?: return
        turnOffJob = null
        job.cancel()
        if (announce) Toast.makeText(this, R.string.player_turn_off_canceled, Toast.LENGTH_SHORT).show()
    }

    private fun keepScreenOn(on: Boolean) {
        playerView.keepScreenOn = on
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun handlePlayerKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && turnOffJob != null) {
            cancelTurnOff(announce = true)
            return true
        }
        // Com a tela do fim aberta, as teclas são dela (e cada uma recomeça a contagem); "voltar" sai do player.
        val end = endScreen
        if (end != null && end.shown) {
            if (event.action == KeyEvent.ACTION_DOWN) end.touched()
            return false
        }
        swallowedKey?.let { key ->
            if (event.keyCode == key) {
                if (event.action == KeyEvent.ACTION_UP) swallowedKey = null
                return true
            }
            swallowedKey = null
        }
        if (failurePanel?.visibility == View.VISIBLE) return false
        if (event.action == KeyEvent.ACTION_DOWN && !touch && ::playerView.isInitialized && ::controller.isInitialized) {
            // Volume, reprodução dedicada e repetições não precisam preparar sugestões.
            if (event.requestsShelf()) wantShelf()
            if (tvKey(event)) return true
        }
        return false
    }

    /**
     * O controle remoto da TV (1.0.21, propostas aceitas pelo Johan em 2026-12-02). true = a tecla
     * foi atendida aqui. Os controles só somem pelo tempo ou pelo "voltar": até a 1.0.20, descer da
     * última linha ou subir da primeira os escondia (pedido dele de 2026-11-04, que ele trocou por
     * este quando a fileira "Up next" entrou embaixo dos botões).
     *
     * - Fileira aberta: [shelfKey].
     * - Painel aberto: o de dormir tem as linhas dele ([SleepRows.key]), e o da resolução, [qualityKey].
     *   Do botão do painel, os lados andam pela linha como sempre, e a caixa fecha ([bindButtons]).
     * - Controles escondidos: [hiddenKey].
     * - Só a barra na tela: [slimKey].
     * - Controles inteiros: [openKey].
     */
    private fun tvKey(event: KeyEvent): Boolean {
        if (!playerView.useController) return false
        val key = event.keyCode
        val first = event.repeatCount == 0
        val shelf = shelf
        // A tecla dedicada de avanço também pode escolher a bolinha, sem efetivar um pulo
        // enquanto a prévia aguarda OK. Fora dos trechos, o Media3 mantém o avanço habitual.
        if (key == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD && openPanel == null && shelf?.open != true && timeBar.isEnabled) {
            val from = screenPlayer.currentPosition
            if (timeBar.keyScrubbing || first && jumpTarget(from, from + TouchRules.SEEK_STEP_MS) != null) {
                if (!playerView.isControllerFullyVisible) setSlim(true)
                playerView.showController()
                if (timeBar.requestFocus()) return timeBar.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, event)
                setSlim(false)
            }
        }
        // Um OK mantido não pode confirmar e depois pausar na primeira repetição.
        if (timeBar.keyScrubbing && timeBar.isFocused &&
            (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER)
        ) {
            swallowedKey = key
            return timeBar.onKeyDown(key, event)
        }
        return when {
            shelf != null && shelf.open -> shelfKey(shelf, key, first)
            openPanel != null -> panelKey(key) || (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) && openKey(key, first)
            !playerView.isControllerFullyVisible -> hiddenKey(event)
            slim -> slimKey(key)
            else -> openKey(key, first)
        }
    }

    /**
     * A caixa da resolução aberta (1.0.23, pedido do Johan): cima no botão entra na opção marcada,
     * como na lua; nas opções, os lados andam sem sair da linha, e baixo volta direto para o botão
     * (antes ia para o botão mais perto, que nem sempre era ele).
     */
    private fun panelKey(key: Int): Boolean =
        if (openPanel == sleepPanel) sleepRows?.key(key, sleepButton) == true else qualityKey(key)

    private fun qualityKey(key: Int): Boolean {
        if (qualityButton.isFocused) {
            if (key != KeyEvent.KEYCODE_DPAD_UP) return false
            qualityRow.findViewWithTag<View>(controller.quality.value.manual ?: AUTO_QUALITY)?.requestFocus()
            return true
        }
        val at = (0 until qualityRow.childCount).firstOrNull { qualityRow.getChildAt(it).isFocused } ?: return false
        when (key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> qualityRow.getChildAt(at - 1)?.requestFocus()
            KeyEvent.KEYCODE_DPAD_RIGHT -> qualityRow.getChildAt(at + 1)?.requestFocus()
            KeyEvent.KEYCODE_DPAD_DOWN -> qualityButton.requestFocus()
            KeyEvent.KEYCODE_DPAD_UP -> Unit
            else -> return false
        }
        return true
    }

    /**
     * Com os controles escondidos, que é como se assiste:
     * - OK pausa (ou continua) na hora e mostra os controles. Até a 1.0.20 o primeiro OK só acendia
     *   os controles, e pausar pedia um segundo.
     * - A tecla de tocar/pausar do controle só mostra o ícone no meio da tela, como os dois toques
     *   no celular, sem abrir os controles.
     * - Esquerda e direita mexem direto na barra de tempo (1.0.11), agora só com a barra e a
     *   miniatura na tela ([setSlim]): o título e os botões não servem para escolher um ponto.
     * - Cima abre os controles no nome do canal, e baixo no tocar/pausar (1.0.11).
     */
    private fun hiddenKey(event: KeyEvent): Boolean {
        val key = event.keyCode
        when (key) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                swallowedKey = key
                Util.handlePlayPauseButtonAction(screenPlayer)
                playerView.showController()
                playPauseButton.requestFocus()
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                swallowedKey = key
                val paused = Util.shouldShowPlayButton(screenPlayer)
                // "Play" com o vídeo tocando, ou "pause" com ele parado, não muda nada.
                if ((key == KeyEvent.KEYCODE_MEDIA_PLAY && !paused) || (key == KeyEvent.KEYCODE_MEDIA_PAUSE && paused)) return true
                // Pausado, o PlayerView abriria os controles sozinho: aqui fica só o ícone.
                val autoShow = playerView.controllerAutoShow
                playerView.controllerAutoShow = false
                togglePlay()
                playerView.controllerAutoShow = autoShow
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                playerView.showController()
                if (timeBar.isShown && timeBar.isEnabled) {
                    setSlim(true)
                    if (timeBar.requestFocus()) {
                        timeBar.onKeyDown(key, event)
                        return true
                    }
                    setSlim(false)
                }
                // Sem a barra (o vídeo ainda carrega), ficam os controles inteiros.
                playPauseButton.requestFocus()
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                playerView.showController()
                if (!(channelButton.isShown && channelButton.requestFocus())) playPauseButton.requestFocus()
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                playerView.showController()
                playPauseButton.requestFocus()
            }
            else -> return false
        }
        return true
    }

    /**
     * Só a barra na tela, com o foco nela: os lados e o OK de um ponto escolhido ficam com a barra
     * ([ChapterTimeBar]). Cima e baixo desistem do ponto e abrem os controles inteiros (no canal e
     * nos botões); "voltar" desiste e esconde a barra de uma vez; sem ponto escolhido, OK pausa.
     */
    private fun slimKey(key: Int): Boolean {
        when (key) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                setSlim(false)
                if (!(channelButton.isShown && channelButton.requestFocus())) playPauseButton.requestFocus()
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                setSlim(false)
                playPauseButton.requestFocus()
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (timeBar.keyScrubbing) return false
                swallowedKey = key
                setSlim(false)
                Util.handlePlayPauseButtonAction(screenPlayer)
                playPauseButton.requestFocus()
            }
            else -> return false
        }
        playerView.showController()
        return true
    }

    /**
     * Os controles inteiros na tela. A linha dos botões dá a volta nas pontas ([PlayerIsland.wrapFocus],
     * 1.0.8), e descer de volta para ela cai no mesmo botão de antes ([PlayerIsland.returnFocus]).
     * Descer da linha dos botões abre a fileira "Up next" (só ao apertar: a seta que abriu os
     * controles, segurada, não vai parar na fileira). Subir da primeira linha não faz nada.
     */
    private fun openKey(key: Int, first: Boolean): Boolean {
        // OK na barra de tempo sem um ponto escolhido pausa e continua, como o botão de tocar, e o
        // foco fica na barra (1.0.23, pedido do Johan). Com um ponto escolhido, OK vai para ele.
        if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            if (!::timeBar.isInitialized || !timeBar.isFocused || timeBar.keyScrubbing) return false
            swallowedKey = key
            Util.handlePlayPauseButtonAction(screenPlayer)
            playerView.showController()
            return true
        }
        val direction = when (key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
            KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
            KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
            else -> return false
        }
        val controls = exoControllerView ?: return false
        val focused = controls.findFocus() ?: return false
        val handled = when {
            direction == View.FOCUS_DOWN && focused.isInside(buttonRow) -> {
                if (first) openShelf()
                true
            }
            island.wrapFocus(focused, direction) || island.returnFocus(focused, direction) -> true
            // Sem para onde ir nessa direção (subir da primeira linha): o foco fica onde está.
            direction == View.FOCUS_UP || direction == View.FOCUS_DOWN -> focused.focusSearch(direction)?.isInside(controls) != true
            else -> false
        }
        // Como qualquer seta com os controles abertos: o tempo para eles sumirem recomeça.
        if (handled) playerView.showController()
        return handled
    }

    /**
     * A fileira "Up next" aberta: os lados andam pelos cards, OK toca o escolhido aqui mesmo, e cima
     * volta para os botões. "Voltar" esconde tudo, como com os controles ([hideControlsOnBack]).
     */
    private fun shelfKey(shelf: PlayerShelf, key: Int, first: Boolean): Boolean {
        when (key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> shelf.move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> shelf.move(1)
            KeyEvent.KEYCODE_DPAD_UP -> closeShelf(animate = true, focusButtons = true)
            KeyEvent.KEYCODE_DPAD_DOWN -> Unit
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                swallowedKey = key
                if (first) shelf.current?.let(::playFromShelf)
                return true
            }
            else -> return false
        }
        playerView.showController()
        return true
    }

    /**
     * TV: só a barra de tempo, a miniatura do ponto e uma linha com o que OK e "voltar" fazem, sem o
     * título e os botões (1.0.21). Vale enquanto as setas escolhem um ponto a partir dos controles
     * escondidos; some com os controles, e cima ou baixo trazem os controles inteiros ([slimKey]).
     */
    private fun setSlim(on: Boolean) {
        if (slim == on) return
        slim = on
        topView.visibility = if (on) View.INVISIBLE else View.VISIBLE
        buttonRow.visibility = if (on) View.GONE else View.VISIBLE
        scrubHint.visibility = if (on) View.VISIBLE else View.GONE
        // A fileira some junto: sem ela, a ilha volta a ter a margem de baixo.
        shelf?.view?.visibility = if (on) View.GONE else View.VISIBLE
        islandView.setPadding(
            islandView.paddingLeft,
            islandView.paddingTop,
            islandView.paddingRight,
            if (on) resources.getDimensionPixelSize(R.dimen.player_bar_bottom) else 0,
        )
    }

    /**
     * Pede a fileira "Up next" do vídeo atual, uma vez por vídeo, na primeira tecla de navegação: quem
     * só assiste não gasta nada com ela. Com a conta, os relacionados são os da página do vídeo que o
     * player já pediu ([PlaybackController.Controls.page]); ela pode ainda estar chegando.
     */
    private fun wantShelf() {
        val shelf = shelf ?: return
        val id = controller.videoId ?: return
        if (shelfVideo == id || controller.state.value !is PlaybackController.State.Playing) return
        shelfVideo = id
        val title = titleView.text?.toString().orEmpty()
        shelfJob?.cancel()
        shelfJob = lifecycleScope.launch {
            // Na rádio da Music, a fileira mostra os próximos clipes dela, na ordem em que vão tocar.
            val videos = PlayQueue.radioUpcoming(RADIO_SHELF) ?: ShelfVideos.load(
                videoId = id,
                title = title,
                besideProvider = {
                    val signed = withContext(Dispatchers.IO) { AuthRepository.isSigned() }
                    if (signed && controller.controls.value.page == null) {
                        withTimeoutOrNull(SHELF_PAGE_WAIT_MS) { controller.controls.first { it.page != null } }
                    }
                    controller.controls.value.page?.related
                },
                after = UpNext.after(id),
                filters = SettingsRepository.current().filters,
            )
            if (controller.videoId == id) shelf.show(videos)
        }
    }

    private fun resetShelf() {
        shelfJob?.cancel()
        shelfJob = null
        shelfVideo = null
        closeShelf(animate = false, focusButtons = false)
        shelf?.clear()
    }

    /**
     * Descer da linha dos botões: a fileira sobe inteira, a barra de tempo fica logo acima dela, e
     * o título e os botões saem (com tudo junto, mais da metade do vídeo ficaria coberta). false se
     * não há fileira para abrir.
     */
    private fun openShelf(): Boolean {
        val shelf = shelf ?: return false
        if (shelf.open || !shelf.available) return false
        val row = buttonRow.height
        if (!shelf.enter()) return false
        buttonRow.visibility = View.GONE
        topView.visibility = View.INVISIBLE
        updateTimeout()
        slideShelf(all = (shelf.full - shelf.peek - row).toFloat(), shelfOnly = row.toFloat())
        return true
    }

    /** Subir da fileira (ou os controles sumirem): volta a aparecer só o começo dela, embaixo dos botões. */
    private fun closeShelf(animate: Boolean, focusButtons: Boolean) {
        val shelf = shelf ?: return
        if (!shelf.open) return
        shelf.leave()
        buttonRow.visibility = View.VISIBLE
        topView.visibility = View.VISIBLE
        updateTimeout()
        if (focusButtons && !island.focusLast()) playPauseButton.requestFocus()
        val row = buttonRow.height
        if (animate) {
            slideShelf(all = -(shelf.full - shelf.peek - row).toFloat(), shelfOnly = -row.toFloat())
        } else {
            shelfSlide++
            bottomView.animate().cancel()
            shelf.view.animate().cancel()
            bottomView.translationY = 0f
            shelf.view.translationY = 0f
        }
    }

    /**
     * A fileira abrindo ou fechando muda a altura da ilha de uma vez; para o olho, ela desliza: a
     * parte de baixo dos controles começa deslocada de [all] (onde estava antes) e a fileira de mais
     * [shelfOnly], e as duas voltam ao lugar em [SHELF_SLIDE_MS]. Os deslocamentos entram depois do
     * layout, para a legenda ([CaptionLift]) já ir para o lugar final.
     */
    private fun slideShelf(all: Float, shelfOnly: Float) {
        val shelfView = shelf?.view ?: return
        val slide = ++shelfSlide
        bottomView.animate().cancel()
        shelfView.animate().cancel()
        bottomView.doOnPreDraw {
            if (slide != shelfSlide) return@doOnPreDraw
            bottomView.translationY = all
            shelfView.translationY = shelfOnly
            bottomView.animate().translationY(0f).setDuration(SHELF_SLIDE_MS).start()
            shelfView.animate().translationY(0f).setDuration(SHELF_SLIDE_MS).start()
        }
    }

    /**
     * Um card da fileira: toca aqui mesmo, como uma sugestão da tela do fim, guardando onde o vídeo
     * atual parou. Na rádio da Music, a fileira é a fila dela: o clipe escolhido toca como parte da
     * rádio, e ela segue a partir dele.
     */
    private fun playFromShelf(video: Video) {
        controller.saveProgress()
        playerView.hideController()
        resetShelf()
        if (PlayQueue.jumpTo(video)) {
            hideEndScreen()
            published = Published.of(video)
            thumbnail = video.thumbnailUrl
            controller.playQueued(video)
        } else {
            playSuggestion(video)
        }
    }

    private fun View.isInside(group: View): Boolean {
        var current: View? = this
        while (current != null) {
            if (current === group) return true
            current = current.parent as? View
        }
        return false
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && turnOffJob != null) cancelTurnOff(announce = true)
        val end = endScreen
        if (event.actionMasked == MotionEvent.ACTION_DOWN && end != null && end.shown) end.touched()
        return super.dispatchTouchEvent(event)
    }

    /** A legenda (centralizada, [CaptionRules]) e o sentido da tela seguem o player. */
    private inner class PlayerScreenListener : Player.Listener {
        override fun onCues(cueGroup: CueGroup) {
            captionsView.setCues(CaptionRules.centered(cueGroup.cues))
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) = followVideo(videoSize)

        override fun onRenderedFirstFrame() = loading.firstFrame()

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) dismissJump()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) clearJump()
            if (events.containsAny(Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_VIDEO_SIZE_CHANGED)) {
                updateMiniPlayer()
            }
            if (events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)) renderLoading()
            if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_PLAYBACK_STATE_CHANGED)) {
                renderLive()
            }
        }
    }

    /** Celular e tablet: deitado para vídeo horizontal, em pé para vertical (a não ser que o botão tenha escolhido). */
    private fun followVideo(size: VideoSize) {
        if (!touch || chosenOrientation != null || size.width <= 0 || size.height <= 0) return
        val landscape = size.width * size.pixelWidthHeightRatio >= size.height
        requestedOrientation =
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

    /** O botão de girar: troca entre deitado e em pé, e a escolha fica até fechar o player. */
    private fun rotate() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val next = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        chosenOrientation = next
        requestedOrientation = next
    }

    /**
     * O mini player flutuante (pedido do Johan, 2026-11-11): sair do app com o vídeo tocando deixa
     * o vídeo numa janelinha por cima dos outros apps. Nela fica só o vídeo; tocar/pausar são os do
     * Android, pela sessão de mídia do [PlaybackService]. Fechar a janelinha fecha o vídeo, e
     * tocar nela volta para o player.
     */
    private fun bindMiniPlayer() {
        addOnPictureInPictureModeChangedListener { showFloating(it.isInPictureInPictureMode) }
        // Onde o vídeo está na tela, para a janelinha sair dele.
        exoContentFrame?.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) updateMiniPlayer()
        }
    }

    private fun showFloating(on: Boolean) {
        floating = on
        if (on) {
            floatingPlayer = WeakReference(this)
            clearJump()
            closePanel(focusButton = false)
            seekBadge.animate().cancel()
            seekBadge.visibility = View.GONE
            preview.visibility = View.GONE
        } else {
            if (floatingPlayer?.get() === this) floatingPlayer = null
            // A janelinha saiu com a tela já fora de vista: foi fechada (o X ou arrastar para baixo),
            // não aberta de volta. Fecha o vídeo, e a tarefa que o Android criou para a janelinha.
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                if (isTaskRoot) finishAndRemoveTask() else finish()
            }
        }
        // Sem os controles da tela na janelinha (escondê-los também baixa a legenda).
        playerView.useController = !on && endScreen?.shown != true
    }

    private fun floats() =
        MiniPlayerRules.floats(touch, controller.player.playWhenReady, controller.player.playbackState, isFinishing)

    /** A forma da janelinha, de onde ela sai e, do Android 12 em diante, se ela abre sozinha ao sair do app. */
    @RequiresApi(Build.VERSION_CODES.O)
    private fun miniPlayerParams(): PictureInPictureParams {
        val size = controller.player.videoSize
        val (width, height) = MiniPlayerRules.shape(size.width, size.height, size.pixelWidthHeightRatio)
        val params = PictureInPictureParams.Builder().setAspectRatio(Rational(width, height))
        val video = exoContentFrame
        if (!floating && video != null && video.getGlobalVisibleRect(videoBounds) && !videoBounds.isEmpty) {
            params.setSourceRectHint(videoBounds)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) params.setAutoEnterEnabled(floats())
        return params.build()
    }

    private fun updateMiniPlayer() {
        if (!miniPlayerSupported || !::controller.isInitialized || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching { setPictureInPictureParams(miniPlayerParams()) }
            .onFailure { Log.w(TAG, "couldn't set up the mini player", it) }
    }

    /** Até o Android 11 a janelinha abre à mão, ao sair do app; do 12 em diante, sozinha ([miniPlayerParams]). */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        if (!miniPlayerSupported || !::controller.isInitialized || floating || !floats()) return
        runCatching { enterPictureInPictureMode(miniPlayerParams()) }
            .onFailure { Log.w(TAG, "couldn't open the mini player", it) }
    }

    override fun finish() {
        super.finish()
        // Até o Android 13, a animação de fechar vale só se pedida logo depois do finish.
        if (transitions && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.player_hold, closeExit())
        }
        // Fechando o player (voltar, ou o canal do vídeo), sair não abre a janelinha.
        updateMiniPlayer()
    }

    /**
     * Abrir e fechar o player com uma animação curta (1.0.7, pedido do Johan: "coisinhas rápidas, só
     * para dar um pouquinho mais de vida", "rápida e leve"), na TV e no celular: o player aparece
     * crescendo um pouco por cima da lista (0,2 s) e, ao voltar, some encolhendo (0,17 s). A lista
     * fica parada por baixo. Do Android 14 em diante, vale também para o voltar com prévia do gesto.
     */
    private fun useTransitions() {
        transitions = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.player_open_enter, R.anim.player_hold)
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.player_hold, closeExit())
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.player_open_enter, R.anim.player_hold)
        }
    }

    /**
     * Como o player sai ao fechar: encolhendo (voltar) ou, depois de arrastado para baixo, com a tela
     * já preta sumindo devagar, então a lista aparece saindo do preto (pedido do Johan depois da
     * 1.0.9: a volta para a lista era muito brusca). [closeBySwipe].
     */
    private fun closeExit(): Int = if (closingBySwipe) R.anim.player_fade_exit else R.anim.player_close_exit

    /**
     * Arrastado para baixo e solto ([SwipeToClose]): a miniatura desfocada termina de cobrir o vídeo,
     * a tela vai ao preto e o player fecha (1.0.9, pedido do Johan: "um blur, um fade to black, e daí
     * fecha"; [PlayerLoading.fadeOut]). Na 1.0.8 o vídeo descia com o dedo e o desfoque só vinha ao
     * soltar. A lista volta saindo do preto ([closeExit]). Com as animações desligadas no Android,
     * fecha na hora.
     */
    private fun closeBySwipe() {
        if (isFinishing || closingBySwipe) return
        closingBySwipe = true
        playerView.hideController()
        val animations = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        if (!transitions || !animations) return close()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.player_hold, closeExit())
        }
        loading.fadeOut(FADE_OUT_MS)
        screen.postDelayed(::close, FADE_OUT_MS)
    }

    /** O dedo arrastando para fechar: o vídeo parado, ficando desfocado e escuro ([PlayerLoading.drag]). */
    private fun dragToClose(progress: Float) {
        if (playerView.isControllerFullyVisible) playerView.hideController()
        loading.drag(progress)
    }

    /**
     * Toques no vídeo ([TouchRules]): um toque mostra ou esconde os controles (o PlayerView faz
     * isso no performClick); dois toques nos lados voltam ou avançam 10 s, e cada toque a mais do
     * mesmo lado logo em seguida soma outros 10 s; dois toques no meio pausam ou tocam. Avançar
     * perto de um trecho que o público costuma pular oferece o botão temporário de pular.
     * Arrastar para baixo fecha o player ([SwipeToClose]).
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun bindTouchGestures() {
        // O segundo toque já executou o avanço ou retrocesso no DOWN. Não pode contar
        // como o começo de uma aceleração, mesmo se o dedo demorar para sair.
        var doubleTap = false
        val detector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent) = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean = playerView.performClick()

                override fun onLongPress(e: MotionEvent) {
                    val player = screenPlayer
                    if (doubleTap || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || floating || !player.isPlaying ||
                        !player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH) || player.isCurrentMediaItemLive || player.isPlayingAd
                    ) return
                    dismissJump()
                    speedBeforeHold = player.playbackParameters.speed
                    player.setPlaybackSpeed(2f)
                    flash("2×", R.drawable.ic_skip_ahead, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                }

                // onDoubleTap recebe o primeiro DOWN. Aqui vale o instante do segundo toque,
                // mesmo se a thread da tela demorar para processar os eventos enfileirados.
                override fun onDoubleTapEvent(e: MotionEvent): Boolean {
                    if (e.actionMasked != MotionEvent.ACTION_DOWN) return true
                    doubleTap = true
                    endHold(suggest = false)
                    when (val zone = TouchRules.zone(e.x, playerView.width)) {
                        TouchRules.Zone.PLAY_PAUSE -> togglePlay()
                        else -> seek(zone, e.eventTime)
                    }
                    return true
                }
            },
        )
        val swipe = SwipeToClose(screen, onDrag = ::dragToClose, onCancel = loading::undrag, onClose = ::closeBySwipe)
        playerView.setOnTouchListener { _, event ->
            // Solto para fechar: a tela vai ao preto, e nenhum toque conta mais.
            if (closingBySwipe) return@setOnTouchListener true
            val wasDragging = swipe.dragging
            if (swipe.onTouch(event)) {
                // Virou arrastar: o toque que começou não mostra os controles nem conta como toque duplo.
                if (!wasDragging) {
                    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                    detector.onTouchEvent(cancel)
                    cancel.recycle()
                    endHold(suggest = false)
                    dismissJump()
                    streakTap = false
                }
                return@setOnTouchListener true
            }
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                doubleTap = false
                val zone = TouchRules.zone(event.x, playerView.width)
                streakTap = zone != TouchRules.Zone.PLAY_PAUSE && zone == streakZone && event.eventTime < streakUntil
            }
            val streak = streakZone
            if (streakTap && streak != null) {
                if (event.actionMasked == MotionEvent.ACTION_UP) seek(streak, event.downTime)
            } else {
                detector.onTouchEvent(event)
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_UP -> endHold(suggest = true)
                MotionEvent.ACTION_CANCEL -> endHold(suggest = false)
            }
            true
        }
    }

    /** Segurar acelera só até soltar o dedo. O ponto da sugestão é o de soltar. */
    private fun endHold(suggest: Boolean) {
        val speed = speedBeforeHold ?: return
        speedBeforeHold = null
        val player = screenPlayer
        player.setPlaybackSpeed(speed)
        val now = player.currentPosition
        if (suggest) offerJump(now, now)
    }

    private fun seek(zone: TouchRules.Zone, now: Long) {
        streakSeconds = if (zone == streakZone && now < streakUntil) streakSeconds + STEP_SECONDS else STEP_SECONDS
        streakZone = zone
        streakUntil = now + TouchRules.STREAK_MS
        val player = screenPlayer
        val from = player.currentPosition
        val to = TouchRules.seekTarget(from, player.duration, zone)
        dismissJump()
        player.seekTo(to)
        if (zone == TouchRules.Zone.FORWARD) offerJump(from, to)
        val back = zone == TouchRules.Zone.BACK
        flash(
            text = getString(if (back) R.string.player_seek_back else R.string.player_seek_forward, streakSeconds),
            icon = 0,
            gravity = (if (back) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL,
        )
    }

    /**
     * A barra de tempo: o nome do capítulo acompanha a posição, e arrastar a barra mostra o preview
     * ([showPreview]). Na TV a barra já escolheu o ponto exato antes do OK. Só o PlayerControlView
     * faz o seek, inclusive quando o usuário confirmou a sugestão.
     */
    private fun bindScrubbing() {
        timeBar.onPosition = { if (!scrubbing) showChapter(it) }
        timeBar.addListener(
            object : TimeBar.OnScrubListener {
                override fun onScrubStart(timeBar: TimeBar, position: Long) {
                    dismissJump()
                    scrubbing = true
                    closePanel(focusButton = false)
                    showPreview(position)
                    scrubChanged()
                }

                override fun onScrubMove(timeBar: TimeBar, position: Long) = showPreview(position)

                override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                    scrubbing = false
                    preview.visibility = View.GONE
                    if (canceled) {
                        // Desistiu do ponto (saiu da barra sem OK, 1.0.4): o tempo volta para o do vídeo,
                        // que o PlayerControlView só atualizaria no próximo tique (parado, nunca).
                        val now = screenPlayer.currentPosition
                        (positionView as? TextView)?.text = Util.getStringForTime(timeText, timeFormat, now)
                        showChapter(now)
                    } else {
                        showChapter(position)
                    }
                    scrubChanged()
                }

                /** Um ponto escolhido pelo controle espera mais pelo OK ([updateTimeout]), com o lembrete das teclas. */
                private fun scrubChanged() {
                    if (touch) return
                    updateTimeout()
                    if (slim) scrubHint.visibility = if (this@PlayerActivity.timeBar.keyScrubbing) View.VISIBLE else View.INVISIBLE
                }
            },
        )
    }

    /** O nome do capítulo em que [positionMs] está, logo acima da ilha (some sem capítulos). */
    private fun showChapter(positionMs: Long) {
        val title = Chapters.at(chapters, positionMs)?.title
        if (!TextUtils.equals(chapterView.text, title ?: "")) chapterView.text = title
        chapterView.visibility = if (title != null && !scrubbing) View.VISIBLE else View.GONE
    }

    /**
     * O cartão acima da ilha ao arrastar a barra (pedido do Johan, 2026-11-03): a miniatura daquele
     * ponto (se o YouTube mandou o storyboard), o capítulo e o tempo, centrado no círculo da barra.
     */
    private fun showPreview(positionMs: Long) {
        chapterView.visibility = View.GONE
        val chapter = Chapters.at(chapters, positionMs)?.title
        if (!TextUtils.equals(previewChapter.text, chapter ?: "")) previewChapter.text = chapter
        previewChapter.visibility = if (chapter != null) View.VISIBLE else View.GONE
        val formattedTime = previewTimeOf(positionMs)
        if (!TextUtils.equals(previewTime.text, formattedTime)) previewTime.text = formattedTime
        val target = timeBar.jumpTargetMs
        val hint = when {
            target != null -> getString(R.string.player_jump_to, previewTimeOf(target))
            timeBar.jumpSelected -> getString(R.string.player_jump_confirm)
            else -> null
        }
        if (!TextUtils.equals(previewJump.text, hint.orEmpty())) previewJump.text = hint
        previewJump.visibility = if (hint == null) View.GONE else View.VISIBLE
        if (positionMs != previewAt) previewStep = if (positionMs < previewAt) -1 else 1
        val board = storyboard
        val shown = board != null && showFrame(board, positionMs)
        previewImage.visibility = if (shown) View.VISIBLE else View.GONE
        preview.visibility = View.VISIBLE
        placePreview(positionMs)
        previewAt = positionMs
        // Na primeira vez (1.0.12, achado do Johan na TV): a seta com os controles escondidos abre os
        // controles e o preview juntos, antes do layout. A barra, a ilha e a própria miniatura ainda
        // tinham as medidas de antes (ou nenhuma), e o cartão abria fora do lugar e maior. Com um
        // layout pendente, o lugar e o quadro são refeitos logo antes de desenhar, já com as medidas novas.
        val root = preview.parent as? View
        if (!previewRedoPending && (root == null || root.isLayoutRequested || preview.isLayoutRequested || !previewImage.isLaidOut)) {
            previewRedoPending = true
            preview.doOnPreDraw {
                previewRedoPending = false
                if (preview.visibility != View.VISIBLE) return@doOnPreDraw
                val board = storyboard
                val shown = board != null && showFrame(board, previewAt)
                val visibility = if (shown) View.VISIBLE else View.GONE
                if (previewImage.visibility != visibility) previewImage.visibility = visibility
                placePreview(previewAt)
            }
        }
    }

    /** Centra o cartão no círculo da barra, sem sair da tela, logo acima da ilha. */
    private fun placePreview(positionMs: Long) {
        val root = preview.parent as? View ?: return
        val spot = previewSpot
        root.getLocationInWindow(spot)
        val rootX = spot[0]
        val rootY = spot[1]
        timeBar.getLocationInWindow(spot)
        val center = spot[0] - rootX + timeBar.xOf(positionMs)
        islandView.getLocationInWindow(spot)
        val islandTop = spot[1] - rootY
        val width = preview.layoutParams.width.toFloat()
        val edge = previewEdgePx
        val left = (center - width / 2).coerceIn(edge, (root.width - edge - width).coerceAtLeast(edge))
        preview.translationX = left
        // O cartão fica embaixo (layout_gravity bottom): sobe até 10 dp acima da ilha.
        preview.translationY = (islandTop - previewGapPx - root.height).toFloat()
    }

    /**
     * O tempo do cartão. Numa live (2026-12-11), quanto o ponto está atrás do ao vivo, como no app do
     * YouTube ("−12:34"): o tempo desde o começo da janela que dá para voltar não diz nada, e muda
     * enquanto a janela anda.
     */
    private fun previewTimeOf(positionMs: Long): String {
        val player = screenPlayer
        if (!player.isCurrentMediaItemLive) return Util.getStringForTime(timeText, timeFormat, positionMs)
        val duration = player.duration
        val behind = if (duration == C.TIME_UNSET) 0 else (duration - positionMs).coerceAtLeast(0)
        return "\u2212" + Util.getStringForTime(timeText, timeFormat, behind)
    }

    /**
     * Mostra o quadro de [positionMs] na miniatura do preview, baixando a folha dele se faltar, e já
     * pede a folha vizinha no sentido em que a barra anda ([previewStep]), para o arrastar não esperar
     * na virada de folha. false = não há quadro para esse ponto (live sem o manifest ainda): o cartão
     * fica só com o tempo.
     */
    private fun showFrame(board: Storyboard, positionMs: Long): Boolean {
        val frame: Storyboard.Frame
        val lastSheet: Int
        var edge = 0L
        if (board.live) {
            val player = screenPlayer
            val timeline = player.currentTimeline
            if (timeline.isEmpty) return false
            val window = timeline.getWindow(player.currentMediaItemIndex, previewWindow)
            val manifest = player.currentManifest
            val segment = LiveSegments.at(manifest, window.positionInFirstPeriodUs, positionMs) ?: return false
            val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: positionMs
            edge = maxOf(LiveSegments.at(manifest, window.positionInFirstPeriodUs, duration) ?: segment, segment)
            frame = board.frameOfSegment(segment)
            lastSheet = board.frameOfSegment(edge).sheet
        } else {
            frame = board.frameAt(positionMs)
            lastSheet = board.sheetCount(controller.player.duration) - 1
        }
        previewFrame = frame
        val sheet = sheets[frame.sheet]
        if (sheet == null || !drawFrame(sheet, board, frame)) {
            lastDrawnSheet = null
            lastDrawnFrame = null
            previewImage.setImageDrawable(null)
        }
        loadSheet(board, frame.sheet, open = board.live && board.isOpen(frame.sheet, edge))
        val next = frame.sheet + previewStep
        if (next in 0..lastSheet) loadSheet(board, next, open = board.live && board.isOpen(next, edge))
        return true
    }

    /**
     * Baixa a folha [index], se ainda não veio. [open]: folha de uma live perto do ponto ao vivo, que
     * ainda pode ganhar quadros: vem sem os caches do carregador de imagens e é pedida de novo quando
     * aparece depois de [OPEN_SHEET_REFRESH_MS]. Uma folha que falhou espera [SHEET_RETRY_MS].
     */
    private fun loadSheet(board: Storyboard, index: Int, open: Boolean) {
        if (index in sheetsLoading) return
        val openAt = if (sheets.containsKey(index)) sheetsOpenAt[index] ?: return else null
        val failedAt = sheetsFailedAt[index]
        if (openAt != null || failedAt != null) {
            val now = SystemClock.elapsedRealtime()
            if (failedAt != null && now - failedAt < SHEET_RETRY_MS) return
            if (openAt != null && now - openAt < OPEN_SHEET_REFRESH_MS) return
        }
        sheetsLoading.add(index)
        val request = ImageRequest.Builder(this)
            .data(board.url(index))
            .size(CoilSize.ORIGINAL)
            .apply {
                if (open) {
                    memoryCachePolicy(CachePolicy.DISABLED)
                    diskCachePolicy(CachePolicy.DISABLED)
                }
            }
            .target(
                onError = {
                    sheetsLoading.remove(index)
                    if (board === storyboard) sheetsFailedAt[index] = SystemClock.elapsedRealtime()
                },
                onSuccess = { image ->
                    sheetsLoading.remove(index)
                    if (board !== storyboard) return@target
                    sheetsFailedAt.remove(index)
                    if (open) sheetsOpenAt[index] = SystemClock.elapsedRealtime() else sheetsOpenAt.remove(index)
                    val bitmap = image.toBitmap()
                    sheets[index] = bitmap
                    val frame = previewFrame
                    if (frame?.sheet == index && preview.visibility == View.VISIBLE) drawFrame(bitmap, board, frame)
                },
            )
            .build()
        SingletonImageLoader.get(this).enqueue(request)
    }

    /** Recorta o quadro da folha: a folha inteira na ImageView, com uma matriz que mostra só ele. */
    private fun drawFrame(sheet: Bitmap, board: Storyboard, frame: Storyboard.Frame): Boolean {
        val frameWidth = cellSize(sheet.width, board.cols, board.frameWidth.takeIf { board.live } ?: 0)
        val frameHeight = cellSize(sheet.height, board.rows, board.frameHeight.takeIf { board.live } ?: 0)
        val viewWidth = previewImage.width.takeIf { it > 0 } ?: previewImage.layoutParams.width
        val viewHeight = previewImage.height.takeIf { it > 0 } ?: previewImage.layoutParams.height
        if (frameWidth <= 0 || frameHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) return false
        // A folha de uma live que ainda não tem este quadro (veio menor, só com os que já existiam).
        if ((frame.col + 1) * frameWidth > sheet.width + 1 || (frame.row + 1) * frameHeight > sheet.height + 1) return false
        if (lastDrawnSheet === sheet && lastDrawnFrame == frame && lastDrawnW == viewWidth && lastDrawnH == viewHeight &&
            (previewImage.drawable as? BitmapDrawable)?.bitmap === sheet
        ) {
            return true
        }
        lastDrawnSheet = sheet
        lastDrawnFrame = frame
        lastDrawnW = viewWidth
        lastDrawnH = viewHeight
        // Preenche o 16:9 da miniatura (corta um pouco se o quadro tiver outra proporção).
        val scale = maxOf(viewWidth / frameWidth, viewHeight / frameHeight)
        previewMatrix.setScale(scale, scale)
        previewMatrix.postTranslate(
            -frame.col * frameWidth * scale + (viewWidth - frameWidth * scale) / 2,
            -frame.row * frameHeight * scale + (viewHeight - frameHeight * scale) / 2,
        )
        if ((previewImage.drawable as? BitmapDrawable)?.bitmap !== sheet) previewImage.setImageBitmap(sheet)
        previewImage.imageMatrix = previewMatrix
        previewImage.invalidate()
        return true
    }

    /**
     * A largura (ou a altura) de um quadro na folha. Numa live, a folha que ainda não está completa
     * pode vir menor que a grade inteira: vale o tamanho do quadro que a especificação diz ([spec]).
     */
    private fun cellSize(sheetPx: Int, count: Int, spec: Int): Float =
        if (spec > 0 && sheetPx < spec * count) spec.toFloat() else sheetPx / count.toFloat()

    private fun jumpTarget(from: Long, to: Long): Long? {
        val player = screenPlayer
        if (!player.isCurrentMediaItemSeekable || player.isCurrentMediaItemLive || player.isPlayingAd) return null
        return SkipRules.suggestion(timeBar.skipSpans, from, to, player.duration)
    }

    /** O toque duplo já andou 10 s. Só o toque no botão pula o resto do trecho. */
    private fun offerJump(from: Long, to: Long) {
        val button = jumpButton ?: return
        val target = jumpTarget(from, to) ?: return
        if (floating || openPanel != null || scrubbing) return
        button.setOnClickListener {
            dismissJump()
            val player = screenPlayer
            val now = player.currentPosition
            if (now < to || now >= target || jumpTarget(from, to) != target) return@setOnClickListener
            streakUntil = 0L
            player.seekTo(target)
            flash(getString(R.string.player_jumped_ahead), R.drawable.ic_skip_ahead, Gravity.END or Gravity.CENTER_VERTICAL)
        }
        button.visibility = View.VISIBLE
        positionJumpButton()
        button.postDelayed(hideJump, CONTROLS_TIMEOUT_MS.toLong())
    }

    private fun positionJumpButton() {
        val button = jumpButton ?: return
        if (button.visibility == View.VISIBLE) {
            button.translationY = if (playerView.isControllerFullyVisible) -islandView.height.toFloat() else 0f
        }
    }

    private fun dismissJump() {
        val button = jumpButton ?: return
        button.removeCallbacks(hideJump)
        button.visibility = View.GONE
        button.setOnClickListener(null)
    }

    private fun clearJump() {
        endHold(suggest = false)
        dismissJump()
        timeBar.cancelKeyScrub()
        streakUntil = 0L
    }

    /** O player que a tela mostra (o do [controller]; nos testes, o que a tela recebeu). */
    private val screenPlayer: Player get() = playerView.player ?: controller.player

    private fun togglePlay() {
        val player = screenPlayer
        // O ícone mostra o que acabou de acontecer.
        val icon = if (Util.shouldShowPlayButton(player)) R.drawable.ic_play else R.drawable.ic_pause
        Util.handlePlayPauseButtonAction(player)
        flash(text = "", icon = icon, gravity = Gravity.CENTER)
    }

    /** Um aviso rápido por cima do vídeo (o pulo de 10 s, o do trecho ou o tocar/pausar). */
    private fun flash(text: String, icon: Int, gravity: Int) {
        seekBadge.animate().cancel()
        seekBadge.text = text
        seekBadge.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
        val params = seekBadge.layoutParams as FrameLayout.LayoutParams
        params.gravity = gravity
        params.topMargin = if (gravity and Gravity.VERTICAL_GRAVITY_MASK == Gravity.TOP) dp(24) else 0
        val side = (playerView.width * 0.12f).toInt()
        params.marginStart = side
        params.marginEnd = side
        seekBadge.layoutParams = params
        seekBadge.alpha = 1f
        seekBadge.visibility = View.VISIBLE
        seekBadge.animate().alpha(0f).setStartDelay(FLASH_MS).setDuration(FLASH_FADE_MS)
            .withEndAction { seekBadge.visibility = View.GONE }
    }

    /** Ligado: o ícone na cor de destaque, sem fundo (player_icon_tint). */
    private fun ImageButton.setActive(active: Boolean) {
        isActivated = active
    }

    private fun color(id: Int) = ContextCompat.getColor(this, id)

    override fun onStart() {
        super.onStart()
        inOwnSettings = false
        if (!::controller.isInitialized) return
        playerView.requestFocus()
        if (touch) {
            // O serviço que deixa o vídeo continuar com a tela desligada começa com a tela na frente.
            controller.sessionPlayer?.let { PlaybackService.attach(this, it) }
            controller.setBackground(false)
            updateMiniPlayer()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!::controller.isInitialized) return
        clearJump()
        // Saiu do app durante a contagem: não desliga nada.
        cancelTurnOff(announce = false)
        controller.saveProgress()
        val screenOn = getSystemService(PowerManager::class.java)?.isInteractive != false
        // Tela desligada no meio do vídeo (celular e tablet): continua tocando (pedido do Johan, 2026-11-11).
        if (!ScreenOffRules.keepsPlaying(touch, screenOn, controller.player.playWhenReady)) controller.player.pause()
        // Fora da tela, sem imagem: só o som, se continuar (ou se voltar a tocar pela notificação).
        if (touch && !isFinishing) controller.setBackground(true)
        // Na TV, desligar a TV ou sair do app fecha o player: ao voltar, o app está na lista de onde o
        // vídeo foi aberto, e não numa tela preta carregando o vídeo de antes (pedido do Johan, 2026-11-13).
        if (ScreenOffRules.closesOnStop(touch, isChangingConfigurations, inOwnSettings)) finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::controller.isInitialized) return
        outState.putLong(KEY_POSITION, controller.player.currentPosition)
        controller.videoId?.let { outState.putString(KEY_VIDEO, it) }
        controller.titleHint?.let { outState.putString(KEY_TITLE, it) }
        controller.publishedHint?.let { outState.putString(KEY_PUBLISHED, it) }
        controller.thumbnailHint?.let { outState.putString(KEY_THUMBNAIL, it) }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (floatingPlayer?.get() === this) floatingPlayer = null
        if (!::controller.isInitialized) return
        // A notificação e a sessão saem antes de o player ser solto.
        controller.sessionPlayer?.let { PlaybackService.detach(this, it) }
        controller.release()
    }

    private fun buildLayout(initialTitle: String?): View {
        playerView = layoutInflater.inflate(R.layout.player_view, null) as PlayerView
        exoControllerView = playerView.findViewById(androidx.media3.ui.R.id.exo_controller)
        exoContentFrame = playerView.findViewById(androidx.media3.ui.R.id.exo_content_frame)
        previewEdgePx = resources.getDimension(R.dimen.player_edge)
        previewGapPx = dp(10)
        titleView = playerView.findViewById<TextView>(R.id.player_title).apply { text = initialTitle }
        detailView = playerView.findViewById(R.id.player_detail)
        actions = playerView.findViewById(R.id.player_actions)
        likeButton = playerView.findViewById(R.id.player_like)
        dislikeButton = playerView.findViewById(R.id.player_dislike)
        channelButton = playerView.findViewById(R.id.player_channel)
        detailDot = playerView.findViewById(R.id.player_detail_dot)
        playPauseButton = playerView.findViewById(androidx.media3.ui.R.id.exo_play_pause)
        captionsButton = playerView.findViewById(R.id.player_captions)
        sleepButton = playerView.findViewById(R.id.player_sleep)
        rotateButton = playerView.findViewById<ImageButton>(R.id.player_rotate).apply {
            visibility = if (touch) View.VISIBLE else View.GONE
        }
        nextButton = playerView.findViewById(R.id.player_next)
        island = PlayerIsland(playerView, tv = !touch).apply { fit(resources.configuration.screenWidthDp) }
        timeBar = playerView.findViewById<ChapterTimeBar>(R.id.exo_progress).apply {
            // O PlayerView reabre os controles quando um filho consome uma tecla. Voltar precisa
            // chegar ao callback da Activity depois que o PlayerView terminou de tratar o evento.
            systemBack = !touch
            // Esquerda e direita na barra andam 10 s, como os dois toques no celular (achado do Johan
            // na TV, 2026-11-04: o padrão do Media3 anda 1/20 do vídeo, minutos num vídeo longo).
            setKeyTimeIncrement(TouchRules.SEEK_STEP_MS)
        }
        chapterView = playerView.findViewById(R.id.player_chapter)
        islandView = playerView.findViewById(R.id.player_island)
        topView = playerView.findViewById(R.id.player_top)
        bottomView = playerView.findViewById(R.id.player_bottom)
        buttonRow = playerView.findViewById(R.id.player_button_row)
        scrubHint = playerView.findViewById(R.id.player_scrub_hint)
        if (!touch) {
            scrubHint.text = scrubHintText()
            // A fileira "Up next" no fim da ilha, no lugar da margem de baixo: o espaço dela fica
            // reservado desde já, para os controles não pularem quando os vídeos chegam.
            shelf = PlayerShelf(this).also { it.attach(islandView as LinearLayout) }
            islandView.setPadding(islandView.paddingLeft, islandView.paddingTop, islandView.paddingRight, 0)
        }
        preview = playerView.findViewById(R.id.player_preview)
        previewImage = playerView.findViewById<ImageView>(R.id.player_preview_image).apply { clipToOutline = true }
        previewChapter = playerView.findViewById(R.id.player_preview_chapter)
        previewTime = playerView.findViewById(R.id.player_preview_time)
        previewJump = playerView.findViewById(R.id.player_preview_jump)
        sleepPanel = playerView.findViewById(R.id.player_sleep_panel)
        qualityButton = playerView.findViewById(R.id.player_quality_button)
        liveButton = playerView.findViewById(R.id.player_live)
        positionView = playerView.findViewById(androidx.media3.ui.R.id.exo_position)
        durationView = playerView.findViewById(androidx.media3.ui.R.id.exo_duration)
        qualityPanel = playerView.findViewById(R.id.player_quality_panel)
        qualityRow = playerView.findViewById(R.id.player_quality_options)
        brightnessRow = playerView.findViewById(R.id.player_sleep_brightness)
        queueRow = playerView.findViewById(R.id.player_sleep_queue)
        endRow = playerView.findViewById(R.id.player_sleep_end)

        // A miniatura e o círculo de carregando: por cima do vídeo, por baixo do escurecer do modo dormir.
        loading = PlayerLoading(this, tv = !touch)
        (playerView.overlayFrameLayout ?: playerView).addView(loading, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // Por cima do vídeo e da legenda, por baixo dos controles.
        dimView = View(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }
        (playerView.overlayFrameLayout ?: playerView).addView(dimView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // A legenda no estilo do YouTube ([CaptionRules]). Fica no lugar da do PlayerView, que
        // seguiria a posição e o fundo que vêm do YouTube; as falas chegam pelo PlayerScreenListener.
        captionsView = SubtitleView(this).apply {
            setApplyEmbeddedStyles(false)
            setApplyEmbeddedFontSizes(false)
            setStyle(CaptionRules.style(ResourcesCompat.getFont(this@PlayerActivity, R.font.outfit_semibold)))
            setUserDefaultTextSize()
            // Uma margem pequena da borda de baixo, só para a legenda não encostar nela.
            setPadding(0, 0, 0, resources.getDimensionPixelSize(R.dimen.player_captions_bottom))
        }
        val original = playerView.subtitleView
        val captionsParent = original?.parent as? ViewGroup
        if (original != null && captionsParent != null) {
            original.visibility = View.GONE
            captionsParent.addView(captionsView, captionsParent.indexOfChild(original) + 1, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        } else {
            (playerView.overlayFrameLayout ?: playerView).addView(captionsView, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        captionLift = CaptionLift(captionsView, listOf(chapterView, islandView))

        // O aviso dos toques no vídeo (celular e tablet), por cima do escurecer.
        seekBadge = TextView(this).apply {
            setBackgroundResource(R.drawable.player_badge_bg)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = ResourcesCompat.getFont(this@PlayerActivity, R.font.outfit_semibold)
            compoundDrawableTintList = ColorStateList.valueOf(Color.WHITE)
            gravity = Gravity.CENTER
            minWidth = dp(64)
            minHeight = dp(48)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            visibility = View.GONE
        }
        (playerView.overlayFrameLayout ?: playerView).addView(
            seekBadge,
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER),
        )

        // A tela do fim ([EndScreen]) entra só quando o vídeo acaba ([ensureEndScreen]).
        // Intercepta as teclas só dentro da hierarquia do player. O Android continua entregando
        // eventos da janela e Voltar pelos mecanismos normais da Activity.
        screen = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                handlePlayerKey(event) || super.dispatchKeyEvent(event)
        }.apply {
            setBackgroundColor(Color.BLACK)
            addView(playerView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            if (touch) {
                jumpButton = layoutInflater.inflate(R.layout.player_jump_button, this, false)
                addView(jumpButton)
                islandView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> positionJumpButton() }
            }
        }
        return screen
    }

    /** "OK  Jump here      Back  Cancel": os nomes das teclas mais claros que o que elas fazem. */
    private fun scrubHintText(): CharSequence {
        val text = android.text.SpannableStringBuilder()
        fun key(name: String, does: String) {
            val start = text.length
            text.append(name)
            text.setSpan(android.text.style.ForegroundColorSpan(color(R.color.player_icon)), start, text.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.append("  ").append(does)
        }
        key("OK", getString(R.string.player_scrub_ok))
        text.append("        ")
        key(getString(R.string.player_scrub_back_key), getString(R.string.player_scrub_cancel))
        return text
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        previewEdgePx = resources.getDimension(R.dimen.player_edge)
        previewGapPx = dp(10)
        if (::island.isInitialized) island.fit(newConfig.screenWidthDp)
    }

    /** @param resumeMs onde o card do YouTube diz que o vídeo parou (0 = não diz). */
    private data class Target(val videoId: String, val startMs: Long, val external: Boolean, val resumeMs: Long = 0)

    private fun linkText(intent: Intent): String? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.dataString
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
        else -> null
    }

    /** Vídeo pedido: de dentro do app (extra) ou de um link externo (VIEW ou SEND). */
    private fun resolveTarget(intent: Intent): Target? {
        intent.getStringExtra(EXTRA_VIDEO_ID)?.let { return Target(it, 0, external = false, resumeMs = intent.getLongExtra(EXTRA_RESUME, 0L)) }
        val link = VideoLinks.parse(linkText(intent)) ?: return null
        return Target(link.videoId, link.startSeconds * 1000, external = true)
    }

    private fun playlistLink(intent: Intent): String? = VideoLinks.parsePlaylist(linkText(intent))

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG = "BeamTube"
        private const val EXTRA_VIDEO_ID = "video_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_PUBLISHED = "published"
        private const val EXTRA_REQUESTED_AT = "requested_at"
        private const val EXTRA_RESUME = "resume_ms"
        private const val EXTRA_BACK_TO_PLAYER = "back_to_player"
        private const val KEY_POSITION = "position"
        private const val KEY_VIDEO = "video"
        private const val KEY_TITLE = "video_title"
        private const val KEY_PUBLISHED = "video_published"
        private const val EXTRA_THUMBNAIL = "thumbnail"
        private const val KEY_THUMBNAIL = "video_thumbnail"

        /** O mesmo show_timeout do player_view. */
        private const val CONTROLS_TIMEOUT_MS = 4000

        /** TV: com um ponto escolhido na barra, à espera do OK, os controles ficam este tempo. */
        private const val SCRUB_TIMEOUT_MS = 15_000

        /** TV: com a fileira "Up next" aberta, sem tecla por este tempo ela some com os controles. */
        private const val SHELF_TIMEOUT_MS = 10_000

        /** A fileira subindo e descendo. */
        private const val SHELF_SLIDE_MS = 160L

        /** Quanto a fileira espera a página do vídeo que o player já pediu, antes de pedir ela mesma. */
        private const val SHELF_PAGE_WAIT_MS = 3_000L

        /** Quantos próximos clipes da rádio a fileira mostra (cada um conferido: três imagens pequenas). */
        private const val RADIO_SHELF = 8

        /** De quanto em quanto tempo o botão LIVE confere se o vídeo está no ao vivo. */
        private const val LIVE_TICK_MS = 1000L

        /** Até esta distância do ponto ao vivo o vídeo ainda conta como ao vivo (o player oscila um pouco). */
        private const val LIVE_SLACK_MS = 10_000L

        /** A opção "Auto" do painel de resolução (as outras são as alturas). */
        private const val AUTO_QUALITY = 0

        /** O player que está no mini player agora, se houver (um vídeo novo o fecha). */
        private var floatingPlayer: WeakReference<PlayerActivity>? = null

        /** Tempo para cancelar o "Turn off" depois que os vídeos acabam. */
        private const val TURN_OFF_DELAY_MS = 10_000L

        /**
         * Arrastado para fechar: o tempo da miniatura desfocada voltar por cima do vídeo, antes de o
         * player fechar encolhendo (0,17 s). Na abertura, ela sai em 0,3 s; aqui, mais rápido, para
         * o fechar não parecer lento.
         */
        private const val FADE_OUT_MS = 180L

        private const val STEP_SECONDS = (TouchRules.SEEK_STEP_MS / 1000).toInt()

        /** Folhas do storyboard guardadas (cada uma tem 25 quadros, uns 50 s de vídeo; numa live, 9 trechos). */
        private const val SHEETS_KEPT = 4

        /** Live: a folha perto do ponto ao vivo é pedida de novo depois deste tempo, com os quadros novos. */
        private const val OPEN_SHEET_REFRESH_MS = 15_000L

        /** Uma folha que o YouTube não entregou espera este tempo para ser pedida de novo. */
        private const val SHEET_RETRY_MS = 10_000L

        /** O aviso dos toques fica este tempo e some em [FLASH_FADE_MS]. */
        private const val FLASH_MS = 450L
        private const val DAY_MS = 86_400_000L
        private const val FLASH_FADE_MS = 250L

        /**
         * O toque na notificação do vídeo tocando com a tela desligada ([PlaybackService]). Com o
         * player em cima da tarefa do app, o Android só a traz para a frente (SINGLE_TOP); senão, a
         * tela nova o procura e fecha ([PlaybackService.bringPlayerToFront]).
         */
        fun backIntent(context: Context): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_BACK_TO_PLAYER, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        /**
         * @param resumeMs onde o card do YouTube diz que o vídeo parou ([Video.resumeMs]).
         * @param thumbnail a miniatura do card, que fica na tela enquanto o vídeo carrega.
         */
        fun intent(
            context: Context,
            videoId: String,
            title: String?,
            resumeMs: Long = 0,
            published: String? = null,
            thumbnail: String? = null,
        ): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_VIDEO_ID, videoId)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_PUBLISHED, published)
                .putExtra(EXTRA_THUMBNAIL, thumbnail)
                .putExtra(EXTRA_RESUME, resumeMs)
                .putExtra(EXTRA_REQUESTED_AT, SystemClock.elapsedRealtime())
    }
}
