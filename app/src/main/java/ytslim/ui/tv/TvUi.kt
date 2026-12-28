package ytslim.ui.tv

import android.content.Context
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedButtonDefaults
import androidx.tv.material3.RadioButton
import androidx.tv.material3.RadioButtonDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Switch
import androidx.tv.material3.Tab
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.TabRow
import androidx.tv.material3.Text
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ytslim.R
import ytslim.data.AppIcon
import ytslim.data.AppScope
import ytslim.data.AuthRepository
import ytslim.data.User
import ytslim.data.Users
import ytslim.data.Channel
import ytslim.data.Playlist
import ytslim.data.RelatedVideos
import ytslim.data.SavedVideos
import ytslim.data.SearchFilters
import ytslim.data.SearchItem
import ytslim.data.Topic
import ytslim.data.TopicRules
import ytslim.data.UpNext
import ytslim.data.Video
import ytslim.player.ScreenOffService
import ytslim.ui.AppIconPreview
import ytslim.ui.ChannelViewModel
import ytslim.ui.ExploreViewModel
import ytslim.ui.Accent
import ytslim.ui.AccentSwatch
import ytslim.ui.Accents
import ytslim.ui.Background
import ytslim.ui.BackgroundSwatch
import ytslim.ui.Backgrounds
import ytslim.ui.FeedViewModel
import ytslim.ui.HistoryViewModel
import ytslim.ui.MusicViewModel
import ytslim.ui.rememberFullRows
import ytslim.ui.HomeTab
import ytslim.ui.LightSlit
import ytslim.ui.LocalAddAccount
import ytslim.ui.LocalOpenRelated
import ytslim.ui.LocalOpenSettings
import ytslim.ui.LocalOpenSubscribedChannels
import ytslim.ui.SubscribedChannelsViewModel
import ytslim.ui.channelPhoto
import ytslim.ui.LocalSession
import ytslim.ui.homeTabs
import ytslim.ui.monogramOf
import ytslim.ui.ListTop
import ytslim.ui.LocalTabVisit
import ytslim.ui.channelNameOf
import ytslim.ui.metaAfterChannel
import ytslim.ui.AppLanguage
import ytslim.ui.Language
import ytslim.ui.Look
import ytslim.ui.TopicsViewModel
import ytslim.ui.findActivity
import ytslim.ui.label
import ytslim.ui.TypeScale
import ytslim.ui.Wordmark
import ytslim.ui.BeamGlyph
import ytslim.ui.Notice
import ytslim.ui.Notices
import ytslim.ui.blockNotice
import ytslim.ui.PlaylistViewModel
import ytslim.ui.Subscription
import ytslim.ui.PlaylistsViewModel
import ytslim.ui.PrefetchSearchThumbnails
import ytslim.ui.PrefetchThumbnails
import ytslim.ui.SeenRows
import ytslim.ui.QrCode
import ytslim.ui.RecommendedViewModel
import ytslim.ui.RelatedViewModel
import ytslim.ui.Screens
import ytslim.ui.SearchFilterChoice
import ytslim.ui.SearchSession
import ytslim.ui.SearchViewModel
import ytslim.ui.SettingsViewModel
import ytslim.ui.SubscribedPlaylistsViewModel
import ytslim.ui.TopicListsViewModel
import ytslim.ui.TopicListsViewModel.TopicList
import ytslim.ui.topicCounts
import ytslim.ui.SignInViewModel
import ytslim.ui.UiState
import ytslim.ui.VideoListContent
import ytslim.ui.openChannelOf
import ytslim.ui.exploreFilterChoices
import ytslim.ui.captionChoices
import ytslim.ui.endActionOptions
import ytslim.ui.externalLinkOptions
import ytslim.ui.formatDuration
import ytslim.ui.searchFilterChoices
import ytslim.ui.sleepDim
import ytslim.ui.spacedDots
import ytslim.ui.subtitleOf
import ytslim.ui.text
import ytslim.ui.toggleSaved

/**
 * Na abertura do app o foco vai para o primeiro vídeo das Inscrições. Depois disso, as abas não
 * puxam o foco: andar pelas abas com o D-pad troca o conteúdo sem tirar o foco das abas.
 */
private val LocalInitialFocus = compositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }

// O clickable do Compose pode recusar foco se o Android abriu a janela em modo de toque.
// Na TV o controle deve funcionar desde a primeira tecla, inclusive depois de usar um mouse.
internal val TvButtonFocus = Modifier.focusProperties { canFocus = true }

/**
 * Subir do conteúdo até uma fileira de abas para na aba aberta ([selected]), e não na aba que
 * estiver mais perto do card focado: como a aba muda com o foco, a de perto trocava a página
 * (achado do Johan na TV, 2026-11-04: das Inscrições ia para os Ajustes).
 */
private fun Modifier.entersAt(selected: FocusRequester) =
    focusProperties {
        onEnter = {
            // Só se entra nas abas subindo ou descendo. Com as abas encostadas à direita, a seta para a
            // direita no último card de uma fileira achava uma aba "mais à direita" e pulava para lá.
            if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) {
                cancelFocusChange()
            } else {
                selected.requestFocus()
            }
        }
    }.focusGroup()

/**
 * Entrar no menu lateral (pela esquerda, vindo do conteúdo) para na aba aberta ([selected]), como
 * subir até as abas de cima ([entersAt]). Subindo ou descendo não se entra: o menu fica ao lado, e
 * subir da primeira fileira de cards (ou descer da última) achava o item mais perto dele e trocava a
 * página.
 */
private fun Modifier.sideEntersAt(selected: FocusRequester) =
    focusProperties {
        onEnter = {
            if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                cancelFocusChange()
            } else {
                selected.requestFocus()
            }
        }
    }.focusGroup()

/**
 * As cores do BeamTube na TV. O foco é a luz da fresta: linhas e menus focados ficam na versão clara
 * da cor de destaque ([Look.GlowSoft]) com texto escuro, e os cards ganham um contorno claro. O que
 * tem texto em cima usa [Look.Fill], e a cor cheia fica nas marcas finas (1.0.22, ver [ytslim.ui.Accent]).
 * Refeitas quando a cor de destaque muda ([Look.accent]).
 */
private fun colors() = darkColorScheme(
    primary = Look.Fill,
    onPrimary = Look.OnGlow,
    primaryContainer = Look.SurfaceHigh,
    onPrimaryContainer = Look.Text,
    inversePrimary = Look.Fill,
    secondary = Look.GlowSoft,
    onSecondary = Look.OnGlow,
    secondaryContainer = Look.SurfaceHigh,
    onSecondaryContainer = Look.Text,
    tertiary = Look.GlowSoft,
    onTertiary = Look.OnGlow,
    background = Look.Ground,
    onBackground = Look.Text,
    surface = Look.Ground,
    onSurface = Look.Text,
    surfaceVariant = Look.Surface,
    onSurfaceVariant = Look.Sub,
    surfaceTint = Look.Ground,
    inverseSurface = Look.GlowSoft,
    inverseOnSurface = Look.OnGlow,
    error = Look.Error,
    onError = Look.OnGlow,
    border = Look.GlowSoft,
    borderVariant = Look.Outline,
    scrim = Color.Black,
)

private val Type: Typography = Typography(
    displayLarge = TypeScale.displayLarge,
    displayMedium = TypeScale.displayMedium,
    displaySmall = TypeScale.displaySmall,
    headlineLarge = TypeScale.headlineLarge,
    // Os títulos das páginas (Relacionados, canal, playlist...): 24 em vez de 28 na TV (1.0.22), em bold.
    headlineMedium = TypeScale.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TypeScale.headlineSmall,
    titleLarge = TypeScale.titleLarge,
    titleMedium = TypeScale.titleMedium,
    titleSmall = TypeScale.titleSmall,
    bodyLarge = TypeScale.bodyLarge,
    bodyMedium = TypeScale.bodyMedium,
    bodySmall = TypeScale.bodySmall,
    labelLarge = TypeScale.labelLarge,
    labelMedium = TypeScale.labelMedium,
    labelSmall = TypeScale.labelSmall,
)

/** Sem vidro na TV: as caixas de TV costumam ter pouca GPU, e o desfoque não compensa. */
private val Floating: Color get() = Look.Floating

private val CardShape = RoundedCornerShape(14.dp)

/**
 * Os cantos das miniaturas. Um card da grade da TV tem metade da largura do card do celular, e com
 * os mesmos 14 dp o canto parecia o dobro (achado do Johan, 2026-12-02): 8 dp dá a mesma proporção.
 */
internal val ThumbRadius = 8.dp
internal val ThumbShape = RoundedCornerShape(ThumbRadius)
internal val OkKeys = setOf(android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)
private val PillShape = RoundedCornerShape(28.dp)
private val DialogShape = RoundedCornerShape(16.dp)
private val MenuShape = RoundedCornerShape(22.dp)
private val BadgeShape = RoundedCornerShape(6.dp)
private val FieldShape = RoundedCornerShape(8.dp)

/** O canto dos cartões dos Ajustes (o mesmo do celular). */
private val GroupCorner = 18.dp
private val GroupShapeSingle = RoundedCornerShape(GroupCorner)
private val GroupShapeTop = RoundedCornerShape(topStart = GroupCorner, topEnd = GroupCorner)
private val GroupShapeBottom = RoundedCornerShape(bottomStart = GroupCorner, bottomEnd = GroupCorner)
private val GroupShapeMiddle = RectangleShape

private val CircleCardShape = CardDefaults.shape(CircleShape)
private val UserCardScale = CardDefaults.scale(focusedScale = 1.12f)
private val ThumbRatioModifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)

private val TitleBarStyle = TypeScale.titleLarge.copy(fontSize = 22.sp, letterSpacing = (-0.2).sp)
private val ChannelTabLabels = listOf(R.string.channel_videos, R.string.channel_playlists, R.string.channel_channels)

/** Interface da Android TV: D-pad, foco visível e cards maiores (Compose for TV). */
@Stable
object TvUi : Screens {
    private const val TAG = "BeamTube"
    private val GridGapX = 20.dp

    /** Quantos quadros esperar pelo primeiro card antes de desistir de pôr o foco nele. */
    private const val FOCUS_TRIES = 3
    private val GridGapY = 28.dp
    private val screenPadding = PaddingValues(horizontal = 48.dp, vertical = 26.dp)

