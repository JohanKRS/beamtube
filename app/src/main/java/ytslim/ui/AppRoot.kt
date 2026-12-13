package ytslim.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ytslim.data.AppScope
import ytslim.AppVisibility
import ytslim.data.Channel
import ytslim.data.EngineWarmup
import ytslim.data.FirstRun
import ytslim.data.PlayQueue
import ytslim.data.PlaybackRepository
import ytslim.data.Playlist
import ytslim.data.Published
import ytslim.data.SavedVideos
import ytslim.data.User
import ytslim.data.Users
import ytslim.data.Video
import ytslim.player.MediaHttp
import ytslim.player.PlaybackController
import ytslim.player.PlayerActivity
import ytslim.ui.mobile.MobileUi
import ytslim.ui.tv.TvUi
import ytslim.ui.tv.TvTabPreview

/**
 * Raiz da interface. A navegação e os ViewModels são os mesmos na TV e no celular;
 * só as telas mudam, escolhidas em tempo de execução por [isTv].
 *
 * Cada usuário ([Users]) tem as próprias telas: trocar de usuário refaz a navegação e os ViewModels
 * (as listas, a busca, os Ajustes) do zero, com os dados dele. O app abre no último usuário, sem
 * tela de escolha (pedido do Johan, 2026-11-14).
 *
 * @param links páginas pedidas de fora (link de playlist, canal no player). Cada uma é aberta
 * por cima do início assim que houver um usuário, e então sai da fila.
 */
@Composable
fun AppRoot(isTv: Boolean, links: MutableStateFlow<Link?>) {
    val ui: Screens = remember(isTv) { if (isTv) TvUi else MobileUi }
    // A conta salva é lida aqui, uma vez (leva milissegundos): a primeira tela já é a do usuário certo.
    remember { Users.resolve() }
    val user by Users.current.collectAsStateWithLifecycle()
    val stores: UserStores = viewModel()

    ui.Theme {
        Box(Modifier.fillMaxSize()) {
            val slot = user?.slot
            key(slot, user?.guest) {
                val owner = remember { stores.owner(slot) }
                // Girar a tela mantém o usuário (e os ViewModels dele); outro usuário apaga os deste.
                DisposableEffect(Unit) { onDispose { if (Users.current.value?.slot != slot) stores.drop(slot) } }
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalSession provides stores.session) {
                    UserScreens(ui, user, links)
                }
            }

            NoticeOverlay(ui)
        }
    }
}

@Composable
private fun NoticeOverlay(ui: Screens) {
    val notice by Notices.current.collectAsStateWithLifecycle()
    ui.NoticePill(notice)
    LaunchedEffect(notice?.id) {
        val shown = notice ?: return@LaunchedEffect
        delay(if (shown.action != null) Notices.UNDO_MS else if (shown.long) Notices.LONG_MS else Notices.SHOW_MS)
        Notices.dismiss(shown.id)
    }
}

/** As telas de um usuário ([user] null: ninguém entrou ainda, a tela de entrar com o convidado). */
/**
 * A troca entre as páginas (abrir e voltar): o fade padrão do Navigation leva 0,7 s, e o Johan achou
 * longo entre as Inscrições e a lista dos canais inscritos (2026-11-29). Com as animações desligadas
 * no Android, troca na hora.
 */
private const val PAGE_FADE_MS = 300

