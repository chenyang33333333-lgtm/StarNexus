package zed.rainxch.githubstore

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import zed.rainxch.core.presentation.components.surfaces.GlassMode
import zed.rainxch.core.presentation.components.surfaces.LocalGlassMode
import zed.rainxch.githubstore.core.presentation.res.pc_glass_full
import zed.rainxch.githubstore.core.presentation.res.star_wallpaper
import zed.rainxch.core.presentation.components.surfaces.LocalGlassWallpaper
import zed.rainxch.githubstore.core.presentation.res.pc_glass_light
import zed.rainxch.githubstore.core.presentation.res.pc_glass_off
import zed.rainxch.githubstore.core.presentation.res.pc_failed
import zed.rainxch.githubstore.core.presentation.res.pc_glass
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import zed.rainxch.core.data.network.ProxyManager
import zed.rainxch.core.data.services.GlobalHotkeyStore
import zed.rainxch.core.data.services.LocalizationManager
import zed.rainxch.core.data.services.WindowsPackageReview
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.repository.ProxyRepository
import zed.rainxch.core.domain.repository.TweaksRepository
import zed.rainxch.core.domain.system.DesktopOs
import zed.rainxch.core.domain.system.DownloadOrchestrator
import zed.rainxch.core.domain.system.TrayExitPolicy
import zed.rainxch.githubstore.app.desktop.KeyboardNavigation
import zed.rainxch.githubstore.app.desktop.KeyboardNavigationEvent
import zed.rainxch.githubstore.app.di.initKoin
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.app_icon
import zed.rainxch.githubstore.core.presentation.res.app_name
import zed.rainxch.githubstore.core.presentation.res.bottom_nav_explore_title
import zed.rainxch.githubstore.core.presentation.res.bottom_nav_search_title
import zed.rainxch.githubstore.core.presentation.res.favourites
import zed.rainxch.githubstore.core.presentation.res.hotkey_title
import zed.rainxch.githubstore.core.presentation.res.menubar_file_menu
import zed.rainxch.githubstore.core.presentation.res.menubar_file_quit
import zed.rainxch.githubstore.core.presentation.res.menubar_go_menu
import zed.rainxch.githubstore.core.presentation.res.menubar_help_about
import zed.rainxch.githubstore.core.presentation.res.menubar_help_feedback
import zed.rainxch.githubstore.core.presentation.res.menubar_help_licenses
import zed.rainxch.githubstore.core.presentation.res.menubar_help_menu
import zed.rainxch.githubstore.core.presentation.res.menubar_help_privacy
import zed.rainxch.githubstore.core.presentation.res.recently_viewed
import zed.rainxch.githubstore.core.presentation.res.sandbox_title
import zed.rainxch.githubstore.core.presentation.res.source_build_title
import zed.rainxch.githubstore.core.presentation.res.tray_open
import zed.rainxch.githubstore.core.presentation.res.tweaks_title
import zed.rainxch.githubstore.core.presentation.res.win_inventory
import zed.rainxch.githubstore.core.presentation.res.win_lookup
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_title
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_title
import zed.rainxch.githubstore.core.presentation.res.pc_review
import zed.rainxch.githubstore.core.presentation.res.pc_sync_title
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_title
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_title
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_title
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_title
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_title
import zed.rainxch.githubstore.core.presentation.res.zentra_search_title
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_list
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_title
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_title
import zed.rainxch.githubstore.desktop.TraySupport
import zed.rainxch.githubstore.desktop.WindowStateStore
import zed.rainxch.githubstore.desktop.WindowsGlobalHotkey
import zed.rainxch.githubstore.desktop.applyMacosWindowAppearance
import zed.rainxch.githubstore.desktop.applyWindowsImmersiveDarkMode
import zed.rainxch.githubstore.desktop.installMacosSystemAppearance
import zed.rainxch.githubstore.utils.STARTUP_PREFERENCE_TIMEOUT_MS
import java.awt.Desktop
import java.net.URI
import java.security.Security
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds

private const val PRIVACY_POLICY_URL = "https://komistore.app/privacy-policy"