    /**
     * As telas com lista (o início, uma playlist, um canal): sem margem embaixo, para a lista rolar
     * até a borda da tela em vez de ser cortada antes dela (achado do Johan na TV, 2026-11-04). O
     * respiro do fim da lista fica no contentPadding de cada uma. Em cima, 16 dp (1.0.22, como a
     * barra das abas na 1.0.21; eram 26).
     */
    private val listScreenPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 16.dp)

    /**
     * O início com as abas em cima: a linha das abas mais perto do alto da tela, e a lista mais perto
     * dela ([TabsGap]). O Johan achou a barra alta, com muito espaço vazio em cima e embaixo
     * (2026-12-02); a primeira fileira subiu 20 dp. As outras telas ficam como estavam.
     */
    private val tabsScreenPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 16.dp)

    @Composable
    override fun Theme(content: @Composable () -> Unit) {
        MaterialTheme(colorScheme = remember(Look.accent, Look.tones) { colors() }, typography = Type) {
            Surface(modifier = Modifier.fillMaxSize(), shape = RectangleShape) { VideoMenuLayer(content) }
        }
    }

    @Composable
    override fun NoticePill(notice: Notice?) {
        val shown = remember { arrayOfNulls<Notice>(1) }
        if (notice != null) shown[0] = notice
        Box(Modifier.fillMaxSize().padding(bottom = 28.dp), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(
                visible = notice != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                Text(
                    shown[0]?.text.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Look.Text,
                    modifier = Modifier.background(Floating, PillShape)
                        .border(1.dp, Look.Hairline, PillShape)
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                )
            }
        }
    }

    @Composable
    override fun SignIn(vm: SignInViewModel, onGuest: (() -> Unit)?, onCancel: (() -> Unit)?) {
        val state by vm.state.collectAsStateWithLifecycle()
        SignInContent(state, vm::requestCode, onGuest, onCancel)
    }

    @Composable
    internal fun SignInContent(
        state: SignInViewModel.State,
        onRetry: () -> Unit,
        onGuest: (() -> Unit)?,
        onCancel: (() -> Unit)?,
    ) {
        BackHandler(enabled = onCancel != null) { onCancel?.invoke() }

        Column(
            Modifier.fillMaxSize().padding(screenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Wordmark(40.sp)
            Spacer(Modifier.height(44.dp))
            Text(stringResource(R.string.sign_in_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(28.dp))
            when (val s = state) {
                SignInViewModel.State.Requesting, SignInViewModel.State.SignedIn ->
                    Text(stringResource(R.string.sign_in_requesting), style = MaterialTheme.typography.titleMedium)
                is SignInViewModel.State.ShowCode -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.sign_in_tv_open), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.sign_in_tv_url), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.sign_in_tv_enter), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(16.dp))
                        Text(s.code, fontSize = 64.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.height(24.dp))
                        Text(stringResource(R.string.sign_in_waits), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(64.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(240.dp)) {
                        QrCode(AuthRepository.activateUrl(s.code), Modifier.size(220.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.sign_in_tv_scan),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                is SignInViewModel.State.Error -> {
                    Text(
                        stringResource(s.reason.text),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    val focus = remember { FocusRequester() }
                    Button(onClick = onRetry, modifier = Modifier.focusRequester(focus)) { Text(stringResource(R.string.retry)) }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                }
            }
            // Sem conta: o convidado (só na primeira vez); ao acrescentar uma conta, voltar. O botão
            // fica com o foco, que não tem outro lugar para ir enquanto o código está na tela.
            val other = onGuest ?: onCancel
            if (other != null) {
                val failed = state is SignInViewModel.State.Error
                Spacer(Modifier.height(if (failed) 16.dp else 32.dp))
                val focus = remember { FocusRequester() }
                OutlinedButton(onClick = other, modifier = Modifier.focusRequester(focus)) {
                    Text(stringResource(if (onGuest != null) R.string.sign_in_guest else R.string.cancel))
                }
                LaunchedEffect(failed) { if (!failed) focus.requestFocus() }
            }
        }
    }

    /**
     * As abas da TV, na ordem da fileira. A Busca é a lupa à esquerda das Inscrições (pedido do Johan,
     * 2026-11-29; até a 1.0.14 era a aba "Search", em quarto), mas o app continua abrindo nas
     * Inscrições ([homeTabOf]). Os Ajustes saíram da fileira na 1.0.23 (pedido do Johan: itens demais)
     * e abrem pelo menu da foto ([UserMenu]), como uma página.
     */
    private val allTabs = listOf(
        HomeTab.SEARCH to R.string.tab_search,
        HomeTab.SUBSCRIPTIONS to R.string.tab_subscriptions,
        HomeTab.RECOMMENDED to R.string.tab_recommended,
        HomeTab.EXPLORE to R.string.tab_explore,
        // Logo depois da Explore (pedido do Johan, 2026-12-03).
        HomeTab.MUSIC to R.string.tab_music,
        HomeTab.PLAYLISTS to R.string.tab_playlists,
        HomeTab.HISTORY to R.string.tab_history,
    )

    /**
     * O menu lateral ([TvLayout.SIDE_MENU]): os ícones do trilho do tablet deitado, na ordem das abas
     * de cima, com a lupa da Busca acima das Inscrições (até a 1.0.14, no meio, como no tablet). Os
     * Ajustes ficavam no pé do trilho até a 1.0.22; desde a 1.0.23 abrem pelo menu da foto.
     */
    private val sideTabs = listOf(
        HomeTab.SEARCH to Icons.Outlined.Search,
        HomeTab.SUBSCRIPTIONS to Icons.Outlined.Subscriptions,
        HomeTab.RECOMMENDED to Icons.Outlined.Explore,
        HomeTab.EXPLORE to Icons.Outlined.GridView,
        HomeTab.MUSIC to Icons.Outlined.MusicNote,
        HomeTab.PLAYLISTS to Icons.AutoMirrored.Outlined.PlaylistPlay,
        HomeTab.HISTORY to Icons.Outlined.History,
    )

    /**
     * A aba do início, onde o app abre e onde o voltar para antes de fechar: as Inscrições, ou a
     * Busca para o convidado, que só tem ela.
     */
    private fun homeTabOf(tabs: List<HomeTab>): HomeTab =
        if (HomeTab.SUBSCRIPTIONS in tabs) HomeTab.SUBSCRIPTIONS else tabs.first()

    @Composable
    override fun Home(tab: HomeTab, onTab: (HomeTab) -> Unit, onReload: (HomeTab) -> Unit, content: @Composable (HomeTab) -> Unit) {
        val initialFocus = rememberSaveable(LocalSession.current) {
            mutableStateOf(tab == HomeTab.SUBSCRIPTIONS || (tab == HomeTab.SEARCH && Users.isGuest))
        }
        val tabsFocused = remember { mutableStateOf(false) }
        val menuFocus = Modifier.onFocusChanged { tabsFocused.value = it.hasFocus }
        // OK na aba aberta recarrega a lista dela (1.0.6, pedido do Johan: "quando tiver em cima da
        // aba e apertar OK, recarrega"; até a 1.0.5 só segurando o OK). Conta só o OK que desceu
        // nesta aba: a subida de um OK apertado em outro lugar (no launcher, ao abrir o app) não
        // recarrega nada. A aba segue recebendo as teclas (o clique dela só escolhe a aba, que já
        // está escolhida). Vale nas abas de cima e no menu lateral.
        val pressedTab = remember { mutableStateOf<HomeTab?>(null) }
        val selectedTab = remember { FocusRequester() }
        // O convidado só tem a busca ([homeTabs]), nos dois layouts.
        val allowed = remember { homeTabs() }
        val tabs = remember(allowed) { allTabs.filter { it.first in allowed } }
        val tabIds = remember(tabs) { tabs.map { it.first } }
        val rawLabels = tabs.map { stringResource(it.second) }
        val labels = remember(rawLabels) { rawLabels }
        val selectedIndex = tabIds.indexOf(tab)
        // Voltar nunca fecha o app fora do início (pedido do Johan, 2026-11-29): de dentro do
        // conteúdo vai para as abas (ou o menu lateral); numa aba que não é a do início, volta para
        // as Inscrições, com o foco na aba delas (que troca a página, como andar pelas abas); só
        // nelas o voltar passa adiante e fecha o app. Até a 1.0.14 qualquer aba fechava.
        val homeTab = remember(tabIds) { homeTabOf(tabIds) }
        // Os Ajustes não são mais uma aba na TV (viraram página na 1.0.23): o início abre.
        if (tab == HomeTab.SETTINGS) {
            SideEffect { onTab(homeTab) }
            return
        }
        val homeFocus = remember { FocusRequester() }
        HomeBackHandler(tabsFocused, tab, homeTab, onTab, homeFocus, selectedTab)
        // Cada aba leva o foco da aba aberta e, a do início, o do voltar.
        val tabFocus = { item: HomeTab ->
            (if (item == tab) Modifier.focusRequester(selectedTab) else Modifier)
                .then(if (item == homeTab) Modifier.focusRequester(homeFocus) else Modifier)
        }
        // As abas em cima (o padrão) ou o menu lateral do tablet (pedido do Johan, 2026-11-14), à
        // escolha nos Ajustes. O conteúdo fica no mesmo lugar da composição nos dois, então trocar
        // nos Ajustes não perde a posição nem o foco da linha escolhida.
        val side = TvLayouts.current == TvLayout.SIDE_MENU

        // Depois da primeira tecla na tela, os vídeos que chegaram da rede não puxam mais o foco.
        Row(Modifier.fillMaxSize().onPreviewKeyEvent {
            if (it.type == KeyEventType.KeyDown) initialFocus.value = false
            false
        }) {
            if (side) {
                SideMenu(
                    tab = tab,
                    onTab = onTab,
                    tabs = tabIds,
                    labels = labels,
                    itemModifier = { item -> tabFocus(item).reloadsOnOk(item, pressedTab, onReload) },
                    modifier = menuFocus.sideEntersAt(selectedTab)
                        .oneTabPerPress(android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN),
                )
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(if (side) sideScreenPadding else tabsScreenPadding)) {
                // A foto do usuário abre o menu de troca (pedido do Johan, 2026-11-14): no fim da
                // linha das abas, ou no canto direito da barra do título no menu lateral.
                if (side) {
                    TitleBar(labels[selectedIndex], trailing = { UserButton(Modifier.photoFocus(selectedTab, side = true)) })
                } else {
                  // O logotipo inteiro (a fresta, o facho com a poeira e o nome), sem fundo, na mesma linha
                  // das abas (pedido do Johan, 2026-11-13), com a letra do tamanho da das abas (ele achou o de
                  // 22sp grande demais). O logotipo fica à esquerda e as abas, encostadas à direita (pedido dele
                  // do mesmo dia): o nome da última aba termina na linha da borda direita dos cards.
                  // A Busca é só a lupa: fora da conta dos nomes, entra como uma aba de ícone.
                  val textLabels = remember(labels, tabIds) { labels.filterIndexed { index, _ -> tabIds[index] !in iconTabs } }
                  val iconCount = remember(tabIds) { tabIds.count { it in iconTabs } }
                  // O foco nas abas é a cor do tema (2026-12-13, pedido do Johan: o foco na cor do tema,
                  // como antes). Até a 1.0.26 era a versão clara dela, e no branco com vermelho, no
                  // vermelho e no prata com vermelho ela era quase o creme da aba aberta: não se via o
                  // foco chegar às abas. Na 1.0.27 a aba aberta ficou apagada para o foco clarear, e o
                  // Johan achou discreto demais.
                  val tabColors = TabDefaults.underlinedIndicatorTabColors(
                      contentColor = Look.Sub,
                      inactiveContentColor = Look.Sub,
                      selectedContentColor = Look.Text,
                      focusedContentColor = Look.Glow,
                      focusedSelectedContentColor = Look.Glow,
                  )
                  LogoAndTabs(textLabels, icons = iconCount, logo = { Wordmark(LogoSize.toFixedSp()) }, trailing = { UserButton(Modifier.photoFocus(selectedTab, side = false)) }) { fit ->
                    TabRow(
                        selectedTabIndex = selectedIndex,
                        modifier = menuFocus.entersAt(selectedTab)
                            .oneTabPerPress(android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT),
                        separator = { Spacer(Modifier.width(TabSeparator)) },
                        // A lupa não ganha a fresta embaixo (pedido do Johan: nela, a fresta fica do tamanho
                        // do ícone e destoa); escolhida, ela só fica mais grossa, como os nomes.
                        indicator = { positions, _ ->
                            if (tabIds.getOrNull(selectedIndex) !in iconTabs) positions.getOrNull(selectedIndex)?.let { SlitIndicator(it) }
                        },
                    ) {
                        tabs.forEachIndexed { index, (item, _) ->
                            Tab(
                                selected = item == tab,
                                onFocus = { onTab(item) },
                                onClick = { onTab(item) },
                                colors = tabColors,
                                modifier = tabFocus(item).reloadsOnOk(item, pressedTab, onReload),
                            ) {
                                if (item in iconTabs) {
                                    TabIcon(labels[index], selected = item == tab, size = fit.size)
                                } else {
                                    TabLabel(labels[index], selected = item == tab, fit = fit)
                                }
                            }
                        }
                    }
                  }
                }
                Spacer(Modifier.height(if (side) ContentGap else TabsGap))
                CompositionLocalProvider(LocalInitialFocus provides initialFocus, LocalTabsFocused provides tabsFocused) {
                    // Sair da lista para o menu (ou para as abas) e voltar devolve o foco ao mesmo card
                    // (pedido do Johan): até a 1.0.7 a volta caía no card mais perto do item do menu,
                    // quase sempre uma fileira acima, e a lista subia. Só aqui, na 1.0.8, não bastava:
                    // o que guarda o card é o focusRestorer na própria grade (VideoGrid e as outras
                    // listas das abas), que também segura o card composto enquanto o foco está fora.
                    Box(Modifier.fillMaxSize().focusRestorer().focusGroup()) { content(tab) }
                }
            }
        }
    }

    /** Isola a leitura de [tabsFocused] para mudar foco entre abas e grade não recompor [Home] nem [LogoAndTabs]. */
    @Composable
    private fun HomeBackHandler(
        tabsFocused: State<Boolean>,
        tab: HomeTab,
        homeTab: HomeTab,
        onTab: (HomeTab) -> Unit,
        homeFocus: FocusRequester,
        selectedTab: FocusRequester,
    ) {
        val focused = tabsFocused.value
        BackHandler(enabled = !focused || tab != homeTab) {
            if (focused) {
                onTab(homeTab)
                runCatching { homeFocus.requestFocus() }
            } else {
                runCatching { selectedTab.requestFocus() }
            }
        }
    }

    /**
     * O foco da foto do usuário ao lado das abas. Com as abas em cima, subir do conteúdo continua
     * parando na aba aberta (0.6.0), mesmo debaixo da foto: ela só se alcança andando pelas abas até
     * o fim. Com o menu lateral, subir da primeira fileira chega nela. Nos dois, a seta para a
     * esquerda volta para a aba aberta.
     */
    private fun Modifier.photoFocus(selected: FocusRequester, side: Boolean): Modifier =
        focusProperties {
            onEnter = {
                if (!side && requestedFocusDirection == FocusDirection.Up) selected.requestFocus()
            }
        }.focusGroup().onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (key.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT && event.type == KeyEventType.KeyDown) {
                runCatching { selected.requestFocus() }
                true
            } else {
                false
            }
        }

    /**
     * Nas abas, e no menu lateral, cada toque anda uma aba só: as repetições de uma seta segurada
     * ([keys]) não contam (1.0.11, pedido do Johan). Logo depois de ligar a TV, o controle às vezes
     * manda a soltura da tecla atrasada, o Android repete a seta como se ela estivesse segurada, e
     * um toque pulava duas ou três abas (das Inscrições direto para a Busca). Como cada aba troca a
     * página, andar uma por toque é o esperado.
     */
    private fun Modifier.oneTabPerPress(vararg keys: Int): Modifier =
        onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            val held = event.type == KeyEventType.KeyDown && key.repeatCount > 0 && key.keyCode in keys
            if (held && key.repeatCount == 1) Log.i(TAG, "tabs: held arrow ignored (${key.eventTime - key.downTime} ms)")
            held
        }

    /** OK nesta aba ([item]) recarrega a lista dela, se o OK desceu nela (ver [Home]). */
    private fun Modifier.reloadsOnOk(item: HomeTab, pressed: MutableState<HomeTab?>, onReload: (HomeTab) -> Unit): Modifier =
        onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (key.keyCode in OkKeys) {
                if (event.type == KeyEventType.KeyDown && key.repeatCount == 0) {
                    pressed.value = item
                } else if (event.type == KeyEventType.KeyUp) {
                    if (!key.isCanceled && pressed.value == item) onReload(item)
                    pressed.value = null
                }
            }
            false
        }

    /**
     * A largura do menu lateral, da borda da tela até o fio que o separa do conteúdo. Um pouco mais
     * estreito na 1.0.8 (pedido do Johan: os ícones estavam grandes), junto com [SideIconSize],
     * [SideFocusSize] e [SideItemHeight]; até a 1.0.7, 88, 24, 46 e 52.
     */
    private val SideMenuWidth = 80.dp

    /** O ícone de cada aba no menu lateral. */
    private val SideIconSize = 21.dp

    /** A área do foco em volta do ícone (sem desenho desde a 1.0.24: só o ícone muda de cor). */
    private val SideFocusSize = 40.dp

    /** A altura de cada item do menu lateral. */
    private val SideItemHeight = 46.dp

    /** O espaço entre a barra do título do menu lateral e o conteúdo. */
    private val ContentGap = 24.dp

    /** O espaço entre a linha das abas de cima e o conteúdo (ver [tabsScreenPadding]). */
    private val TabsGap = 12.dp

    /** O respiro em cima da grade de vídeos (para o contorno do card focado não ser cortado). */
    private val GridTop = 8.dp

    /**
     * O espaço entre a fresta do alto do menu e o primeiro item, calculado para o topo do círculo do
     * foco do primeiro item ficar na linha do topo da primeira fileira de miniaturas. A 1.0.8 alinhou
     * o desenho do ícone, e o círculo focado parecia subir; o Johan preferiu o bloco alinhado, como
     * era até a 1.0.7 (1.0.9).
     */
    private val SideFirstItemGap = ContentGap + GridTop - (SideItemHeight - SideFocusSize) / 2

    /** O espaço de cima do menu lateral e da barra do título, que ficam na mesma linha. */
    private val SideTop = 22.dp

    /** A altura da barra do título, a mesma da fresta com o facho no alto do menu. */
    private val SideTitleHeight = 30.dp

    /** O conteúdo ao lado do menu lateral: a margem da direita é a mesma das abas em cima. */
    private val sideScreenPadding = PaddingValues(start = 40.dp, end = 48.dp, top = SideTop)

    /** Largura da maior célula da grade de quatro colunas, para o Coil já acertar o tamanho. */
    @Composable
    internal fun tabThumbnailWidth(): State<Int> {
        val side = TvLayouts.current == TvLayout.SIDE_MENU
        val padding = if (side) sideScreenPadding else tabsScreenPadding
        val screen = LocalConfiguration.current.screenWidthDp.dp
        val direction = LayoutDirection.Ltr // A soma das duas margens é a mesma nos dois sentidos.
        val width = with(LocalDensity.current) {
            val reserved = padding.calculateLeftPadding(direction).roundToPx() +
                padding.calculateRightPadding(direction).roundToPx() +
                (if (side) SideMenuWidth.roundToPx() else 0) + 3 * GridGapX.roundToPx()
            (screen.roundToPx() - reserved + 3) / 4
        }
        return rememberUpdatedState(width)
    }

    /**
     * O menu lateral, como o trilho do tablet deitado: a fresta com o facho em cima e os ícones das
     * abas, com um fio separando do conteúdo. Como nas abas de cima, a aba muda com o
     * foco, e a aberta tem a fresta de luz ao lado. O foco acende o ícone na cor de destaque, sem fundo
     * (até a 1.0.23, um círculo claro).
     * [itemModifier] vai em cada item (o foco da aba aberta e o OK que recarrega). [tabs] são as
     * abas do usuário aberto, na ordem de [labels] (o convidado só tem a Busca).
     */
    @Composable
    private fun SideMenu(
        tab: HomeTab,
        onTab: (HomeTab) -> Unit,
        tabs: List<HomeTab>,
        labels: List<String>,
        itemModifier: (HomeTab) -> Modifier,
        modifier: Modifier,
    ) {
        val shownSideTabs = remember(tabs) { sideTabs.filter { it.first in tabs } }
        Box(Modifier.fillMaxHeight().width(SideMenuWidth)) {
            Column(
                modifier.fillMaxSize().padding(top = SideTop, bottom = SideTop),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BeamGlyph(Modifier.size(width = 40.dp, height = SideTitleHeight))
                Spacer(Modifier.height(SideFirstItemGap))
                shownSideTabs.forEach { (item, icon) ->
                    SideItem(item, icon, labels[tabs.indexOf(item)], item == tab, onTab, itemModifier(item))
                }
            }
            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(1.dp).background(Look.Hairline))
        }
    }

    @Composable
    private fun SideItem(item: HomeTab, icon: ImageVector, label: String, selected: Boolean, onTab: (HomeTab) -> Unit, modifier: Modifier) {
        var focused by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth().height(SideItemHeight), contentAlignment = Alignment.Center) {
            if (selected) LightSlit(Modifier.align(Alignment.CenterStart).padding(start = 9.dp).size(3.dp, 20.dp))
            // Só muda a cor do ícone. Não há fundo, borda ou escala para animar.
            Box(
                modifier = modifier.size(SideFocusSize)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (focused) onTab(item)
                    }
                    .semantics { this.selected = selected }
                    .then(TvButtonFocus)
                    .clickable(interactionSource = null, indication = null, role = Role.Tab) { onTab(item) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon, contentDescription = label, modifier = Modifier.size(SideIconSize),
                    tint = if (focused) Look.Glow else if (selected) Look.Text else Look.Sub,
                )
            }
        }
    }

    /**
     * O nome da aba aberta em cima do conteúdo, no menu lateral (como a barra de cima do tablet), com
     * [trailing] (a foto do usuário) no canto direito.
     */
    @Composable
    private fun TitleBar(title: String, trailing: @Composable () -> Unit) {
        Row(Modifier.fillMaxWidth().height(SideTitleHeight), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = TitleBarStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            trailing()
        }
    }

    /** [LogoAndTabs] já mediu os nomes em negrito. Reutilizar as larguras evita seis textos invisíveis. */
    private class TabFit(val size: TextUnit, val widths: Map<String, Dp>) {
        val bold = TypeScale.titleMedium.copy(fontSize = size, fontWeight = FontWeight.Bold)
        val light = TypeScale.titleMedium.copy(fontSize = size, fontWeight = FontWeight.Light)
    }

    @Composable
    private fun TabLabel(text: String, selected: Boolean, fit: TabFit) {
        Box(
            Modifier.padding(horizontal = TabLabelPadding, vertical = 6.dp).widthIn(min = fit.widths.getValue(text)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = if (selected) fit.bold else fit.light, maxLines = 1)
        }
    }

    /** As abas de cima que são só um ícone, sem o nome: a lupa da Busca (pedido do Johan, 2026-11-29). */
    private val iconTabs = setOf(HomeTab.SEARCH)

    /**
     * A altura da lupa em relação à letra dos nomes: a altura das maiúsculas da Outfit (0,69 a 0,71
     * do tamanho da letra), para ela ficar do tamanho dos nomes (pedido do Johan: com o ícone do
     * Material, de 1,3 vez a letra, ela parecia maior que as outras abas). A largura é a mesma.
     */
    private const val TabIconScale = 0.8f

    /**
     * A espessura do traço da lupa, em relação à letra: a das hastes da Outfit Light (0,07) e da Bold
     * (0,15), os pesos dos nomes das abas fora e dentro da escolhida ([TabLabel]).
     */
    private const val TabIconLight = 0.075f
    private const val TabIconBold = 0.13f

    /**
     * Uma aba de ícone ([iconTabs]): a lupa, desenhada do tamanho das maiúsculas dos nomes e
     * apoiada na mesma linha de base, com o mesmo respiro e a mesma altura de linha deles. Como os
     * nomes, ela fica mais grossa quando escolhida ([selected]). [label] é o nome para a
     * Acessibilidade.
     */
    @Composable
    private fun TabIcon(label: String, selected: Boolean, size: TextUnit) {
        val line = remember(size) { TypeScale.titleMedium.copy(fontSize = size, fontWeight = FontWeight.Bold) }
        val color = LocalContentColor.current
        val stroke = with(LocalDensity.current) { (size * if (selected) TabIconBold else TabIconLight).toPx() }
        Layout(
            content = {
                Text("", style = line, maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
                Canvas(Modifier) { drawSearchGlyph(color, stroke) }
            },
            modifier = Modifier.padding(horizontal = TabLabelPadding, vertical = 6.dp).semantics { contentDescription = label },
        ) { measurables, constraints ->
            val text = measurables[0].measure(constraints.copy(minWidth = 0))
            val side = (size * TabIconScale).roundToPx()
            val glyph = measurables[1].measure(androidx.compose.ui.unit.Constraints.fixed(side, side))
            val baseline = text[FirstBaseline].takeIf { it != androidx.compose.ui.layout.AlignmentLine.Unspecified } ?: text.height
            layout(side, text.height) {
                glyph.place(0, baseline - side)
            }
        }
    }

    /** A lupa num quadrado: o aro em cima à esquerda e o cabo descendo até o canto de baixo à direita. */
    private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSearchGlyph(color: Color, stroke: Float) {
        val side = size.minDimension
        // O aro ocupa 3/4 do lado, por fora do traço; o cabo sai dele a 45 graus.
        val outer = side * 0.75f
        val radius = (outer - stroke) / 2
        val center = Offset(outer / 2, outer / 2)
        drawCircle(color, radius, center, style = Stroke(stroke))
        val diagonal = 0.70710677f
        val from = center + Offset(diagonal, diagonal) * (radius + stroke / 2)
        val to = Offset(side - stroke / 2 * diagonal, side - stroke / 2 * diagonal)
        drawLine(color, from, to, strokeWidth = stroke, cap = StrokeCap.Round)
    }

    /** O espaço de cada lado do nome de uma aba. */
    private val TabLabelPadding = 12.dp

    /** O espaço entre uma aba e a outra, além do [TabLabelPadding] de cada uma. */
    private val TabSeparator = 2.dp

    /** O espaço mínimo entre o logotipo e o nome da primeira aba. */
    private val LogoGap = 40.dp

    /** O espaço entre o nome da última aba e a foto do usuário. */
    private val TrailingGap = 24.dp

    /**
     * A altura da letra do logotipo, a mesma das abas no tamanho normal. Ela não cresce com a letra
     * maior da Acessibilidade ([toFixedSp]), para sobrar espaço para os nomes das abas.
     */
    private val LogoSize = 16.dp

    @Composable
    private fun Dp.toFixedSp(): TextUnit = with(LocalDensity.current) { this@toFixedSp.toSp() }

    /**
     * O logotipo à esquerda e as abas encostadas à direita, sempre numa linha só (pedido do Johan,
     * 2026-11-13). Quando os nomes não cabem (num idioma de palavras mais longas, ou com a letra maior
     * da Acessibilidade), a letra das abas diminui até caberem todas, com pelo menos [LogoGap] entre o
     * logotipo e o nome da primeira. As abas passam [TabLabelPadding] da borda direita, para o nome da
     * última terminar na linha dos cards. [tabs] recebe o tamanho da letra dos nomes. [labels] são os
     * nomes das abas com nome; [icons], quantas são só um ícone ([TabIcon]), que cresce e diminui
     * junto com a letra.
     */
    @Composable
    private fun LogoAndTabs(
        labels: List<String>,
        icons: Int,
        logo: @Composable () -> Unit,
        trailing: @Composable () -> Unit,
        tabs: @Composable (TabFit) -> Unit,
    ) {
        val measurer = rememberTextMeasurer(cacheSize = 16)
        // O nome escolhido fica em bold, e cada aba já tem a largura do bold ([TabLabel]).
        val style = remember { TypeScale.titleMedium.copy(fontWeight = FontWeight.Bold) }
        // O tamanho que coube em cada largura, para não medir os nomes de novo a cada foco.
        val fitted = remember(labels, icons, measurer, LocalDensity.current) { HashMap<Int, TabFit>() }
        val count = labels.size + icons
        SubcomposeLayout { constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val logoPlaceables = subcompose("logo", logo).map { it.measure(loose) }
            val logoWidth = logoPlaceables.maxOfOrNull { it.width } ?: 0
            val trailingPlaceables = subcompose("trailing", trailing).map { it.measure(loose) }
            val trailingWidth = trailingPlaceables.maxOfOrNull { it.width } ?: 0
            // A foto encosta na borda direita dos cards, a [TrailingGap] do nome da última aba.
            val trailingRoom = if (trailingWidth > 0) trailingWidth + TrailingGap.roundToPx() else 0
            val padding = TabLabelPadding.roundToPx()
            // Cabe quando o começo do primeiro nome fica a [LogoGap] do logotipo.
            val room = constraints.maxWidth - logoWidth - LogoGap.roundToPx() - trailingRoom -
                (count * 2 - 2) * padding - (count - 1).coerceAtLeast(0) * TabSeparator.roundToPx()
            val fit = fitted.getOrPut(room) {
                val widths = HashMap<String, Dp>(labels.size)
                fun width(size: TextUnit): Int {
                    val bold = style.copy(fontSize = size)
                    return labels.sumOf {
                        val px = measurer.measure(it, bold, maxLines = 1, softWrap = false).size.width
                        widths[it] = px.toDp()
                        px
                    } + icons * (size * TabIconScale).roundToPx()
                }
                // Diminui de pouco em pouco: com a letra maior da Acessibilidade (Android 14+), a
                // letra pequena cresce mais que a grande, e a largura não cai na mesma proporção.
                var size = style.fontSize
                var width = width(size)
                var tries = 0
                while (width > room && size.value > style.fontSize.value * 0.4f && tries++ < 8) {
                    size = (size.value * room / width * 0.98f).coerceAtLeast(style.fontSize.value * 0.4f).sp
                    width = width(size)
                }
                TabFit(size, widths)
            }
            val tabPlaceables = subcompose("tabs") { tabs(fit) }.map { it.measure(loose) }
            val tabsWidth = tabPlaceables.maxOfOrNull { it.width } ?: 0
            val height = maxOf(
                logoPlaceables.maxOfOrNull { it.height } ?: 0,
                tabPlaceables.maxOfOrNull { it.height } ?: 0,
                trailingPlaceables.maxOfOrNull { it.height } ?: 0,
            )
            layout(constraints.maxWidth, height) {
                logoPlaceables.forEach { it.placeRelative(0, (height - it.height) / 2) }
                tabPlaceables.forEach { it.placeRelative(constraints.maxWidth - trailingRoom - tabsWidth + padding, (height - it.height) / 2) }
                trailingPlaceables.forEach { it.placeRelative(constraints.maxWidth - it.width, (height - it.height) / 2) }
            }
        }
    }

    /**
     * A foto do usuário aberto, no fim da linha das abas ou no canto da barra do título (pedido do
     * Johan, 2026-11-14). O foco não troca nada; OK abre o menu de troca ([UserMenu]). [modifier]
     * diz como o foco chega e sai dela ([photoFocus]).
     */
    @Composable
    internal fun UserButton(modifier: Modifier = Modifier) {
        val user by Users.current.collectAsStateWithLifecycle()
        var open by remember { mutableStateOf(false) }
        val label = stringResource(R.string.user_menu)
        val focusedBorder = remember(Look.accent) { Border(BorderStroke(2.dp, Look.GlowSoft), shape = CircleShape) }
        Box(modifier) {
            Card(
                onClick = { open = true },
                shape = CircleCardShape,
                colors = CardDefaults.colors(containerColor = Look.Surface),
                scale = UserCardScale,
                border = CardDefaults.border(focusedBorder = focusedBorder),
                // Do tamanho dela mesmo na barra do título do menu lateral, um pouco mais baixa.
                modifier = Modifier.requiredSize(UserPhotoSize).semantics { contentDescription = label },
            ) {
                UserPhoto(user, UserPhotoSize)
            }
            // Dentro da caixa da foto: o menu abre embaixo dela ([UnderPhoto]).
            if (open) UserMenu(user, onDismiss = { open = false })
        }
    }

    /** O tamanho da foto do usuário na linha das abas. */
    private val UserPhotoSize = 34.dp

    /**
     * O menu da foto, embaixo dela e alinhado pela direita, como o do celular (2026-12-05, pedido do
     * Johan: cada linha tinha um jeito, e o do celular ficou bom). O usuário aberto em cima (a foto e
     * o nome), um traço, e as linhas todas iguais, as mesmas dos outros menus da TV ([MenuItem]):
     * a foto ou o ícone do mesmo tamanho e o mesmo texto. Traços separam os canais inscritos (só na
     * TV, a primeira linha), as outras contas com o convidado e "Add account" e, por último, os
     * Ajustes (1.0.23). OK num usuário troca na hora; Voltar fecha.
     */
    @Composable
    private fun UserMenu(user: User?, onDismiss: () -> Unit) {
        val accounts by Users.accounts.collectAsStateWithLifecycle()
        val addAccount = LocalAddAccount.current
        val openChannels = LocalOpenSubscribedChannels.current
        val openSettings = LocalOpenSettings.current
        val others = remember(accounts, user?.slot, user?.guest) {
            accounts.filter { it.slot != user?.slot } + listOfNotNull(Users.guestUser.takeIf { user?.guest != true })
        }
        // O convidado não tem os canais inscritos nem os Ajustes ([homeTabs]).
        val signedIn = user != null && !user.guest
        val first = remember { FocusRequester() }
        val gap = with(LocalDensity.current) { UserMenuGap.roundToPx() }
        val maxHeight = LocalConfiguration.current.screenHeightDp.dp - UserMenuRoom
        val dim = sleepDim(tv = true)
        Popup(
            popupPositionProvider = remember(gap) { UnderPhoto(gap) },
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true),
        ) {
            Column(
                Modifier.width(UserMenuWidth)
                    .heightIn(max = maxHeight)
                    .sleepDim(dim, MenuShape)
                    // Sem nada passando por baixo: o menu é maior que os outros e fica sobre a grade.
                    .background(Floating.copy(alpha = 1f), MenuShape)
                    .border(1.dp, Look.Hairline, MenuShape)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // O usuário aberto, em cima, maior; o meio da foto alinhado com o das fotos da lista.
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    UserPhoto(user, UserMenuPhotoSize)
                    Text(
                        userName(user),
                        style = UserMenuNameStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 14.dp),
                    )
                }
                UserMenuLine()
                if (signedIn) {
                    // Os canais inscritos (pedido do Johan, 2026-11-29): na TV, a primeira linha do
                    // menu, porque as abas de cima não têm a barra com o nome onde o celular põe o ícone.
                    UserMenuRow(stringResource(R.string.subscribed_channels), Modifier.focusRequester(first), leading = { UserMenuIcon(Icons.Outlined.Groups) }) {
                        onDismiss()
                        openChannels()
                    }
                    UserMenuLine()
                }
                others.forEachIndexed { index, other ->
                    UserMenuRow(
                        userName(other),
                        if (index == 0 && !signedIn) Modifier.focusRequester(first) else Modifier,
                        leading = { UserPhoto(other, UserMenuLeadingSize) },
                    ) {
                        onDismiss()
                        AppScope.launch { Users.switchTo(other) }
                    }
                }
                UserMenuRow(
                    stringResource(R.string.user_add),
                    if (others.isEmpty() && !signedIn) Modifier.focusRequester(first) else Modifier,
                    leading = { UserMenuIcon(Icons.Outlined.PersonAdd) },
                ) {
                    onDismiss()
                    addAccount()
                }
                if (signedIn) {
                    UserMenuLine()
                    UserMenuRow(stringResource(R.string.tab_settings), leading = { UserMenuIcon(Icons.Outlined.Tune) }) {
                        onDismiss()
                        openSettings()
                    }
                }
            }
            // Dentro do popup: a janela dele já existe quando o foco é pedido.
            LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
        }
    }

    /** Uma linha do menu da foto: a de todos os menus da TV, com a foto ou o ícone num lugar de 28 dp. */
    @Composable
    private fun UserMenuRow(text: String, modifier: Modifier = Modifier, leading: @Composable () -> Unit, onClick: () -> Unit) {
        MenuItem(
            text = text,
            supporting = null,
            leading = { Box(Modifier.size(UserMenuLeadingSize), contentAlignment = Alignment.Center) { leading() } },
            // Mais baixa que o padrão com ícone (56 dp), como as linhas do menu do celular.
            modifier = modifier.padding(horizontal = 8.dp).height(UserMenuRowHeight),
            onClick = onClick,
        )
    }

    /** Um ícone do menu da foto, na cor do texto mais apagada (escuro com o foco, como o texto). */
    @Composable
    private fun UserMenuIcon(icon: ImageVector) {
        Icon(icon, contentDescription = null, tint = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.size(24.dp))
    }

    /** O traço entre os grupos do menu da foto, de uma borda à outra, como no celular. */
    @Composable
    private fun UserMenuLine() {
        Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(Look.Outline))
    }

    /** Põe o menu da foto embaixo dela, alinhado pela direita da foto (no canto da tela, como no celular). */
    private class UnderPhoto(private val gap: Int) : PopupPositionProvider {
        override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
            val x = (anchorBounds.right - popupContentSize.width).coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
            val y = (anchorBounds.bottom + gap).coerceAtMost(windowSize.height - popupContentSize.height).coerceAtLeast(0)
            return IntOffset(x, y)
        }
    }

    private val UserMenuWidth = 300.dp
    private val UserMenuGap = 12.dp

    /** O que fica de fora da altura do menu: a linha das abas em cima e um respiro embaixo. */
    private val UserMenuRoom = 96.dp
    private val UserMenuPhotoSize = 40.dp
    private val UserMenuLeadingSize = 28.dp
    private val UserMenuRowHeight = 52.dp
    private val UserMenuNameStyle = TypeScale.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp)

    /** O nome de um usuário no menu e nos Ajustes ("Guest" no convidado). */
    @Composable
    private fun userName(user: User?): String =
        if (user == null || user.guest) stringResource(R.string.user_guest) else user.name.orEmpty().ifBlank { "?" }

    /**
     * A foto de um usuário: a da conta (sem foto, a inicial num círculo), ou um boneco num círculo
     * contornado no convidado (como no celular; sem o contorno, o círculo sumia no fundo do menu).
     */
    @Composable
    private fun UserPhoto(user: User?, size: Dp) {
        val name = user?.name.orEmpty()
        val guest = user == null || user.guest
        val circle = Modifier.size(size).clip(CircleShape)
        Box(if (guest) circle.background(Look.SurfaceHigh).border(1.dp, Look.Outline, CircleShape) else circle.background(Look.monogramTone(name)), contentAlignment = Alignment.Center) {
            when {
                user == null || user.guest -> Icon(Icons.Outlined.Person, contentDescription = null, tint = Look.Sub, modifier = Modifier.size(size * 0.62f))
                user.photo != null -> AsyncImage(model = user.photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else -> Text(monogramOf(name), style = MaterialTheme.typography.labelLarge.copy(fontSize = (size.value * 0.45f).sp), color = Look.Text)
            }
        }
    }

    /** A fresta de luz embaixo da aba escolhida, que anda junto quando a aba muda. */
    @Composable
    private fun SlitIndicator(position: androidx.compose.ui.unit.DpRect) {
        val width = 14.dp
        val left = animateDpAsState(position.left + (position.right - position.left - width) / 2, label = "slit")
        LightSlit(
            Modifier.fillMaxWidth().wrapContentSize(Alignment.BottomStart)
                .offset { IntOffset(left.value.roundToPx(), 0) }
                .size(width, 3.dp),
        )
    }

    @Composable
    override fun Feed(vm: FeedViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        val initialFocus = LocalInitialFocus.current
        Loadable(state, onRetry = { initialFocus.value = true; vm.reload() }, focusRetry = initialFocus.value) { content ->
            VideoGrid(
                content = content,
                emptyText = stringResource(R.string.feed_empty),
                onNearEnd = vm::loadMore,
                onPlay = onPlay,
                onOpenChannel = onOpenChannel,
                takeFocus = initialFocus.value,
                onFocusTaken = { initialFocus.value = false },
            )
        }
    }

    @Composable
    override fun Recommended(vm: RecommendedViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        // Com a aba na tela, a lista nova entra abaixo do que já foi visto ([RecommendedViewModel.onScreen]).
        DisposableEffect(vm) {
            vm.onScreen(true)
            onDispose { vm.onScreen(false) }
        }
        Loadable(state, onRetry = vm::reload) { content ->
            VideoGrid(content, stringResource(R.string.recommended_empty), vm::loadMore, onPlay, onOpenChannel, takeFocus = false, onFocusTaken = {}, onSeen = vm::seen)
        }
    }

    @Composable
    override fun Explore(vm: ExploreViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        val filters by vm.filters.collectAsStateWithLifecycle()
        val showIntro by vm.showIntro.collectAsStateWithLifecycle()
        val channels by vm.channels.collectAsStateWithLifecycle()
        val choices = remember(filters) { exploreFilterChoices(filters) }
        // A aba abriu de verdade (ela carrega por trás antes disso): o próximo sorteio pode ser preparado.
        LaunchedEffect(Unit) { vm.seen() }
        Column(Modifier.fillMaxSize()) {
            ExploreHeader(channels, choices, onFilters = vm::setFilters, onOpenChannel = onOpenChannel)
            Spacer(Modifier.height(14.dp))
            Loadable(state, onRetry = vm::reload) { content ->
                val empty = stringResource(if (filters.isDefault) R.string.explore_empty else R.string.explore_filtered_empty)
                VideoGrid(content, empty, vm::loadMore, onPlay, onOpenChannel, takeFocus = false, onFocusTaken = {})
            }
        }
        // Só na primeira vez (enquanto os primeiros vídeos carregam): o que é a Explore.
        if (showIntro) ExploreIntro(onDismiss = vm::dismissIntro)
    }

    /**
     * A linha de cima da Explore: as fotos dos canais deste sorteio à esquerda e os filtros à direita
     * (os filtros desde a 1.0.22, como nos Relacionados; as fotos desde a 1.0.24, ideia do Johan para
     * o espaço vazio, como a Busca tem o campo nessa linha). As fotos têm a altura dos filtros e vêm
     * na ordem da grade, só as que couberem; OK numa abre o canal, e o foco mostra o nome ao lado.
     */
    @Composable
    internal fun ExploreHeader(
        channels: List<Channel>,
        choices: List<SearchFilterChoice>,
        onFilters: (SearchFilters) -> Unit,
        onOpenChannel: (Channel) -> Unit,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ExploreChannels(channels, onOpenChannel, Modifier.weight(1f))
            Spacer(Modifier.width(20.dp))
            FilterButtons(choices, onChange = onFilters)
        }
    }

    @Composable
    private fun ExploreChannels(channels: List<Channel>, onOpen: (Channel) -> Unit, modifier: Modifier) {
        val focused = remember { mutableStateOf<String?>(null) }
        BoxWithConstraints(modifier.height(ExploreAvatarSize)) {
            // Sobra espaço para o nome do canal com foco depois da última foto.
            val fit = ((maxWidth - ExploreNameRoom + ExploreAvatarGap) / (ExploreAvatarSize + ExploreAvatarGap)).toInt().coerceAtLeast(0)
            val shown = remember(channels, fit) { if (channels.size > fit) channels.subList(0, fit) else channels }
            Row(
                Modifier.fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ExploreAvatarGap),
            ) {
                shown.forEach { channel ->
                    key(channel.id) {
                        ExploreAvatar(channel, onClick = { onOpen(channel) }) { has ->
                            if (has) focused.value = channel.id else if (focused.value == channel.id) focused.value = null
                        }
                    }
                }
                FocusedChannelName(shown, focused)
            }
        }
    }

    /** Isola o nome do canal com foco para mover o D-pad entre avatares não recompor todas as fotos. */
    @Composable
    private fun FocusedChannelName(channels: List<Channel>, focused: State<String?>) {
        val id = focused.value ?: return
        channels.firstOrNull { it.id == id }?.let { channel ->
            Text(
                channel.title,
                style = MaterialTheme.typography.labelLarge,
                color = Look.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }

    /** A foto de um canal na linha da Explore: o contorno claro no foco, como a foto do usuário. */
    @Composable
    private fun ExploreAvatar(channel: Channel, onClick: () -> Unit, onFocus: (Boolean) -> Unit) {
        val focusedBorder = remember(Look.accent) { Border(BorderStroke(2.dp, Look.GlowSoft), shape = CircleShape) }
        Card(
            onClick = onClick,
            shape = CircleCardShape,
            colors = CardDefaults.colors(containerColor = Look.monogramTone(channel.title)),
            scale = UserCardScale,
            border = CardDefaults.border(focusedBorder = focusedBorder),
            modifier = Modifier.size(ExploreAvatarSize).onFocusChanged { onFocus(it.isFocused) }.semantics { contentDescription = channel.title },
        ) {
            ChannelPhoto(channel.title, channel.thumbnailUrl, MaterialTheme.typography.labelLarge)
        }
    }

    /** As fotos da linha da Explore: da altura dos filtros ([FilterButtons]) e da foto do usuário. */
    private val ExploreAvatarSize = 34.dp
    private val ExploreAvatarGap = 10.dp

    /** O espaço reservado para o nome do canal com foco, depois das fotos. */
    private val ExploreNameRoom = 180.dp

    @Composable
    private fun ExploreIntro(onDismiss: () -> Unit) {
        val button = remember { FocusRequester() }
        val dim = sleepDim(tv = true)
        Dialog(onDismissRequest = onDismiss) {
            Surface(shape = DialogShape, modifier = Modifier.width(560.dp).sleepDim(dim, DialogShape)) {
                Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.tab_explore), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.explore_intro_tv), style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = onDismiss, modifier = Modifier.focusRequester(button)) { Text(stringResource(R.string.got_it)) }
                }
            }
            // Dentro do diálogo: a janela dele já existe quando o foco é pedido.
            LaunchedEffect(Unit) { runCatching { button.requestFocus() } }
        }
    }

    @Composable
    override fun History(vm: HistoryViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        val res = LocalResources.current
        Loadable(state, onRetry = vm::reload) { content ->
            VideoGrid(
                content,
                stringResource(R.string.history_empty),
                vm::loadMore,
                onPlay,
                onOpenChannel,
                takeFocus = false,
                onFocusTaken = {},
                onRemove = { video ->
                    vm.remove(video) { Notices.show(res.getString(R.string.history_remove_failed, it)) }
                    Notices.show(res.getString(R.string.history_removed))
                },
                removeLabel = stringResource(R.string.history_remove),
            )
        }
    }

    @Composable
    override fun Search(
        vm: SearchViewModel,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
    ) {
        LaunchedEffect(vm) { vm.loadRecent() }
        val text = rememberSaveable { mutableStateOf(vm.query.value) }
        val onKey = remember(vm) {
            { cap: TvKeyboard.Cap ->
                val next = TvKeyboard.apply(text.value, cap)
                if (text.value != next) {
                    text.value = next
                    vm.type(next)
                }
            }
        }
        val keys = remember { FocusRequester() }
        val submit = remember(vm, keys) {
            { query: String ->
                // A sugestão ou busca recente que recebeu OK vai sair da tela.
                keys.requestFocus()
                text.value = query
                vm.search(query)
            }
        }
        // A busca é a tela inicial do convidado. A primeira tecla já serve para digitar.
        val initialFocus = LocalInitialFocus.current
        LaunchedEffect(keys) {
            if (initialFocus.value) {
                withFrameNanos { }
                if (initialFocus.value && keys.requestFocus()) initialFocus.value = false
            }
        }
        // Abrir um resultado da busca que veio sozinha a guarda nas buscas recentes.
        val play = remember(vm, onPlay) { { video: Video -> vm.keep(); onPlay(video) } }
        val channel = remember(vm, onOpenChannel) { { c: Channel -> vm.keep(); onOpenChannel(c) } }
        val playlist = remember(vm, onOpenPlaylist) { { p: Playlist -> vm.keep(); onOpenPlaylist(p) } }

        // O teclado à esquerda, as sugestões embaixo dele e os resultados à direita (opção A, escolhida
        // pelo Johan em 2026-12-11; a B era o teclado do celular numa faixa em cima).
        Row(Modifier.fillMaxSize().downEntersKeys(keys)) {
            SearchKeyboard(text, stringResource(R.string.search_hint), vm.suggestions, keys, onKey = onKey, onSuggestion = submit)
            Spacer(Modifier.width(32.dp))
            SearchResultsPane(vm, text, play, channel, playlist, submit, keys, Modifier.weight(1f))
        }
    }

    /** Isola filtros, recentes e resultados da Busca para digitar no teclado não recompor a grade (nem vice-versa). */
    @Composable
    private fun SearchResultsPane(
        vm: SearchViewModel,
        text: State<String>,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
        onSearch: (String) -> Unit,
        keys: FocusRequester,
        modifier: Modifier,
    ) {
        val filters by vm.filters.collectAsStateWithLifecycle()
        val results by vm.results.collectAsStateWithLifecycle()
        val recent by vm.recent.collectAsStateWithLifecycle()
        val choices = remember(filters) { searchFilterChoices(filters) }
        val retry = remember { FocusRequester() }
        val filterBar = remember { FocusRequester() }
        val shown = results
        // Na TV a primeira opção de filtro fica mais perto do teclado que a mensagem de erro.
        // Direita da última tecla deve alcançar a ação, independentemente da altura da fileira.
        Column(
            modifier.onFocusChanged { if (it.hasFocus) vm.settle() }
                .focusProperties {
                    onEnter = {
                        if (shown is UiState.Error && requestedFocusDirection == FocusDirection.Right) retry.requestFocus()
                    }
                }.focusGroup(),
        ) {
            FilterButtons(
                choices, onChange = vm::setFilters,
                modifier = Modifier.focusRequester(filterBar).focusProperties { if (shown is UiState.Error) down = retry },
            )
            Spacer(Modifier.height(14.dp))
            if (shown != null) {
                Loadable(
                    shown, onRetry = { keys.requestFocus(); vm.search(text.value) }, columns = 3,
                    modifier = Modifier.focusRequester(retry).focusProperties {
                        left = keys
                        up = filterBar
                    },
                ) { data ->
                    SearchResults(data, vm::loadMore, onPlay, onOpenChannel, onOpenPlaylist, keys, columns = 3)
                }
            } else if (recent.isNotEmpty() && text.value.isBlank()) {
                RecentSearchList(recent, onSearch = onSearch, onClear = {
                    keys.requestFocus()
                    vm.clearRecent()
                })
            } else {
                Text(
                    pluralStringResource(R.plurals.search_tv_hint, SearchSession.MIN_CHARS, SearchSession.MIN_CHARS),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Look.Sub,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }

    /** A largura do teclado da Busca ao lado dos resultados: seis teclas de 40 dp. */
    private val KeyboardWidth = 264.dp

    /**
     * A coluna da esquerda da Busca e da Music: o texto digitado, o teclado do app ([TvKeyboard]) e,
     * embaixo, até quatro sugestões. As setas saem pela direita para os resultados.
     */
    @Composable
    private fun SearchKeyboard(
        text: State<String>,
        placeholder: String,
        suggestions: StateFlow<List<String>>,
        keys: FocusRequester,
        onKey: (TvKeyboard.Cap) -> Unit,
        onSuggestion: (String) -> Unit,
    ) {
        Column(Modifier.width(KeyboardWidth)) {
            QueryLine(text, placeholder, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            // Voltando dos resultados (ou das abas), o foco volta para a última tecla.
            TvKeyboard.Keys(TvKeyboard.Alphabet, onKey = onKey, modifier = Modifier.focusRequester(keys).focusRestorer().focusGroup())
            Spacer(Modifier.height(10.dp))
            SuggestionsColumn(suggestions, onSuggestion)
        }
    }

    /** Isola as sugestões para atualizações de rede recomporem só as 4 linhas, sem tocar nas 39 teclas. */
    @Composable
    private fun SuggestionsColumn(suggestionsFlow: StateFlow<List<String>>, onSuggestion: (String) -> Unit) {
        val suggestions by suggestionsFlow.collectAsStateWithLifecycle()
        if (suggestions.isEmpty()) return
        // Em janelas mais baixas, a última sugestão ainda fica alcançável pela seta.
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            suggestions.take(MAX_SUGGESTIONS).forEach { suggestion ->
                key(suggestion) {
                    TvKeyboard.Suggestion(suggestion, Modifier.fillMaxWidth()) { onSuggestion(suggestion) }
                }
            }
        }
    }

    /** Quantas sugestões cabem embaixo do teclado. */
    private const val MAX_SUGGESTIONS = 4

    /**
     * Descer das abas para a Busca ou a Music entra no teclado, e não no que estiver mais perto da aba
     * (da lupa, os filtros; da Music, os clipes do meio da tela).
     */
    private fun Modifier.downEntersKeys(keys: FocusRequester) =
        focusProperties {
            onEnter = { if (requestedFocusDirection == FocusDirection.Down) keys.requestFocus() }
        }.focusGroup()

    /**
     * O texto digitado no teclado do app, numa caixa como a do campo de antes, com o cursor no fim.
     * Não recebe o foco: as setas vão do teclado direto para as abas.
     */
    @Composable
    private fun QueryLine(textState: State<String>, placeholder: String, modifier: Modifier = Modifier) {
        val text = textState.value
        val colors = MaterialTheme.colorScheme
        Row(
            modifier
                .background(colors.surfaceVariant, FieldShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (text.isEmpty()) {
                Box(Modifier.width(2.dp).height(22.dp).background(Look.Glow))
                Spacer(Modifier.width(6.dp))
                Text(placeholder, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                // O começo some quando o texto passa da caixa: o fim, onde se digita, fica à vista.
                Text(
                    text,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.StartEllipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(Modifier.padding(start = 2.dp).width(2.dp).height(22.dp).background(Look.Glow))
            }
        }
    }

    /**
     * As últimas buscas, na Busca ainda vazia (1.0.22, pedido do Johan): OK numa delas busca de novo,
     * sem digitar com o controle. A última linha apaga todas. Ver [ytslim.data.RecentSearches].
     */
    @Composable
    private fun RecentSearchList(recent: List<String>, onSearch: (String) -> Unit, onClear: () -> Unit) = TabList { focus ->
        Column(Modifier.fillMaxSize()) {
            Text(
                stringResource(R.string.search_recent),
                style = MaterialTheme.typography.labelLarge,
                color = Look.Sub,
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
            )
            LazyColumn(
                modifier = focus.widthIn(max = 560.dp).focusRestorer(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(recent, key = { it }) { query ->
                    MenuItem(
                        text = query,
                        supporting = null,
                        leading = { Icon(Icons.Outlined.History, contentDescription = null, tint = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.size(20.dp)) },
                        modifier = Modifier.height(44.dp),
                    ) { onSearch(query) }
                }
                // Toda consulta é uma String, inclusive a palavra "clear".
                item(key = 0) {
                    MenuItem(
                        text = stringResource(R.string.search_recent_clear),
                        supporting = null,
                        leading = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.size(20.dp)) },
                        modifier = Modifier.height(44.dp),
                    ) { onClear() }
                }
            }
        }
    }

    /**
     * A aba Music (pedido do Johan, 2026-12-03): a busca só de vídeos e, antes de buscar, os clipes do
     * Histórico. OK num clipe começa a rádio de clipes parecidos.
     */
    @Composable
    override fun Music(vm: MusicViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val text = rememberSaveable { mutableStateOf(vm.query.value) }
        val onKey = remember(vm) {
            { cap: TvKeyboard.Cap ->
                val next = TvKeyboard.apply(text.value, cap)
                if (text.value != next) {
                    text.value = next
                    vm.type(next)
                }
            }
        }
        val keys = remember { FocusRequester() }
        val submit = remember(vm, keys) {
            { query: String ->
                // A sugestão ou busca recente que recebeu OK vai sair da tela.
                keys.requestFocus()
                text.value = query
                vm.search(query)
            }
        }
        // O mesmo teclado da Busca (2026-12-11): os clipes vêm sozinhos enquanto digita.
        Row(Modifier.fillMaxSize().downEntersKeys(keys)) {
            SearchKeyboard(text, stringResource(R.string.music_search_hint), vm.suggestions, keys, onKey = onKey, onSuggestion = submit)
            Spacer(Modifier.width(32.dp))
            MusicResultsPane(vm, text, onPlay, onOpenChannel, keys, Modifier.weight(1f))
        }
    }

    /** Isola o histórico e os resultados da Music para digitar no teclado não recompor a grade (nem vice-versa). */
    @Composable
    private fun MusicResultsPane(
        vm: MusicViewModel,
        text: State<String>,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        keys: FocusRequester,
        modifier: Modifier,
    ) {
        val shelf by vm.shelf.collectAsStateWithLifecycle()
        val results by vm.results.collectAsStateWithLifecycle()
        Box(modifier.onFocusChanged { if (it.hasFocus) vm.settle() }) {
            val found = results
            if (found != null) {
                Loadable(
                    found, onRetry = { keys.requestFocus(); vm.search(text.value) }, columns = 3,
                    modifier = Modifier.focusProperties { left = keys },
                ) { data ->
                    MusicGrid(data.videos, { if (!data.moreFailed) vm.loadMore() }, onPlay, onOpenChannel, columns = 3) {
                        searchFooter(data.videos.isEmpty(), data.hasMore, data.loadingMore, data.moreFailed, keys, vm::loadMore)
                    }
                }
            } else {
                // Antes de buscar, os clipes do histórico, sem título nem texto (pedido do Johan, 2026-12-03),
                // até fechar a última linha inteira (2026-12-11; com três colunas ao lado do teclado, 48 clipes).
                MusicGrid(shelf.fromHistory.orEmpty(), onNearEnd = {}, onPlay, onOpenChannel, columns = 3, fullRows = true)
            }
        }
    }

    /**
     * Os clipes da Music em [columns] colunas, com o [footer] embaixo. [fullRows]: o histórico, que
     * vai até a última linha inteira ([MusicShelf.fullRows], 48 na TV).
     */
    @Composable
    private fun MusicGrid(
        videos: List<Video>,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        columns: Int = 4,
        fullRows: Boolean = false,
        footer: LazyGridScope.() -> Unit = {},
    ) = TabList { focus ->
        val grid = rememberLazyGridState()
        val shown = if (fullRows) rememberFullRows(grid, videos) else videos
        NearEnd(grid, shown.size, onNearEnd)
        PrefetchThumbnails(shown, grid)
        val savedIds = SavedVideos.ids.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val navigation = rememberTvGridFocus(grid, columns, shown)
        MediaGrid(state = grid, columns = columns, modifier = focus.then(navigation.keys).focusRestorer()) {
            itemsIndexed(shown, key = { _, video -> video.id }, contentType = { _, _ -> "video" }) { index, video ->
                VideoCard(
                    video, savedIds = savedIds, scope = scope, onOpenChannel = onOpenChannel,
                    modifier = Modifier.gridItem(navigation, video.id, index), onPlay = onPlay,
                )
            }
            footer()
        }
    }

    /** Se a página inteira foi filtrada, não existe um card para disparar NearEnd. */
    private fun LazyGridScope.searchFooter(
        empty: Boolean, hasMore: Boolean, loading: Boolean, failed: Boolean,
        keys: FocusRequester, onMore: () -> Unit,
    ) {
        if (!empty && !failed) return
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "searchFooter") {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                if (loading || !hasMore) {
                    Text(stringResource(if (loading) R.string.loading else R.string.search_empty), style = MaterialTheme.typography.titleMedium)
                } else {
                    val focus = LocalFocusManager.current
                    OutlinedButton(
                        onClick = {
                            // O botão vai desaparecer. Devolve o foco à grade ou ao teclado antes do pedido.
                            if (empty || !focus.moveFocus(FocusDirection.Up)) keys.requestFocus()
                            onMore()
                        },
                        // Sem cards, a seta não deve cair no filtro mais perto do botão.
                        modifier = Modifier.focusProperties { if (empty) left = keys },
                    ) { Text(stringResource(if (failed) R.string.retry else R.string.load_more)) }
                }
            }
        }
    }

    /**
     * Os filtros (Explore, Busca e Relacionados): cada botão abre a lista dos valores, com o atual em
     * foco. Desde a 1.0.22 (pedido do Johan) são pequenos como os do celular: no padrão, só o nome
     * ("Duration ▾"); mudado, o valor ("Over 20 minutes ▾"). Antes eram maiores, com "nome: valor".
     */
    @Composable
    internal fun FilterButtons(choices: List<SearchFilterChoice>, onChange: (SearchFilters) -> Unit, modifier: Modifier = Modifier) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            choices.forEach { choice ->
                key(choice.label) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        val label = if (choice.isDefault) stringResource(choice.label) else choice.selected.text()
                        // Leves (2026-11-03): sem contorno, num cinza um pouco mais claro que o fundo; o filtro
                        // mudado fica na cor de destaque, e o foco, creme como os outros botões da TV.
                        Button(
                            onClick = { open = true },
                            colors = ButtonDefaults.colors(
                                containerColor = if (choice.isDefault) Look.Surface else Look.Glow.copy(alpha = 0.16f),
                                contentColor = if (choice.isDefault) Look.Sub else Look.Fill,
                                focusedContainerColor = Look.Text,
                                focusedContentColor = Look.Ground,
                            ),
                            contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 0.dp, bottom = 0.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.padding(start = 2.dp).size(20.dp))
                        }
                        if (open) {
                            FilterMenu(choice, onDismiss = { open = false }) { picked ->
                                open = false
                                onChange(picked)
                            }
                        }
                    }
                }
            }
        }
    }

    /** A lista de valores de um filtro, embaixo do botão. "Voltar" fecha sem mudar. */
    @Composable
    private fun FilterMenu(choice: SearchFilterChoice, onDismiss: () -> Unit, onPick: (SearchFilters) -> Unit) {
        val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
        val selected = choice.options.indexOfFirst { it.selected }.coerceAtLeast(0)
        val focus = remember { FocusRequester() }
        val list = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 2).coerceAtLeast(0))
        val dim = sleepDim(tv = true)
        Popup(
            popupPositionProvider = remember(gap) { BelowAnchor(gap) },
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true),
        ) {
            LazyColumn(
                state = list,
                modifier = Modifier.width(260.dp).heightIn(max = 420.dp)
                    .sleepDim(dim, MenuShape)
                    .background(Floating, MenuShape)
                    .border(1.dp, Look.Hairline, MenuShape),
                contentPadding = PaddingValues(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(choice.options) { index, option ->
                    var itemFocused by remember { mutableStateOf(false) }
                    MenuItem(
                        text = option.text(),
                        supporting = null,
                        leading = {
                            if (option.selected) Icon(Icons.Filled.Check, contentDescription = null, tint = if (itemFocused) Look.OnGlow else Look.Glow, modifier = Modifier.size(20.dp))
                            else Spacer(Modifier.size(20.dp))
                        },
                        modifier = (if (index == selected) Modifier.focusRequester(focus) else Modifier).height(44.dp).onFocusChanged { itemFocused = it.isFocused },
                    ) { onPick(option.filters) }
                }
            }
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        }
    }

    /** Põe a lista embaixo do botão (ou em cima, se não couber). */
    private class BelowAnchor(private val gap: Int) : PopupPositionProvider {
        override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
            // Alinhada pela esquerda do botão; se passar da tela (os filtros à direita), pela direita dele.
            val fits = anchorBounds.left + popupContentSize.width <= windowSize.width
            val x = (if (fits) anchorBounds.left else anchorBounds.right - popupContentSize.width)
                .coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
            val below = anchorBounds.bottom + gap
            val y = if (below + popupContentSize.height <= windowSize.height) below
            else (anchorBounds.top - gap - popupContentSize.height).coerceAtLeast(0)
            return IntOffset(x, y)
        }
    }

    @Composable
    private fun SearchResults(
        data: SearchViewModel.Results,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
        keys: FocusRequester,
        columns: Int = 4,
    ) = TabList { focus ->
        val grid = rememberLazyGridState()
        NearEnd(grid, data.items.size, { if (!data.moreFailed) onNearEnd() })
        PrefetchSearchThumbnails(data.items, grid)
        val savedIds = SavedVideos.ids.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val navigation = rememberTvGridFocus(grid, columns, data.items)
        MediaGrid(state = grid, columns = columns, modifier = focus.then(navigation.keys).focusRestorer()) {
            itemsIndexed(
                data.items,
                key = { _, item -> item.key },
                contentType = { _, item ->
                    when (item) {
                        is SearchItem.VideoItem -> "video"
                        is SearchItem.ChannelItem -> "channel"
                        is SearchItem.PlaylistItem -> "playlist"
                    }
                },
            ) { index, item ->
                val modifier = Modifier.gridItem(navigation, item.key, index)
                when (item) {
                    is SearchItem.VideoItem -> VideoCard(
                        item.video, savedIds = savedIds, scope = scope, onOpenChannel = onOpenChannel,
                        modifier = modifier, onPlay = onPlay,
                    )
                    is SearchItem.ChannelItem -> ChannelCard(item.channel, modifier) { onOpenChannel(item.channel) }
                    is SearchItem.PlaylistItem -> MediaCard(
                        modifier = modifier,
                        title = item.playlist.title,
                        subtitle = item.playlist.info,
                        imageUrl = item.playlist.thumbnailUrl,
                        badge = null,
                        onClick = { onOpenPlaylist(item.playlist) },
                    )
                }
            }
            searchFooter(data.items.isEmpty(), data.hasMore, data.loadingMore, data.moreFailed, keys, onNearEnd)
        }
    }

    @Composable
    override fun Playlists(vm: PlaylistsViewModel, onOpen: (Playlist) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        Loadable(state, onRetry = vm::reload) { playlists -> PlaylistGrid(playlists, onOpen) }
    }

    @Composable
    internal fun PlaylistGrid(playlists: List<Playlist>, onOpen: (Playlist) -> Unit) = TabList { focus ->
        val grid = rememberLazyGridState()
        val navigation = rememberTvGridFocus(grid, columns = 4, items = playlists)
        MediaGrid(state = grid, modifier = focus.then(navigation.keys).focusRestorer()) {
            itemsIndexed(playlists, key = { _, p -> p.browseId }) { index, playlist ->
                MediaCard(
                    modifier = Modifier.gridItem(navigation, playlist.browseId, index),
                    title = playlist.title,
                    subtitle = playlist.info,
                    imageUrl = playlist.thumbnailUrl,
                    badge = null,
                    onClick = { onOpen(playlist) },
                )
            }
        }
    }

    @Composable
    override fun Settings(
        vm: SettingsViewModel,
        onOpenPlaylists: () -> Unit,
        onOpenTopics: () -> Unit,
        onOpenTopicLists: () -> Unit,
        onAddAccount: () -> Unit,
    ) {
        val settings by vm.settings.collectAsStateWithLifecycle()
        val user by vm.user.collectAsStateWithLifecycle()
        val accounts by vm.accounts.collectAsStateWithLifecycle()
        val ownPlaylists by vm.ownPlaylists.collectAsStateWithLifecycle()
        val appIcon by vm.appIcon.collectAsStateWithLifecycle()
        var choosingTarget by rememberSaveable { mutableStateOf(false) }
        val context = LocalContext.current
        val activity = context.findActivity()
        val currentLanguage = remember { activity?.let(AppLanguage::current) ?: Language.SYSTEM }
        val otherUsers = remember(accounts, user?.slot) { accounts.filter { it.slot != user?.slot } + Users.guestUser }
        val captions = remember(context, settings.captionLanguage) { captionChoices(context, settings.captionLanguage) }
        // Lido de novo a cada volta para o app: a pessoa liga o serviço nos ajustes do Android e o
        // botão é aprendido com o BeamTube fora da tela.
        var remoteButton by remember { mutableStateOf(RemoteButtonState.of(context)) }
        // Nas TCL, sem o autoinício, o botão some depois de cada atualização ou reinício até o app abrir.
        var autoStartBlocked by remember { mutableStateOf(ScreenOffService.autoStartBlocked(context)) }
        LifecycleResumeEffect(Unit) {
            remoteButton = RemoteButtonState.of(context)
            autoStartBlocked = ScreenOffService.autoStartBlocked(context)
            onPauseOrDispose { }
        }

        val sections = TvSettingsSections().apply {
            // Os usuários (pedido do Johan, 2026-11-14): o aberto primeiro; OK em outro troca na hora.
            // O Sign out continua no fim dos Ajustes, longe do foco que chega aqui em cima.
            group(
                "users",
                R.string.users_title,
                hint = R.string.users_hint,
                rows = buildList<Pair<Any, @Composable () -> Unit>> {
                    add(
                        row("current") {
                            SettingsRow(
                                onClick = {},
                                headlineContent = { Text(userName(user), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(stringResource(R.string.settings_account)) },
                                leadingContent = { UserPhoto(user, 32.dp) },
                                trailingContent = { Radio(true) },
                            )
                        },
                    )
                    otherUsers.forEach { other ->
                        add(
                            row("user:${other.slot}") {
                                SettingsRow(
                                    onClick = { vm.switchTo(other) },
                                    headlineContent = { Text(userName(other), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = if (other.guest) ({ Text(stringResource(R.string.user_guest_desc)) }) else null,
                                    leadingContent = { UserPhoto(other, 32.dp) },
                                    trailingContent = { Radio(false) },
                                )
                            },
                        )
                    }
                    add(
                        row("add") {
                            SettingsRow(
                                onClick = onAddAccount,
                                headlineContent = { Text("+ " + stringResource(R.string.user_add), color = Look.Fill) },
                            )
                        },
                    )
                },
            )

            group(
                "lives",
                R.string.settings_subscriptions,
                rows = listOf(
                    row("show") {
                        SettingsRow(
                            onClick = { vm.setShowLives(!settings.showLives) },
                            headlineContent = { Text(stringResource(R.string.settings_show_lives)) },
                            supportingContent = { Text(stringResource(R.string.settings_show_lives_desc)) },
                            trailingContent = { Switch(checked = settings.showLives, onCheckedChange = null) },
                        )
                    },
                ),
            )

            val targetRows = buildList<Pair<Any, @Composable () -> Unit>> {
                add(
                    row("current") {
                        val target = settings.saveTarget.title ?: stringResource(R.string.watch_later)
                        SettingsRow(
                            onClick = {
                                choosingTarget = !choosingTarget
                                if (choosingTarget) vm.loadOwnPlaylists()
                            },
                            headlineContent = { Text(stringResource(R.string.settings_save_target_row)) },
                            trailingContent = { Text(target, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    },
                )
                if (choosingTarget) {
                    when (val own = ownPlaylists) {
                        null, UiState.Loading -> add(row("loading") { EmptyRow(stringResource(R.string.loading)) })
                        is UiState.Error -> add(
                            row("error") {
                                SettingsRow(
                                    onClick = vm::loadOwnPlaylists,
                                    headlineContent = { Text(stringResource(own.reason.text)) },
                                    trailingContent = { Text(stringResource(R.string.retry)) },
                                )
                            },
                        )
                        is UiState.Ready -> own.data.forEach { playlist ->
                            add(
                                row(playlist.id) {
                                    SettingsRow(
                                        onClick = {
                                            vm.setSaveTarget(playlist)
                                            choosingTarget = false
                                        },
                                        headlineContent = { Text(playlist.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingContent = { Radio(playlist.id == settings.saveTarget.playlistId) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            group("target", R.string.settings_save_target, rows = targetRows)

            // O fim do vídeo (1.0, pedido do Johan): sugestões, voltar, tocar a próxima ou ficar parado.
            group(
                "end",
                R.string.settings_end,
                hint = R.string.settings_end_hint,
                rows = endActionOptions.map { (action, label) ->
                    row(action) {
                        SettingsRow(
                            onClick = { vm.setEndAction(action) },
                            headlineContent = { Text(stringResource(label)) },
                            trailingContent = { Radio(settings.endAction == action) },
                        )
                    }
                },
            )

            // O idioma da legenda (pedido do Johan depois da 1.0.9): o botão do player só liga e desliga.
            group(
                "captions",
                R.string.settings_captions,
                hint = R.string.settings_captions_hint,
                rows = captions.map { choice ->
                    row(choice.value) {
                        SettingsRow(
                            onClick = { vm.setCaptionLanguage(choice.value) },
                            headlineContent = { Text(choice.title) },
                            supportingContent = if (choice.subtitle != null) ({ Text(choice.subtitle) }) else null,
                            trailingContent = { Radio(choice.selected) },
                        )
                    }
                },
            )

            // Os tópicos um por um ficam numa tela só deles (1.0.8, pedido do Johan: as duas listas
            // no meio dos Ajustes faziam a página crescer a cada tópico).
            group(
                "topics",
                R.string.settings_topics,
                hint = R.string.settings_topics_hint,
                rows = listOf(
                    row("choose") {
                        SettingsRow(
                            onClick = onOpenTopics,
                            headlineContent = { Text(stringResource(R.string.settings_topics_choose)) },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                        )
                    },
                    row("yours") {
                        SettingsRow(
                            onClick = onOpenTopicLists,
                            headlineContent = { Text(stringResource(R.string.settings_topics_yours)) },
                            supportingContent = { Text(spacedDots(topicCounts(settings.filters.preferred.size, settings.filters.excluded.size))) },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                        )
                    },
                ),
            )

            group(
                "blocked",
                R.string.settings_blocked,
                canJump = settings.filters.blocked.isNotEmpty(),
                hint = R.string.settings_blocked_hint,
                rows = if (settings.filters.blocked.isEmpty()) {
                    listOf(row("empty") { EmptyRow(stringResource(R.string.settings_blocked_empty)) })
                } else {
                    settings.filters.blocked.map { channel ->
                        row(channel.id) {
                            SettingsRow(
                                onClick = { vm.unblock(channel.id) },
                                headlineContent = { Text(channel.name.ifBlank { channel.id }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                // O bloqueio vale neste aparelho; esta linha diz se a conta já recebeu o "Don't recommend channel".
                                supportingContent = {
                                    Text(stringResource(if (channel.onAccount) R.string.settings_blocked_account else R.string.settings_blocked_device))
                                },
                                trailingContent = { Text(stringResource(R.string.unblock)) },
                            )
                        }
                    }
                },
            )

            group(
                "links",
                R.string.settings_links,
                rows = externalLinkOptions.map { (mode, label) ->
                    row(mode) {
                        SettingsRow(
                            onClick = { vm.setExternalLinks(mode) },
                            headlineContent = { Text(stringResource(label)) },
                            leadingContent = { Radio(settings.externalLinks == mode) },
                        )
                    }
                },
            )

            // O botão YouTube do controle (1.0.4, pedido do Johan): desde a 0.6.1 o botão abre o
            // BeamTube, mas nada no app dizia isso nem onde ligar. A linha diz se o serviço de
            // Acessibilidade está ligado e leva aos ajustes do Android, onde ele é ligado.
            group(
                "remote",
                R.string.settings_remote,
                hint = R.string.settings_remote_hint,
                rows = listOf(
                    row("accessibility") {
                        val on = remoteButton != RemoteButtonState.OFF
                        val unavailable = stringResource(R.string.settings_remote_no_settings)
                        SettingsRow(
                            onClick = {
                                if (!ScreenOffService.openSettings(activity ?: context)) {
                                    Notices.show(unavailable, long = true)
                                }
                            },
                            headlineContent = { Text(stringResource(R.string.settings_remote_open)) },
                            supportingContent = {
                                // Nas TCL (1.0.12): o app não consegue se liberar, então diz o que esperar.
                                val text = stringResource(remoteButton.text)
                                Text(if (on && autoStartBlocked) text + "\n" + stringResource(R.string.settings_remote_auto_start) else text)
                            },
                            trailingContent = {
                                Text(stringResource(if (on) R.string.settings_remote_on else R.string.settings_remote_off))
                            },
                        )
                    },
                ),
            )

            // As playlists inscritas ficam numa tela só delas (1.0.9, pedido do Johan, como os tópicos).
            group(
                "playlists",
                R.string.tab_playlists,
                hint = R.string.settings_playlists_hint,
                rows = listOf(
                    row("subscribed") {
                        SettingsRow(
                            onClick = onOpenPlaylists,
                            headlineContent = { Text(stringResource(R.string.settings_playlists)) },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                        )
                    },
                ),
            )

            // O layout do início (pedido do Johan, 2026-11-14): as abas em cima, como sempre foi, ou o
            // menu lateral do tablet. Muda na hora, sem sair dos Ajustes.
            group(
                "layout",
                R.string.settings_tv_layout,
                hint = R.string.settings_tv_layout_hint,
                rows = TvLayout.entries.map { layout ->
                    row(layout.name) {
                        SettingsRow(
                            onClick = { TvLayouts.select(layout) },
                            headlineContent = { Text(stringResource(layout.label)) },
                            trailingContent = { Radio(TvLayouts.current == layout) },
                        )
                    }
                },
            )

            // O idioma do app (pedido do Johan, 2026-11-13); cada um com o nome na própria língua.
            group(
                "language",
                R.string.settings_language,
                rows = Language.entries.map { language ->
                    row(language.name) {
                        SettingsRow(
                            onClick = { activity?.let { AppLanguage.select(it, language) } },
                            headlineContent = { Text(language.native ?: stringResource(language.label ?: R.string.language_system)) },
                            trailingContent = { Radio(currentLanguage == language) },
                        )
                    }
                },
            )

            group(
                "icon",
                R.string.settings_app_icon,
                hint = R.string.settings_app_icon_hint,
                rows = AppIcon.entries.map { icon ->
                    row(icon.name) {
                        SettingsRow(
                            onClick = { vm.setAppIcon(icon) },
                            headlineContent = { Text(stringResource(icon.label)) },
                            leadingContent = { AppIconPreview(icon) },
                            trailingContent = { Radio(appIcon == icon) },
                        )
                    }
                },
            )

            // A cor de destaque, como a do ícone (pedido do Johan, 2026-11-03).
            group(
                "accent",
                R.string.settings_accent,
                hint = R.string.settings_accent_hint,
                rows = Accent.entries.map { option ->
                    row(option.name) {
                        SettingsRow(
                            onClick = { Accents.select(option) },
                            headlineContent = { Text(stringResource(option.label)) },
                            leadingContent = { AccentSwatch(option, 24.dp) },
                            trailingContent = { Radio(Look.accent == option) },
                        )
                    }
                },
            )

            // O fundo do app (1.0.8, pedido do Johan): o grafite do celular, o quase preto da TV
            // (o padrão aqui) ou o preto puro das telas OLED. Vale para o aparelho.
            group(
                "background",
                R.string.settings_background,
                hint = R.string.settings_background_hint,
                rows = Background.entries.map { option ->
                    row(option.name) {
                        SettingsRow(
                            onClick = { Backgrounds.select(option) },
                            headlineContent = { Text(stringResource(option.label)) },
                            leadingContent = { BackgroundSwatch(option, 24.dp) },
                            trailingContent = { Radio(Backgrounds.current == option) },
                        )
                    }
                },
            )

            group(
                "account",
                R.string.settings_account,
                // Sair da conta continua no fim da lista, acessível descendo, sem atalho direto.
                canJump = false,
                rows = listOf(
                    row("signout") {
                        SettingsRow(
                            onClick = vm::signOut,
                            headlineContent = { Text(stringResource(R.string.sign_out)) },
                            supportingContent = user?.name?.let { { Text(stringResource(R.string.settings_signed_in_as, it)) } },
                        )
                    },
                ),
            )
        }
        SettingsList(sections)
    }

    /** Cima/baixo percorrem linhas. Esquerda/direita vão à primeira opção da seção vizinha. */
    @Composable
    internal fun SettingsList(groups: TvSettingsSections) {
        val list = rememberLazyListState()
        val first = remember { FocusRequester() }
        val target = remember { FocusRequester() }
        val last = rememberSaveable { arrayOfNulls<String>(1) }
        val restored = remember { last[0] }
        var jump by remember { mutableStateOf<TvSettingsSections.Destination?>(null) }
        var okRow by remember { mutableStateOf<String?>(null) }
        // O destino que produziu estas linhas. Outro toque pode chegar enquanto a rolagem
        // aguarda o desenho. Nesse intervalo o pedido antigo não pode mover nem gravar o foco.
        val destination = jump
        val rowKey = destination?.firstRow ?: restored
        // Guarda o destino já ao receber a tecla. Dois toques podem chegar no mesmo quadro.
        fun go(next: TvSettingsSections.Destination) {
            okRow = null
            last[0] = next.firstRow
            jump = next
        }
        LaunchedEffect(groups) {
            last[0]?.let(groups::afterRemoval)?.let(::go)
        }
        LaunchedEffect(destination) {
            if (jump !== destination) return@LaunchedEffect
            destination?.let { list.scrollToItem(it.titleIndex) }
            repeat(FOCUS_TRIES) {
                withFrameNanos { }
                if (jump !== destination) return@LaunchedEffect
                val visible = list.layoutInfo.visibleItemsInfo
                if (visible.isEmpty()) return@repeat
                val request = if (rowKey != null && visible.any { it.key == rowKey }) target else first
                if (request.requestFocus()) return@LaunchedEffect
            }
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().padding(listScreenPadding).focusRequester(first).focusRestorer()
                .onPreviewKeyEvent { event ->
                    val row = last[0] ?: return@onPreviewKeyEvent false
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val forward = when (event.key) {
                        Key.DirectionRight -> true
                        Key.DirectionLeft -> false
                        else -> return@onPreviewKeyEvent false
                    }
                    if (event.nativeKeyEvent.repeatCount == 0) {
                        groups.neighbor(row, forward)?.let(::go)
                    }
                    true
                },
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            item(key = "title") {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.tab_settings),
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, Modifier.size(18.dp), tint = Look.Sub)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = Look.Sub)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.settings_jump_section), style = MaterialTheme.typography.bodyMedium, color = Look.Sub)
                }
            }
            groups.sections.forEach { section ->
                group(section.key, section.title, section.hint, section.rows) { key ->
                    val focus = if (key == rowKey) Modifier.focusRequester(target) else Modifier
                    focus.onFocusChanged {
                        if (it.hasFocus && jump === destination) last[0] = key
                        if (!it.hasFocus && okRow == key) okRow = null
                    }.onPreviewKeyEvent { event ->
                        // Durante o salto a linha anterior ainda pode receber um OK. Nunca
                        // ativar essa opção nem aproveitar a soltura na próxima linha.
                        val native = event.nativeKeyEvent
                        if (native.keyCode !in OkKeys) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown && native.repeatCount == 0) {
                            okRow = key.takeIf { it == last[0] }
                        }
                        val block = okRow != key || key != last[0]
                        if (event.type == KeyEventType.KeyUp) okRow = null
                        block
                    }
                }
            }
        }
    }

    @Composable
    override fun TopicLists(vm: TopicListsViewModel, onBack: () -> Unit) {
        val settings by vm.settings.collectAsStateWithLifecycle()
        var editing by remember { mutableStateOf<Pair<TopicList, Int?>?>(null) }
        val first = remember { FocusRequester() }

        Column(Modifier.fillMaxSize().padding(listScreenPadding)) {
            Text(stringResource(R.string.settings_topics_yours), style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().focusRequester(first),
                contentPadding = PaddingValues(bottom = 48.dp),
            ) {
                topicGroup(
                    key = "preferred",
                    title = R.string.settings_preferred,
                    hint = R.string.settings_preferred_hint,
                    topics = settings.filters.preferred,
                    onEdit = { editing = TopicList.PREFERRED to it },
                    onRemove = { vm.removeTopic(TopicList.PREFERRED, it) },
                )
                topicGroup(
                    key = "excluded",
                    title = R.string.settings_excluded,
                    hint = R.string.settings_excluded_hint,
                    topics = settings.filters.excluded,
                    onEdit = { editing = TopicList.EXCLUDED to it },
                    onRemove = { vm.removeTopic(TopicList.EXCLUDED, it) },
                )
            }
        }
        // O foco entra na lista (na primeira linha que aceita foco) assim que a tela abre.
        LaunchedEffect(Unit) {
            repeat(FOCUS_TRIES) {
                withFrameNanos { }
                if (runCatching { first.requestFocus() }.getOrElse { false } != false) return@LaunchedEffect
            }
        }

        editing?.let { (list, index) ->
            val topics = if (list == TopicList.EXCLUDED) settings.filters.excluded else settings.filters.preferred
            TopicDialog(
                initial = index?.let(topics::getOrNull),
                onDismiss = { editing = null },
                onSave = { name, keywords ->
                    vm.saveTopic(list, index, name, keywords)
                    editing = null
                },
            )
        }
    }

    @Composable
    override fun SubscribedPlaylists(vm: SubscribedPlaylistsViewModel, onOpen: (Playlist) -> Unit, onBack: () -> Unit) {
        val playlists by vm.playlists.collectAsStateWithLifecycle()
        val error by vm.error.collectAsStateWithLifecycle()
        val list = remember { FocusRequester() }

        val rows = buildList<Pair<Any, @Composable () -> Unit>> {
            error?.let { message ->
                add(row("error") { EmptyRow(stringResource(R.string.action_failed, message), MaterialTheme.colorScheme.error) })
            }
            when (val p = playlists) {
                UiState.Loading -> add(row("loading") { EmptyRow(stringResource(R.string.loading)) })
                is UiState.Error -> add(
                    row("retry") {
                        SettingsRow(
                            onClick = vm::reload,
                            headlineContent = { Text(stringResource(p.reason.text)) },
                            trailingContent = { Text(stringResource(R.string.retry)) },
                        )
                    },
                )
                is UiState.Ready -> {
                    if (p.data.isEmpty()) add(row("empty") { EmptyRow(stringResource(R.string.settings_playlists_empty)) })
                    p.data.forEach { item ->
                        add(
                            row(item.playlist.browseId) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SettingsRow(
                                        onClick = { onOpen(item.playlist) },
                                        headlineContent = { Text(item.playlist.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        supportingContent = item.playlist.info?.let { { Text(spacedDots(it), maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    OutlinedButton(onClick = { vm.unsubscribe(item.playlist) }, enabled = !item.busy) {
                                        Text(stringResource(R.string.settings_unsubscribe))
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        Column(Modifier.fillMaxSize().padding(listScreenPadding)) {
            Text(stringResource(R.string.settings_playlists), style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().focusRequester(list),
                contentPadding = PaddingValues(bottom = 48.dp),
            ) {
                group("playlists", title = null, hint = R.string.settings_playlists_hint, rows = rows)
            }
        }
        // O foco entra na lista assim que ela tem uma linha que aceita foco (a lista chega da rede).
        val ready = playlists !is UiState.Loading
        LaunchedEffect(ready) {
            if (!ready) return@LaunchedEffect
            repeat(FOCUS_TRIES) {
                withFrameNanos { }
                if (runCatching { list.requestFocus() }.getOrElse { false } != false) return@LaunchedEffect
            }
        }
    }

    /** O que a linha do botão YouTube do controle diz: o serviço desligado, à espera do botão ou pronto. */
    private enum class RemoteButtonState(val text: Int) {
        OFF(R.string.settings_remote_state_off),
        WAITING(R.string.settings_remote_state_waiting),
        READY(R.string.settings_remote_state_ready);

        companion object {
            fun of(context: Context): RemoteButtonState = when {
                !ScreenOffService.isOn(context) -> OFF
                ScreenOffService.knowsYouTubeButton(context) -> READY
                else -> WAITING
            }
        }
    }

    private fun LazyListScope.topicGroup(
        key: String,
        title: Int,
        hint: Int,
        topics: List<Topic>,
        onEdit: (Int?) -> Unit,
        onRemove: (Int) -> Unit,
    ) {
        val rows = buildList<Pair<Any, @Composable () -> Unit>> {
            if (topics.isEmpty()) add(row("empty") { EmptyRow(stringResource(R.string.settings_topics_empty)) })
            topics.forEachIndexed { index, topic ->
                add(
                    row("$index:${topic.name}") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsRow(
                                onClick = { onEdit(index) },
                                headlineContent = { Text(topic.label()) },
                                supportingContent = { Text(topic.keywords.joinToString(", "), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(12.dp))
                            OutlinedButton(onClick = { onRemove(index) }) { Text(stringResource(R.string.topic_remove)) }
                        }
                    },
                )
            }
            add(
                row("add") {
                    SettingsRow(
                        onClick = { onEdit(null) },
                        headlineContent = { Text("+ " + stringResource(R.string.topic_add), color = Look.Fill) },
                    )
                },
            )
        }
        group(key, title, hint = hint, rows = rows)
    }

    /**
     * Um grupo dos Ajustes: [title] em cima, as [rows] num cartão e [hint] embaixo. O cartão é
     * desenhado em pedaços, um por linha da lista (cantos arredondados só no primeiro e no último).
     */
    private fun LazyListScope.group(
        key: String, title: Int?, hint: Int? = null, rows: List<Pair<Any, @Composable () -> Unit>>,
        modifier: (String) -> Modifier = { Modifier },
    ) {
        if (title != null) item(key = "$key:title", contentType = "title") { SectionTitle(stringResource(title)) }
        rows.forEachIndexed { index, (rowKey, content) ->
            val id = "$key:row:$rowKey"
            item(key = id, contentType = "row") { Box(modifier(id).groupPiece(index, rows.size)) { content() } }
        }
        if (hint != null) item(key = "$key:hint", contentType = "hint") { Hint(stringResource(hint)) }
    }

    /**
     * Uma linha dos Ajustes: o ListItem da TV, sem crescer com o foco. Crescendo (o padrão, 5%), a
     * linha com foco passava da borda do cartão, e a de baixo era desenhada por cima dela: no meio do
     * grupo a barra creme ficava cortada reto embaixo, e na última linha (ou na única) o canto do
     * cartão aparecia por baixo dos cantos dela (achado do Johan, 2026-11-14). Sem crescer, a barra
     * fica dentro do cartão e é igual em qualquer linha.
     */
    @Composable
    private fun SettingsRow(
        onClick: () -> Unit,
        headlineContent: @Composable () -> Unit,
        modifier: Modifier = Modifier,
        supportingContent: (@Composable () -> Unit)? = null,
        leadingContent: (@Composable BoxScope.() -> Unit)? = null,
        trailingContent: (@Composable () -> Unit)? = null,
    ) = ListItem(
        selected = false,
        onClick = onClick,
        headlineContent = headlineContent,
        modifier = modifier,
        supportingContent = supportingContent,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        scale = ListItemDefaults.scale(focusedScale = 1f),
    )

    /**
     * A bolinha de uma escolha dos Ajustes. Na linha com foco (o fundo claro com o texto escuro), ela
     * fica escura como o texto (2026-12-11, conferindo o pedido do Johan do foco com um tom diferente
     * do ligado): na cor do marcado ela sumia no fundo claro (no branco com vermelho, quase o mesmo
     * tom), e a linha escolhida com foco parecia não escolhida.
     */
    @Composable
    private fun Radio(selected: Boolean) {
        val onFocusedRow = LocalContentColor.current.luminance() < 0.5f
        RadioButton(
            selected = selected,
            onClick = null,
            colors = if (onFocusedRow) {
                RadioButtonDefaults.colors(selectedColor = Look.OnGlow, unselectedColor = Look.OnGlow.copy(alpha = 0.6f))
            } else {
                RadioButtonDefaults.colors()
            },
        )
    }

    /** Uma linha de um [group], com a chave dela na lista. */
    private fun row(key: Any, content: @Composable () -> Unit): Pair<Any, @Composable () -> Unit> = key to content

    private fun Modifier.groupPiece(index: Int, count: Int): Modifier {
        val first = index == 0
        val last = index == count - 1
        val shape = when {
            first && last -> GroupShapeSingle
            first -> GroupShapeTop
            last -> GroupShapeBottom
            else -> GroupShapeMiddle
        }
        return fillMaxWidth()
            .background(Look.Surface, shape)
            .padding(start = 8.dp, end = 8.dp, top = if (first) 8.dp else 0.dp, bottom = if (last) 8.dp else 0.dp)
    }

    /** Uma linha só de texto num grupo (vazio, carregando, erro). */
    @Composable
    private fun EmptyRow(text: String, color: Color = Look.Sub) {
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
    }

    @Composable
    private fun TopicDialog(initial: Topic?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
        var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
        var keywords by rememberSaveable { mutableStateOf(initial?.keywords?.joinToString(", ").orEmpty()) }
        val valid = name.isNotBlank() && TopicRules.parseKeywords(keywords).isNotEmpty()
        val first = remember { FocusRequester() }
        val dim = sleepDim(tv = true)
        Dialog(onDismissRequest = onDismiss) {
            Surface(shape = DialogShape, modifier = Modifier.width(640.dp).sleepDim(dim, DialogShape)) {
                Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        stringResource(if (initial == null) R.string.topic_add else R.string.topic_edit),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(stringResource(R.string.topic_name), style = MaterialTheme.typography.labelLarge)
                    TvTextField(name, { name = it }, placeholder = "", modifier = Modifier.fillMaxWidth().focusRequester(first))
                    Text(stringResource(R.string.topic_keywords), style = MaterialTheme.typography.labelLarge)
                    TvTextField(keywords, { keywords = it }, placeholder = "", modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { onSave(name, keywords) }, enabled = valid) { Text(stringResource(R.string.save)) }
                        OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    }
                }
            }
            // Dentro do diálogo: a janela dele já existe quando o foco é pedido.
            LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
        }
    }

    @Composable
    override fun Topics(vm: TopicsViewModel, firstRun: Boolean, onDone: () -> Unit) = TvTopics(vm, firstRun, onDone)

    @Composable
    override fun PlaylistPage(
        title: String,
        vm: PlaylistViewModel,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onBack: () -> Unit,
    ) {
        val state by vm.state.collectAsStateWithLifecycle()
        val subscription by vm.subscription.collectAsStateWithLifecycle()
        val editable by vm.editable.collectAsStateWithLifecycle()
        val res = LocalResources.current
        val target by SavedVideos.target.collectAsStateWithLifecycle()
        val loadedTitle = (state as? UiState.Ready)?.data?.title
        val shownTitle = title.ifBlank { loadedTitle ?: stringResource(R.string.playlist_default_title) }
        key(vm) {
            PlaylistContent(
                shownTitle, state, editable, subscription,
                showSaved = vm.playlistId != target.playlistId,
                onSubscribe = { vm.toggleSubscription(shownTitle) },
                onRetry = vm::reload, onNearEnd = vm::loadMore, onPlay = onPlay, onOpenChannel = onOpenChannel,
                onRemove = { video ->
                    vm.remove(video) { Notices.show(res.getString(R.string.playlist_remove_failed, it)) }
                    Notices.show(res.getString(R.string.playlist_removed, shownTitle))
                },
                onMove = { move ->
                    // A conta pode ter atualizado a lista entre o desenho do card e a soltura do OK.
                    val latest = (vm.state.value as? UiState.Ready)?.data
                    if (latest != null && !latest.cached && vm.editable.value && move.matches(latest.videos)) {
                        vm.moveInGrid(move.from, move.to) { Notices.show(res.getString(R.string.reorder_failed, it)) }
                    }
                },
            )
        }
    }

    /** Reordenar muda os comandos da mesma grade. O cabeçalho conserva a altura e a lista, o lugar. */
    @Composable
    internal fun PlaylistContent(
        title: String,
        state: UiState<VideoListContent>,
        editable: Boolean,
        subscription: Subscription,
        showSaved: Boolean,
        onSubscribe: () -> Unit,
        onRetry: () -> Unit,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onRemove: (Video) -> Unit,
        onMove: (TvPlaylistMove) -> Unit,
    ) {
        val content = (state as? UiState.Ready)?.data
        val canArrange = editable && content != null && !content.cached && content.videos.isNotEmpty()
        var editing by remember(canArrange) { mutableStateOf<TvPlaylistOrder?>(null) }
        val submit by rememberUpdatedState(onMove)
        val videos by rememberUpdatedState(content?.videos.orEmpty())
        val order = editing
        val picked = order?.held
        // A opção pertence ao vídeo que abriu o menu. Entrar já o pega na posição atual,
        // mesmo se a primeira fileira não estiver mais na tela.
        val startReorder: ((String, Int) -> Unit)? = if (canArrange && order == null) {
            { key, index ->
                val next = TvPlaylistOrder { submit(it) }
                next.select(key, index, videos)
                if (next.held != null) editing = next
            }
        } else null
        BackHandler(enabled = order != null) {
            if (order?.held != null) order.cancel() else editing = null
        }
        val header = remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().padding(listScreenPadding)) {
            Row(Modifier.trackHeader(header).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                (subscription as? Subscription.Shown)?.let { shown ->
                    Spacer(Modifier.width(24.dp))
                    SubscribeButton(shown, onSubscribe)
                }
                if (order != null) {
                    Spacer(Modifier.width(24.dp))
                    if (picked != null) {
                        Text(
                            stringResource(R.string.reorder_target_tv, picked.from + 1, picked.to + 1),
                            color = Look.OnGlow,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.background(Look.GlowSoft, CardShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    } else {
                        Button(onClick = { editing = null }) {
                            Text(stringResource(R.string.reorder_done))
                        }
                    }
                }
            }
            if (order != null) {
                Text(
                    stringResource(if (picked == null) R.string.reorder_hint_tv else R.string.reorder_moving_tv),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Look.Text,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else {
                (subscription as? Subscription.Shown)?.let { shown ->
                    Text(
                        shown.error?.let { stringResource(R.string.action_failed, it) }
                            ?: stringResource(if (shown.subscribed) R.string.playlist_subscribed_hint_tv else R.string.playlist_subscribe_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (shown.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
            Loadable(state, onRetry = onRetry, focusRetry = !header.value) { ready ->
                VideoGrid(
                    ready, stringResource(R.string.list_empty), onNearEnd, onPlay, onOpenChannel,
                    takeFocus = true, onFocusTaken = {},
                    // Na playlist do Save, o marcador estaria em todos os vídeos.
                    showSaved = showSaved,
                    onRemove = if (editable) onRemove else null,
                    removeLabel = stringResource(R.string.playlist_remove),
                    order = order, onReorder = startReorder,
                )
            }
        }
    }

    @Composable
    override fun RelatedPage(
        title: String,
        vm: RelatedViewModel,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onBack: () -> Unit,
    ) {
        val state by vm.state.collectAsStateWithLifecycle()
        val filters by vm.filters.collectAsStateWithLifecycle()
        RelatedPage(title, state, filters, onFilters = vm::setFilters, onRetry = vm::reload, onNearEnd = vm::loadMore, onPlay = onPlay, onOpenChannel = onOpenChannel)
    }

    /**
     * Os vídeos relacionados (1.0.15): "Related videos" em cima e o título do vídeo de onde se veio
     * logo abaixo, como o nome e a nota de uma playlist. Os cartões vazios ficam até a primeira
     * página chegar, e o foco vai para o primeiro vídeo. Separada para as fotos de tela.
     *
     * Os filtros de data, duração e ordem (pedido do Johan, 2026-11-30) são os botões da Explore, na
     * linha do título, à direita (1.0.22): dos vídeos da direita, "cima" chega neles. Mudar um filtro traz a lista
     * nova sem tirar o foco do botão (só a primeira lista pega o foco), para dar para mudar outro.
     */
    @Composable
    internal fun RelatedPage(
        title: String,
        state: UiState<VideoListContent>,
        filters: SearchFilters,
        onFilters: (SearchFilters) -> Unit,
        onRetry: () -> Unit,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
    ) {
        val choices = remember(filters) { exploreFilterChoices(filters) }
        // A primeira lista pega o foco (e de novo ao voltar de outra página, como antes); a de um
        // filtro novo, não: o foco fica no botão.
        var focusTaken by remember { mutableStateOf(false) }
        val header = remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().padding(listScreenPadding)) {
            // Os filtros na linha do título, à direita (1.0.22, pedido do Johan): a primeira fileira sobe uns 75 dp.
            Row(Modifier.trackHeader(header), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 24.dp)) {
                    Text(
                        stringResource(R.string.related_title),
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (title.isNotBlank()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                FilterButtons(choices, onChange = onFilters)
            }
            Spacer(Modifier.height(14.dp))
            Loadable(state, onRetry = onRetry, focusRetry = !header.value) { content ->
                VideoGrid(
                    content = content,
                    emptyText = stringResource(if (filters.isDefault) R.string.related_empty else R.string.related_filtered_empty),
                    onNearEnd = onNearEnd,
                    onPlay = onPlay,
                    onOpenChannel = onOpenChannel,
                    takeFocus = !focusTaken,
                    onFocusTaken = { focusTaken = true },
                )
            }
        }
    }

    @Composable
    override fun ChannelPage(
        title: String,
        vm: ChannelViewModel,
        onPlay: (Video) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onBack: () -> Unit,
    ) {
        val state by vm.state.collectAsStateWithLifecycle()
        val blocked by vm.blocked.collectAsStateWithLifecycle()
        val subscription by vm.subscription.collectAsStateWithLifecycle()
        val res = LocalResources.current
        ChannelPage(
            title, state, blocked, subscription,
            onSubscribe = vm::toggleSubscribed,
            onBlock = { vm.toggleBlocked { blockNotice(res, it) } },
            onRetry = vm::reload,
            onNearEnd = vm::loadMore,
            onPlay = onPlay,
            onOpenPlaylist = onOpenPlaylist,
            onOpenChannel = onOpenChannel,
        )
    }

    /** A página do canal com o que o [ChannelViewModel] diz (separada para as fotos de tela). */
    @Composable
    internal fun ChannelPage(
        title: String,
        state: UiState<ChannelViewModel.Content>,
        blocked: Boolean,
        subscription: Subscription,
        onSubscribe: () -> Unit,
        onBlock: () -> Unit,
        onRetry: () -> Unit,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
        onOpenChannel: (Channel) -> Unit = {},
        initialTab: Int = 0,
    ) {
        var tab by rememberSaveable { mutableIntStateOf(initialTab) }
        var focusFirstVideo by remember { mutableStateOf(tab == 0) }
        val lists = rememberSaveableStateHolder()
        val tabsFocused = remember { mutableStateOf(false) }
        val header = remember { mutableStateOf(false) }

        Column(Modifier.fillMaxSize().padding(listScreenPadding)) {
            Row(Modifier.trackHeader(header), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.ifBlank { stringResource(R.string.channel_default_title) },
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // A inscrição, o mesmo botão da playlist (pedido do Johan, 2026-11-04), e o bloqueio.
                (subscription as? Subscription.Shown)?.let { shown ->
                    Spacer(Modifier.width(24.dp))
                    SubscribeButton(shown, onToggle = onSubscribe)
                }
                Spacer(Modifier.width(16.dp))
                BlockButton(blocked, onToggle = onBlock)
            }
            (subscription as? Subscription.Shown)?.error?.let {
                Text(
                    stringResource(R.string.action_failed, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Loadable(state, onRetry = onRetry, focusRetry = !header.value) { content ->
                // As abas que o canal tem: Vídeos sempre; Playlists e Canais só com o que mostrar.
                val tabs = listOf(0) + listOfNotNull(1.takeIf { content.playlists.isNotEmpty() }, 2.takeIf { content.channels.isNotEmpty() })
                val current = tab.takeIf { it in tabs } ?: 0
                Column(Modifier.fillMaxSize()) {
                    if (tabs.size > 1) {
                        ChannelTabs(tabs, current, onTab = {
                            // Andar pelas abas não deve puxar o foco para o primeiro vídeo.
                            focusFirstVideo = false
                            tab = it
                        }, modifier = Modifier.onFocusChanged { tabsFocused.value = it.hasFocus })
                        Spacer(Modifier.height(16.dp))
                    }
                    CompositionLocalProvider(LocalTabsFocused provides tabsFocused) {
                        lists.SaveableStateProvider(current) {
                            when (current) {
                                1 -> PlaylistGrid(content.playlists, onOpenPlaylist)
                                2 -> ChannelGrid(content.channels, emptyText = "", onOpen = onOpenChannel)
                                else -> VideoGrid(
                                    content = content.videos,
                                    emptyText = stringResource(R.string.list_empty),
                                    onNearEnd = onNearEnd,
                                    onPlay = onPlay,
                                    onOpenChannel = null,
                                    takeFocus = focusFirstVideo,
                                    onFocusTaken = { focusFirstVideo = false },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * "Subscribe" ou "✓ Subscribed" (contornado), na playlist e no canal; apertar de novo cancela a
     * inscrição. Um botão só, que só muda de cara: o foco fica nele quando a inscrição muda (dois
     * botões trocando, ou um desligado enquanto vai para a conta, soltavam o foco).
     */
    @Composable
    private fun SubscribeButton(state: Subscription.Shown, onToggle: () -> Unit) {
        Button(
            onClick = { if (!state.busy) onToggle() },
            colors = if (state.subscribed) OutlinedButtonDefaults.colors() else ButtonDefaults.colors(),
            border = if (state.subscribed) OutlinedButtonDefaults.border() else ButtonDefaults.border(),
        ) {
            if (state.subscribed) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(if (state.subscribed) R.string.playlist_subscribed else R.string.playlist_subscribe))
        }
    }

    /** Vídeos e Playlists do canal. A aba muda com o foco, como as de cima. */
    @Composable
    internal fun ChannelTabs(tabs: List<Int>, tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
        val selected = remember { FocusRequester() }
        TabRow(
            selectedTabIndex = tabs.indexOf(tab).coerceAtLeast(0),
            modifier = modifier.entersAt(selected)
                .oneTabPerPress(android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT),
        ) {
            tabs.forEach { i ->
                val label = ChannelTabLabels[i]
                Tab(
                    selected = tab == i,
                    onFocus = { onTab(i) },
                    onClick = { onTab(i) },
                    modifier = if (tab == i) Modifier.focusRequester(selected) else Modifier,
                ) {
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    /**
     * Bloquear o canal: um ícone pequeno ao lado do nome (na cor de destaque mais forte quando
     * bloqueado). O texto só aparece com o foco nele; o resultado vem num aviso. O foco é a cor do tema,
     * bloqueado ou não, como os botões do player (2026-12-13, pedido do Johan: o foco na cor do tema e o
     * ligado num tom mais forte dela). Na 1.0.27 o foco era o creme, discreto demais.
     */
    @Composable
    private fun BlockButton(blocked: Boolean, onToggle: () -> Unit) {
        var focused by remember { mutableStateOf(false) }
        val label = stringResource(if (blocked) R.string.channel_unblock else R.string.channel_block)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.size(36.dp).onFocusChanged { focused = it.isFocused },
                // Sem fundo no foco (1.0.24): só o ícone muda de cor, e o texto aparece ao lado.
                colors = IconButtonDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = if (blocked) Look.GlowStrong else Look.Sub,
                    focusedContainerColor = Color.Transparent,
                    focusedContentColor = Look.Glow,
                    pressedContainerColor = Color.Transparent,
                    pressedContentColor = Look.Glow,
                ),
            ) {
                Icon(Icons.Outlined.Block, contentDescription = label, modifier = Modifier.size(18.dp))
            }
            if (focused) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = Look.Sub, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }

    /** Pede a próxima página quando faltam [ahead] itens para o fim, num único observador da grade. */
    @Composable
    private fun NearEnd(grid: LazyGridState, count: Int, onNearEnd: () -> Unit, ahead: Int = 8) {
        val currentOnNearEnd by rememberUpdatedState(onNearEnd)
        val nearEnd by remember(grid, ahead) {
            derivedStateOf {
                val info = grid.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
                info.totalItemsCount > 0 && last >= info.totalItemsCount - ahead
            }
        }
        LaunchedEffect(nearEnd, count) { if (nearEnd && count > 0) currentOnNearEnd() }
    }

    /**
     * Em vez de esperar o foco bater na borda, deixa o título à vista e uma parte da próxima
     * fileira pronta para a seta seguinte. Com a fileira toda fora da tela, a busca de foco
     * podia mudar de coluna (do vídeo 10 para o 13, em vez do 14). A grade limita nos extremos.
     */
    @OptIn(ExperimentalFoundationApi::class)
    private object RowFocus : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
            val target = (containerSize - size).coerceAtLeast(0f) * 0.45f
            return offset - target
        }
    }

    /**
     * Busca, Music e Playlists não passam pelo ListTop. Ao voltar, recria só a lista, sem
     * perder o texto, os filtros ou o foco no teclado ou nas abas. A lista que tinha o foco
     * volta a recebê-lo no primeiro item. O focusRestorer da visita anterior sai com a lista.
     */
    @Composable
    private fun TabList(content: @Composable (Modifier) -> Unit) {
        val focused = remember { booleanArrayOf(false) }
        key(LocalTabVisit.current) {
            val restore = remember { focused[0] }
            val target = remember { FocusRequester() }
            content(Modifier.focusRequester(target).onFocusChanged { focused[0] = it.hasFocus })
            if (restore) LaunchedEffect(target) {
                repeat(FOCUS_TRIES) {
                    withFrameNanos { }
                    if (runCatching { target.requestFocus() }.getOrElse { false }) return@LaunchedEffect
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun MediaGrid(
        state: LazyGridState = rememberLazyGridState(),
        columns: Int = 4,
        modifier: Modifier,
        content: LazyGridScope.() -> Unit,
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides RowFocus) {
            LazyVerticalGrid(
                state = state,
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(GridGapX),
                verticalArrangement = Arrangement.spacedBy(GridGapY),
                contentPadding = PaddingValues(bottom = 48.dp, top = GridTop),
                modifier = modifier,
                content = content,
            )
        }
    }

    @Composable
    internal fun VideoGrid(
        content: VideoListContent,
        emptyText: String,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: ((Channel) -> Unit)?,
        takeFocus: Boolean,
        onFocusTaken: () -> Unit,
        showSaved: Boolean = true,
        onRemove: ((Video) -> Unit)? = null,
        removeLabel: String? = null,
        onSeen: ((Int) -> Unit)? = null,
        order: TvPlaylistOrder? = null,
        onReorder: ((String, Int) -> Unit)? = null,
    ) {
        val firstFocus = remember { FocusRequester() }
        val savedIds = SavedVideos.ids.collectAsStateWithLifecycle()
        val grid = rememberLazyGridState()
        val scope = rememberCoroutineScope()
        val inGrid = remember { booleanArrayOf(false) }
        val navigation = key(content.jumpToTop) { rememberTvGridFocus(grid, columns = VIDEO_COLUMNS, items = content.videos, takeFocus = takeFocus) }
        val controls = order?.run { Modifier.controls(grid, navigation, content.videos) } ?: Modifier
        val moving = order?.held?.takeIf { it.matches(content.videos) }
        fun videoAt(index: Int): Video = content.videos[moving?.source(index) ?: index]
        val gridFocus = remember { FocusRequester() }
        val hadFocus = remember { booleanArrayOf(false) }
        var resetFocus by remember { mutableStateOf(false) }
        val currentVideos by rememberUpdatedState(content.videos)
        // Tirar o vídeo focado (no menu do OK longo): o foco vai para o vídeo que ocupa o lugar dele
        // (o seguinte, ou o anterior se era o último), e a grade fica onde estava. Sem isso, o card
        // sumia com o foco e ele caía no topo da página (pedido do Johan, 2026-11-29).
        // [refocus]: a chave do vídeo tirado e a de quem fica com o foco.
        var refocus by remember { mutableStateOf<Pair<String, String>?>(null) }
        val refocusRequester = remember { FocusRequester() }
        val removeAction = remember(onRemove, removeLabel) {
            onRemove?.let { remove ->
                removeLabel?.let { label ->
                    label to { video: Video ->
                        val videos = currentVideos
                        val index = videos.indexOfFirst { it.rowKey == video.rowKey }
                        val next = if (index < 0) null else videos.getOrNull(index + 1) ?: videos.getOrNull(index - 1)
                        refocus = next?.let { video.rowKey to it.rowKey }
                        remove(video)
                    }
                }
            }
        }
        LaunchedEffect(refocus) {
            val (gone, next) = refocus ?: return@LaunchedEffect
            // Só com a grade já sem o vídeo tirado: antes, o foco no vizinho rolaria a grade até ele.
            // Na mesma volta, se der: o card não chega a mostrar o foco em outro lugar.
            repeat(FOCUS_TRIES + 1) { attempt ->
                if (attempt > 0) withFrameNanos { }
                if (currentVideos.none { it.rowKey == gone } &&
                    runCatching { refocusRequester.requestFocus() }.getOrElse { false } != false
                ) {
                    // Quando o card some, a primeira fileira pode ganhar foco por um instante.
                    // Interromper a rolagem dela só se a pessoa ainda estiver no substituto.
                    withFrameNanos { }
                    if (navigation.focused == next && grid.isScrollInProgress) grid.stopScroll()
                    refocus = null
                    return@LaunchedEffect
                }
            }
            refocus = null
        }
        NearEnd(grid, content.videos.size, onNearEnd)
        // A prévia desloca os índices. Até confirmar ou cancelar, priorizar só os cards na tela.
        if (moving == null) PrefetchThumbnails(content.videos, grid)
        if (onSeen != null) SeenRows(grid, onSeen)
        // De volta ao começo com vídeos novos: o foco que estava na grade vai para o primeiro deles.
        // Com o foco fora (nas abas ou no menu lateral), o focusRestorer ainda lembraria o card
        // antigo (agora fileiras abaixo), e entrar na grade rolaria até ele: [resetFocus] faz a
        // próxima entrada cair no primeiro vídeo.
        // Ao confirmar a mudança do primeiro vídeo, o novo início é resultado do próprio
        // movimento. Não é uma atualização da lista que deva levar o foco de volta ao topo.
        if (order == null) ListTop(
            grid = grid,
            content = content,
            onStartTop = { hadFocus[0] = inGrid[0] },
        ) {
            val focused = hadFocus[0] || inGrid[0]
            hadFocus[0] = false
            if (!focused) {
                resetFocus = true
                return@ListTop
            }
            // O primeiro card só existe depois que a grade mede a lista nova.
            repeat(FOCUS_TRIES) {
                withFrameNanos { }
                if (runCatching { firstFocus.requestFocus() }.getOrElse { false } != false) return@ListTop
            }
            resetFocus = true
        }
        val firstKey = content.videos.firstOrNull()?.rowKey
        val playVideo = remember(onPlay) { { video: Video -> UpNext.opened(currentVideos, video); onPlay(video) } }
        MediaGrid(
            state = grid, columns = VIDEO_COLUMNS,
            // Ir ao menu (ou às abas) e voltar devolve o foco a este card (1.0.9, [Home]);
            // depois de subir ao topo com o foco fora, [resetFocus] ignora o card antigo.
            modifier = controls.then(navigation.keys).focusRequester(gridFocus)
                .onFocusChanged {
                    inGrid[0] = it.hasFocus
                    if (it.hasFocus) resetFocus = false
                }
                .then(
                    if (resetFocus) {
                        Modifier.focusProperties {
                            onEnter = { if (currentVideos.isNotEmpty()) runCatching { firstFocus.requestFocus() } }
                        }
                    } else {
                        Modifier.focusRestorer()
                    },
                ),
        ) {
            if (content.videos.isEmpty() && !content.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                    Text(emptyText, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(24.dp))
                }
            }
            items(
                count = content.videos.size,
                key = { index -> videoAt(index).rowKey },
                contentType = { "video" },
            ) { index ->
                val video = videoAt(index)
                val key = video.rowKey
                val itemModifier = when {
                    key == firstKey && refocus?.second == key -> Modifier.focusRequester(firstFocus).focusRequester(refocusRequester)
                    key == firstKey -> Modifier.focusRequester(firstFocus)
                    refocus?.second == key -> Modifier.focusRequester(refocusRequester)
                    else -> Modifier
                }
                VideoCard(
                    video,
                    savedIds = savedIds,
                    scope = scope,
                    showSaved = showSaved,
                    onOpenChannel = onOpenChannel,
                    onRemove = removeAction,
                    modifier = itemModifier.gridItem(navigation, key, index),
                    playlistPosition = if (order != null) index + 1 else null,
                    picked = moving?.key == key,
                    onReorder = onReorder?.let { start -> { start(key, index) } },
                    onPlay = if (order == null) playVideo else { _ -> order.select(key, index, currentVideos) },
                )
            }
            // Parou com mais páginas (os filtros esvaziaram várias seguidas): um botão para continuar.
            if (content.hasMore && !content.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "load_more") {
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        OutlinedButton(onClick = onNearEnd) { Text(stringResource(R.string.load_more)) }
                    }
                }
            }
        }
        LaunchedEffect(content.videos.isNotEmpty(), order != null) {
            if (takeFocus && content.videos.isNotEmpty() && !inGrid[0]) {
                // Ao voltar, o primeiro vídeo pode estar muitas telas acima e nem existir no layout.
                for (attempt in 0..FOCUS_TRIES) {
                    if (attempt > 0) withFrameNanos { }
                    if (grid.layoutInfo.visibleItemsInfo.isEmpty()) continue
                    if (navigation.restore() || gridFocus.requestFocus()) break
                }
                onFocusTaken()
            }
        }
    }

    /**
     * Card de vídeo. OK abre o vídeo; segurar o OK abre um menu pequeno ao lado do card, com
     * "Save to Watch later" (ou "Remove from…", se já estiver lá), "Go to channel", "Related
     * videos" (1.0.15) e, no Histórico e nas playlists do usuário ([onRemove]: o texto e a ação),
     * tirar o vídeo da lista.
     *
     * @param showSaved false na própria playlist do botão Save: sem o marcador (estaria em todos)
     * e sem a opção de salvar (tirar é o [onRemove]).
     */
    @Composable
    private fun VideoCard(
        video: Video,
        savedIds: State<Set<String>>,
        scope: CoroutineScope,
        onOpenChannel: ((Channel) -> Unit)?,
        modifier: Modifier = Modifier,
        showSaved: Boolean = true,
        onRemove: Pair<String, (Video) -> Unit>? = null,
        playlistPosition: Int? = null,
        picked: Boolean = false,
        onReorder: (() -> Unit)? = null,
        onPlay: (Video) -> Unit,
    ) {
        // O convidado não tem conta: nem playlist do Save, nem marcador.
        @Suppress("NAME_SHADOWING")
        val showSaved = showSaved && !Users.isGuest
        val saved by remember(video.id, savedIds, showSaved) {
            derivedStateOf { showSaved && video.id in savedIds.value }
        }
        // O menu aparece no toque longo, com o OK ainda apertado (pedido do Johan), mas só pega o
        // foco quando o OK é solto: se pegasse antes, o "soltar" iria para o menu (e escolheria a
        // primeira opção) e o card ficaria esperando um soltar que não vem.
        var menu by remember { mutableStateOf<VideoMenuAnchor?>(null) }
        val anchor = menu
        val res = LocalResources.current
        val openRelated = LocalOpenRelated.current
        val options = stringResource(R.string.video_menu_open)
        val canOpen = showSaved || onRemove != null || onReorder != null || openRelated != null || onOpenChannel != null
        val openMenu: (Boolean) -> Unit = { ready ->
            if (canOpen && menu == null) {
                menu = VideoMenuAnchor(ready)
                // Enquanto a pessoa escolhe, adianta a página e a consulta de relacionados.
                if (openRelated != null || onOpenChannel != null) RelatedVideos.prefetch(video, related = openRelated != null)
            }
        }
        val duration = remember(video.durationMs) { video.durationMs.takeIf { it > 0 }?.let(::formatDuration) }
        val click = remember(onPlay, video) { { onPlay(video) } }
        val position = playlistPosition?.let {
            stringResource(if (picked) R.string.reorder_held_tv else R.string.reorder_position_tv, it)
        }
        Column(modifier) {
            Box {
                GlowCard(
                    onClick = click,
                    scope = scope,
                    // O que o YouTube entrega para uma live ou estreia muda a cada instante.
                    preloadId = video.id.takeUnless { position != null || video.isLive || video.isUpcoming },
                    menuOpen = anchor != null,
                    modifier = when {
                        position != null -> Modifier.playlistOk(click)
                        anchor != null -> Modifier.focusRequester(anchor.origin)
                        else -> Modifier
                    }.semantics {
                        contentDescription = video.title
                        if (position != null) {
                            stateDescription = position
                            selected = picked
                        } else if (canOpen) onLongClick(label = options) {
                            openMenu(true)
                            true
                        }
                    },
                    onLongClick = if (position != null) null else ({ openMenu(false) }),
                    onLongRelease = { canceled ->
                        menu?.let { shown ->
                            if (!shown.ready) {
                                if (canceled) menu = null else shown.ready = true
                            }
                        }
                    },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = video.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (playlistPosition != null) {
                            PositionBadge(playlistPosition, picked, Modifier.align(Alignment.TopStart))
                        }
                        val badge = if (video.isLive) stringResource(R.string.search_live) else duration
                        if (badge != null) Badge(badge, if (video.isLive) Look.Live else Look.Badge, Modifier.align(Alignment.BottomEnd))
                        if (video.percentWatched > 0) {
                            Box(
                                Modifier.align(Alignment.BottomStart).fillMaxWidth(video.percentWatched.coerceIn(0, 100) / 100f)
                                    .height(3.dp).background(Look.Glow),
                            )
                        }
                        if (saved) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(7.dp).size(20.dp).background(Look.BadgeSoft, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_bookmark),
                                    contentDescription = stringResource(R.string.video_saved),
                                    tint = Look.Glow,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                }
                if (anchor != null) {
                    val channelName = remember(video) { channelNameOf(video) }
                    VideoMenu(
                        saved = saved,
                        channelName = channelName,
                        anchor = anchor,
                        label = options,
                        onDismiss = {
                            anchor.close()
                            menu = null
                        },
                        onSave = if (showSaved) {
                            { toggleSaved(res, video) }
                        } else {
                            null
                        },
                        // Sempre, também sem o ID do canal no card (as Recomendações): ele é procurado na hora.
                        onChannel = onOpenChannel?.let { open -> { scope.openChannelOf(video, res, open) } },
                        onRelated = openRelated?.let { open -> { open(video) } },
                        onReorder = onReorder,
                        remove = onRemove?.let { (label, remove) -> label to { remove(video) } },
                    )
                }
            }
            VideoText(video)
        }
    }

    /** O menu do OK longo: abre ao lado do card (à direita, ou à esquerda na última coluna). */
    @Composable
    private fun BoxScope.VideoMenu(
        saved: Boolean,
        channelName: String?,
        anchor: VideoMenuAnchor,
        label: String,
        onDismiss: () -> Unit,
        onSave: (() -> Unit)?,
        onChannel: (() -> Unit)?,
        onRelated: (() -> Unit)? = null,
        onReorder: (() -> Unit)? = null,
        remove: Pair<String, () -> Unit>? = null,
    ) {
        val gap = with(LocalDensity.current) { 18.dp.roundToPx() }
        val target by SavedVideos.target.collectAsStateWithLifecycle()
        val playlist = target.title ?: stringResource(R.string.watch_later)
        val first = remember { FocusRequester() }
        fun choose(action: () -> Unit) {
            // Mesmo um toque direto ou uma ação de acessibilidade precisa esperar o fim do OK.
            if (anchor.ready && !anchor.closing) {
                onDismiss()
                action()
            }
        }
        @Composable
        fun VideoOption(
            text: String,
            supporting: String?,
            leading: @Composable () -> Unit,
            modifier: Modifier,
            action: () -> Unit,
        ) {
            val activate by rememberUpdatedState { choose(action) }
            MenuItem(text, supporting, leading, modifier.menuTap { activate() }) { activate() }
        }
        // O menu está na mesma janela da grade e já recebe o brilho do modo dormir.
        InlineVideoMenu(anchor, label, remember(gap) { BesideAnchor(gap) }, onDismiss) {
            Column(
                Modifier.width(320.dp)
                    .background(Floating, MenuShape)
                    .border(1.dp, Look.Hairline, MenuShape)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // O foco começa na primeira opção que aparece.
                val firstFocus = Modifier.focusRequester(first)
                val firstItem = when {
                    onReorder != null -> 0
                    onSave != null -> 1
                    onChannel != null -> 2
                    onRelated != null -> 3
                    else -> 4
                }
                fun rowFocus(item: Int) = if (firstItem == item) firstFocus else Modifier
                if (onReorder != null) {
                    VideoOption(
                        text = stringResource(R.string.reorder),
                        supporting = null,
                        leading = {
                            Icon(Icons.Outlined.OpenWith, contentDescription = null, modifier = Modifier.size(22.dp))
                        },
                        modifier = rowFocus(0),
                        action = onReorder,
                    )
                }
                if (onSave != null) {
                    var saveFocused by remember { mutableStateOf(false) }
                    VideoOption(
                        text = stringResource(if (saved) R.string.video_menu_remove else R.string.video_menu_save, playlist),
                        supporting = null,
                        leading = {
                            Icon(
                                painterResource(if (saved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border),
                                contentDescription = null,
                                tint = if (saveFocused) Look.OnGlow else Look.Glow,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        modifier = rowFocus(1).onFocusChanged { saveFocused = it.isFocused },
                        action = onSave,
                    )
                }
                if (onChannel != null) {
                    VideoOption(
                        text = stringResource(R.string.video_menu_channel),
                        supporting = channelName,
                        modifier = rowFocus(2),
                        leading = {
                            Box(
                                Modifier.size(24.dp).background(Look.monogramTone(channelName.orEmpty()), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(ytslim.ui.monogramOf(channelName), style = MaterialTheme.typography.labelMedium, color = Look.Text)
                            }
                        },
                        action = onChannel,
                    )
                }
                if (onRelated != null) {
                    VideoOption(
                        text = stringResource(R.string.video_menu_related),
                        supporting = null,
                        leading = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.size(22.dp)) },
                        modifier = rowFocus(3),
                        action = onRelated,
                    )
                }
                if (remove != null) {
                    VideoOption(
                        text = remove.first,
                        supporting = null,
                        leading = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.size(22.dp)) },
                        modifier = rowFocus(4),
                        action = remove.second,
                    )
                }
            }
            LaunchedEffect(anchor.ready) { if (anchor.ready && !anchor.closing) first.requestFocus() }
        }
    }

    /**
     * Uma linha dos menus (o do vídeo, o de tirar da playlist e as listas dos filtros). O foco enche a
     * linha com o creme dos Ajustes e do menu da foto, com o texto e os ícones escuros (1.0.22, pedido
     * do Johan; antes, um fundo quase transparente com contorno, o único foco diferente da TV).
     */
    @Composable
    private fun MenuItem(
        text: String,
        supporting: String?,
        leading: @Composable () -> Unit,
        modifier: Modifier = Modifier,
        onClick: () -> Unit,
    ) {
        ListItem(
            selected = false,
            onClick = onClick,
            headlineContent = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = supporting?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, color = LocalContentColor.current.copy(alpha = 0.72f)) } },
            leadingContent = { leading() },
            shape = ListItemDefaults.shape(CardShape),
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Look.Text,
                focusedContainerColor = Look.GlowSoft,
                focusedContentColor = Look.OnGlow,
                pressedContainerColor = Look.GlowSoft.copy(alpha = 0.22f),
                pressedContentColor = Look.Text,
            ),
            scale = ListItemDefaults.scale(focusedScale = 1f),
            modifier = modifier,
        )
    }

    /** Põe o menu ao lado do card: à direita se couber, senão à esquerda. */
    private class BesideAnchor(private val gap: Int) : PopupPositionProvider {
        override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
            val right = anchorBounds.right + gap
            val x = if (right + popupContentSize.width <= windowSize.width) right
            else (anchorBounds.left - gap - popupContentSize.width).coerceAtLeast(0)
            val y = (anchorBounds.top + gap).coerceAtMost(windowSize.height - popupContentSize.height).coerceAtLeast(0)
            return IntOffset(x, y)
        }
    }

    /**
     * Card com o foco da TV: cresce 6% e ganha um contorno claro, sem brilho em volta (pedido do
     * Johan, 2026-11-03: brilho só no ícone do canto; e a sombra borrada pesava nas TVs de 32
     * bits). Com [onLongClick], o OK curto e o longo são medidos pelo app ([OkHold]).
     */
    @Composable
    internal fun GlowCard(
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        scope: CoroutineScope? = null,
        preloadId: String? = null,
        menuOpen: Boolean = false,
        onLongClick: (() -> Unit)? = null,
        onLongRelease: (Boolean) -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        val owner = scope ?: rememberCoroutineScope()
        // Ao sair de Reordenar, o mesmo cartão continua focado. O Android pode não
        // repetir onFocusChanged quando a preparação do vídeo volta a ficar ativa.
        val focus = remember(owner) { TvCardFocus(owner) }
        val hold = onLongClick?.let { rememberOkHold(focus, owner, onClick, it, onLongRelease) }
        val events = remember(focus, hold) {
            val observer = Modifier.onFocusChanged {
                focus.focusChanged(it.isFocused)
                if (!it.hasFocus) hold?.cancel()
            }
            if (hold != null) observer.okHold(hold) else observer
        }
        DisposableEffect(focus) { onDispose(focus::dispose) }
        if (preloadId != null || hold != null) DisposableEffect(focus, hold, preloadId) {
            focus.preload(preloadId)
            onDispose {
                hold?.cancel()
                focus.preload(null)
            }
        }
        // O foco real vai para as opções. O contorno continua identificando o vídeo de origem
        // mesmo se a transferência de foco chegar antes da próxima composição do card.
        if (menuOpen) DisposableEffect(focus) {
            focus.menuVisible(true)
            onDispose { focus.menuVisible(false) }
        }
        // Um único alvo de foco e clique, inclusive para a acessibilidade. A própria miniatura
        // já mostra o foco e o estado apertado, sem um observador de interações por card.
        Box(
            modifier.then(ThumbRatioModifier).then(events).then(TvButtonFocus)
                .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
                .then(focus.drawing)
                .background(Look.Surface),
        ) { content() }
    }

    /** O [OkHold] de um card, com o "apertado" passado direto para a camada da miniatura. */
    @Composable
    private fun rememberOkHold(
        focus: TvCardFocus,
        scope: CoroutineScope,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
        onLongRelease: (Boolean) -> Unit,
    ): OkHold {
        val click by rememberUpdatedState(onClick)
        val longClick by rememberUpdatedState(onLongClick)
        val release by rememberUpdatedState(onLongRelease)
        return remember(focus, scope) {
            OkHold(
                scope,
                onPress = focus::press,
                onClick = { click() },
                onLongClick = { longClick() },
                onLongRelease = { release(it) },
            )
        }
    }

    /** Todas as teclas de OK vão para o [hold] antes do clique. Sair do card cancela o OK. */
    private fun Modifier.okHold(hold: OkHold): Modifier =
        onPreviewKeyEvent { event ->
            val key = event.nativeKeyEvent
            if (key.keyCode !in OkKeys) return@onPreviewKeyEvent false
            when (event.type) {
                KeyEventType.KeyDown -> if (key.repeatCount == 0) hold.down(key.eventTime) else hold.repeatedDown()
                KeyEventType.KeyUp -> if (key.isCanceled) hold.cancel() else hold.up(key.downTime, key.eventTime)
            }
            true
        }

    /** A posição e o símbolo de mover distinguem o vídeo pego mesmo em temas sem cor. */
    @Composable
    private fun PositionBadge(number: Int, picked: Boolean, modifier: Modifier) {
        val foreground = if (picked) Look.OnGlow else Look.Text
        Row(
            modifier.padding(8.dp).background(if (picked) Look.GlowSoft else Look.Badge, BadgeShape)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (picked) Icon(Icons.Outlined.OpenWith, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
            BasicText(number.toString(), style = TypeScale.labelLarge.copy(color = foreground))
        }
    }

    @Composable
    private fun Badge(text: String, color: Color, modifier: Modifier) {
        BasicText(
            text,
            style = CardBadge,
            modifier = modifier.padding(8.dp)
                .background(color, BadgeShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }

    /**
     * O título e, embaixo, o canal numa linha e o resto (visualizações, data) na outra, em vez de
     * os dois numa linha só, cortados.
     */
    @Composable
    private fun VideoText(video: Video) {
        if (video.fromPlaylist != null) return CardText(video.title, subtitleOf(video))
        val name = remember(video.channelName, video.info) { channelNameOf(video) }
            ?: return CardText(video.title, video.info)
        CardText(video.title, null)
        val rest = remember(video.info, name, video.published) {
            metaAfterChannel(video.info, name, video.published)?.let(::spacedDots)
        }
        BasicText(
            name,
            style = CardMeta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = CardMetaGap, start = 2.dp, end = 2.dp),
        )
        if (rest != null) {
            BasicText(
                rest,
                style = CardMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }

    /**
     * Os textos dos cards (pedido do Johan, 2026-11-13): o título um pouco menor, para caber mais
     * dele, com as duas linhas mais juntas, e um respiro maior entre ele e o canal. Antes era o
     * titleSmall (14 sp, linhas de 20 sp), com o canal colado, e as linhas do título ficavam tão
     * longe uma da outra quanto do canal.
     */
    private val CardTitle = TypeScale.titleSmall.copy(color = Look.Text, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp)
    private val CardMeta = TypeScale.bodySmall.copy(color = Look.Sub, lineHeight = 15.sp)
    private val CardBadge = TypeScale.labelMedium.copy(color = Look.Text)

    private val CardMetaGap = 5.dp

    @Composable
    private fun CardText(title: String, subtitle: String?) {
        BasicText(
            title,
            style = CardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 11.dp, start = 2.dp, end = 2.dp),
        )
        if (subtitle != null) {
            val formatted = remember(subtitle) { spacedDots(subtitle) }
            BasicText(
                formatted,
                style = CardMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = CardMetaGap, start = 2.dp, end = 2.dp),
            )
        }
    }

    @Composable
    private fun MediaCard(
        title: String,
        subtitle: String?,
        imageUrl: String?,
        badge: String?,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        Column(modifier) {
            GlowCard(onClick = onClick, modifier = Modifier.semantics { contentDescription = title }) {
                Box(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().background(Look.Surface),
                    )
                    if (badge != null) Badge(badge, Look.Badge, Modifier.align(Alignment.BottomEnd))
                }
            }
            CardText(title, subtitle)
        }
    }

    @Composable
    override fun SubscribedChannels(vm: SubscribedChannelsViewModel, onOpen: (Channel) -> Unit, onBack: () -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        SubscribedChannelsPage(state, onRetry = vm::reload, onOpen = onOpen)
    }

    /**
     * Os canais inscritos (pedido do Johan, 2026-11-29): a foto e o nome, em ordem alfabética; OK
     * abre o canal.
     */
    @Composable
    internal fun SubscribedChannelsPage(state: UiState<List<Channel>>, onRetry: () -> Unit, onOpen: (Channel) -> Unit) {
        Column(Modifier.fillMaxSize().padding(listScreenPadding)) {
            Text(stringResource(R.string.subscribed_channels), style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Spacer(Modifier.height(20.dp))
            Loadable(state, onRetry = onRetry, focusRetry = true) { channels ->
                ChannelGrid(
                    channels,
                    emptyText = stringResource(R.string.subscribed_channels_empty),
                    onOpen = onOpen,
                    takeFocus = true,
                )
            }
        }
    }

    /** Canais numa grade (a foto redonda e o nome): os inscritos e os que um canal mostra na página dele. */
    @Composable
    internal fun ChannelGrid(channels: List<Channel>, emptyText: String, onOpen: (Channel) -> Unit, takeFocus: Boolean = false) {
        if (channels.isEmpty()) {
            Hint(emptyText)
            return
        }
        val grid = rememberLazyGridState()
        val navigation = rememberTvGridFocus(grid, columns = 6, items = channels, takeFocus = takeFocus)
        val first = remember { FocusRequester() }
        if (takeFocus) LaunchedEffect(grid) {
            withFrameNanos { }
            if (!navigation.restore()) first.requestFocus()
        }
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(GridGapX),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp),
            modifier = Modifier.focusRequester(first).then(navigation.keys).focusRestorer(),
        ) {
            itemsIndexed(channels, key = { _, c -> c.id }) { index, channel ->
                ChannelTile(channel, Modifier.gridItem(navigation, channel.id, index), onClick = { onOpen(channel) })
            }
        }
    }

    @Composable
    private fun ChannelTile(channel: Channel, modifier: Modifier, onClick: () -> Unit) {
        val focusedBorder = remember(Look.accent) { Border(BorderStroke(3.dp, Look.GlowSoft), shape = CircleShape) }
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Card(
                onClick = onClick,
                shape = CircleCardShape,
                border = CardDefaults.border(focusedBorder = focusedBorder),
                modifier = Modifier.size(88.dp).semantics { contentDescription = channel.title },
            ) {
                // A foto vem do tamanho dos avatares dos cards (88 px): aqui o círculo é maior.
                val photo = remember(channel.thumbnailUrl) {
                    channel.thumbnailUrl?.let { channelPhoto(it, TilePhotoPx) }
                }
                ChannelPhoto(channel.title, photo, MaterialTheme.typography.headlineSmall.copy(fontSize = 38.sp))
            }
            Text(
                channel.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }

    /** A foto dos canais na grade: 88 dp a 2x. */
    private const val TilePhotoPx = 176

    /** Sem foto ou com erro na rede, mantém o canal reconhecível. O nome já está no card. */
    @Composable
    private fun ChannelPhoto(title: String, photo: String?, style: TextStyle) {
        var failed by remember(photo) { mutableStateOf(false) }
        val background = Modifier.fillMaxSize().background(Look.monogramTone(title))
        if (photo.isNullOrBlank() || failed) {
            Box(background, contentAlignment = Alignment.Center) {
                Text(monogramOf(title), style = style, color = Look.Text, modifier = Modifier.clearAndSetSemantics {})
            }
        } else {
            AsyncImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = background,
                onError = { failed = true },
            )
        }
    }

    /** Um canal nos resultados: a foto redonda e o nome. */
    @Composable
    private fun ChannelCard(channel: Channel, modifier: Modifier, onClick: () -> Unit) {
        val focusedBorder = remember(Look.accent) { Border(BorderStroke(3.dp, Look.GlowSoft), shape = CircleShape) }
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Card(
                onClick = onClick,
                shape = CircleCardShape,
                border = CardDefaults.border(focusedBorder = focusedBorder),
                modifier = Modifier.size(128.dp).semantics { contentDescription = channel.title },
            ) {
                ChannelPhoto(channel.title, channel.thumbnailUrl, MaterialTheme.typography.headlineSmall.copy(fontSize = 48.sp))
            }
            Text(
                channel.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp),
            )
            channel.info?.let { info ->
                val formatted = remember(info) { spacedDots(info) }
                Text(
                    formatted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    /**
     * Campo de texto para o D-pad. Com o foco passando, ele é só uma caixa: o campo de texto de
     * verdade nem pode ter o foco, então as setas passam direto e o teclado não abre. OK abre o
     * campo e o teclado; a tecla de ação do teclado, cima, baixo ou "voltar" (com o teclado fechado)
     * fecham o teclado e devolvem o foco à caixa, e cima e baixo já seguem para o vizinho.
     *
     * Até a 1.0.22 o foco ia direto para o campo de texto, e o Compose só passa as setas adiante
     * quando o controle se apresenta como D-pad; nas TVs do Johan, o foco parava no campo, o
     * teclado abria e baixo não descia para a lista, na Busca e na Music (1.0.23).
     */
    @Composable
    private fun TvTextField(
        value: String,
        onValueChange: (String) -> Unit,
        placeholder: String,
        modifier: Modifier = Modifier,
        imeAction: ImeAction = ImeAction.Done,
        onAction: () -> Unit = {},
    ) {
        var editing by remember { mutableStateOf(false) }
        var focused by remember { mutableStateOf(false) }
        val box = remember { FocusRequester() }
        val field = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val stop = {
            keyboard?.hide()
            editing = false
            box.requestFocus()
        }
        LaunchedEffect(editing) { if (editing) field.requestFocus() }
        val colors = MaterialTheme.colorScheme
        val textStyle = remember(colors.onSurface) { TypeScale.titleMedium.copy(color = colors.onSurface) }
        val cursorBrush = remember(colors.onSurface) { SolidColor(colors.onSurface) }
        Box(
            modifier
                .focusRequester(box)
                .onFocusChanged { focused = it.hasFocus }
                .onKeyEvent { event ->
                    val ok = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (!ok || editing) return@onKeyEvent false
                    if (event.type == KeyEventType.KeyUp) editing = true
                    true
                }
                .focusable(),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = textStyle,
                cursorBrush = cursorBrush,
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(onAny = {
                    onAction()
                    stop()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(field)
                    .focusProperties { canFocus = editing }
                    .onFocusChanged { if (!it.isFocused && editing) editing = false }
                    .onPreviewKeyEvent { event ->
                        val direction = when (event.key) {
                            Key.DirectionUp -> FocusDirection.Up
                            Key.DirectionDown -> FocusDirection.Down
                            Key.Back -> null
                            Key.DirectionCenter -> {
                                // Com o teclado fechado (pelo "voltar" dele), OK o abre de novo.
                                if (event.type == KeyEventType.KeyUp) keyboard?.show()
                                return@onPreviewKeyEvent true
                            }
                            else -> return@onPreviewKeyEvent false
                        }
                        // Sai no "soltar" do voltar, para a tecla não chegar inteira ao app.
                        if (direction == null && event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent true
                        if (direction != null && event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                        stop()
                        direction?.let(focusManager::moveFocus)
                        true
                    },
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth()
                            .background(if (focused) colors.surfaceVariant else colors.surface, FieldShape)
                            .border(2.dp, if (focused) colors.border else colors.surfaceVariant, FieldShape)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                        inner()
                    }
                },
            )
        }
    }

    @Composable
    private fun SectionTitle(text: String) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = Look.Sub,
            modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
        )
    }

    @Composable
    private fun Hint(text: String) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
    }

    @Composable
    internal fun GridSkeleton(columns: Int = 4) {
        val label = stringResource(R.string.loading)
        // Tela estática: um desenho, sem montar e medir outra grade antes da de verdade.
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = label }) {
            val gap = GridGapX.toPx()
            val width = (size.width - gap * (columns - 1)) / columns
            if (width <= 0f) return@Canvas
            val height = width * 9f / 16f
            val row = height + 52.dp.toPx() + GridGapY.toPx()
            val color = Look.Surface
            val thumb = CornerRadius(ThumbRadius.toPx())
            val bar = CornerRadius(6.dp.toPx())
            clipRect {
                var y = GridTop.toPx()
                while (y < size.height) {
                    repeat(columns) { column ->
                        val x = column * (width + gap)
                        drawRoundRect(color, Offset(x, y), Size(width, height), thumb)
                        drawRoundRect(color, Offset(x, y + height + 14.dp.toPx()), Size(width * 0.85f, 16.dp.toPx()), bar)
                        drawRoundRect(color, Offset(x, y + height + 40.dp.toPx()), Size(width * 0.5f, 12.dp.toPx()), bar)
                    }
                    y += row
                }
            }
        }
    }

    /** Uma falha em segundo plano não pode tirar o controle de um filtro ou botão do título. */
    private fun Modifier.trackHeader(focused: MutableState<Boolean>) =
        onFocusChanged { focused.value = it.hasFocus }.focusGroup()

    /** [modifier] define os caminhos de foco do botão de nova tentativa, presente só na falha. */
    @Composable
    private fun <T> Loadable(
        state: UiState<T>,
        onRetry: () -> Unit,
        modifier: Modifier = Modifier,
        columns: Int = 4,
        focusRetry: Boolean = false,
        content: @Composable (T) -> Unit,
    ) {
        when (state) {
            // No lugar do "Loading…" (2026-11-03): cartões vazios onde os vídeos vão entrar, parados.
            UiState.Loading -> GridSkeleton(columns)
            is UiState.Error -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val retry = remember { FocusRequester() }
                Text(stringResource(state.reason.text), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                Button(onClick = onRetry, modifier = modifier.focusRequester(retry)) { Text(stringResource(R.string.retry)) }
                // Só ao aparecer. Sair do título ou voltar para o menu não dispara outro pedido.
                LaunchedEffect(Unit) { if (focusRetry) retry.requestFocus() }
            }
            is UiState.Ready -> content(state.data)
        }
    }
}