@Composable
private fun UserScreens(ui: Screens, user: User?, links: MutableStateFlow<Link?>) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val guest = user?.guest == true
    // No primeiro uso de cada conta, depois do login, vem a escolha de tópicos ([TopicsRoute]).
    val start: Any = remember {
        when {
            user == null -> SignInRoute(adding = false)
            !FirstRun.topicsChosen -> TopicsRoute(firstRun = true)
            else -> HomeRoute
        }
    }
    val openPlayer: (Video) -> Unit = remember(context) {
        { video ->
            // O vídeo começa a ser pedido já no toque, enquanto a tela do player abre.
            PlaybackRepository.prefetch(video.id)
            context.startActivity(PlayerActivity.intent(context, video.id, video.title, video.resumeMs, Published.of(video), video.thumbnailUrl))
        }
    }
    // Só a página de uma playlist toca em sequência; o resto abre um vídeo sozinho.
    val play: (Video) -> Unit = remember(openPlayer) {
        { video ->
            PlayQueue.clear()
            openPlayer(video)
        }
    }
    // Um clipe da aba Music começa a rádio de clipes parecidos ([PlayQueue.startRadio]).
    val playRadio: (Video) -> Unit = remember(openPlayer) {
        { video ->
            PlayQueue.startRadio(video)
            openPlayer(video)
        }
    }
    val openPlaylist: (Playlist) -> Unit = remember(nav) { { nav.navigate(PlaylistRoute.from(it)) } }
    val openChannel: (Channel) -> Unit = remember(nav) { { nav.navigate(ChannelRoute(it.id, it.title)) } }
    val addAccount: () -> Unit = remember(nav) { { nav.navigate(SignInRoute(adding = true)) { launchSingleTop = true } } }
    val openRelated: (Video) -> Unit = remember(nav) { { nav.navigate(RelatedRoute(it.id, it.title)) } }
    val openSubscribedChannels: () -> Unit = remember(nav) { { nav.navigate(SubscribedChannelsRoute) { launchSingleTop = true } } }
    val openSettings: () -> Unit = remember(nav) { { nav.navigate(SettingsRoute) { launchSingleTop = true } } }
    val settings: @Composable () -> Unit = {
        ui.Settings(
            vm = viewModel<SettingsViewModel>(),
            onOpenPlaylists = { nav.navigate(SubscribedPlaylistsRoute) { launchSingleTop = true } },
            onOpenTopics = { nav.navigate(TopicsRoute(firstRun = false)) },
            onOpenTopicLists = { nav.navigate(TopicListsRoute) { launchSingleTop = true } },
            onAddAccount = addAccount,
        )
    }

    // A playlist do botão Save (o marcador do Watch later nos cards) é lida uma vez por usuário. O
    // efeito do Início roda de novo a cada volta de outra página (canal, playlist, Ajustes), e a
    // leitura são até 10 pedidos ao YouTube.
    val savedRead = remember { AtomicBoolean(false) }

    CompositionLocalProvider(
        LocalAddAccount provides addAccount,
        LocalOpenRelated provides openRelated,
        LocalOpenSubscribedChannels provides openSubscribedChannels,
        LocalOpenSettings provides openSettings,
    ) {
        NavHost(
            navController = nav,
            startDestination = start,
            enterTransition = { fadeIn(tween(PAGE_FADE_MS)) },
            exitTransition = { fadeOut(tween(PAGE_FADE_MS)) },
        ) {
            composable<SignInRoute> { entry ->
                val route = entry.toRoute<SignInRoute>()
                val vm: SignInViewModel = viewModel()
                // Entrou: o usuário novo abre sozinho ([Users.signedIn]). Se a conta já estava aqui
                // e era a aberta, nada muda, e a tela de entrar fecha.
                LaunchedEffect(vm) {
                    vm.state.first { it == SignInViewModel.State.SignedIn }
                    if (route.adding) nav.popBackStack()
                }
                ui.SignIn(
                    vm,
                    onGuest = if (route.adding) null else ({ AppScope.launch { Users.switchTo(Users.guestUser) } }),
                    onCancel = if (route.adding) ({ nav.popBackStack() }) else null,
                )
            }
            composable<TopicsRoute> { entry ->
                val route = entry.toRoute<TopicsRoute>()
                ui.Topics(viewModel<TopicsViewModel>(), firstRun = route.firstRun) {
                    if (route.firstRun) {
                        nav.navigate(HomeRoute) { popUpTo<TopicsRoute> { inclusive = true } }
                    } else {
                        nav.popBackStack()
                    }
                }
            }
            composable<TopicListsRoute> {
                ui.TopicLists(viewModel<TopicListsViewModel>(), onBack = { nav.popBackStack() })
            }
            composable<SubscribedChannelsRoute> {
                ui.SubscribedChannels(viewModel<SubscribedChannelsViewModel>(), onOpen = openChannel, onBack = { nav.popBackStack() })
            }
            // Na TV, os Ajustes são uma página aberta pelo menu da foto (1.0.23); no celular, uma aba.
            composable<SettingsRoute> { settings() }
            composable<SubscribedPlaylistsRoute> {
                ui.SubscribedPlaylists(viewModel<SubscribedPlaylistsViewModel>(), onOpen = openPlaylist, onBack = { nav.popBackStack() })
            }
            composable<HomeRoute> { entry ->
                // O convidado só tem a busca (1.0.8: sem conta, o Início do YouTube vem vazio).
                var tab by rememberSaveable { mutableStateOf(if (guest) HomeTab.SEARCH else HomeTab.SUBSCRIPTIONS) }
                // Cada aba guarda o próprio estado (a posição da lista) quando sai da tela.
                val tabStates = rememberSaveableStateHolder()
                // As outras abas carregam logo depois das Inscrições, para já estarem prontas ao trocar.
                // A Explore também (1.0.11, pedido do Johan): com o sorteio guardado da abertura
                // anterior, ela só lê um arquivo e prepara o próximo sorteio por trás. Uma aba de cada
                // vez, e de cada lista só as miniaturas da primeira tela ([TabWarmup]).
                val appContext = LocalContext.current.applicationContext
                val tvWidth = if (ui === TvUi && !guest) TvUi.tabThumbnailWidth() else null
                LaunchedEffect(Unit) {
                    // Rede HTTP/2 do player e consulta aos decodificadores de hardware não tocam na thread da tela:
                    // aquecem já no início, antes mesmo de as outras abas terminarem.
                    AppScope.launch(Dispatchers.IO) {
                        MediaHttp.warmUp(appContext)
                        PlaybackController.warmUpDecoders()
                    }
                    if (!guest) {
                        val vms = ViewModelProvider.create(entry)
                        withTimeoutOrNull(6_000) { vms[FeedViewModel::class].state.first { it !is UiState.Loading } }
                        // O marcador do Watch later e o motor do player começam assim que o feed aparece,
                        // em paralelo ao aquecimento das outras abas (sem disputar a rede antes da primeira tela).
                        if (savedRead.compareAndSet(false, true)) launch { SavedVideos.refresh() }
                        EngineWarmup.start(delayMs = EngineWarmup.AFTER_LISTS_MS)
                        // As miniaturas da primeira tela de cada lista, assim que ela abre por trás.
                        val preview = tvWidth?.let { TvTabPreview(appContext) }
                        fun warm(which: HomeTab, state: StateFlow<UiState<VideoListContent>>) = state.also {
                            launch {
                                entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                    TabWarmup.firstScreen(state).collectLatest { urls ->
                                        Thumbnails.prefetch(appContext, urls)
                                        if (preview != null && urls.isNotEmpty()) {
                                            preview.observe(which, urls, snapshotFlow { tab to tvWidth.value })
                                        }
                                    }
                                }
                            }
                        }
                        // As Playlists por último: sem lista guardada, são as que esperam a rede.
                        TabWarmup.oneAtATime(
                            listOf(
                                { warm(HomeTab.RECOMMENDED, vms[RecommendedViewModel::class].state) },
                                { warm(HomeTab.EXPLORE, vms[ExploreViewModel::class].state) },
                                { warm(HomeTab.HISTORY, vms[HistoryViewModel::class].state) },
                                { vms[PlaylistsViewModel::class].state },
                            ),
                        )
                    } else {
                        EngineWarmup.start(delayMs = EngineWarmup.AFTER_LISTS_MS)
                    }
                }
                // Os ViewModels das abas são os do início (os mesmos que viewModel() devolve abaixo).
                // Na TV (OK na aba aberta), a lista sai na hora e os cartões vazios ficam até a nova
                // chegar, para o OK ter resposta visível; a Explore também (até a 1.0.5 ela mantinha
                // a lista velha na tela, sem sinal de que o OK tinha feito algo).
                val reload: (HomeTab) -> Unit = { which ->
                    val vms = ViewModelProvider.create(entry)
                    when (which) {
                        HomeTab.SUBSCRIPTIONS -> vms[FeedViewModel::class].reload()
                        HomeTab.RECOMMENDED -> vms[RecommendedViewModel::class].reload()
                        HomeTab.PLAYLISTS -> vms[PlaylistsViewModel::class].reload()
                        HomeTab.HISTORY -> vms[HistoryViewModel::class].reload()
                        HomeTab.EXPLORE -> vms[ExploreViewModel::class].reload()
                        HomeTab.MUSIC, HomeTab.SEARCH, HomeTab.SETTINGS -> Unit
                    }
                }
                // O botão dos filtros da Explore, na moldura, e a fileira deles, na Explore (1.0.8).
                val exploreFilters = remember { ExploreFilterBar() }
                val session = LocalSession.current
                val visit by AppVisibility.tabVisit.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalExploreFilterBar provides exploreFilters, LocalTabVisit provides visit) {
                    ui.Home(tab = tab, onTab = { tab = it }, onReload = reload) { current ->
                        // Com o processo vivo (trocar aba, girar a tela, mudar idioma), cada aba
                        // mantém a rolagem; se o Android matou o processo enquanto o app ficou fora,
                        // o [session] muda e a volta começa no topo (em vez de restaurar uma rolagem
                        // velha em cima da lista recém-carregada).
                        tabStates.SaveableStateProvider("$session:${current.name}") {
                            when (current) {
                                HomeTab.SUBSCRIPTIONS -> ui.Feed(viewModel<FeedViewModel>(), onPlay = play, onOpenChannel = openChannel)
                                HomeTab.RECOMMENDED -> ui.Recommended(viewModel<RecommendedViewModel>(), onPlay = play, onOpenChannel = openChannel)
                                HomeTab.EXPLORE -> ui.Explore(viewModel<ExploreViewModel>(), onPlay = play, onOpenChannel = openChannel)
                                HomeTab.MUSIC -> ui.Music(viewModel { MusicViewModel(tv = ui === TvUi) }, onPlay = playRadio, onOpenChannel = openChannel)
                                HomeTab.SEARCH -> ui.Search(
                                    vm = viewModel<SearchViewModel>(),
                                    onPlay = play,
                                    onOpenChannel = openChannel,
                                    onOpenPlaylist = openPlaylist,
                                )
                                HomeTab.PLAYLISTS -> ui.Playlists(viewModel<PlaylistsViewModel>(), onOpen = openPlaylist)
                                HomeTab.HISTORY -> ui.History(viewModel<HistoryViewModel>(), onPlay = play, onOpenChannel = openChannel)
                                HomeTab.SETTINGS -> settings()
                            }
                        }
                    }
                }
            }
            composable<PlaylistRoute> { entry ->
                val route = entry.toRoute<PlaylistRoute>()
                val vm = viewModel { PlaylistViewModel(route.toPlaylist()) }
                val playInOrder: (Video) -> Unit = { video ->
                    vm.queueFrom(video)
                    openPlayer(video)
                }
                ui.PlaylistPage(title = route.title, vm = vm, onPlay = playInOrder, onOpenChannel = openChannel, onBack = { nav.popBackStack() })
            }
            composable<RelatedRoute> { entry ->
                val route = entry.toRoute<RelatedRoute>()
                val vm = viewModel { RelatedViewModel(route.videoId, route.title) }
                ui.RelatedPage(title = route.title, vm = vm, onPlay = play, onOpenChannel = openChannel, onBack = { nav.popBackStack() })
            }
            composable<ChannelRoute> { entry ->
                val route = entry.toRoute<ChannelRoute>()
                val vm = viewModel { ChannelViewModel(route.channelId, route.title) }
                ui.ChannelPage(
                    title = route.title,
                    vm = vm,
                    onPlay = play,
                    onOpenPlaylist = openPlaylist,
                    onOpenChannel = openChannel,
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }

    val link by links.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        val target = link ?: return@LaunchedEffect
        if (user == null) return@LaunchedEffect
        links.value = null
        when (target) {
            is Link.Playlist -> nav.navigate(PlaylistRoute.fromId(target.id))
            is Link.Channel -> nav.navigate(ChannelRoute(target.id, target.name)) { launchSingleTop = true }
        }
    }
}