fun main(args: Array<String>) {
    installMacosSystemAppearance()
    CrashReporter.install()

    A11yCrashGuard.install()

    selectLinuxRenderBackendIfRequested()

    val deepLinkArg = args.firstOrNull()

    if (deepLinkArg != null && DesktopDeepLink.tryForwardToRunningInstance(deepLinkArg)) {
        exitProcess(0)
    }

    Security.setProperty("networkaddress.cache.ttl", "30")
    Security.setProperty("networkaddress.cache.negative.ttl", "5")

    initKoin()

    // title/MenuBar compose outside App() and never recompose, so apply the stored language first.
    runBlocking {
        val koin = GlobalContext.get()
        val tweaksRepo = koin.get<TweaksRepository>()
        val localization = koin.get<LocalizationManager>()
        val tag =
            try {
                withTimeoutOrNull(STARTUP_PREFERENCE_TIMEOUT_MS.milliseconds) {
                    tweaksRepo.getAppLanguage().first()
                }
            } catch (_: Exception) {
                null
            }
        localization.setActiveLanguageTag(tag)
    }

    bootstrapProxy()

    DesktopDeepLink.registerUriSchemeIfNeeded()

    application {
        var deepLinkUri by mutableStateOf(deepLinkArg)
        val glassFile = remember { java.io.File(zed.rainxch.core.data.local.DesktopAppDataPaths.appDataDir(), "glass-mode.txt") }
        var glassMode by remember {
            mutableStateOf(runCatching { GlassMode.valueOf(glassFile.readText().trim()) }.getOrDefault(GlassMode.FULL))
        }
        val backgroundFile = remember { glassFile.resolveSibling("wallpaper.properties") }
        var wallpaper by remember { mutableStateOf<zed.rainxch.core.presentation.components.surfaces.GlassWallpaper?>(null) }
        LaunchedEffect(backgroundFile) {
            wallpaper = withContext(Dispatchers.IO) { runCatching { readWallpaper(backgroundFile) }.getOrNull() }
        }
        val windowState = remember { WindowStateStore.load() }
        val desktopScope = rememberCoroutineScope()
        var windowVisible by remember { mutableStateOf(true) }
        var mainWindow by remember { mutableStateOf<java.awt.Window?>(null) }
        var activeTasks by remember { mutableStateOf(TrayExitPolicy.Tasks(0, 0)) }
        val orchestrator = remember { GlobalContext.get().get<DownloadOrchestrator>() }
        val trayAvailable = remember { TraySupport.isAvailable() }

        LaunchedEffect(Unit) {
            orchestrator.downloads.collect { entries ->
                activeTasks = TrayExitPolicy.count(entries.values.map { it.stage })
            }
        }

        val cancelTasksAndExit: () -> Unit = {
            desktopScope.launch {
                TrayExitPolicy.activeKeys(orchestrator.downloads.value).forEach { orchestrator.cancel(it) }
                WindowStateStore.save(windowState)
                exitApplication()
            }
        }
        val requestClose: () -> Unit = {
            when (TrayExitPolicy.onClose(activeTasks)) {
                TrayExitPolicy.CloseAction.EXIT -> {
                    WindowStateStore.save(windowState)
                    exitApplication()
                }

                TrayExitPolicy.CloseAction.ASK -> {
                    desktopScope.launch {
                        when (confirmTrayExit(if (windowVisible) mainWindow else null, activeTasks, trayAvailable)) {
                            TrayExitPolicy.Choice.HIDE_TO_TRAY -> windowVisible = false
                            TrayExitPolicy.Choice.CANCEL_AND_EXIT -> cancelTasksAndExit()
                            TrayExitPolicy.Choice.STAY -> Unit
                        }
                    }
                }
            }
        }

        if (trayAvailable) {
            val trayImage = imageResource(Res.drawable.app_icon).toAwtImage()
            val trayAppName = stringResource(Res.string.app_name)
            val trayOpen = stringResource(Res.string.tray_open)
            val trayQuit = stringResource(Res.string.menubar_file_quit)
            val tray =
                remember(trayImage, trayAppName, trayOpen, trayQuit) {
                    TraySupport(
                        image = trayImage,
                        appName = trayAppName,
                        openLabel = trayOpen,
                        quitLabel = trayQuit,
                        onOpen = { windowVisible = true },
                        onQuit = requestClose,
                    )
                }
            DisposableEffect(tray) {
                tray.install()
                onDispose { tray.dispose() }
            }
            LaunchedEffect(tray, activeTasks) { tray.updateTasks(activeTasks.total) }
        }

        val hotkeyStore = remember { GlobalHotkeyStore() }
        val hotkeyService =
            remember {
                WindowsGlobalHotkey(
                    onTrigger = {
                        windowVisible = true
                        deepLinkUri = "githubstore://search"
                    },
                )
            }
        var hotkeyPreference by remember { mutableStateOf(hotkeyStore.load()) }
        LaunchedEffect(Unit) {
            if (hotkeyPreference.enabled) hotkeyService.register(hotkeyPreference.combo)
        }
        DisposableEffect(Unit) {
            onDispose { hotkeyService.unregister() }
        }

        DisposableEffect(windowState) {
            val hook = Thread { WindowStateStore.save(windowState) }
            runCatching { Runtime.getRuntime().addShutdownHook(hook) }
            onDispose {
                runCatching { Runtime.getRuntime().removeShutdownHook(hook) }
            }
        }

        @OptIn(FlowPreview::class)
        LaunchedEffect(windowState) {
            snapshotFlow {
                Triple(windowState.placement, windowState.position, windowState.size)
            }.distinctUntilChanged()
                .debounce(500.milliseconds)
                .collect {
                    withContext(Dispatchers.IO) {
                        WindowStateStore.save(windowState)
                    }
                }
        }

        LaunchedEffect(Unit) {
            DesktopDeepLink.startInstanceListener { uri ->
                deepLinkUri = uri
            }
        }

        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().let { desktop ->
                if (desktop.isSupported(Desktop.Action.APP_OPEN_URI)) {
                    desktop.setOpenURIHandler { event ->
                        deepLinkUri = event.uri.toString()
                    }
                }
                if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
                    runCatching {
                        desktop.setAboutHandler {
                            deepLinkUri = "githubstore://tweaks/app-info"
                        }
                    }
                }
            }
        }

        Window(
            undecorated = DesktopOs.isWindows,
            onCloseRequest = requestClose,
            visible = windowVisible,
            state = windowState,
            title = stringResource(Res.string.app_name),
            icon = painterResource(Res.drawable.app_icon),
            onKeyEvent = { keyEvent ->
                if (keyEvent.key == Key.F && keyEvent.type == KeyEventType.KeyDown) {
                    if (keyEvent.isCtrlPressed || keyEvent.isMetaPressed) {
                        KeyboardNavigation.onKeyClicked(KeyboardNavigationEvent.OnCtrlFClick)
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            },
        ) {
            var resolvedDark by remember { mutableStateOf<Boolean?>(null) }
            var chromeTint by remember { mutableStateOf(0xFF537BAB.toInt()) }
            LaunchedEffect(window, resolvedDark, glassMode, chromeTint) {
                val dark = resolvedDark ?: return@LaunchedEffect
                if (DesktopOs.isWindows) {
                    applyWindowsImmersiveDarkMode(window, dark, glassMode == GlassMode.FULL)
                    DesktopGlass.install(window, dark, glassMode, chromeTint)
                }
                applyMacosWindowAppearance(window, dark)
            }
            val owner = window
            val setupQueue = remember(owner) { SetupQueueDialog(owner, desktopScope) }
            DisposableEffect(owner) {
                mainWindow = owner
                WindowsPackageReview.confirm = { owner.reviewInstaller(it) }
                onDispose {
                    mainWindow = null
                    WindowsPackageReview.confirm = { false }
                }
            }
            val commands = zed.rainxch.core.presentation.components.surfaces.DesktopCommands(
                tools = mapOf(
                    Res.string.zentra_setup_list to { desktopScope.launch { owner.editSetupList { deepLinkUri = it } } },
                    Res.string.star_wallpaper to { desktopScope.launch { owner.editWallpaper(backgroundFile) { wallpaper = it } } },
                    Res.string.zentra_search_title to { desktopScope.launch { owner.searchProjects() } },
                    Res.string.hotkey_title to {
                        desktopScope.launch {
                            val chosen = editGlobalHotkey(owner, hotkeyPreference) ?: return@launch
                            hotkeyStore.save(chosen)
                            hotkeyPreference = chosen
                            val result =
                                if (chosen.enabled) {
                                    hotkeyService.register(chosen.combo)
                                } else {
                                    hotkeyService.unregister()
                                    WindowsGlobalHotkey.HotkeyResult.OK
                                }
                            if (result == WindowsGlobalHotkey.HotkeyResult.BUSY) {
                                showHotkeyConflict(owner, chosen.combo)
                            }
                        }
                    },
                    Res.string.zentra_alt_title to { desktopScope.launch { owner.browseAlternatives { deepLinkUri = it } } },
                    Res.string.pc_review to { desktopScope.launch { owner.reviewInstalled() } },
                    Res.string.pc_sync_title to { desktopScope.launch { owner.deviceTransfer { deepLinkUri = it } } },
                    Res.string.zentra_collection_title to { desktopScope.launch { owner.favoriteCollections() } },
                    Res.string.zentra_zip_title to { desktopScope.launch { owner.extractPortableZip() } },
                    Res.string.zentra_portable_title to { desktopScope.launch { owner.managePortableApps() } },
                    Res.string.zentra_updates_title to { desktopScope.launch { owner.checkManagedUpdates() } },
                    Res.string.zentra_backup_title to { desktopScope.launch { owner.manageBackups() } },
                    Res.string.zentra_queue_title to { desktopScope.launch { setupQueue.show() } },
                    Res.string.win_lookup to { desktopScope.launch { owner.lookupWinGet() } },
                    Res.string.source_build_title to { desktopScope.launch { owner.inspectSourceArchive() } },
                    Res.string.sandbox_title to { desktopScope.launch { owner.sandboxTrial() } },
                    Res.string.win_inventory to { desktopScope.launch { owner.chooseWindowsApps() } },
                    Res.string.zentra_runtime_title to { desktopScope.launch { owner.showRuntimeInventory() } },
                    Res.string.zentra_publishers_title to { desktopScope.launch { owner.managePublisherRecords() } },
                ),
                selectGlass = { mode ->
                    runCatching { glassFile.writeText(mode.name) }
                        .onSuccess { glassMode = mode }
                        .onFailure { desktopScope.launch {
                            javax.swing.JOptionPane.showMessageDialog(owner, org.jetbrains.compose.resources.getString(Res.string.pc_failed))
                        } }
                },
            )
            MenuBar {
                Menu(text = stringResource(Res.string.menubar_file_menu)) {
                    Item(
                        text = stringResource(Res.string.zentra_setup_list),
                        onClick = commands.tools.getValue(Res.string.zentra_setup_list),
                    )
                    if (DesktopOs.isWindows) {
                        Item(
                            text = stringResource(Res.string.star_wallpaper),
                            onClick = commands.tools.getValue(Res.string.star_wallpaper),
                        )
                        Menu(text = stringResource(Res.string.pc_glass)) {
                            for (mode in GlassMode.entries) {
                                val label = when (mode) {
                                    GlassMode.FULL -> Res.string.pc_glass_full
                                    GlassMode.LIGHT -> Res.string.pc_glass_light
                                    GlassMode.OFF -> Res.string.pc_glass_off
                                }
                                CheckboxItem(
                                    text = stringResource(label),
                                    checked = glassMode == mode,
                                    onCheckedChange = { commands.selectGlass(mode) },
                                )
                            }
                        }
                        Item(
                            text = stringResource(Res.string.zentra_search_title),
                            onClick = commands.tools.getValue(Res.string.zentra_search_title),
                        )
                        Item(
                            text = stringResource(Res.string.hotkey_title),
                            onClick = commands.tools.getValue(Res.string.hotkey_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_alt_title),
                            onClick = commands.tools.getValue(Res.string.zentra_alt_title),
                        )
                        Item(
                            text = stringResource(Res.string.pc_review),
                            onClick = commands.tools.getValue(Res.string.pc_review),
                        )
                        Item(
                            text = stringResource(Res.string.pc_sync_title),
                            onClick = commands.tools.getValue(Res.string.pc_sync_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_collection_title),
                            onClick = commands.tools.getValue(Res.string.zentra_collection_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_zip_title),
                            onClick = commands.tools.getValue(Res.string.zentra_zip_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_portable_title),
                            onClick = commands.tools.getValue(Res.string.zentra_portable_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_updates_title),
                            onClick = commands.tools.getValue(Res.string.zentra_updates_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_backup_title),
                            onClick = commands.tools.getValue(Res.string.zentra_backup_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_queue_title),
                            onClick = commands.tools.getValue(Res.string.zentra_queue_title),
                        )
                        Item(
                            text = stringResource(Res.string.win_lookup),
                            onClick = commands.tools.getValue(Res.string.win_lookup),
                        )
                        Item(
                            text = stringResource(Res.string.source_build_title),
                            onClick = commands.tools.getValue(Res.string.source_build_title),
                        )
                        Item(
                            text = stringResource(Res.string.sandbox_title),
                            onClick = commands.tools.getValue(Res.string.sandbox_title),
                        )
                        Item(
                            text = stringResource(Res.string.win_inventory),
                            onClick = commands.tools.getValue(Res.string.win_inventory),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_runtime_title),
                            onClick = commands.tools.getValue(Res.string.zentra_runtime_title),
                        )
                        Item(
                            text = stringResource(Res.string.zentra_publishers_title),
                            onClick = commands.tools.getValue(Res.string.zentra_publishers_title),
                        )
                    }
                    Item(
                        text = stringResource(Res.string.tweaks_title),
                        onClick = { deepLinkUri = "githubstore://tweaks" },
                    )
                    Separator()
                    Item(
                        text = stringResource(Res.string.menubar_file_quit),
                        onClick = requestClose,
                    )
                }
                Menu(text = stringResource(Res.string.menubar_go_menu)) {
                    Item(
                        text = stringResource(Res.string.bottom_nav_explore_title),
                        onClick = { deepLinkUri = "githubstore://home" },
                    )
                    Item(
                        text = stringResource(Res.string.bottom_nav_search_title),
                        onClick = { deepLinkUri = "githubstore://search" },
                    )
                    Item(
                        text = stringResource(Res.string.favourites),
                        onClick = { deepLinkUri = "githubstore://favourites" },
                    )
                    Item(
                        text = stringResource(Res.string.recently_viewed),
                        onClick = { deepLinkUri = "githubstore://recent" },
                    )
                }
                Menu(text = stringResource(Res.string.menubar_help_menu)) {
                    Item(
                        text = stringResource(Res.string.menubar_help_about),
                        onClick = { deepLinkUri = "githubstore://tweaks/app-info" },
                    )
                    Item(
                        text = stringResource(Res.string.menubar_help_feedback),
                        onClick = { deepLinkUri = "githubstore://tweaks/feedback" },
                    )
                    Item(
                        text = stringResource(Res.string.menubar_help_licenses),
                        onClick = { deepLinkUri = "githubstore://tweaks/licenses" },
                    )
                    Item(
                        text = stringResource(Res.string.menubar_help_privacy),
                        onClick = {
                            runCatching {
                                if (Desktop.isDesktopSupported() &&
                                    Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
                                ) {
                                    Desktop.getDesktop().browse(URI(PRIVACY_POLICY_URL))
                                }
                            }
                        },
                    )
                }
            }
            CompositionLocalProvider(
                LocalGlassMode provides glassMode,
                LocalGlassWallpaper provides wallpaper,
                zed.rainxch.core.presentation.components.surfaces.LocalDesktopCommands provides commands.takeIf { DesktopOs.isWindows },
            ) {
                App(
                    deepLinkUri = deepLinkUri,
                    onDeepLinkConsumed = { deepLinkUri = null },
                    onResolvedDarkTheme = { resolvedDark = it },
                    onChromeTint = { chromeTint = it },
                )
            }
        }
    }
}

private fun bootstrapProxy() {
    val koin = GlobalContext.get()
    val appScope = koin.get<CoroutineScope>()
    val proxyRepository = koin.get<ProxyRepository>()
    val logger = koin.get<KomiStoreLogger>()

    runCatching {
        ProxyManager.bootstrap(
            repository = proxyRepository,
            appScope = appScope,
        )
    }.onFailure {
        logger.warn("$it - Proxy bootstrap failed")
    }
}

private fun selectLinuxRenderBackendIfRequested() {
    if (!DesktopOs.isLinux) return
    if (System.getProperty("skiko.renderApi") != null) return
    val fromEnv = System.getenv("SKIKO_RENDER_API")?.trim().orEmpty()
    if (fromEnv.isEmpty()) return
    System.setProperty("skiko.renderApi", fromEnv)
}
