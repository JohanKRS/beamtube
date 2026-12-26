package ytslim.ui.mobile

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.material3.Surface
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeEffectScope
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import ytslim.R
import ytslim.data.AppIcon
import ytslim.data.AppScope
import ytslim.data.AuthRepository
import ytslim.data.User
import ytslim.data.Users
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import ytslim.ui.LocalAddAccount
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import ytslim.data.RelatedVideos
import ytslim.ui.LocalOpenRelated
import ytslim.ui.RelatedViewModel
import ytslim.ui.LocalOpenSubscribedChannels
import ytslim.ui.SubscribedChannelsViewModel
import ytslim.ui.homeTabs
import ytslim.data.Channel
import ytslim.data.ChannelPhotos
import ytslim.data.Playlist
import ytslim.data.SavedVideos
import ytslim.data.SearchFilters
import ytslim.data.SearchItem
import ytslim.data.Topic
import ytslim.data.TopicRules
import ytslim.data.UpNext
import ytslim.data.Video
import ytslim.ui.AppIconPreview
import ytslim.ui.ChannelViewModel
import ytslim.ui.ExploreViewModel
import ytslim.ui.Accent
import ytslim.ui.AccentSwatch
import ytslim.ui.Accents
import ytslim.ui.Background
import ytslim.ui.BackgroundSwatch
import ytslim.ui.Backgrounds
import ytslim.ui.BeamGlyph
import ytslim.ui.FeedViewModel
import ytslim.ui.HistoryViewModel
import ytslim.ui.MusicViewModel
import ytslim.ui.rememberFullRows
import ytslim.ui.HomeTab
import ytslim.ui.LightSlit
import ytslim.ui.MetaLine
import ytslim.ui.ListMotion
import ytslim.ui.ListTop
import ytslim.ui.LocalTabVisit
import ytslim.ui.rememberTabGridState
import ytslim.ui.AppLanguage
import ytslim.ui.Language
import ytslim.ui.Look
import ytslim.ui.ExploreFilterBar
import ytslim.ui.LocalExploreFilterBar
import ytslim.ui.sleepDim
import ytslim.ui.TopicsViewModel
import ytslim.ui.findActivity
import ytslim.ui.label
import ytslim.ui.TypeScale
import ytslim.ui.Wordmark
import ytslim.ui.YouTubeLinks
import ytslim.ui.spacedDots
import ytslim.ui.channelNameOf
import ytslim.ui.Notice
import ytslim.ui.NoticeAction
import ytslim.ui.Notices
import ytslim.ui.blockNotice
import ytslim.ui.PlaylistViewModel
import ytslim.ui.Subscription
import ytslim.ui.PlaylistsViewModel
import ytslim.ui.PrefetchSearchThumbnails
import ytslim.ui.PrefetchThumbnails
import ytslim.ui.SeenRows
import ytslim.ui.RecommendedViewModel
import ytslim.ui.Refreshable
import ytslim.ui.Screens
import ytslim.ui.SearchFilterChoice
import ytslim.ui.SearchViewModel
import ytslim.ui.SettingsViewModel
import ytslim.ui.SubscribedPlaylistsViewModel
import ytslim.ui.TopicListsViewModel
import ytslim.ui.TopicListsViewModel.TopicList
import ytslim.ui.topicCounts
import ytslim.ui.SignInViewModel
import ytslim.ui.UiState
import ytslim.ui.VideoListContent
import ytslim.ui.VideoShare
import ytslim.ui.openChannelOf
import ytslim.ui.exploreFilterChoices
import ytslim.ui.captionChoices
import ytslim.ui.endActionOptions
import ytslim.ui.externalLinkOptions
import ytslim.ui.formatDuration
import ytslim.ui.metaAfterChannel
import ytslim.ui.monogramOf
import ytslim.ui.searchFilterChoices
import ytslim.ui.text
import ytslim.ui.toggleSaved

/** Altura das barras de vidro, sem contar as barras do sistema que ficam atrás delas. */
private val TopBarHeight = 56.dp

/** A chave do aviso no topo da lista de reordenar (os vídeos usam o próprio ID). */
private val BottomBarHeight = 60.dp
private val RailWidth = 80.dp

/** O espaço em cima da fresta com o facho, no alto do trilho. */
private val RailTop = 20.dp

/** A altura da fresta com o facho, no alto do trilho. */
private val RailGlyphHeight = 30.dp

/** A altura de cada ícone do trilho (o ícone tem 24). */
private val RailItemHeight = 56.dp

/** O respiro em cima da grade de vídeos, embaixo da barra de cima. */
private val GridTop = 20.dp

/**
 * O espaço entre a fresta e o primeiro item do trilho, calculado para o topo do item (o bloco que o
 * toque escolhe) ficar na linha do topo da primeira fileira de miniaturas, como na TV. A 1.0.8
 * alinhava o desenho do ícone, e o Johan preferiu o bloco, como era até a 1.0.7 (1.0.9).
 */
private val RailFirstItemGap = TopBarHeight + GridTop - RailTop - RailGlyphHeight

/** A fileira dos filtros da Explore, embaixo do nome na barra de cima, quando aberta (1.0.8). */
private val FilterBarHeight = 50.dp

/** Abrir e fechar a fileira dos filtros: a barra cresce e a lista desce, rápido. */
private const val FILTER_BAR_MS = 180

/** Quantos cartões o esqueleto de carregamento mostra (o bastante para encher a tela). */
private const val SKELETON_CARDS = 8

/**
 * Quanto as barras de vidro cobrem de cada lado. O conteúdo ocupa a tela inteira e rola por baixo
 * delas; as listas usam isto no contentPadding para o primeiro e o último item ficarem visíveis.
 */
private val LocalBars = compositionLocalOf { PaddingValues(0.dp) }

/**
 * A aba desta página é a que está aberta. O deslizar de lado também compõe as vizinhas fora de
 * hora: o pager adianta a próxima (ao chegar nos Recomendados, a Explore) e mostra a que aparece
 * pela borda durante o gesto. O que é só da aba aberta, como o aviso da Explore, olha isto.
 */
internal val LocalTabShown = compositionLocalOf { true }

/** No Android 12+ há desfoque real (RenderEffect); antes, um degradê quase opaco sem gravar a tela toda. */
private val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** De que borda da tela a barra de vidro sai: ali ela é mais opaca, e menos junto da lista. */
private enum class GlassEdge { Top, Bottom, Start }

private fun glassBrush(edge: GlassEdge, outer: Color, inner: Color): Brush = when (edge) {
    GlassEdge.Top -> Brush.verticalGradient(listOf(outer, inner))
    GlassEdge.Bottom -> Brush.verticalGradient(listOf(inner, outer))
    GlassEdge.Start -> Brush.horizontalGradient(listOf(outer, inner))
}

/** Vidro fosco com o desfoque do que passa por baixo (Android 12+; antes, quase opaco), em degradê (ver [Look.GlassEdge]). */
private fun glassStyle(edge: GlassEdge): HazeStyle = HazeStyle(
    backgroundColor = Look.Ground,
    tints = listOf(HazeTint(glassBrush(edge, Look.GlassEdge, Look.GlassInner))),
    blurRadius = 24.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(glassBrush(edge, Look.GlassFallbackEdge, Look.GlassFallbackInner)),
)

@Composable
private fun rememberGlassState(): HazeState? = if (supportsBlur) rememberHazeState() else null

private fun Modifier.glassSource(haze: HazeState?): Modifier = if (haze != null) hazeSource(haze) else this

/** O vidro segue o tom do fundo escolhido nos Ajustes ([Look.tones]): refeito quando ele muda. */
@Composable
private fun Modifier.glassEffect(haze: HazeState?, edge: GlassEdge): Modifier =
    if (haze != null) {
        val style = remember(Look.tones, edge) { glassStyle(edge) }
        hazeEffect(haze, style, block = LightGlass)
    } else {
        val brush = remember(Look.tones, edge) { glassBrush(edge, Look.GlassFallbackEdge, Look.GlassFallbackInner) }
        background(brush)
    }

/**
 * O desfoque calculado numa cópia menor do que passa por baixo e ampliado (o Haze escolhe a
 * escala): com 24 dp de desfoque a diferença não aparece, e rolar fica bem mais barato
 * (2026-11-03, sugestão da thread de desempenho).
 */
@OptIn(ExperimentalHazeApi::class)
private val LightGlass: HazeEffectScope.() -> Unit = { inputScale = HazeInputScale.Auto }

/** As cores do tema, refeitas quando a cor de destaque muda ([Look.accent]). */
private fun colors() = darkColorScheme(
    primary = Look.Fill,
    onPrimary = Look.OnGlow,
    primaryContainer = Look.SurfaceHigh,
    onPrimaryContainer = Look.Text,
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
    surfaceTint = Color.Transparent,
    surfaceBright = Look.SurfaceHigh,
    surfaceDim = Look.Ground,
    surfaceContainerLowest = Look.Ground,
    surfaceContainerLow = Look.Surface,
    surfaceContainer = Look.Surface,
    surfaceContainerHigh = Look.SurfaceHigh,
    surfaceContainerHighest = Look.SurfaceHigh,
    inverseSurface = Look.Text,
    inverseOnSurface = Look.Ground,
    inversePrimary = Look.Fill,
    outline = Look.Outline,
    outlineVariant = Look.Hairline,
    error = Look.Error,
    onError = Look.OnGlow,
)