/** As telas que cada interface (TV ou celular) implementa. */
interface Screens {
    @Composable
    fun Theme(content: @Composable () -> Unit)

    /**
     * Entrar com uma conta pelo código. [onGuest]: usar sem conta (só na primeira vez, quando ninguém
     * entrou ainda); [onCancel]: voltar (ao acrescentar uma conta pelo menu da foto ou pelos Ajustes).
     */
    @Composable
    fun SignIn(vm: SignInViewModel, onGuest: (() -> Unit)?, onCancel: (() -> Unit)?)

    /**
     * Moldura do início: as abas ([homeTabs]: o convidado tem menos), a foto do usuário, que abre o
     * menu de troca, e o conteúdo da aba atual. [onReload] recarrega a lista de uma aba: a TV chama
     * com OK na aba aberta; o celular não usa, porque tem o puxar para atualizar.
     */
    @Composable
    fun Home(tab: HomeTab, onTab: (HomeTab) -> Unit, onReload: (HomeTab) -> Unit, content: @Composable (HomeTab) -> Unit)

    /** O aviso curto do momento ("Saved to Watch later"), em cima de tudo. */
    @Composable
    fun NoticePill(notice: Notice?)

    @Composable
    fun Feed(vm: FeedViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit)

    @Composable
    fun Recommended(vm: RecommendedViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit)