private val Type: Typography = Typography(
    displayLarge = TypeScale.displayLarge,
    displayMedium = TypeScale.displayMedium,
    displaySmall = TypeScale.displaySmall,
    headlineLarge = TypeScale.headlineLarge,
    headlineMedium = TypeScale.headlineMedium,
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

/**
 * Títulos de vídeo em medium: a Outfit em semibold fica apertada em frases longas. O resto da
 * linha (canal, visualizações, data) em regular, com as letras um fio mais soltas.
 */
private val CardTitle = TextStyle(fontFamily = Look.Outfit, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp)
private val RowTitle = TextStyle(fontFamily = Look.Outfit, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
private val Meta = TextStyle(fontFamily = Look.Outfit, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.01.em, color = Look.Sub)
private val PillLabelStyle = TypeScale.labelLarge.copy(fontSize = 14.sp)
private val TopBarTitleStyle = TypeScale.titleLarge.copy(fontSize = 20.sp, letterSpacing = (-0.2).sp)
private val DetailTitleStyle = TypeScale.titleMedium.copy(fontSize = 17.sp)
private val MenuUserTitleStyle = RowTitle.copy(fontSize = 16.sp)
private val MenuVideoTitleStyle = RowTitle.copy(fontSize = 14.sp, lineHeight = 19.sp)
private val MenuItemStyle = TypeScale.bodyLarge.copy(fontSize = 15.sp)
private val SettingsUserStyle = TypeScale.bodyLarge.copy(fontSize = 15.sp)
private val SettingsActionStyle = TypeScale.labelLarge.copy(fontSize = 15.sp)
private val SettingsTitleStyle = TypeScale.labelLarge.copy(letterSpacing = 0.2.sp)
private val SettingsHintStyle = TypeScale.bodySmall.copy(lineHeight = 17.sp)
private val SettingsRowTitleStyle = TypeScale.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp)
private val SettingsValueStyle = Meta.copy(fontSize = 14.sp)
private val BadgeStyleNormal = TextStyle(fontFamily = Look.Outfit, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp)
private val BadgeStyleCompact = TextStyle(fontFamily = Look.Outfit, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp)

private val PillShape = RoundedCornerShape(22.dp)
private val MenuShape = RoundedCornerShape(18.dp)

/** A folga entre o menu do toque longo e as bordas da tela (pedido do Johan, 2026-11-30). */
private val MenuEdgeMargin = 12.dp
private val MenuThumbShape = RoundedCornerShape(8.dp)
private val SearchFieldShape = RoundedCornerShape(26.dp)
private val CardShape = RoundedCornerShape(14.dp)
private val RowShape = RoundedCornerShape(10.dp)
private val PlaylistShape = RoundedCornerShape(12.dp)
private val AvatarChipShape = RoundedCornerShape(8.dp)
private val BadgeShape = RoundedCornerShape(6.dp)
private val ChannelTabLabels = listOf(R.string.channel_videos, R.string.channel_playlists, R.string.channel_channels)

/** Interface de toque, para celular e tablet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
object MobileUi : Screens {

    @Composable
    override fun Theme(content: @Composable () -> Unit) {
        MaterialTheme(colorScheme = remember(Look.accent, Look.tones) { colors() }, typography = Type) {
            // Sem Scaffold, quem dá a cor do texto é isto (senão o texto sai preto).
            CompositionLocalProvider(LocalContentColor provides Look.Text, content = content)
        }
    }

    @Composable
    override fun NoticePill(notice: Notice?) {
        // O texto fica durante a animação de saída.
        var shown by remember { mutableStateOf(notice) }
        if (notice != null) shown = notice
        Box(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = BottomBarHeight + 20.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = notice != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                val action = shown?.action
                Row(
                    Modifier.padding(horizontal = 24.dp)
                        .shadow(16.dp, PillShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .background(Look.Pill, PillShape)
                        .border(1.dp, Look.Outline, PillShape)
                        .padding(start = 18.dp, end = if (action != null) 6.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        shown?.text.orEmpty(),
                        style = PillLabelStyle,
                        color = Look.Text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 12.dp).weight(1f, fill = false),
                    )
                    if (action != null) {
                        // "Undo": desfaz e a pílula some na hora.
                        TextButton(onClick = {
                            action.run()
                            shown?.let { Notices.dismiss(it.id) }
                        }) {
                            Text(action.label, style = PillLabelStyle, color = Look.Fill)
                        }
                    }
                }
            }
        }
    }

    @Composable
    override fun SignIn(vm: SignInViewModel, onGuest: (() -> Unit)?, onCancel: (() -> Unit)?) {
        val state by vm.state.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val clipboard = LocalClipboardManager.current
        BackHandler(enabled = onCancel != null) { onCancel?.invoke() }

        Column(
            modifier = Modifier.fillMaxSize().background(Look.Ground).windowInsetsPadding(WindowInsets.systemBars).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Wordmark(34.sp)
            Spacer(Modifier.height(40.dp))
            Text(stringResource(R.string.sign_in_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(24.dp))
            when (val s = state) {
                SignInViewModel.State.Requesting, SignInViewModel.State.SignedIn -> CircularProgressIndicator()
                is SignInViewModel.State.ShowCode -> {
                    Text(
                        stringResource(R.string.sign_in_instructions_touch),
                        textAlign = TextAlign.Center,
                        color = Look.Sub,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        s.code,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Look.GlowSoft,
                        modifier = Modifier.clickable { clipboard.setText(AnnotatedString(s.code)) },
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        clipboard.setText(AnnotatedString(s.code))
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AuthRepository.activateUrl(s.code))))
                    }) { Text(stringResource(R.string.sign_in_open_site)) }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.sign_in_waits), style = MaterialTheme.typography.bodySmall, color = Look.Sub)
                }
                is SignInViewModel.State.Error -> {
                    Text(stringResource(s.reason.text), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = vm::requestCode) { Text(stringResource(R.string.retry)) }
                }
            }
            // Sem conta: o convidado (só na primeira vez); ao acrescentar uma conta, voltar.
            if (onGuest != null || onCancel != null) {
                Spacer(Modifier.height(28.dp))
                TextButton(onClick = { (onGuest ?: onCancel)?.invoke() }) {
                    Text(stringResource(if (onGuest != null) R.string.sign_in_guest else R.string.cancel), color = Look.Sub)
                }
            }
        }
    }

    private data class TabInfo(val tab: HomeTab, val label: Int, val icon: ImageVector)

    /**
     * As abas da barra de baixo, na ordem do deslizar de lado: a Music logo depois da Explore
     * (pedido do Johan, 2026-12-03; com ela são seis ícones, uns 68 dp cada no celular). A Busca
     * abre pela lupa da barra de cima e as Configurações pelo menu da foto do usuário, também em
     * cima. O convidado só tem a busca ([homeTabs]).
     */
    private val tabs = listOf(
        TabInfo(HomeTab.SUBSCRIPTIONS, R.string.tab_subscriptions, Icons.Outlined.Subscriptions),
        TabInfo(HomeTab.RECOMMENDED, R.string.tab_recommended, Icons.Outlined.Explore),
        TabInfo(HomeTab.EXPLORE, R.string.tab_explore, Icons.Outlined.GridView),
        TabInfo(HomeTab.MUSIC, R.string.tab_music, Icons.Outlined.MusicNote),
        TabInfo(HomeTab.PLAYLISTS, R.string.tab_playlists, Icons.AutoMirrored.Outlined.PlaylistPlay),
        TabInfo(HomeTab.HISTORY, R.string.tab_history, Icons.Outlined.History),
    )
    /** No trilho lateral (tela deitada) cabe a Busca também. */
    private val railTabs = tabs.take(4) + TabInfo(HomeTab.SEARCH, R.string.tab_search, Icons.Outlined.Search) + tabs.drop(4)

    /** Os títulos da barra de cima, inclusive das telas que não estão nas barras de abas. */
    private val titles = railTabs + TabInfo(HomeTab.SETTINGS, R.string.tab_settings, Icons.Outlined.Tune)

    @Composable
    override fun Home(tab: HomeTab, onTab: (HomeTab) -> Unit, onReload: (HomeTab) -> Unit, content: @Composable (HomeTab) -> Unit) {
        val allowed = remember { homeTabs() }
        val barTabs = remember(allowed) { tabs.filter { it.tab in allowed } }
        val shownRailTabs = remember(allowed) { railTabs.filter { it.tab in allowed } }
        val swipe = remember(barTabs) { barTabs.map { it.tab } }
        // O convidado só tem a busca (1.0.8): ela é o início dele, sem abas nem "voltar".
        val searchOnly = swipe.isEmpty()
        // Voltar, na Busca e nas Configurações, leva de volta à aba de onde elas foram abertas.
        var lastTab by rememberSaveable { mutableStateOf(swipe.firstOrNull() ?: HomeTab.SEARCH) }
        LaunchedEffect(tab) { if (tab in swipe) lastTab = tab }
        val selectedPage = swipe.indexOf(tab)
        val pager = if (selectedPage >= 0) rememberPagerState(initialPage = selectedPage) { swipe.size } else null
        // O título e o indicador mudam juntos. A visita à aba só é confirmada no fim do gesto.
        val displayedTab = if (pager == null) tab else swipe[displayedPage(pager, selectedPage)]
        val aside = pager == null && !searchOnly
        BackHandler(enabled = aside) { onTab(lastTab) }
        // Tocar de novo na aba aberta sobe a lista dela ao começo ([ToTopOnTabTap]).
        val taps = remember { mutableStateMapOf<HomeTab, Int>() }
        val onTabTap: (HomeTab) -> Unit = { tapped -> if (tapped == tab) taps[tapped] = (taps[tapped] ?: 0) + 1 else onTab(tapped) }

        val haze = rememberGlassState()
        val config = LocalConfiguration.current
        // Tela deitada (tablet, ou celular de lado): trilho de ícones à esquerda em vez da barra de baixo.
        val rail = config.screenWidthDp > config.screenHeightDp && config.screenWidthDp >= 600 && !searchOnly
        // Com uma aba só, a barra de baixo não tem o que trocar.
        val showBottom = !rail && !aside && swipe.size > 1
        val system = systemInsets()
        val railWidth = RailWidth + system.start
        // Os filtros da Explore, abertos pelo botão ao lado do nome (1.0.8): a barra de cima cresce
        // para mostrá-los, e só a lista da Explore desce junto. As outras abas ficam no lugar.
        val exploreFilters = LocalExploreFilterBar.current
        val exploreChoices = remember(exploreFilters.filters) { exploreFilterChoices(exploreFilters.filters) }
        val filtersHeight by animateDpAsState(
            if (exploreFilters.open) FilterBarHeight else 0.dp,
            tween(FILTER_BAR_MS),
            label = "explore filters",
        )
        fun bars(extra: Dp) = PaddingValues(
            start = if (rail) railWidth else system.start,
            top = system.top + TopBarHeight + extra,
            end = system.end,
            bottom = system.bottom + if (showBottom) BottomBarHeight else 0.dp,
        )
        val bars = bars(0.dp)
        val exploreBars = bars(filtersHeight)

        Box(Modifier.fillMaxSize().background(Look.Ground)) {
            Box(Modifier.fillMaxSize().glassSource(haze)) {
                if (pager == null) {
                    CompositionLocalProvider(LocalBars provides bars) { content(tab) }
                } else {
                    SwipeTabs(
                        pager, swipe, selectedPage, onTab,
                        barsFor = { if (it == HomeTab.EXPLORE) exploreBars else bars },
                        tapsFor = { taps[it] ?: 0 },
                        content = content,
                    )
                }
            }
            val title = stringResource(titles.first { it.tab == displayedTab }.label)
            TopBar(
                haze,
                system,
                Modifier.padding(start = if (rail) railWidth else 0.dp),
                extra = if (displayedTab == HomeTab.EXPLORE) filtersHeight else 0.dp,
                below = {
                    Box(Modifier.padding(start = if (rail) 0.dp else system.start, end = system.end)) {
                        FilterRow(
                            exploreChoices,
                            onChange = { exploreFilters.onChange(it) },
                            padding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp),
                        )
                    }
                },
            ) {
                val back = !searchOnly && (tab == HomeTab.SETTINGS || (tab == HomeTab.SEARCH && !rail))
                if (back) BackButton { onTab(lastTab) } else Spacer(Modifier.width(8.dp))
                Row(Modifier.weight(1f).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = TopBarTitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (displayedTab == HomeTab.EXPLORE) FilterToggle(exploreFilters)
                    if (displayedTab == HomeTab.SUBSCRIPTIONS) ChannelsButton()
                }
                if (!aside && !rail && tab != HomeTab.SEARCH) {
                    BareIconButton(onClick = { onTab(HomeTab.SEARCH) }) {
                        Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.tab_search))
                    }
                }
                if (tab != HomeTab.SETTINGS) UserButton(onSettings = if (HomeTab.SETTINGS in allowed) ({ onTab(HomeTab.SETTINGS) }) else null)
            }
            if (rail) {
                Rail(haze, system, shownRailTabs, displayedTab, onTabTap, Modifier.align(Alignment.CenterStart))
            } else if (showBottom) {
                BottomNav(haze, system, barTabs, displayedTab, onTabTap, Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    /**
     * O botão dos filtros da Explore, logo depois do nome dela na barra de cima (1.0.8, pedido do
     * Johan): abre e fecha a fileira. Com algum filtro mudado, num tom diferente do parado
     * ([Look.ToolOn]), para isso não passar despercebido com a fileira fechada.
     */
    @Composable
    private fun FilterToggle(bar: ExploreFilterBar) = FilterToggle(open = bar.open, active = bar.active, onClick = bar::toggle)

    /**
     * O botão dos filtros ([open]: a fileira aberta; [active]: algum filtro mudado), na Explore e nos
     * relacionados. Sem fundo desde a 1.0.24 (antes, aberto, ganhava um círculo): parado, na cor de
     * destaque; aberto, claro; com um filtro mudado, no prata ou no branco do marcado nas cores de duas
     * metades e no creme nas outras ([Look.Tool], [Look.ToolOn], desde 2026-12-13).
     */
    @Composable
    private fun FilterToggle(open: Boolean, active: Boolean, onClick: () -> Unit) {
        val label = stringResource(if (open) R.string.explore_filters_hide else R.string.explore_filters_show)
        BareIconButton(onClick = onClick, modifier = Modifier.padding(start = 2.dp), tint = if (active) Look.ToolOn else if (open) Look.Text else Look.Tool) {
            Icon(Icons.Outlined.FilterList, contentDescription = label, modifier = Modifier.size(20.dp))
        }
    }

    /**
     * A lista dos canais inscritos, logo depois do nome "Subscriptions" na barra de cima (pedido do
     * Johan, 2026-11-29: sem pôr nada na grade das Inscrições; o mesmo lugar do botão dos filtros da
     * Explore).
     */
    @Composable
    private fun ChannelsButton() {
        val open = LocalOpenSubscribedChannels.current
        BareIconButton(onClick = open, modifier = Modifier.padding(start = 2.dp), tint = Look.Tool) {
            Icon(Icons.Outlined.Groups, contentDescription = stringResource(R.string.subscribed_channels), modifier = Modifier.size(22.dp))
        }
    }

    /**
     * Só o salto iniciado pela seleção de outra aba fixa o título e o indicador no destino. Durante um deslize
     * ou a continuação dele, currentPage acompanha o centro mesmo ao soltar e tocar de novo.
     */
    @Composable
    private fun displayedPage(pager: PagerState, selectedPage: Int): Int {
        var jumping by remember(pager, selectedPage) { mutableStateOf(pager.currentPage != selectedPage) }
        if (!jumping) return pager.currentPage
        LaunchedEffect(pager, selectedPage) {
            try {
                pager.animateScrollToPage(selectedPage)
            } finally {
                // Arrastar com o dedo também pode encerrar o salto antes de chegar.
                jumping = false
            }
        }
        return selectedPage
    }

    /**
     * As abas da barra de baixo lado a lado: deslizar para o lado troca de aba, e tocar numa aba
     * desliza até ela. Cada aba guarda a própria posição da lista (ver AppRoot).
     */
    @Composable
    private fun SwipeTabs(
        pager: PagerState,
        swipeTabs: List<HomeTab>,
        selectedPage: Int,
        onTab: (HomeTab) -> Unit,
        barsFor: (HomeTab) -> PaddingValues,
        tapsFor: (HomeTab) -> Int,
        content: @Composable (HomeTab) -> Unit,
    ) {
        var shownPage by remember(pager) { mutableIntStateOf(selectedPage) }
        val onSettled by rememberUpdatedState { page: Int ->
            shownPage = page
            if (page != selectedPage) onTab(swipeTabs[page])
        }
        LaunchedEffect(pager) {
            // settledPage pode mudar durante o embalo, antes de parar. A navegação e os efeitos
            // da aba (por exemplo, o aviso da Explore) só contam a página parada e alinhada.
            snapshotFlow {
                if (!pager.isScrollInProgress && pager.currentPageOffsetFraction == 0f) pager.currentPage else null
            }.filterNotNull().collect { onSettled(it) }
        }
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { swipeTabs[it].name }) { page ->
            val shown by remember(pager, page) { derivedStateOf { shownPage == page } }
            CompositionLocalProvider(
                LocalTabShown provides shown,
                LocalBars provides barsFor(swipeTabs[page]),
                LocalTabTaps provides tapsFor(swipeTabs[page]),
            ) { content(swipeTabs[page]) }
        }
    }

    /**
     * A foto do usuário, no canto da barra de cima (pedido do Johan, 2026-11-14): abre o menu com o
     * usuário aberto em cima (a foto e o nome), as outras contas, o convidado, "Add account" e os
     * Ajustes ([onSettings]; o convidado não tem). Tocar num usuário troca na hora.
     */
    @Composable
    private fun UserButton(onSettings: (() -> Unit)?) {
        val user by Users.current.collectAsStateWithLifecycle()
        val accounts by Users.accounts.collectAsStateWithLifecycle()
        val addAccount = LocalAddAccount.current
        var open by remember { mutableStateOf(false) }
        val others = remember(accounts, user?.slot, user?.guest) {
            accounts.filter { it.slot != user?.slot } + listOfNotNull(Users.guestUser.takeIf { user?.guest != true })
        }
        Box {
            BareIconButton(onClick = { open = true }) {
                UserPhoto(user, 30.dp, contentDescription = stringResource(R.string.user_menu))
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                shape = MenuShape,
                containerColor = Look.SurfaceHigh,
                modifier = Modifier.widthIn(min = 248.dp),
            ) {
                // O usuário aberto, em cima, maior.
                Row(Modifier.padding(start = 16.dp, end = 20.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    UserPhoto(user, 40.dp)
                    Text(
                        userName(user),
                        style = MenuUserTitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                Hairline(Modifier.fillMaxWidth().height(1.dp))
                others.forEach { other ->
                    DropdownMenuItem(
                        text = { Text(userName(other), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { UserPhoto(other, 28.dp) },
                        onClick = {
                            open = false
                            AppScope.launch { Users.switchTo(other) }
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.user_add)) },
                    leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = Look.Sub, modifier = Modifier.size(28.dp).padding(2.dp)) },
                    onClick = {
                        open = false
                        addAccount()
                    },
                )
                if (onSettings != null) {
                    Hairline(Modifier.fillMaxWidth().height(1.dp))
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tab_settings)) },
                        leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null, tint = Look.Sub, modifier = Modifier.size(28.dp).padding(2.dp)) },
                        onClick = {
                            open = false
                            onSettings()
                        },
                    )
                }
            }
        }
    }

    /** O nome de um usuário no menu e nos Ajustes ("Guest" no convidado). */
    @Composable
    private fun userName(user: User?): String =
        if (user == null || user.guest) stringResource(R.string.user_guest) else user.name.orEmpty().ifBlank { "?" }

    /** A foto de um usuário: a da conta, ou um círculo com um boneco no convidado. */
    @Composable
    private fun UserPhoto(user: User?, size: Dp, contentDescription: String? = null) {
        val modifier = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
        Box(modifier) {
            if (user == null || user.guest) {
                Box(Modifier.size(size).background(Look.SurfaceHigh, CircleShape).border(1.dp, Look.Outline, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = Look.Sub, modifier = Modifier.size(size * 0.62f))
                }
            } else {
                Avatar(user.name.orEmpty().ifBlank { "?" }, user.photo, size)
            }
        }
    }

    /** As barras do sistema (status, navegação). O recorte da câmera fica de fora de propósito. */
    @Immutable
    private data class SystemInsets(val start: Dp, val top: Dp, val end: Dp, val bottom: Dp)

    @Composable
    private fun systemInsets(): SystemInsets {
        val dir = LocalLayoutDirection.current
        val nav = WindowInsets.navigationBars.asPaddingValues()
        return SystemInsets(
            start = nav.calculateStartPadding(dir),
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
            end = nav.calculateEndPadding(dir),
            bottom = nav.calculateBottomPadding(),
        )
    }

    /**
     * Barra de cima de vidro: passa por trás da barra de status. [extra] a mais de altura mostra
     * [below] embaixo da linha do nome (os filtros da Explore, 1.0.8).
     */
    @Composable
    private fun TopBar(
        haze: HazeState?,
        system: SystemInsets,
        modifier: Modifier = Modifier,
        extra: Dp = 0.dp,
        below: @Composable () -> Unit = {},
        content: @Composable RowScope.() -> Unit,
    ) {
        Box(modifier.fillMaxWidth().height(system.top + TopBarHeight + extra).glassEffect(haze, GlassEdge.Top)) {
            Column(Modifier.fillMaxSize().padding(top = system.top)) {
                Row(
                    Modifier.fillMaxWidth().height(TopBarHeight).padding(start = 4.dp, end = system.end + 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
                if (extra > 0.dp) Box(Modifier.fillMaxWidth().height(extra).clipToBounds()) { below() }
            }
            Hairline(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp))
        }
    }

    /** Barra de abas de vidro, só com ícones: vai até o fim da tela, por trás da barra de gestos. */
    @Composable
    private fun BottomNav(haze: HazeState?, system: SystemInsets, tabs: List<TabInfo>, tab: HomeTab, onTab: (HomeTab) -> Unit, modifier: Modifier) {
        Box(modifier.fillMaxWidth().height(system.bottom + BottomBarHeight).glassEffect(haze, GlassEdge.Bottom)) {
            Hairline(Modifier.align(Alignment.TopStart).fillMaxWidth().height(1.dp))
            Row(
                Modifier.align(Alignment.TopCenter).widthIn(max = 520.dp).fillMaxWidth().height(BottomBarHeight)
                    .padding(start = system.start + 12.dp, end = system.end + 12.dp),
            ) {
                tabs.forEach { info ->
                    val selected = info.tab == tab
                    val label = stringResource(info.label)
                    // Sem o fundo do toque (1.0.24): o ícone tocado só acende na cor de destaque (no
                    // branco nas cores de duas metades, com o indicador vermelho embaixo).
                    val press = remember { MutableInteractionSource() }
                    val pressed by press.collectIsPressedAsState()
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .selectable(selected = selected, interactionSource = press, indication = null, role = Role.Tab, onClick = { onTab(info.tab) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(info.icon, contentDescription = label, tint = if (pressed) Look.Pressed else if (selected) Look.Text else Look.Sub)
                        if (selected) LightSlit(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(14.dp, 3.dp), Look.TouchSlit)
                    }
                }
            }
        }
    }

    /** Trilho de vidro à esquerda, na tela deitada: vai de cima a baixo, por trás das barras do sistema. */
    @Composable
    private fun Rail(haze: HazeState?, system: SystemInsets, items: List<TabInfo>, tab: HomeTab, onTab: (HomeTab) -> Unit, modifier: Modifier) {
        Box(modifier.fillMaxHeight().width(RailWidth + system.start).glassEffect(haze, GlassEdge.Start)) {
            Column(
                Modifier.fillMaxHeight().padding(start = system.start, top = system.top + RailTop, bottom = system.bottom + 16.dp).width(RailWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BeamGlyph(Modifier.size(width = 40.dp, height = RailGlyphHeight))
                Spacer(Modifier.height(RailFirstItemGap))
                items.forEach { info ->
                    val selected = info.tab == tab
                    val press = remember { MutableInteractionSource() }
                    val pressed by press.collectIsPressedAsState()
                    Box(
                        Modifier.fillMaxWidth().height(RailItemHeight)
                            .selectable(selected = selected, interactionSource = press, indication = null, role = Role.Tab, onClick = { onTab(info.tab) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(info.icon, contentDescription = stringResource(info.label), tint = if (pressed) Look.Pressed else if (selected) Look.Text else Look.Sub)
                        if (selected) LightSlit(Modifier.align(Alignment.CenterStart).size(3.dp, 22.dp), Look.TouchSlit)
                    }
                }
            }
            Hairline(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(1.dp))
        }
    }

    @Composable
    private fun Hairline(modifier: Modifier) {
        Box(modifier.background(Look.Hairline))
    }

    /**
     * Página fora das abas (playlist, canal): barra de vidro com o Voltar, e o conteúdo rolando por
     * baixo. [titleEnd] fica logo depois do título (o botão dos filtros nos relacionados, como o
     * da Explore); [extra] a mais de altura mostra [below] embaixo da linha do título, e o
     * conteúdo desce junto.
     */
    @Composable
    internal fun DetailFrame(
        title: String,
        navigation: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit = {},
        titleEnd: (@Composable RowScope.() -> Unit)? = null,
        extra: Dp = 0.dp,
        below: @Composable () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        val haze = rememberGlassState()
        val system = systemInsets()
        val bars = PaddingValues(start = system.start, top = system.top + TopBarHeight + extra, end = system.end, bottom = system.bottom)
        Box(Modifier.fillMaxSize().background(Look.Ground)) {
            Box(Modifier.fillMaxSize().glassSource(haze)) {
                CompositionLocalProvider(LocalBars provides bars) { content() }
            }
            TopBar(
                haze,
                system,
                extra = extra,
                below = { Box(Modifier.padding(start = system.start, end = system.end)) { below() } },
            ) {
                navigation()
                if (titleEnd == null) {
                    Text(
                        title,
                        style = DetailTitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                } else {
                    Row(Modifier.weight(1f).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            style = DetailTitleStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        titleEnd()
                    }
                }
                actions()
            }
        }
    }

    /** O contentPadding das listas: o espaço das barras de vidro mais uma margem. */
    @Composable
    private fun barsPlus(start: Dp = 16.dp, top: Dp = 16.dp, end: Dp = 16.dp, bottom: Dp = 28.dp): PaddingValues {
        val bars = LocalBars.current
        val dir = LocalLayoutDirection.current
        return PaddingValues(
            start = bars.calculateStartPadding(dir) + start,
            top = bars.calculateTopPadding() + top,
            end = bars.calculateEndPadding(dir) + end,
            bottom = bars.calculateBottomPadding() + bottom,
        )
    }

    @Composable
    override fun Feed(vm: FeedViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        Loadable(state, onRetry = vm::reload, refresh = vm, placeholder = { VideoGridSkeleton() }) { content ->
            VideoGrid(content, emptyText = stringResource(R.string.feed_empty), onNearEnd = vm::loadMore, onPlay = onPlay, onOpenChannel = onOpenChannel)
        }
    }

    @Composable
    override fun Recommended(vm: RecommendedViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        // Com a aba na tela (e não só preparada ao lado, no deslizar), a lista nova entra abaixo do
        // que já foi visto ([RecommendedViewModel.onScreen]).
        val tabShown = LocalTabShown.current
        DisposableEffect(vm, tabShown) {
            vm.onScreen(tabShown)
            onDispose { vm.onScreen(false) }
        }
        Loadable(state, onRetry = vm::reload, refresh = vm, placeholder = { VideoGridSkeleton() }) { content ->
            VideoGrid(content, emptyText = stringResource(R.string.recommended_empty), onNearEnd = vm::loadMore, onPlay = onPlay, onOpenChannel = onOpenChannel, onSeen = vm::seen)
        }
    }

    @Composable
    override fun Explore(vm: ExploreViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        val filters by vm.filters.collectAsStateWithLifecycle()
        val showIntro by vm.showIntro.collectAsStateWithLifecycle()
        // Os filtros ficam na barra de cima, atrás do botão ao lado do nome (1.0.8, [ExploreFilterBar]).
        val filterBar = LocalExploreFilterBar.current
        LaunchedEffect(filters) { filterBar.filters = filters }
        SideEffect { filterBar.onChange = vm::setFilters }
        // A aba abriu de verdade (e não só preparada ao lado dos Recomendados, ou por trás): o
        // próximo sorteio pode ser preparado.
        val tabShown = LocalTabShown.current
        LaunchedEffect(tabShown) { if (tabShown) vm.seen() }
        Loadable(state, onRetry = vm::reload, refresh = vm, placeholder = { VideoGridSkeleton() }) { content ->
            VideoGrid(
                content,
                emptyText = stringResource(if (filters.isDefault) R.string.explore_empty else R.string.explore_filtered_empty),
                onNearEnd = vm::loadMore,
                onPlay = onPlay,
                onOpenChannel = onOpenChannel,
            )
        }
        // Só na primeira vez (enquanto os primeiros vídeos carregam): o que é a Explore. Só com a
        // Explore aberta, e não quando ela é preparada ao lado dos Recomendados.
        if (showIntro && LocalTabShown.current) {
            AlertDialog(
                onDismissRequest = vm::dismissIntro,
                modifier = Modifier.sleepDim(sleepDim(tv = false), AlertDialogDefaults.shape),
                title = { Text(stringResource(R.string.tab_explore)) },
                text = { Text(stringResource(R.string.explore_intro)) },
                confirmButton = { TextButton(onClick = vm::dismissIntro) { Text(stringResource(R.string.got_it)) } },
            )
        }
    }

    @Composable
    override fun History(vm: HistoryViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        val res = LocalResources.current
        val remove = { video: Video ->
            val undo = vm.remove(video) { Notices.show(res.getString(R.string.history_remove_failed, it)) }
            Notices.show(res.getString(R.string.history_removed), NoticeAction(res.getString(R.string.undo), undo))
        }
        // O mesmo visual das playlists (pedido do Johan): miniatura ao lado do título.
        Loadable(state, onRetry = vm::reload, refresh = vm) { content ->
            VideoRows(
                content,
                onNearEnd = vm::loadMore,
                onPlay = onPlay,
                onOpenChannel = onOpenChannel,
                showSaved = true,
                header = null,
                onRemove = remove,
                emptyText = stringResource(R.string.history_empty),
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
        val filters by vm.filters.collectAsStateWithLifecycle()
        val results by vm.results.collectAsStateWithLifecycle()
        val suggestions by vm.suggestions.collectAsStateWithLifecycle()
        val choices = remember(filters) { searchFilterChoices(filters) }
        // O texto do campo fica aqui (um StateFlow no campo faz o cursor pular).
        var text by rememberSaveable { mutableStateOf(vm.query.value) }
        var fieldFocused by remember { mutableStateOf(false) }
        val focus = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val submit = { query: String ->
            text = query
            vm.search(query)
            keyboard?.hide()
            focusManager.clearFocus()
        }
        LaunchedEffect(Unit) { if (results == null) runCatching { focus.requestFocus() } }

        val bars = LocalBars.current
        val dir = LocalLayoutDirection.current
        Column(
            Modifier.fillMaxSize().padding(
                start = bars.calculateStartPadding(dir),
                top = bars.calculateTopPadding(),
                end = bars.calculateEndPadding(dir),
            ),
        ) {
            SearchField(
                text,
                onChange = {
                    text = it
                    vm.onQueryChange(it)
                },
                hint = stringResource(R.string.search_hint),
                focus = focus,
                onFocused = { fieldFocused = it },
                onSubmit = { submit(text) },
            )
            FilterRow(choices, onChange = vm::setFilters)
            if (fieldFocused && suggestions.isNotEmpty()) {
                Suggestions(suggestions, bottom = bars.calculateBottomPadding(), onPick = submit)
            } else {
                results?.let { state ->
                    CompositionLocalProvider(LocalBars provides PaddingValues(bottom = bars.calculateBottomPadding())) {
                        Loadable(state, onRetry = { vm.search() }, placeholder = { VideoGridSkeleton(top = 12.dp) }) { data ->
                            SearchResults(data, onNearEnd = vm::loadMore, onPlay, onOpenChannel, onOpenPlaylist)
                        }
                    }
                }
            }
        }
    }

    /** O campo da busca (Busca e Music): o X apaga o texto e deixa o cursor no campo. */
    @Composable
    private fun SearchField(
        text: String,
        onChange: (String) -> Unit,
        hint: String,
        focus: FocusRequester,
        onFocused: (Boolean) -> Unit,
        onSubmit: () -> Unit,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                .focusRequester(focus)
                .onFocusChanged { onFocused(it.isFocused) },
            placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (text.isEmpty()) null else {
                {
                    BareIconButton(onClick = {
                        onChange("")
                        runCatching { focus.requestFocus() }
                    }) { Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.search_clear)) }
                }
            },
            singleLine = true,
            shape = SearchFieldShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Look.Surface,
                unfocusedContainerColor = Look.Surface,
                focusedBorderColor = Look.Glow.copy(alpha = 0.55f),
                unfocusedBorderColor = Look.Hairline,
                cursorColor = Look.Glow,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        )
    }

    /** As sugestões do YouTube embaixo do campo da busca. */
    @Composable
    private fun Suggestions(suggestions: List<String>, bottom: Dp, onPick: (String) -> Unit) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottom + 16.dp)) {
            items(suggestions) { suggestion ->
                ListItem(
                    headlineContent = { Text(suggestion) },
                    leadingContent = { Icon(Icons.Outlined.Search, contentDescription = null, tint = Look.Sub) },
                    modifier = Modifier.clickable { onPick(suggestion) },
                )
            }
        }
    }

    /**
     * A aba Music (pedido do Johan, 2026-12-03): a busca só de vídeos e, antes de buscar, os clipes do
     * Histórico. Tocar num clipe começa a rádio de clipes parecidos.
     */
    @Composable
    override fun Music(vm: MusicViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit) {
        val shelf by vm.shelf.collectAsStateWithLifecycle()
        val results by vm.results.collectAsStateWithLifecycle()
        val suggestions by vm.suggestions.collectAsStateWithLifecycle()
        var text by rememberSaveable { mutableStateOf(vm.query.value) }
        var fieldFocused by remember { mutableStateOf(false) }
        val focus = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val submit = { query: String ->
            text = query
            vm.search(query)
            keyboard?.hide()
            focusManager.clearFocus()
        }
        val bars = LocalBars.current
        val dir = LocalLayoutDirection.current
        Column(
            Modifier.fillMaxSize().padding(
                start = bars.calculateStartPadding(dir),
                top = bars.calculateTopPadding(),
                end = bars.calculateEndPadding(dir),
            ),
        ) {
            SearchField(
                text,
                onChange = {
                    text = it
                    vm.onQueryChange(it)
                },
                hint = stringResource(R.string.music_search_hint),
                focus = focus,
                onFocused = { fieldFocused = it },
                onSubmit = { submit(text) },
            )
            CompositionLocalProvider(LocalBars provides PaddingValues(bottom = bars.calculateBottomPadding())) {
                val found = results
                when {
                    fieldFocused && suggestions.isNotEmpty() -> Suggestions(suggestions, bottom = bars.calculateBottomPadding(), onPick = submit)
                    found != null -> Loadable(found, onRetry = { vm.search() }, placeholder = { VideoGridSkeleton(top = 12.dp) }) { data ->
                        MusicGrid(data.videos, data.loadingMore, { if (!data.moreFailed) vm.loadMore() }, onPlay, onOpenChannel) {
                            searchFooter(data.videos.isEmpty(), data.hasMore, data.loadingMore, data.moreFailed, vm::loadMore)
                        }
                    }
                    // Antes de buscar, os clipes do histórico, sem título nem texto (pedido do Johan, 2026-12-03),
                    // até fechar a última linha inteira (2026-12-11).
                    else -> MusicGrid(shelf.fromHistory.orEmpty(), loadingMore = false, onNearEnd = {}, onPlay, onOpenChannel, fullRows = true)
                }
            }
        }
    }

    /**
     * Os clipes da Music, com o [footer] da busca embaixo. [fullRows]: o
     * histórico, que vai até a última linha inteira com as colunas deste aparelho
     * ([MusicShelf.fullRows]: 50 no celular em pé, 48 com três colunas).
     */
    @Composable
    private fun MusicGrid(
        videos: List<Video>,
        loadingMore: Boolean,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        fullRows: Boolean = false,
        footer: LazyGridScope.() -> Unit = {},
    ) {
        val grid = rememberTabGridState()
        val shown = if (fullRows) rememberFullRows(grid, videos) else videos
        ToTopOnTabTap(grid)
        NearEnd(grid, shown.size, onNearEnd)
        PrefetchThumbnails(shown, grid)
        val cards = rememberCardState()
        val stacked = LocalConfiguration.current.screenWidthDp >= 560
        LazyVerticalGrid(
            state = grid,
            columns = videoColumns(),
            contentPadding = barsPlus(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(shown, key = { it.id }, contentType = { "video" }) { video ->
                VideoCard(video, cards, onPlay, onOpenChannel, stacked = stacked)
            }
            footer()
            if (loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "progress") { Progress() }
            }
        }
    }

    /** Os filtros (busca e Recomendações): um chip por filtro, cada um com o menu dos valores. */
    @Composable
    internal fun FilterRow(
        choices: List<SearchFilterChoice>,
        onChange: (SearchFilters) -> Unit,
        padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(padding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.forEach { choice ->
                key(choice.label) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        FilterChip(
                            selected = !choice.isDefault,
                            onClick = { open = true },
                            label = { Text(if (choice.isDefault) stringResource(choice.label) else choice.selected.text()) },
                            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
                            shape = MenuShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = Look.Text,
                                iconColor = Look.Sub,
                                selectedContainerColor = Look.Glow.copy(alpha = 0.14f),
                                selectedLabelColor = Look.GlowSoft,
                                selectedTrailingIconColor = Look.GlowSoft,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = !choice.isDefault,
                                borderColor = Look.Outline,
                                selectedBorderColor = Look.Glow.copy(alpha = 0.45f),
                            ),
                        )
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            choice.options.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.text()) },
                                    leadingIcon = { if (option.selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Look.Glow) },
                                    onClick = {
                                        open = false
                                        onChange(option.filters)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun LazyGridScope.searchFooter(
        empty: Boolean, hasMore: Boolean, loading: Boolean, failed: Boolean, onMore: () -> Unit,
    ) {
        if (loading || (!empty && !failed)) return
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "searchFooter") {
            if (!hasMore) {
                Text(stringResource(R.string.search_empty), textAlign = TextAlign.Center, color = Look.Sub, modifier = Modifier.fillMaxWidth().padding(32.dp))
            } else {
                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                    TextButton(onClick = onMore) { Text(stringResource(if (failed) R.string.retry else R.string.load_more)) }
                }
            }
        }
    }

    @Composable
    internal fun SearchResults(
        data: SearchViewModel.Results,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
    ) {
        val grid = rememberTabGridState()
        NearEnd(grid, data.items.size, { if (!data.moreFailed) onNearEnd() })
        PrefetchSearchThumbnails(data.items, grid)
        val cards = rememberCardState()
        val stacked = LocalConfiguration.current.screenWidthDp >= 560
        LazyVerticalGrid(
            state = grid,
            columns = videoColumns(),
            contentPadding = barsPlus(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(
                data.items,
                key = { it.key },
                span = { if (it is SearchItem.ChannelItem) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                contentType = {
                    when (it) {
                        is SearchItem.VideoItem -> "video"
                        is SearchItem.ChannelItem -> "channel"
                        is SearchItem.PlaylistItem -> "playlist"
                    }
                },
            ) { item ->
                when (item) {
                    is SearchItem.VideoItem -> VideoCard(item.video, cards, onPlay, onOpenChannel, stacked = stacked)
                    is SearchItem.ChannelItem -> ChannelRow(item.channel, onClick = { onOpenChannel(item.channel) })
                    is SearchItem.PlaylistItem -> PlaylistRow(item.playlist, onClick = { onOpenPlaylist(item.playlist) })
                }
            }
            searchFooter(data.items.isEmpty(), data.hasMore, data.loadingMore, data.moreFailed, onNearEnd)
            if (data.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "progress") { Progress() }
            }
        }
    }

    @Composable
    override fun Playlists(vm: PlaylistsViewModel, onOpen: (Playlist) -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        Loadable(state, onRetry = vm::reload, refresh = vm) { playlists -> PlaylistGrid(playlists, onOpen) }
    }

    @Composable
    internal fun PlaylistGrid(playlists: List<Playlist>, onOpen: (Playlist) -> Unit, header: (@Composable () -> Unit)? = null) {
        val grid = rememberTabGridState()
        ToTopOnTabTap(grid)
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(minSize = 340.dp),
            contentPadding = barsPlus(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
            items(playlists, key = { it.browseId }) { playlist ->
                PlaylistRow(playlist, onClick = { onOpen(playlist) })
            }
        }
    }

    @Composable
    override fun SubscribedChannels(vm: SubscribedChannelsViewModel, onOpen: (Channel) -> Unit, onBack: () -> Unit) {
        val state by vm.state.collectAsStateWithLifecycle()
        SubscribedChannelsPage(state, onRetry = vm::reload, onOpen = onOpen, onBack = onBack)
    }

    /**
     * Os canais inscritos (pedido do Johan, 2026-11-29): a foto e o nome, em ordem alfabética, e
     * tocar abre o canal. Uma coluna no celular; mais colunas no tablet.
     */
    @Composable
    internal fun SubscribedChannelsPage(state: UiState<List<Channel>>, onRetry: () -> Unit, onOpen: (Channel) -> Unit, onBack: () -> Unit) {
        DetailFrame(title = stringResource(R.string.subscribed_channels), navigation = { BackButton(onBack) }) {
            Loadable(state, onRetry = onRetry) { channels ->
                ChannelList(channels, emptyText = stringResource(R.string.subscribed_channels_empty), onOpen = onOpen)
            }
        }
    }

    /** Canais em linhas (a foto e o nome): os inscritos e os que um canal mostra na página dele. */
    @Composable
    internal fun ChannelList(channels: List<Channel>, emptyText: String, onOpen: (Channel) -> Unit, header: (@Composable () -> Unit)? = null) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 300.dp),
            contentPadding = barsPlus(start = 8.dp, top = 8.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (header != null) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 12.dp)) { header() }
                }
            }
            if (channels.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                    Text(emptyText, textAlign = TextAlign.Center, color = Look.Sub, modifier = Modifier.fillMaxWidth().padding(32.dp))
                }
            }
            items(channels, key = { it.id }, contentType = { "channel" }) { channel ->
                ChannelLine(channel, onClick = { onOpen(channel) })
            }
        }
    }

    @Composable
    private fun ChannelLine(channel: Channel, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clip(PlaylistShape).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(channel.title, channel.thumbnailUrl, 40.dp)
            Text(
                channel.title,
                style = RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 16.dp),
            )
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
        val otherUsers = remember(accounts, user?.slot) { accounts.filter { it.slot != user?.slot } + Users.guestUser }

        // Em grupos (cartões arredondados com as linhas dentro), com a explicação embaixo de cada
        // um, em letra pequena. Os usuários ficam em cima: as Configurações abrem pelo menu da foto.
        LazyColumn(
            Modifier.fillMaxSize(),
            state = key(LocalTabVisit.current) { rememberLazyListState() },
            contentPadding = barsPlus(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Os usuários (pedido do Johan, 2026-11-14): o aberto em cima, com o Sign out; tocar em
            // outro troca na hora; o convidado e "Add account" no fim.
            item(key = "users") {
                SettingsGroup(stringResource(R.string.users_title), hint = stringResource(R.string.users_hint)) {
                    val current = user
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        UserPhoto(current, 44.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(userName(current), style = RowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.settings_account), style = Meta)
                        }
                        TextButton(onClick = vm::signOut) { Text(stringResource(R.string.sign_out)) }
                    }
                    otherUsers.forEach { other ->
                        RowDivider()
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.switchTo(other) }
                                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserPhoto(other, 36.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(userName(other), style = SettingsUserStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (other.guest) Text(stringResource(R.string.user_guest_desc), style = Meta, maxLines = 2)
                            }
                        }
                    }
                    RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onAddAccount).padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Look.Fill, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.user_add), style = SettingsActionStyle, color = Look.Fill)
                    }
                }
            }

            item(key = "subscriptions") {
                SettingsGroup(stringResource(R.string.settings_subscriptions)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_show_lives),
                        subtitle = stringResource(R.string.settings_show_lives_desc),
                        modifier = Modifier.clickable(role = Role.Switch) { vm.setShowLives(!settings.showLives) },
                    ) { SettingsSwitch(settings.showLives) }
                }
            }

            item(key = "save") {
                SettingsGroup(stringResource(R.string.settings_save_target)) {
                    val target = settings.saveTarget.title ?: stringResource(R.string.watch_later)
                    SettingsRow(
                        title = stringResource(R.string.settings_save_target_row),
                        modifier = Modifier.clickable {
                            choosingTarget = !choosingTarget
                            if (choosingTarget) vm.loadOwnPlaylists()
                        },
                    ) { Value(target, open = choosingTarget) }
                    if (choosingTarget) {
                        when (val own = ownPlaylists) {
                            null, UiState.Loading -> { RowDivider(); Progress() }
                            is UiState.Error -> { RowDivider(); ErrorRow(stringResource(own.reason.text), onRetry = vm::loadOwnPlaylists) }
                            is UiState.Ready -> own.data.forEach { playlist ->
                                val selected = playlist.id == settings.saveTarget.playlistId
                                RowDivider()
                                SettingsRow(
                                    title = playlist.title,
                                    modifier = Modifier.selectable(selected = selected, role = Role.RadioButton) {
                                        vm.setSaveTarget(playlist)
                                        choosingTarget = false
                                    },
                                    indent = true,
                                ) { if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Look.Glow, modifier = Modifier.size(20.dp)) }
                            }
                        }
                    }
                }
            }

            // Os tópicos um por um ficam numa tela só deles (1.0.8, pedido do Johan: as duas listas
            // no meio dos Ajustes faziam a página crescer a cada tópico).
            item(key = "topics") {
                SettingsGroup(stringResource(R.string.settings_topics), hint = stringResource(R.string.settings_topics_hint)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_topics_choose),
                        modifier = Modifier.clickable(onClick = onOpenTopics),
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Look.Sub) }
                    RowDivider()
                    SettingsRow(
                        title = stringResource(R.string.settings_topics_yours),
                        subtitle = topicCounts(settings.filters.preferred.size, settings.filters.excluded.size),
                        modifier = Modifier.clickable(onClick = onOpenTopicLists),
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Look.Sub) }
                }
            }

            item(key = "blocked") {
                SettingsGroup(stringResource(R.string.settings_blocked), hint = stringResource(R.string.settings_blocked_hint)) {
                    if (settings.filters.blocked.isEmpty()) EmptyRow(stringResource(R.string.settings_blocked_empty))
                    settings.filters.blocked.forEachIndexed { i, channel ->
                        if (i > 0) RowDivider()
                        // O bloqueio vale neste aparelho; a linha de baixo diz se a conta já recebeu o "Don't recommend channel".
                        SettingsRow(
                            title = channel.name.ifBlank { channel.id },
                            subtitle = stringResource(if (channel.onAccount) R.string.settings_blocked_account else R.string.settings_blocked_device),
                        ) {
                            TextButton(onClick = { vm.unblock(channel.id) }) { Text(stringResource(R.string.unblock)) }
                        }
                    }
                }
            }

            // O fim do vídeo (1.0, pedido do Johan): sugestões, voltar, tocar a próxima ou ficar parado.
            item(key = "end") {
                SettingsGroup(stringResource(R.string.settings_end), hint = stringResource(R.string.settings_end_hint)) {
                    endActionOptions.forEachIndexed { i, (action, label) ->
                        if (i > 0) RowDivider()
                        val selected = settings.endAction == action
                        SettingsRow(
                            title = stringResource(label),
                            modifier = Modifier.selectable(selected = selected, role = Role.RadioButton) { vm.setEndAction(action) },
                        ) { if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Look.Glow, modifier = Modifier.size(20.dp)) }
                    }
                }
            }

            // O idioma da legenda (pedido do Johan depois da 1.0.9): o botão do player só liga e desliga.
            item(key = "captions") {
                val context = LocalContext.current
                val captions = remember(context, settings.captionLanguage) { captionChoices(context, settings.captionLanguage) }
                SettingsGroup(stringResource(R.string.settings_captions), hint = stringResource(R.string.settings_captions_hint)) {
                    captions.forEachIndexed { i, choice ->
                        if (i > 0) RowDivider()
                        SettingsRow(
                            title = choice.title,
                            subtitle = choice.subtitle,
                            modifier = Modifier.selectable(selected = choice.selected, role = Role.RadioButton) { vm.setCaptionLanguage(choice.value) },
                        ) { if (choice.selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Look.Glow, modifier = Modifier.size(20.dp)) }
                    }
                }
            }

            // Os links do YouTube de outros apps (pedido do Johan, 2026-11-29): do Android 12 em
            // diante eles só abrem aqui depois que a pessoa marca os endereços na tela "Abrir por
            // padrão" do BeamTube. A linha diz como está e abre essa tela.
            if (YouTubeLinks.supported) item(key = "open_links") { OpenLinksGroup() }

            item(key = "links") {
                SettingsGroup(stringResource(R.string.settings_links)) {
                    externalLinkOptions.forEachIndexed { i, (mode, label) ->
                        if (i > 0) RowDivider()
                        val selected = settings.externalLinks == mode
                        SettingsRow(
                            title = stringResource(label),
                            modifier = Modifier.selectable(selected = selected, role = Role.RadioButton) { vm.setExternalLinks(mode) },
                        ) { if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Look.Glow, modifier = Modifier.size(20.dp)) }
                    }
                }
            }

            // As playlists inscritas ficam numa tela só delas (1.0.9, pedido do Johan, como os tópicos).
            item(key = "playlists") {
                SettingsGroup(stringResource(R.string.tab_playlists), hint = stringResource(R.string.settings_playlists_hint)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_playlists),
                        modifier = Modifier.clickable(onClick = onOpenPlaylists),
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Look.Sub) }
                }
            }

            item(key = "language") {
                val activity = LocalContext.current.findActivity()
                val current = remember { activity?.let(AppLanguage::current) ?: Language.SYSTEM }
                SettingsGroup(stringResource(R.string.settings_language)) {
                    Language.entries.forEachIndexed { i, language ->
                        if (i > 0) RowDivider()
                        val selected = current == language
                        SettingsRow(
                            title = language.native ?: stringResource(language.label ?: R.string.language_system),
                            modifier = Modifier.selectable(selected = selected, role = Role.RadioButton) {
                                activity?.let { AppLanguage.select(it, language) }
                            },
                        ) { if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Look.Glow, modifier = Modifier.size(20.dp)) }
                    }
                }
            }

            item(key = "icon") {
                // As cores em fileiras de sete, nas mesmas colunas das cores de destaque: em cima as
                // sete delas, embaixo as antigas (1.0.22). A escolhida ganha um anel e o nome embaixo.
                SettingsGroup(stringResource(R.string.settings_app_icon), hint = stringResource(R.string.settings_app_icon_hint)) {
                    AppIcon.entries.chunked(ICON_ROW).forEachIndexed { row, icons ->
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = if (row == 0) 16.dp else 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            icons.forEach { icon ->
                                val selected = appIcon == icon
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape)
                                        .border(2.dp, if (selected) Look.Glow else Color.Transparent, CircleShape)
                                        .selectable(selected = selected, role = Role.RadioButton) { vm.setAppIcon(icon) },
                                    contentAlignment = Alignment.Center,
                                ) { AppIconPreview(icon, 36.dp) }
                            }
                            // A fileira incompleta guarda o lugar das que faltam, para as colunas baterem.
                            repeat(ICON_ROW - icons.size) { Spacer(Modifier.size(44.dp)) }
                        }
                    }
                    Text(
                        stringResource(appIcon.label),
                        style = Meta,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
                    )
                }
            }

            item(key = "accent") {
                // As cores de destaque do mesmo jeito que as do ícone: bolinhas lado a lado, a
                // escolhida com um anel claro e o nome embaixo (pedido do Johan, 2026-11-03).
                val accent = Look.accent
                SettingsGroup(stringResource(R.string.settings_accent), hint = stringResource(R.string.settings_accent_hint)) {
                    // Em fileiras de sete, como as do ícone: as de duas cores (1.0.24) ficam embaixo.
                    Accent.entries.chunked(ICON_ROW).forEachIndexed { row, options ->
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = if (row == 0) 16.dp else 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            options.forEach { option ->
                                val selected = accent == option
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape)
                                        .border(2.dp, if (selected) Look.Text else Color.Transparent, CircleShape)
                                        .selectable(selected = selected, role = Role.RadioButton) { Accents.select(option) },
                                    contentAlignment = Alignment.Center,
                                ) { AccentSwatch(option, 30.dp) }
                            }
                            repeat(ICON_ROW - options.size) { Spacer(Modifier.size(44.dp)) }
                        }
                    }
                    Text(
                        stringResource(accent.label),
                        style = Meta,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
                    )
                }
            }

            item(key = "background") {
                // O fundo do app (1.0.8, pedido do Johan): o grafite do celular (o padrão aqui), o
                // quase preto da TV ou o preto puro das telas OLED. Os três quase se confundem no
                // cartão, então cada um leva o nome embaixo.
                val current = Backgrounds.current
                SettingsGroup(stringResource(R.string.settings_background), hint = stringResource(R.string.settings_background_hint)) {
                    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 14.dp)) {
                        Background.entries.forEach { option ->
                            val selected = current == option
                            Column(
                                Modifier.weight(1f).clip(PlaylistShape)
                                    .selectable(selected = selected, role = Role.RadioButton) { Backgrounds.select(option) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(44.dp).border(2.dp, if (selected) Look.Text else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { BackgroundSwatch(option, 32.dp) }
                                Text(
                                    stringResource(option.label),
                                    style = Meta,
                                    color = if (selected) Look.Text else Look.Sub,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

    }

    @Composable
    override fun TopicLists(vm: TopicListsViewModel, onBack: () -> Unit) {
        val settings by vm.settings.collectAsStateWithLifecycle()
        // Tópico aberto no diálogo: a lista e a posição (null = tópico novo).
        var editing by remember { mutableStateOf<Pair<TopicList, Int?>?>(null) }

        DetailFrame(title = stringResource(R.string.settings_topics_yours), navigation = { BackButton(onBack) }) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = barsPlus(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "preferred") {
                    TopicGroup(
                        title = R.string.settings_preferred,
                        hint = R.string.settings_preferred_hint,
                        topics = settings.filters.preferred,
                        onEdit = { editing = TopicList.PREFERRED to it },
                        onRemove = { vm.removeTopic(TopicList.PREFERRED, it) },
                    )
                }
                item(key = "excluded") {
                    TopicGroup(
                        title = R.string.settings_excluded,
                        hint = R.string.settings_excluded_hint,
                        topics = settings.filters.excluded,
                        onEdit = { editing = TopicList.EXCLUDED to it },
                        onRemove = { vm.removeTopic(TopicList.EXCLUDED, it) },
                    )
                }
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

        DetailFrame(title = stringResource(R.string.settings_playlists), navigation = { BackButton(onBack) }) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = barsPlus(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "playlists") {
                    SettingsGroup(title = null, hint = stringResource(R.string.settings_playlists_hint)) {
                        error?.let { message ->
                            Text(
                                stringResource(R.string.action_failed, message),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                        when (val p = playlists) {
                            UiState.Loading -> Progress()
                            is UiState.Error -> ErrorRow(stringResource(p.reason.text), onRetry = vm::reload)
                            is UiState.Ready -> {
                                if (p.data.isEmpty()) EmptyRow(stringResource(R.string.settings_playlists_empty))
                                p.data.forEachIndexed { i, item ->
                                    if (i > 0) RowDivider()
                                    Row(
                                        Modifier.fillMaxWidth().clickable { onOpen(item.playlist) }
                                            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Thumbnail(item.playlist.thumbnailUrl, Modifier.width(80.dp), shape = AvatarChipShape)
                                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                            Text(item.playlist.title, style = RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            item.playlist.info?.let { info ->
                                                val formatted = remember(info) { spacedDots(info) }
                                                Text(formatted, style = Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (item.busy) {
                                            CircularProgressIndicator(Modifier.padding(horizontal = 12.dp).size(22.dp), strokeWidth = 2.dp)
                                        } else {
                                            TextButton(onClick = { vm.unsubscribe(item.playlist) }) { Text(stringResource(R.string.settings_unsubscribe)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Se os links do YouTube abrem no BeamTube, com a linha que abre a tela "Abrir por padrão" do
     * Android. Lido de novo a cada volta para o app: a pessoa marca os endereços com ele por trás.
     */
    @Composable
    private fun OpenLinksGroup() {
        val unavailable = stringResource(R.string.settings_open_links_no_settings)
        val context = LocalContext.current
        var status by remember { mutableStateOf(YouTubeLinks.read(context)) }
        LifecycleResumeEffect(Unit) {
            status = YouTubeLinks.read(context)
            onPauseOrDispose { }
        }
        // Os passos só enquanto falta algo: com tudo ligado, a linha basta.
        val current = status
        val hint = if (current?.state == YouTubeLinks.State.ON) null else stringResource(R.string.settings_open_links_hint)
        SettingsGroup(stringResource(R.string.settings_open_links), hint = hint) {
            SettingsRow(
                title = stringResource(R.string.settings_open_links_row),
                subtitle = current?.let { openLinksText(it) },
                // Inteiro, sem reticências: com a letra maior ou a tela estreita (o S24 Ultra do
                // Johan), duas linhas cortavam o texto ao lado do "Desligado".
                subtitleLines = 4,
                modifier = Modifier.clickable {
                    if (!YouTubeLinks.openSettings(context.findActivity() ?: context)) {
                        Notices.show(unavailable, long = true)
                    }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (current != null) {
                        Text(
                            stringResource(openLinksLabel(current.state)),
                            style = SettingsValueStyle,
                            color = if (current.state == YouTubeLinks.State.ON) Look.Fill else Look.Sub,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Look.Sub)
                }
            }
        }
    }

    @Composable
    private fun openLinksText(status: YouTubeLinks.Status): String = when (status.state) {
        YouTubeLinks.State.ON -> stringResource(R.string.settings_open_links_state_on)
        YouTubeLinks.State.SOME -> stringResource(R.string.settings_open_links_state_some, status.missing.joinToString(", "))
        YouTubeLinks.State.OFF -> stringResource(R.string.settings_open_links_state_off)
    }

    private fun openLinksLabel(state: YouTubeLinks.State): Int = when (state) {
        YouTubeLinks.State.ON -> R.string.settings_remote_on
        YouTubeLinks.State.SOME -> R.string.settings_open_links_some
        YouTubeLinks.State.OFF -> R.string.settings_remote_off
    }

    /** Um grupo das Configurações: o nome em cima, um cartão com as linhas e a explicação embaixo. */
    @Composable
    private fun SettingsGroup(title: String?, hint: String? = null, content: @Composable () -> Unit) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 8.dp)) {
            if (title != null) {
                Text(
                    title,
                    style = SettingsTitleStyle,
                    color = Look.Sub,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                )
            }
            Column(Modifier.fillMaxWidth().clip(MenuShape).background(Look.Surface)) { content() }
            if (hint != null) {
                Text(
                    hint,
                    style = SettingsHintStyle,
                    color = Look.Sub.copy(alpha = 0.8f),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
                )
            }
        }
    }

    /** Uma linha dentro de um grupo: o título (e uma linha menor embaixo) e, à direita, o controle. */
    @Composable
    private fun SettingsRow(
        title: String,
        modifier: Modifier = Modifier,
        subtitle: String? = null,
        subtitleLines: Int = 2,
        indent: Boolean = false,
        trailing: (@Composable () -> Unit)? = null,
    ) {
        Row(
            modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = if (indent) 32.dp else 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = SettingsRowTitleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    val formatted = remember(subtitle) { spacedDots(subtitle) }
                    Text(formatted, style = Meta, maxLines = subtitleLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
            trailing?.invoke()
        }
    }

    /** O valor escolhido, à direita da linha, com a seta que abre a escolha. */
    @Composable
    private fun Value(text: String, open: Boolean) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = SettingsValueStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp))
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = Look.Sub,
                modifier = Modifier.graphicsLayer { rotationZ = if (open) 180f else 0f },
            )
        }
    }

    @Composable
    private fun SettingsSwitch(checked: Boolean) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Look.OnGlow,
                checkedTrackColor = Look.Glow,
                checkedBorderColor = Look.Glow,
                uncheckedThumbColor = Look.Sub,
                uncheckedTrackColor = Look.Ground,
                uncheckedBorderColor = Look.Outline,
            ),
        )
    }

    /** O fio entre as linhas de um grupo, a partir do começo do texto. */
    @Composable
    private fun RowDivider() {
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Look.Hairline))
    }

    @Composable
    private fun EmptyRow(text: String) {
        Text(text, style = SettingsValueStyle, modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp))
    }

    @Composable
    private fun TopicGroup(title: Int, hint: Int, topics: List<Topic>, onEdit: (Int?) -> Unit, onRemove: (Int) -> Unit) {
        SettingsGroup(stringResource(title), hint = stringResource(hint)) {
            topics.forEachIndexed { index, topic ->
                if (index > 0) RowDivider()
                SettingsRow(
                    title = topic.label(),
                    subtitle = topic.keywords.joinToString(", "),
                    modifier = Modifier.clickable { onEdit(index) },
                ) {
                    BareIconButton(onClick = { onRemove(index) }, tint = Look.Sub) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.topic_remove), modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (topics.isNotEmpty()) RowDivider()
            Row(
                Modifier.fillMaxWidth().clickable { onEdit(null) }.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Look.Fill, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.topic_add), style = SettingsActionStyle, color = Look.Fill)
            }
        }
    }

    @Composable
    private fun TopicDialog(initial: Topic?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
        var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
        var keywords by rememberSaveable { mutableStateOf(initial?.keywords?.joinToString(", ").orEmpty()) }
        val valid = name.isNotBlank() && TopicRules.parseKeywords(keywords).isNotEmpty()
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.sleepDim(sleepDim(tv = false), AlertDialogDefaults.shape),
            title = { Text(stringResource(if (initial == null) R.string.topic_add else R.string.topic_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.topic_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = keywords,
                        onValueChange = { keywords = it },
                        label = { Text(stringResource(R.string.topic_keywords)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onSave(name, keywords) }, enabled = valid) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
    }

    @Composable
    override fun Topics(vm: TopicsViewModel, firstRun: Boolean, onDone: () -> Unit) = MobileTopics(vm, firstRun, onDone)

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
        val saveTarget by SavedVideos.target.collectAsStateWithLifecycle()
        val res = LocalResources.current
        val loadedTitle = (state as? UiState.Ready)?.data?.title
        val shownTitle = title.ifBlank { loadedTitle ?: stringResource(R.string.playlist_default_title) }

        DetailFrame(title = shownTitle, navigation = { BackButton(onBack) }) {
            Loadable(state, onRetry = vm::reload, refresh = vm) { content ->
                val shown = subscription as? Subscription.Shown
                VideoRows(
                    content = content,
                    onNearEnd = vm::loadMore,
                    onPlay = onPlay,
                    onOpenChannel = onOpenChannel,
                    // Na própria playlist do botão Save, o marcador estaria em todos os vídeos.
                    showSaved = vm.playlistId != saveTarget.playlistId,
                    header = shown?.let { { SubscribeHeader(it) { vm.toggleSubscription(shownTitle) } } },
                    onRemove = if (editable) {
                        { video ->
                            val undo = vm.remove(video) { Notices.show(res.getString(R.string.playlist_remove_failed, it)) }
                            Notices.show(res.getString(R.string.playlist_removed, shownTitle), NoticeAction(res.getString(R.string.undo), undo))
                        }
                    } else {
                        null
                    },
                    // Nas suas playlists, segurar o vídeo e arrastar muda a ordem na hora, e deslizar para a direita leva ao topo.
                    // A lista guardada no aparelho pode estar velha: os dois valem só com a da conta.
                    onMove = if (editable && !content.cached) vm::move else null,
                    onDrop = { vm.drop { Notices.show(res.getString(R.string.reorder_failed, it)) } },
                    onMoveToTop = { video ->
                        if (vm.moveToTop(video) { Notices.show(res.getString(R.string.reorder_failed, it)) }) {
                            Notices.show(res.getString(R.string.moved_to_top))
                        }
                    },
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
        RelatedPage(
            title, state, filters,
            onFilters = vm::setFilters,
            onRetry = vm::reload,
            onNearEnd = vm::loadMore,
            onPlay = onPlay,
            onOpenChannel = onOpenChannel,
            onBack = onBack,
        )
    }

    /**
     * Os vídeos relacionados (1.0.15): "Related videos" na barra de cima e, em cima da grade, o
     * título do vídeo de onde se veio. Cartões vazios enquanto a primeira página não chega.
     * Separada para as fotos de tela.
     *
     * Os filtros de data, duração e ordem (pedido do Johan, 2026-11-30) ficam como os da Explore:
     * atrás do botão logo depois do nome, que abre e fecha a fileira na barra de cima e fica na
     * cor de destaque quando algum filtro está mudado ([filtersOpen]: aberta já de início, para as
     * fotos).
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
        onBack: () -> Unit,
        filtersOpen: Boolean = false,
    ) {
        var open by rememberSaveable { mutableStateOf(filtersOpen) }
        val choices = remember(filters) { exploreFilterChoices(filters) }
        val filtersHeight by animateDpAsState(if (open) FilterBarHeight else 0.dp, tween(FILTER_BAR_MS), label = "related filters")
        DetailFrame(
            title = stringResource(R.string.related_title),
            navigation = { BackButton(onBack) },
            titleEnd = { FilterToggle(open = open, active = !filters.isDefault, onClick = { open = !open }) },
            extra = filtersHeight,
            below = { FilterRow(choices, onChange = onFilters, padding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp)) },
        ) {
            Loadable(state, onRetry = onRetry, placeholder = { VideoGridSkeleton() }) { content ->
                VideoGrid(
                    content,
                    emptyText = stringResource(if (filters.isDefault) R.string.related_empty else R.string.related_filtered_empty),
                    onNearEnd = onNearEnd,
                    onPlay = onPlay,
                    onOpenChannel = onOpenChannel,
                    header = title.takeIf { it.isNotBlank() }?.let {
                        { Text(it, style = Meta, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp)) }
                    },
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
            refresh = vm,
            onNearEnd = vm::loadMore,
            onPlay = onPlay,
            onOpenPlaylist = onOpenPlaylist,
            onBack = onBack,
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
        refresh: Refreshable?,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
        onBack: () -> Unit,
        onOpenChannel: (Channel) -> Unit = {},
        initialTab: Int = 0,
    ) {
        var tab by rememberSaveable { mutableIntStateOf(initialTab) }
        DetailFrame(
            title = title.ifBlank { stringResource(R.string.channel_default_title) },
            navigation = { BackButton(onBack) },
            // Bloquear: só um ícone pequeno na barra de cima (âmbar quando bloqueado); o resultado vem num aviso.
            actions = {
                BareIconButton(onClick = onBlock, tint = if (blocked) Look.Glow else Look.Sub) {
                    Icon(
                        Icons.Outlined.Block,
                        contentDescription = stringResource(if (blocked) R.string.channel_unblock else R.string.channel_block),
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        ) {
            Loadable(state, onRetry = onRetry, refresh = refresh) { content ->
                val hasPlaylists = content.playlists.isNotEmpty()
                val hasChannels = content.channels.isNotEmpty()
                // As abas que o canal tem: Vídeos sempre; Playlists e Canais só com o que mostrar.
                val tabs = listOf(0) + listOfNotNull(1.takeIf { hasPlaylists }, 2.takeIf { hasChannels })
                val shown = subscription as? Subscription.Shown
                // Em cima da lista, numa linha só (1.0.8, pedido do Johan): Vídeos e Playlists à esquerda e
                // a inscrição à direita, do mesmo tamanho. Até a 1.0.7, a inscrição era um botão maior,
                // sozinho numa linha acima dos dois. A inscrição é medida primeiro, inteira, e as abas
                // ficam com o resto e rolam de lado se não couberem (1.0.25: com Vídeos, Playlists e
                // Canais em português, o "Inscrito" ficava espremido, com uma letra embaixo da outra).
                val header: (@Composable () -> Unit)? = if (tabs.size == 1 && shown == null) null else {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                val tabsScroll = rememberScrollState()
                                Row(
                                    Modifier.weight(1f).fadeEnd(tabsScroll.canScrollForward).horizontalScroll(tabsScroll),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (tabs.size > 1) {
                                        tabs.forEach { i ->
                                            Segment(stringResource(ChannelTabLabels[i]), selected = tab == i) { tab = i }
                                        }
                                    }
                                }
                                shown?.let { SubscribeChip(it, onToggle = onSubscribe) }
                            }
                            shown?.error?.let { Text(stringResource(R.string.action_failed, it), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                if (tab == 1 && hasPlaylists) {
                    PlaylistGrid(content.playlists, onOpenPlaylist, header = header)
                } else if (tab == 2 && hasChannels) {
                    ChannelList(content.channels, emptyText = "", onOpen = onOpenChannel, header = header)
                } else {
                    VideoGrid(
                        content.videos,
                        emptyText = stringResource(R.string.list_empty),
                        onNearEnd = onNearEnd,
                        onPlay = onPlay,
                        onOpenChannel = null,
                        header = header,
                    )
                }
            }
        }
    }

    @Composable
    internal fun Segment(label: String, selected: Boolean, onClick: () -> Unit) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label, maxLines = 1, softWrap = false) },
            shape = MenuShape,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = Color.Transparent,
                labelColor = Look.Sub,
                selectedContainerColor = Look.SurfaceHigh,
                selectedLabelColor = Look.Text,
            ),
            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Look.Outline, selectedBorderColor = Color.Transparent),
        )
    }

    /**
     * Apaga aos poucos a ponta direita de uma fileira que rola de lado, quando [more] (tem mais para a
     * direita), em vez de cortar o último item seco na borda.
     */
    private fun Modifier.fadeEnd(more: Boolean): Modifier = if (!more) this else this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val fade = 28.dp.toPx()
            drawRect(
                Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - fade, endX = size.width),
                topLeft = Offset(size.width - fade, 0f),
                size = Size(fade, size.height),
                blendMode = BlendMode.DstIn,
            )
        }

    /**
     * A inscrição na página do canal, do tamanho de Vídeos e Playlists (1.0.8): cheia na cor de
     * destaque ("+ Subscribe") ou contornada nela ("✓ Subscribed"). Tocar de novo cancela.
     */
    @Composable
    internal fun SubscribeChip(state: Subscription.Shown, onToggle: () -> Unit) {
        val subscribed = state.subscribed
        val content = if (subscribed) Look.Fill else Look.OnGlow
        FilterChip(
            selected = false,
            onClick = { if (!state.busy) onToggle() },
            label = { Text(stringResource(if (subscribed) R.string.playlist_subscribed else R.string.playlist_subscribe), maxLines = 1, softWrap = false) },
            leadingIcon = {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = content, strokeWidth = 2.dp)
                } else {
                    Icon(if (subscribed) Icons.Filled.Check else Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            },
            shape = MenuShape,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = if (subscribed) Color.Transparent else Look.Fill,
                labelColor = content,
                iconColor = content,
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = false,
                borderColor = if (subscribed) Look.Fill.copy(alpha = 0.45f) else Color.Transparent,
            ),
        )
    }

    @Composable
    internal fun SubscribeHeader(state: Subscription.Shown, onToggle: () -> Unit) {
        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            SubscribeButton(state, onToggle)
            Text(
                stringResource(if (state.subscribed) R.string.playlist_subscribed_hint_touch else R.string.playlist_subscribe_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Look.Sub,
                modifier = Modifier.padding(top = 8.dp),
            )
            state.error?.let {
                Text(stringResource(R.string.action_failed, it), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    /** "+ Subscribe" ou "✓ Subscribed", na playlist e no canal. Tocar de novo cancela a inscrição. */
    @Composable
    internal fun SubscribeButton(state: Subscription.Shown, onToggle: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.subscribed) {
                // Inscrito: contorno na cor de destaque e um ✓.
                OutlinedButton(
                    onClick = onToggle,
                    enabled = !state.busy,
                    border = BorderStroke(1.dp, Look.Fill.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Look.Fill),
                    contentPadding = PaddingValues(start = 16.dp, end = 22.dp),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.playlist_subscribed))
                }
            } else {
                Button(onClick = onToggle, enabled = !state.busy, contentPadding = PaddingValues(start = 16.dp, end = 22.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.playlist_subscribe))
                }
            }
            if (state.busy) {
                Spacer(Modifier.width(12.dp))
                CircularProgressIndicator(Modifier.size(24.dp))
            }
        }
    }

    /** Chama [onNearEnd] quando a rolagem chega perto do fim (para carregar a próxima página). */
    /**
     * Pede a próxima página quando faltam [ahead] itens para o fim. Cada página que chega muda
     * [count] e pede de novo, então a lista vai carregando à frente enquanto rola. [ready] muda
     * quando a lista da conta troca a guardada no aparelho.
     */
    @Composable
    private fun NearEnd(grid: LazyGridState, count: Int, onNearEnd: () -> Unit, ahead: Int = 6, ready: Boolean = true) {
        val currentOnNearEnd by rememberUpdatedState(onNearEnd)
        val nearEnd by remember(grid, ahead) {
            derivedStateOf {
                val last = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                last >= grid.layoutInfo.totalItemsCount - ahead
            }
        }
        LaunchedEffect(nearEnd, count, ready) { if (nearEnd) currentOnNearEnd() }
    }

    /**
     * O que os cards precisam além do vídeo: quais estão no Watch later, as fotos dos canais, o
     * escopo compartilhado da grade (para abrir canal) e o que vai no menu do toque longo ([VideoMenu]):
     * salvar ([onSave], null dentro da própria playlist do botão Save) e os relacionados
     * ([onRelated]). [saved] e [photos] ficam como State para que cada card leia só o seu
     * vídeo/canal sem recompor a grade inteira.
     */
    @Stable
    private class CardState(
        val saved: State<Set<String>>,
        val photos: State<Map<String, String>>,
        val showSaved: Boolean,
        val scope: CoroutineScope,
        val onSave: ((Video) -> Unit)?,
        val onRelated: ((Video) -> Unit)?,
    )

    /**
     * @param showSaved false na própria playlist do botão Save: lá o marcador estaria em todos os
     * vídeos, e o menu não tem o salvar (para tirar, é deslizar; pedido do Johan, 2026-11-03).
     */
    @Composable
    private fun rememberCardState(showSaved: Boolean = true): CardState {
        val saved = SavedVideos.ids.collectAsStateWithLifecycle()
        val photos = ChannelPhotos.photos.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val res = LocalResources.current
        val related = LocalOpenRelated.current
        // O convidado não tem conta: nem playlist do Save, nem marcador.
        val save = showSaved && !Users.isGuest
        return remember(saved, photos, save, scope, res, related) {
            CardState(saved, photos, save, scope, if (save) { video -> toggleSaved(res, video) } else null, related)
        }
    }

    @Composable
    internal fun VideoGrid(
        content: VideoListContent,
        emptyText: String,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: ((Channel) -> Unit)?,
        header: (@Composable () -> Unit)? = null,
        onSeen: ((Int) -> Unit)? = null,
    ) {
        val grid = rememberLazyGridState()
        NearEnd(grid, content.videos.size, onNearEnd)
        PrefetchThumbnails(content.videos, grid, headerCount = if (header != null) 1 else 0)
        if (onSeen != null) SeenRows(grid, onSeen)
        ListTop(grid, content)
        ToTopOnTabTap(grid)
        val cards = rememberCardState()
        val keys = remember(content.videos) { content.videos.map { it.rowKey } }
        val motion = rememberListMotion(keys)
        val currentVideos by rememberUpdatedState(content.videos)
        val playVideo = remember(onPlay) { { video: Video -> UpNext.opened(currentVideos, video); onPlay(video) } }
        val stacked = LocalConfiguration.current.screenWidthDp >= 560
        LazyVerticalGrid(
            state = grid,
            columns = videoColumns(),
            contentPadding = barsPlus(top = GridTop),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
            if (content.videos.isEmpty() && !content.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                    Text(emptyText, textAlign = TextAlign.Center, color = Look.Sub, modifier = Modifier.fillMaxWidth().padding(32.dp))
                }
            }
            items(content.videos, key = { it.rowKey }, contentType = { "video" }) { video ->
                VideoCard(video, cards, playVideo, onOpenChannel, listMotion(motion), stacked = stacked)
            }
            listEnd(content, onNearEnd)
        }
    }

    /**
     * O fim da lista: o círculo enquanto a próxima página carrega; se parou com mais páginas (os
     * filtros esvaziaram várias seguidas), um botão para continuar.
     */
    private fun LazyGridScope.listEnd(content: VideoListContent, onMore: () -> Unit) {
        if (content.loadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "progress") { Progress() }
        } else if (content.hasMore) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "load_more") {
                Box(Modifier.fillMaxWidth(), Alignment.Center) { TextButton(onClick = onMore) { Text(stringResource(R.string.load_more)) } }
            }
        }
    }

    /**
     * Lista de uma playlist (e do Histórico): miniatura pequena ao lado do título (uma coluna no
     * celular, duas no tablet deitado).
     */
    @Composable
    internal fun VideoRows(
        content: VideoListContent,
        onNearEnd: () -> Unit,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        showSaved: Boolean,
        header: (@Composable () -> Unit)?,
        onRemove: ((Video) -> Unit)? = null,
        emptyText: String = stringResource(R.string.list_empty),
        removeLabel: String = stringResource(R.string.playlist_remove),
        onMove: ((Int, Int) -> Unit)? = null,
        onDrop: () -> Unit = {},
        onMoveToTop: (Video) -> Unit = {},
    ) {
        val grid = rememberTabGridState()
        ToTopOnTabTap(grid)
        // Playlists e Histórico (pedido do Johan, 2026-11-03): as páginas vêm bem antes do fim, para
        // rolar sem esperar.
        NearEnd(grid, content.videos.size, onNearEnd, ahead = ROWS_AHEAD, ready = !content.cached)
        PrefetchThumbnails(content.videos, grid, headerCount = if (header != null) 1 else 0)
        val cards = rememberCardState(showSaved)
        val keys = remember(content.videos) { content.videos.map { it.rowKey } }
        val drag = if (onMove != null) rememberDragReorderState(grid, keys, onMove, onDrop) else null
        // Durante o arrasto sempre há animação. Evita comparar a playlist inteira a cada troca.
        val motion = drag?.draggingKey != null || rememberListMotion(keys)
        // O vídeo levado ao topo (deslizando para a direita): a lista sobe até ele e ele acende um
        // instante, para não parecer que sumiu (1.0.22, pedido do Johan).
        var raised by remember { mutableStateOf<String?>(null) }
        var lit by remember { mutableStateOf<String?>(null) }
        val light = remember { Animatable(0f) }
        val currentKeys by rememberUpdatedState(keys)
        LaunchedEffect(grid) {
            // Quando a lista nova chega com ele em primeiro. Fora de um LaunchedEffect com a chave
            // "chegou", porque limpar [raised] mudaria a chave e cancelaria a subida no meio.
            snapshotFlow { raised?.takeIf { it == currentKeys.firstOrNull() } }.filterNotNull().collectLatest { key ->
                raised = null
                lit = key
                light.snapTo(1f)
                // Espera um quadro: a lista nova só chega à grade na medida seguinte, e até lá ela
                // ainda diz que está no topo. Depois, a grade segura na tela o vídeo que estava em
                // cima (o que subiu fica acima dele, escondido), e só então dá para rolar até ele.
                withFrameNanos { }
                if (grid.firstVisibleItemIndex > RAISE_JUMP_FROM) grid.scrollToItem(RAISE_JUMP_TO)
                grid.animateScrollToItem(0)
                light.animateTo(0f, tween(RAISED_FADE_MS, delayMillis = RAISED_HOLD_MS))
                lit = null
            }
        }
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(minSize = 520.dp),
            contentPadding = barsPlus(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
            if (content.videos.isEmpty() && !content.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                    Text(emptyText, textAlign = TextAlign.Center, color = Look.Sub, modifier = Modifier.fillMaxWidth().padding(32.dp))
                }
            }
            items(content.videos, key = { it.rowKey }, contentType = { "video" }) { video ->
                val key = video.rowKey
                val lifted = drag != null && drag.draggingKey == key
                SwipeToRemove(
                    enabled = onRemove != null,
                    label = removeLabel,
                    corner = 10.dp,
                    onRemove = { onRemove?.invoke(video) },
                    // Nas suas playlists, deslizar para a direita leva ao topo (o primeiro já está lá).
                    onSwipeRight = if (drag != null && key != keys.firstOrNull()) {
                        {
                            raised = key
                            onMoveToTop(video)
                        }
                    } else {
                        null
                    },
                    rightLabel = stringResource(R.string.move_to_top),
                    modifier = if (lifted) {
                        Modifier
                            .zIndex(1f)
                            .graphicsLayer {
                                val offset = drag.offset
                                translationX = offset.x
                                translationY = offset.y
                                scaleX = LIFT_SCALE
                                scaleY = LIFT_SCALE
                            }
                            .shadow(12.dp, RowShape)
                    } else if (lit == key) {
                        listMotion(motion).drawBehind {
                            val pad = RAISED_PAD.toPx()
                            drawRoundRect(
                                Look.Fill.copy(alpha = RAISED_ALPHA * light.value),
                                topLeft = Offset(-pad, -pad),
                                size = Size(size.width + 2 * pad, size.height + 2 * pad),
                                cornerRadius = CornerRadius(14.dp.toPx()),
                            )
                        }
                    } else {
                        listMotion(motion)
                    },
                ) {
                    // Nas suas playlists, segurar pega o vídeo para arrastar; soltar sem arrastar abre o menu.
                    VideoRow(video, cards, onPlay, onOpenChannel, drag = drag)
                }
            }
            listEnd(content, onNearEnd)
        }
    }

    /**
     * Card de vídeo. Tocar abre o vídeo; tocar e segurar abre o menu do vídeo ([VideoMenu], 1.0.15:
     * até a 1.0.14 segurar punha ou tirava do Watch later direto); o avatar e o nome do canal abrem
     * o canal.
     */
    @Composable
    private fun VideoCard(
        video: Video,
        cards: CardState,
        onPlay: (Video) -> Unit,
        onOpenChannel: ((Channel) -> Unit)?,
        modifier: Modifier = Modifier,
        stacked: Boolean = false,
    ) {
        val saved by remember(video.id, cards) {
            derivedStateOf { cards.showSaved && video.id in cards.saved.value }
        }
        val photo by remember(video.channelId, cards) {
            derivedStateOf { video.channelId?.let { cards.photos.value[it] } }
        }
        val press = remember { PressPoint() }
        var menuAt by remember { mutableStateOf<Offset?>(null) }
        Box(modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().clip(CardShape).background(Look.Ground).pressPoint(press).combinedClickable(
                    onClickLabel = video.title,
                    onLongClickLabel = stringResource(R.string.video_menu_open),
                    onLongClick = { menuAt = cards.openMenu(video, press) },
                    onClick = { onPlay(video) },
                ),
            ) {
                VideoThumb(video, saved = saved, shape = CardShape, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Text(video.title, style = CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
                // Em várias colunas, o canal e o resto sempre em duas linhas (os cartões lado a lado ficam iguais).
                MetaRow(video, photo, cards.scope, onOpenChannel, stacked = stacked)
            }
            menuAt?.let { at -> VideoMenu(video, cards, at, saved, photo, onOpenChannel) { menuAt = null } }
        }
    }

    /**
     * Uma linha de vídeo (Histórico e playlists). Com [drag] (as suas playlists), segurar pega o
     * vídeo e arrastar muda a ordem; segurar e soltar sem arrastar abre o menu, como nas outras listas.
     */
    @Composable
    private fun VideoRow(
        video: Video,
        cards: CardState,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        drag: DragReorderState? = null,
    ) {
        val saved by remember(video.id, cards) {
            derivedStateOf { cards.showSaved && video.id in cards.saved.value }
        }
        val photo by remember(video.channelId, cards) {
            derivedStateOf { video.channelId?.let { cards.photos.value[it] } }
        }
        val press = remember { PressPoint() }
        var menuAt by remember { mutableStateOf<Offset?>(null) }
        val haptics = LocalHapticFeedback.current
        // Na lista que se arrasta, o toque longo é do arrastar: ele abre o menu quando solta sem mover.
        // O mesmo [onHold] entre recomposições, para não reiniciar o gesto no meio.
        val currentVideo by rememberUpdatedState(video)
        val onHold = remember(cards) { { at: Offset -> menuAt = cards.openMenu(currentVideo, at) } }
        val reorder = if (drag != null) {
            Modifier.dragReorderOnLongPress(
                drag,
                video.rowKey,
                onLift = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                onHold = onHold,
            )
        } else {
            Modifier
        }
        val longClick = drag == null
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().clip(RowShape).background(Look.Ground).pressPoint(press).combinedClickable(
                    onClickLabel = video.title,
                    onLongClickLabel = if (longClick) stringResource(R.string.video_menu_open) else null,
                    onLongClick = if (longClick) {
                        { menuAt = cards.openMenu(video, press) }
                    } else {
                        null
                    },
                    onClick = { onPlay(video) },
                ).then(reorder),
                verticalAlignment = Alignment.Top,
            ) {
                VideoThumb(video, saved = saved, shape = RowShape, modifier = Modifier.width(152.dp), compact = true)
                Column(Modifier.weight(1f).padding(start = 14.dp, top = 1.dp)) {
                    Text(video.title, style = RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    MetaRow(video, photo, cards.scope, onOpenChannel, stacked = true)
                }
            }
            menuAt?.let { at -> VideoMenu(video, cards, at, saved, photo, onOpenChannel) { menuAt = null } }
        }
    }

    /**
     * Abre o menu de [video] onde o dedo desceu ([press]), e já pede a página do vídeo e a busca
     * pelo título: enquanto a pessoa escolhe, os relacionados e o canal (nos cards que vêm sem ele)
     * chegam.
     */
    private fun CardState.openMenu(video: Video, press: PressPoint): Offset = openMenu(video, press.offset)

    private fun CardState.openMenu(video: Video, at: Offset): Offset {
        RelatedVideos.prefetch(video, related = onRelated != null)
        return at
    }

    /**
     * O menu do toque longo (1.0.15, pedido do Johan: "abrir o submenu de ir para o canal, botar
     * na lista, daí ver os relacionados a partir daquele"), com as mesmas ações da TV: salvar ou tirar
     * do Watch later (a playlist do botão Save), os vídeos relacionados e ir para o canal. Abre onde
     * o dedo está ([at]): desde a 1.0.20, centralizado nele e a [MenuEdgeMargin] das bordas
     * ([VideoMenuPosition]), em vez de encostar num lado da tela como o DropdownMenu fazia.
     *
     * Desde a 1.0.19 (pedido do Johan, 2026-11-30, depois do "Share" e de "opções para melhorar o
     * layout"), a opção B das fotos: o vídeo que se segurou vai em cima (miniatura, título e canal),
     * porque o menu tapa o card; embaixo, as ações na mesma altura, com os ícones em cinza (o
     * marcador fica âmbar só com o vídeo já salvo), e o "Share" ([VideoShare]), que a TV não tem.
     * "Go to channel" fica numa linha só: o nome do canal já está em cima. A 1.0.18 saiu com a
     * opção E (Save e Share como botões lado a lado, entre linhas finas); testando no celular, o
     * Johan achou a B melhor ("A tua opção B original estava melhor").
     */
    @Composable
    private fun VideoMenu(
        video: Video,
        cards: CardState,
        at: Offset,
        saved: Boolean,
        photo: String?,
        onOpenChannel: ((Channel) -> Unit)?,
        onDismiss: () -> Unit,
    ) {
        val context = LocalContext.current
        val res = LocalResources.current
        val target by SavedVideos.target.collectAsStateWithLifecycle()
        val playlist = target.title ?: stringResource(R.string.watch_later)
        val channelName = remember(video) { channelNameOf(video) }
        val density = LocalDensity.current
        var origin by remember { mutableStateOf(TransformOrigin.Center) }
        val position = remember(density) { with(density) { VideoMenuPosition(MenuEdgeMargin.roundToPx()) { origin = it } } }
        // Cresce a partir do dedo, como o DropdownMenu do Material fazia.
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, tween(120, easing = LinearOutSlowInEasing)) }
        Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }) {
            Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
                Surface(
                    shape = MenuShape,
                    color = Look.SurfaceHigh,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        // Nunca maior que a tela menos as folgas: numa tela estreita fica mais fino, e mais alto
                        // que a tela (letra grande, celular deitado) rola.
                        .layout { measurable, constraints ->
                            val edges = (MenuEdgeMargin * 2).roundToPx()
                            val placeable = measurable.measure(
                                Constraints(
                                    maxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth - edges).coerceAtLeast(0) else Constraints.Infinity,
                                    maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - edges).coerceAtLeast(0) else Constraints.Infinity,
                                ),
                            )
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        }
                        .graphicsLayer {
                            val t = appear.value
                            scaleX = 0.8f + 0.2f * t
                            scaleY = 0.8f + 0.2f * t
                            alpha = (t * 4f).coerceAtMost(1f)
                            transformOrigin = origin
                        },
                ) {
                    Column(
                        Modifier.width(320.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Thumbnail(video.thumbnailUrl, Modifier.width(96.dp), shape = MenuThumbShape)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(video.title, style = MenuVideoTitleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (channelName != null) {
                                    Text(channelName, style = Meta, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(bottom = 6.dp), color = Look.Outline.copy(alpha = 0.5f))
                        cards.onSave?.let { save ->
                            VideoMenuItem(
                                stringResource(if (saved) R.string.video_menu_remove else R.string.video_menu_save, playlist),
                                icon = {
                                    Icon(
                                        painterResource(if (saved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border),
                                        contentDescription = null,
                                        tint = if (saved) Look.Glow else Look.Sub,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                            ) {
                                onDismiss()
                                save(video)
                            }
                        }
                        VideoMenuItem(stringResource(R.string.video_menu_share), icon = { MenuIcon(Icons.Outlined.Share) }) {
                            onDismiss()
                            VideoShare.share(context, video)
                        }
                        cards.onRelated?.let { open ->
                            VideoMenuItem(stringResource(R.string.video_menu_related), icon = { MenuIcon(Icons.Outlined.VideoLibrary) }) {
                                onDismiss()
                                open(video)
                            }
                        }
                        if (onOpenChannel != null) {
                            VideoMenuItem(stringResource(R.string.video_menu_channel), icon = { Avatar(channelName.orEmpty(), photo, 22.dp) }) {
                                onDismiss()
                                cards.scope.openChannelOf(video, res, onOpenChannel)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun VideoMenuItem(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
        DropdownMenuItem(
            // Com a letra grande, quebra a linha em vez de cortar o texto.
            text = { Text(label, style = MenuItemStyle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            leadingIcon = icon,
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 16.dp),
        )
    }

    @Composable
    private fun MenuIcon(icon: ImageVector) {
        Icon(icon, contentDescription = null, tint = Look.Sub, modifier = Modifier.size(22.dp))
    }

    /** Miniatura com a duração, o progresso em âmbar e, se o vídeo estiver no Watch later, o marcador discreto. */
    @Composable
    private fun VideoThumb(video: Video, saved: Boolean, shape: RoundedCornerShape, modifier: Modifier, compact: Boolean = false) {
        val duration = remember(video.durationMs) { video.durationMs.takeIf { it > 0 }?.let(::formatDuration) }
        Box(modifier.aspectRatio(16f / 9f).clip(shape).background(Look.Surface)) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            val badge = if (video.isLive) stringResource(R.string.search_live) else duration
            if (badge != null) {
                Text(
                    badge,
                    color = Look.Text,
                    style = if (compact) BadgeStyleCompact else BadgeStyleNormal,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 7.dp, bottom = 8.dp)
                        .background(if (video.isLive) Look.Live else Look.Badge, BadgeShape)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            if (video.percentWatched > 0) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth(video.percentWatched.coerceIn(0, 100) / 100f).height(3.dp)
                        .background(Look.Glow),
                )
            }
            if (saved) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(if (compact) 6.dp else 8.dp).size(if (compact) 22.dp else 24.dp)
                        .background(Look.BadgeSoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_bookmark),
                        contentDescription = stringResource(R.string.video_saved),
                        tint = Look.Glow,
                        modifier = Modifier.size(if (compact) 12.dp else 13.dp),
                    )
                }
            }
        }
    }

    /** "[avatar] Canal · 12K views · 2 hours ago". O avatar e o nome levam ao canal. */
    @Composable
    private fun MetaRow(video: Video, photo: String?, scope: CoroutineScope, onOpenChannel: ((Channel) -> Unit)?, stacked: Boolean) {
        val name = remember(video) { channelNameOf(video) }
        val fromPlaylist = video.fromPlaylist?.let { stringResource(R.string.from_playlist_short, it) }
        val metaRest = remember(video.info, name, video.published) { metaAfterChannel(video.info, name, video.published) }
        val rest = fromPlaylist ?: metaRest
        val formattedRest = remember(rest) { rest?.let(::spacedDots) }
        val res = LocalResources.current
        // O canal e o resto numa linha só quando cabem; senão o resto desce, inteiro (MetaLine).
        MetaLine(
            channel = name?.let {
                {
                    // Sempre, também sem o ID do canal no card (as Recomendações): ele é procurado na hora.
                    val open = if (onOpenChannel != null) {
                        val label = stringResource(R.string.video_open_channel, name)
                        Modifier.clip(AvatarChipShape).clickable(onClickLabel = label) { scope.openChannelOf(video, res, onOpenChannel) }
                    } else {
                        Modifier
                    }
                    Row(open.padding(horizontal = 2.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name, photo, 18.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(name, style = Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            rest = formattedRest?.let {
                { Text(it, style = Meta, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp, vertical = 7.dp)) }
            },
            separator = { Text("·", style = Meta, modifier = Modifier.padding(horizontal = 2.dp)) },
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            stacked = stacked,
            // A linha de baixo encosta na de cima (os 7 dp em volta de cada uma são para o toque).
            lineGap = (-12).dp,
        )
    }

    /** Foto redonda do canal; sem foto (canal em que não está inscrito), a primeira letra. */
    @Composable
    private fun Avatar(name: String, photo: String?, size: Dp) {
        val tone = remember(name) { Look.monogramTone(name) }
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape).background(tone),
            )
        } else {
            val letter = remember(name) { monogramOf(name) }
            val textStyle = remember(size) {
                TextStyle(fontFamily = Look.Outfit, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.5f).sp, lineHeight = (size.value * 0.6f).sp)
            }
            Box(Modifier.size(size).background(tone, CircleShape), contentAlignment = Alignment.Center) {
                Text(letter, color = Look.Text, style = textStyle)
            }
        }
    }

    @Composable
    private fun PlaylistRow(playlist: Playlist, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clip(PlaylistShape).clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Thumbnail(playlist.thumbnailUrl, Modifier.width(152.dp), shape = PlaylistShape)
            Column(Modifier.padding(horizontal = 14.dp)) {
                Text(playlist.title, style = MenuUserTitleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                playlist.info?.let { info ->
                    val formatted = remember(info) { spacedDots(info) }
                    Text(formatted, style = Meta, maxLines = 2, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }

    @Composable
    private fun ChannelRow(channel: Channel, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clip(PlaylistShape).clickable(onClick = onClick).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (channel.thumbnailUrl != null) {
                AsyncImage(
                    model = channel.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(Look.Surface),
                )
            } else {
                Avatar(channel.title, null, 64.dp)
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(channel.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                channel.info?.let { info ->
                    val formatted = remember(info) { spacedDots(info) }
                    Text(formatted, style = Meta, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    @Composable
    internal fun BackButton(onBack: () -> Unit) {
        BareIconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
        }
    }

    /**
     * O esqueleto de uma grade de vídeos enquanto a primeira página carrega, no lugar do círculo
     * (2026-11-03): os cartões aparecem no lugar onde os vídeos vão entrar. Parado, sem brilho
     * correndo, para não custar nada enquanto a rede trabalha.
     */
    @Composable
    internal fun VideoGridSkeleton(header: (@Composable () -> Unit)? = null, top: Dp = 20.dp) {
        LazyVerticalGrid(
            columns = videoColumns(),
            contentPadding = barsPlus(top = top),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
            userScrollEnabled = false,
        ) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
            items(SKELETON_CARDS) { SkeletonCard() }
        }
    }

    @Composable
    private fun SkeletonCard() {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Look.Surface, CardShape))
            Spacer(Modifier.height(14.dp))
            Bone(Modifier.fillMaxWidth(0.88f).height(13.dp))
            Spacer(Modifier.height(8.dp))
            Bone(Modifier.fillMaxWidth(0.5f).height(13.dp))
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).background(Look.Surface, CircleShape))
                Spacer(Modifier.width(8.dp))
                Bone(Modifier.width(132.dp).height(10.dp))
            }
        }
    }

    @Composable
    private fun Bone(modifier: Modifier) {
        Box(modifier.background(Look.Surface, BadgeShape))
    }

    @Composable
    private fun Progress() {
        Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator() }
    }

    @Composable
    private fun ErrorRow(message: String, onRetry: () -> Unit) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }

    @Composable
    private fun Thumbnail(url: String?, modifier: Modifier, shape: RoundedCornerShape) {
        AsyncImage(
            model = url,
            contentDescription = null,
            modifier = modifier.aspectRatio(16f / 9f).clip(shape).background(Look.Surface),
            contentScale = ContentScale.Crop,
        )
    }

    /**
     * Carregando, erro ou o conteúdo. Com [refresh], o conteúdo ganha o "puxar para atualizar": a
     * lista continua na tela enquanto a nova carrega, e o círculo aparece logo abaixo da barra de vidro.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    internal fun <T> Loadable(
        state: UiState<T>,
        onRetry: () -> Unit,
        refresh: Refreshable? = null,
        placeholder: (@Composable () -> Unit)? = null,
        content: @Composable (T) -> Unit,
    ) {
        when (state) {
            UiState.Loading -> placeholder?.invoke()
                ?: Box(Modifier.fillMaxSize().padding(LocalBars.current), Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Column(
                Modifier.fillMaxSize().padding(LocalBars.current).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(stringResource(state.reason.text), textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            is UiState.Ready -> {
                val refreshing = refresh?.refreshing?.collectAsStateWithLifecycle()?.value == true
                val pull = rememberPullToRefreshState()
                Box(Modifier.fillMaxSize().pullToRefresh(refreshing, pull, enabled = refresh != null) { refresh?.refresh() }) {
                    content(state.data)
                    PullToRefreshDefaults.Indicator(
                        state = pull,
                        isRefreshing = refreshing,
                        containerColor = Look.SurfaceHigh,
                        color = Look.Glow,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = LocalBars.current.calculateTopPadding()),
                    )
                }
            }
        }
    }
}

/** Se os cartões podem deslizar nesta troca da lista ([ListMotion]): só quando vídeos saem ou chegam no fim. */
@Composable
private fun rememberListMotion(keys: List<String>): Boolean {
    val shown = remember { arrayOf(keys) }
    val motion = if (shown[0] === keys) true else ListMotion.animates(shown[0], keys)
    SideEffect { shown[0] = keys }
    return motion
}

/**
 * O cartão desliza para o lugar novo, ou só aparece nele. Sem animação, o modificador continua
 * no cartão (com as animações nulas): assim a grade segue sabendo onde cada um estava, e a próxima
 * saída de um vídeo anima direito.
 */
private fun LazyGridItemScope.listMotion(motion: Boolean): Modifier =
    if (motion) Modifier.animateItem() else Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)

private val PortraitColumns = VideoColumns(portrait = true)
private val LandscapeColumns = VideoColumns(portrait = false)

@Composable
private fun videoColumns(): GridCells {
    val config = LocalConfiguration.current
    return if (config.screenHeightDp > config.screenWidthDp) PortraitColumns else LandscapeColumns
}

/**
 * As colunas das grades de vídeo: uma no celular em pé; três no tablet em pé (pedido do Johan,
 * também no de 14,6", que em pé passa de 960 dp) e no celular deitado; quatro ou mais no tablet
 * deitado.
 */
private data class VideoColumns(val portrait: Boolean) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val width = availableSize.toDp()
        val count = when {
            width < 560.dp -> 1
            portrait || width < 960.dp -> 3
            else -> maxOf(4, (availableSize + spacing) / (240.dp.roundToPx() + spacing))
        }
        val cells = availableSize - spacing * (count - 1)
        return List(count) { cells / count + if (it < cells % count) 1 else 0 }
    }
}

/** Onde o dedo desceu por último num card, para o menu do toque longo abrir ali. */
private class PressPoint {
    var offset: Offset = Offset.Zero
}

/** Guarda em [at] onde o dedo desce, sem tomar o toque (o clique e o rolar continuam iguais). */
private fun Modifier.pressPoint(at: PressPoint): Modifier = pointerInput(at) {
    awaitEachGesture {
        at.offset = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
    }
}

/** Nas listas em linhas, quantos vídeos à frente a próxima página já é pedida. */
private const val ROWS_AHEAD = 50

/** Bolinhas por fileira no ícone do app: as sete cores de destaque (Settings). */
private const val ICON_ROW = 7

/** O vídeo levado ao topo: acende, fica um instante e apaga. Numa lista longa, pula até perto do topo antes de animar. */
private const val RAISED_ALPHA = 0.22f
private const val RAISED_HOLD_MS = 500
private const val RAISED_FADE_MS = 900
private val RAISED_PAD = 6.dp
private const val RAISE_JUMP_FROM = 12
private const val RAISE_JUMP_TO = 6