    @Composable
    fun Search(
        vm: SearchViewModel,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
    )

    /** Vídeos dos canais que os canais inscritos destacam; atualizar sorteia outros canais. */
    @Composable
    fun Explore(vm: ExploreViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit)

    /**
     * Os videoclipes (pedido do Johan, 2026-12-03): uma busca só de vídeos e os clipes tocados aqui e
     * os do Histórico. Escolher um começa a rádio de clipes parecidos.
     */
    @Composable
    fun Music(vm: MusicViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit)

    @Composable
    fun Playlists(vm: PlaylistsViewModel, onOpen: (Playlist) -> Unit)

    @Composable
    fun History(vm: HistoryViewModel, onPlay: (Video) -> Unit, onOpenChannel: (Channel) -> Unit)

    /**
     * [onOpenPlaylists] abre a tela das playlists inscritas ([SubscribedPlaylists]); [onOpenTopics],
     * a de tópicos sugeridos ([Topics]); [onOpenTopicLists], a dos tópicos um por um ([TopicLists]);
     * [onAddAccount], a de entrar com outra conta.
     */
    @Composable
    fun Settings(
        vm: SettingsViewModel,
        onOpenPlaylists: () -> Unit,
        onOpenTopics: () -> Unit,
        onOpenTopicLists: () -> Unit,
        onAddAccount: () -> Unit,
    )

    /** Os tópicos de ver mais e ver menos, para ajustar as palavras de cada um, tirar ou criar outros. */
    @Composable
    fun TopicLists(vm: TopicListsViewModel, onBack: () -> Unit)

    /** Os canais inscritos, em ordem alfabética: abrir cada um. */
    @Composable
    fun SubscribedChannels(vm: SubscribedChannelsViewModel, onOpen: (Channel) -> Unit, onBack: () -> Unit)

    /** As playlists inscritas: abrir cada uma ou cancelar a inscrição. */
    @Composable
    fun SubscribedPlaylists(vm: SubscribedPlaylistsViewModel, onOpen: (Playlist) -> Unit, onBack: () -> Unit)

    /**
     * Os tópicos sugeridos, em dois passos (ver mais, ver menos). [firstRun]: a tela do primeiro
     * uso, que pode ser pulada; [onDone] segue (para o início ou de volta aos Ajustes).
     */
    @Composable
    fun Topics(vm: TopicsViewModel, firstRun: Boolean, onDone: () -> Unit)

    @Composable
    fun PlaylistPage(
        title: String,
        vm: PlaylistViewModel,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onBack: () -> Unit,
    )

    /** Os vídeos relacionados ao vídeo [title], pelo menu do toque longo (1.0.15). */
    @Composable
    fun RelatedPage(
        title: String,
        vm: RelatedViewModel,
        onPlay: (Video) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onBack: () -> Unit,
    )

    @Composable
    fun ChannelPage(
        title: String,
        vm: ChannelViewModel,
        onPlay: (Video) -> Unit,
        onOpenPlaylist: (Playlist) -> Unit,
        onOpenChannel: (Channel) -> Unit,
        onBack: () -> Unit,
    )
}
