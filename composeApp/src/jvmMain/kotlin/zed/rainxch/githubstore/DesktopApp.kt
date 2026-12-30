package zed.rainxch.githubstore

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import zed.rainxch.core.presentation.components.surfaces.GlassMode
import zed.rainxch.core.presentation.components.surfaces.LocalGlassMode
import zed.rainxch.core.presentation.components.surfaces.LocalGlassWallpaper
import zed.rainxch.githubstore.core.presentation.res.pc_failed
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import zed.rainxch.core.presentation.components.surfaces.DetailPaneMode
import androidx.compose.ui.window.WindowDecoration
import androidx.compose.ui.unit.dp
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
import zed.rainxch.githubstore.core.presentation.res.sn_inbox
import zed.rainxch.githubstore.core.presentation.res.starnexus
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
import zed.rainxch.githubstore.core.presentation.res.sn_privacy
import zed.rainxch.githubstore.core.presentation.res.sn_privacy_note
import zed.rainxch.githubstore.core.presentation.res.close
import zed.rainxch.githubstore.core.presentation.res.recently_viewed
import zed.rainxch.githubstore.core.presentation.res.sandbox_title
import zed.rainxch.githubstore.core.presentation.res.source_build_title
import zed.rainxch.githubstore.core.presentation.res.tray_open
import zed.rainxch.githubstore.core.presentation.res.close_reset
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
import zed.rainxch.githubstore.core.presentation.res.sn_self_update
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_title
import zed.rainxch.githubstore.desktop.TrayAppearance
import zed.rainxch.githubstore.desktop.TraySupport
import zed.rainxch.githubstore.desktop.WindowStateStore
import zed.rainxch.githubstore.desktop.WindowsGlobalHotkey
import zed.rainxch.githubstore.desktop.applyMacosWindowAppearance
import zed.rainxch.githubstore.desktop.applyWindowsImmersiveDarkMode
import zed.rainxch.githubstore.desktop.installMacosSystemAppearance
import zed.rainxch.githubstore.utils.STARTUP_PREFERENCE_TIMEOUT_MS
import java.awt.Desktop
import java.security.Security
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds


@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    if (DesktopOs.isMac) {
        System.setProperty("apple.awt.application.name", "StarNexus")
        System.setProperty("apple.laf.useScreenMenuBar", "true")
    }
    installMacosSystemAppearance()
    CrashReporter.install()

    A11yCrashGuard.install()

    selectLinuxRenderBackendIfRequested()

    val deepLinkArg = args.firstOrNull()

    val launchRequest = deepLinkArg ?: DesktopDeepLink.SHOW_WINDOW.takeIf { DesktopOs.isWindows }
    if (launchRequest != null && DesktopDeepLink.tryForwardToRunningInstance(launchRequest)) {
        exitProcess(0)
    }

    Security.setProperty("networkaddress.cache.ttl", "30")
    Security.setProperty("networkaddress.cache.negative.ttl", "5")

    zed.rainxch.core.data.local.DesktopAppDataPaths.initializeWindowsProfile()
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

    // 独立运行版和隔离验证不写入系统协议关联。
    if (!java.lang.Boolean.getBoolean("starnexus.portable") && System.getenv("STARNEXUS_PORTABLE") != "1") {
        DesktopDeepLink.registerUriSchemeIfNeeded()
    }

    application {
        var deepLinkUri by mutableStateOf(deepLinkArg)
        val glassFile = remember { java.io.File(zed.rainxch.core.data.local.DesktopAppDataPaths.appDataDir(), "glass-mode.txt") }
        var glassMode by remember {
            mutableStateOf(runCatching { GlassMode.valueOf(glassFile.readText().trim()) }.getOrDefault(GlassMode.FULL))
        }
        val paneFile = remember { glassFile.resolveSibling("detail-pane.txt") }
        var detailPane by remember {
            mutableStateOf(runCatching { DetailPaneMode.valueOf(paneFile.readText().trim()) }.getOrDefault(DetailPaneMode.AUTO))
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
        val showMainWindow: () -> Unit = {
            windowVisible = true
            windowState.isMinimized = false
            desktopScope.launch {
                androidx.compose.runtime.withFrameNanos { }
                mainWindow?.let { frame ->
                    WindowStateStore.recoverHiddenWindow(frame)
                    frame.toFront()
                    frame.requestFocus()
                }
            }
        }
        var activeTasks by remember { mutableStateOf(TrayExitPolicy.Tasks(0, 0)) }
        val orchestrator = remember { GlobalContext.get().get<DownloadOrchestrator>() }
        var resolvedDark by remember { mutableStateOf<Boolean?>(null) }
        var chromeTint by remember { mutableStateOf(0xFF537BAB.toInt()) }
        val trayAvailable = remember { TraySupport.isAvailable() }

        LaunchedEffect(Unit) {
            orchestrator.downloads.collect { entries ->
                activeTasks = TrayExitPolicy.count(entries.values.map { it.stage })
                if (DesktopOs.isWindows) DesktopInbox.update(entries.values)
            }
        }

        val closeFile = remember { glassFile.resolveSibling("window-close.txt") }
        var savedClose by remember { mutableStateOf(runCatching { closeFile.readText().trim() }.getOrNull()) }
        var trayInstalled by remember { mutableStateOf(false) }
        var closing by remember { mutableStateOf(false) }
        val saveClose: (TrayExitPolicy.WindowAction) -> Unit = { action ->
            if (runCatching { closeFile.writeText(action.name) }.isSuccess) {
                savedClose = action.name
            } else {
                windowVisible = true
                desktopScope.launch {
                    ToolSheets.notice(org.jetbrains.compose.resources.getString(Res.string.pc_failed))
                }
            }
        }
        val handleClose: (Boolean) -> Unit = { explicitQuit ->
            if (!closing && !ToolSheets.busy) {
                closing = true
                desktopScope.launch {
                    try {
                        val action = if (explicitQuit) TrayExitPolicy.WindowAction.EXIT
                            else TrayExitPolicy.windowAction(savedClose, trayInstalled)
                        val decision = if (action == TrayExitPolicy.WindowAction.ASK) {
                            chooseWindowAction() ?: return@launch
                        } else {
                            WindowDecision(action, false)
                        }
                        if (decision.action == TrayExitPolicy.WindowAction.TRAY && trayInstalled) {
                            if (decision.remember) saveClose(decision.action)
                            windowVisible = false
                            return@launch
                        }
                        val tasks = TrayExitPolicy.count(orchestrator.downloads.value.values.map { it.stage })
                        if (TrayExitPolicy.onClose(tasks) == TrayExitPolicy.CloseAction.ASK) {
                            if (!windowVisible || windowState.isMinimized) showMainWindow()
                            when (confirmTrayExit(tasks, trayInstalled)) {
                                TrayExitPolicy.Choice.HIDE_TO_TRAY -> {
                                    windowVisible = false
                                    return@launch
                                }
                                TrayExitPolicy.Choice.CANCEL_AND_EXIT ->
                                    TrayExitPolicy.activeKeys(orchestrator.downloads.value).forEach { orchestrator.cancel(it) }
                                TrayExitPolicy.Choice.STAY -> return@launch
                            }
                        }
                        if (decision.remember) saveClose(decision.action)
                        WindowStateStore.save(windowState)
                        exitApplication()
                    } finally {
                        closing = false
                    }
                }
            }
        }
        val requestQuit: () -> Unit = { handleClose(true) }

        if (trayAvailable) {
            val trayImage = remember { zed.rainxch.githubstore.desktop.nexusTrayImage() }
            val trayAppName = stringResource(Res.string.app_name)
            val trayOpen = stringResource(Res.string.tray_open)
            val resetLabel = stringResource(Res.string.close_reset)
            val trayQuit = stringResource(Res.string.menubar_file_quit)
            val tray =
                remember(trayImage, trayAppName, trayOpen, trayQuit, resetLabel) {
                    TraySupport(
                        image = trayImage,
                        appName = trayAppName,
                        appearance = { TrayAppearance(resolvedDark ?: true, glassMode, chromeTint) },
                        openLabel = trayOpen,
                        quitLabel = trayQuit,
                        resetLabel = resetLabel,
                        onReset = { saveClose(TrayExitPolicy.WindowAction.ASK) },
                        onOpen = showMainWindow,
                        onQuit = requestQuit,
                    )
                }
            DisposableEffect(tray) {
                trayInstalled = tray.install()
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
                desktopScope.launch {
                    showMainWindow()
                    if (uri != DesktopDeepLink.SHOW_WINDOW) deepLinkUri = uri
                }
            }
        }

        val currentQuit by androidx.compose.runtime.rememberUpdatedState(requestQuit)
        if (DesktopOs.isMac && Desktop.isDesktopSupported()) {
            DisposableEffect(Unit) {
                val desktop = Desktop.getDesktop()
                val preferences = desktop.isSupported(Desktop.Action.APP_PREFERENCES)
                val quit = desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)
                if (preferences) desktop.setPreferencesHandler {
                    showMainWindow()
                    deepLinkUri = "githubstore://tweaks"
                }
                if (quit) desktop.setQuitHandler { _, response ->
                    response.cancelQuit()
                    currentQuit()
                }
                onDispose {
                    if (preferences) desktop.setPreferencesHandler(null)
                    if (quit) desktop.setQuitHandler(null)
                }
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
            decoration = if (DesktopOs.isWindows) WindowDecoration.Undecorated(0.dp) else WindowDecoration.SystemDefault,
            onCloseRequest = { handleClose(false) },
            visible = windowVisible,
            state = windowState,
            title = stringResource(Res.string.app_name),
            icon = painterResource(Res.drawable.starnexus),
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
            val owner = window
            if (DesktopOs.isMac && System.getenv("STARNEXUS_MAC_WINDOW_TEST") == "1") {
                LaunchedEffect(owner) {
                    // 无录屏权限的构建机也能从应用内核对窗口和帧循环。
                    while (!owner.isShowing || owner.width <= 300 || owner.height <= 200) {
                        kotlinx.coroutines.delay(100)
                    }
                    repeat(3) { androidx.compose.runtime.withFrameNanos { } }
                    kotlinx.coroutines.delay(1500)
                    if (owner.isShowing && owner.isDisplayable && owner.isEnabled) {
                        println("STARNEXUS_WINDOW_READY ${ProcessHandle.current().pid()} ${owner.width}x${owner.height}")
                    }
                }
            }
            LaunchedEffect(owner) {
                if (DesktopOs.isWindows) {
                    kotlinx.coroutines.delay(5000)
                    StarUpdates.checkRelease(automatic = true)
                }
            }
            val setupQueue = remember(owner) { SetupQueueDialog() }
            DisposableEffect(owner) {
                mainWindow = owner
                val resize = if (DesktopOs.isWindows) {
                    owner.minimumSize = WindowStateStore.minimumSize
                    zed.rainxch.core.presentation.utils.WindowResize(owner).also { it.install() }
                } else null
                if (DesktopOs.isWindows) WindowsPackageReview.confirm = { owner.reviewInstaller(it) }
                onDispose {
                    resize?.uninstall()
                    mainWindow = null
                    WindowsPackageReview.confirm = { false }
                }
            }
            val folders = remember {
                (GlobalContext.get().get<zed.rainxch.core.data.services.FileLocationsProvider>()
                    as? zed.rainxch.core.data.services.DesktopFileLocationsProvider)?.downloadFolders
            }
            var downloadPath by remember { mutableStateOf(folders?.root?.absolutePath.orEmpty()) }
            var askForFolder by remember { mutableStateOf(folders?.ask == true) }
            var connected by remember { mutableStateOf(false) }
            DisposableEffect(owner) { onDispose { AgentBridge.stop() } }
            val commands = zed.rainxch.core.presentation.components.surfaces.DesktopCommands(
                bridgeEnabled = connected,
                bridgeHistory = AgentBridge::history,
                bridgeConfig = { AgentBridge.config() },
                probeBridge = AgentBridge::probe,
                copyConfig = { text ->
                    runCatching {
                        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(
                            java.awt.datatransfer.StringSelection(text), null,
                        )
                    }.isSuccess
                },
                toggleBridge = if (!DesktopOs.isWindows) null else ({
                    if (connected) {
                        AgentBridge.stop()
                        connected = false
                    } else {
                        runCatching {
                            AgentBridge.start(desktopScope) { op, value ->
                                AgentBridge.handle(op, value, orchestrator, folders) { action ->
                                    desktopScope.launch {
                                        when (action) {
                                            "install" -> setupQueue.show(value)
                                            "update" -> owner.checkManagedUpdates("github:$value")
                                            "rollback" -> owner.manageBackups("github:$value")
                                            "uninstall" -> owner.reviewInstalled(value)
                                        }
                                    }
                                }
                            }
                            connected = true
                        }.onFailure {
                            AgentBridge.stop()
                            desktopScope.launch { ToolSheets.notice(org.jetbrains.compose.resources.getString(Res.string.pc_failed)) }
                        }
                    }
                }),
                agents = remember { if (DesktopOs.isWindows) detectAgentTools() else emptyList() },
                downloads = folders?.let { storage ->
                    fun change(action: suspend () -> Unit) {
                        desktopScope.launch {
                            try {
                                withContext(Dispatchers.IO) { action() }
                                downloadPath = storage.root.absolutePath
                                askForFolder = storage.ask
                            } catch (cancel: kotlinx.coroutines.CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                ToolSheets.notice(org.jetbrains.compose.resources.getString(Res.string.pc_failed))
                            }
                        }
                    }
                    zed.rainxch.core.presentation.components.surfaces.DownloadFolderControls(
                        path = downloadPath,
                        ask = askForFolder,
                        choose = { change { storage.choose()?.let(storage::setRoot) } },
                        open = { change { storage.openRoot() } },
                        reset = { change { storage.setRoot(storage.defaultRoot) } },
                        toggle = { enabled -> change { storage.setAsk(enabled) } },
                    )
                },
                tools = mapOf(
                    Res.string.zentra_setup_list to { desktopScope.launch { owner.editSetupList { deepLinkUri = it } } },
                    Res.string.zentra_search_title to { desktopScope.launch { owner.searchProjects() } },
                    Res.string.hotkey_title to {
                        desktopScope.launch {
                            val chosen = editGlobalHotkey(hotkeyPreference) ?: return@launch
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
                                showHotkeyConflict(chosen.combo)
                            }
                        }
                    },
                    Res.string.zentra_alt_title to { desktopScope.launch { owner.browseAlternatives { deepLinkUri = it } } },
                    Res.string.pc_review to { desktopScope.launch { owner.reviewInstalled() } },
                    Res.string.pc_sync_title to { desktopScope.launch { owner.deviceTransfer { deepLinkUri = it } } },
                    Res.string.zentra_collection_title to { desktopScope.launch { owner.favoriteCollections() } },
                    Res.string.zentra_zip_title to { desktopScope.launch { owner.extractPortableZip() } },
                    Res.string.zentra_portable_title to { desktopScope.launch { owner.managePortableApps() } },
                    Res.string.sn_self_update to { desktopScope.launch { StarUpdates.checkRelease() } },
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
            )
            val appearance = zed.rainxch.core.presentation.components.surfaces.DesktopAppearance(
                editWallpaper = { desktopScope.launch { owner.editWallpaper(backgroundFile) { wallpaper = it } } },
                detailPane = detailPane,
                selectDetailPane = { mode ->
                    runCatching { paneFile.writeText(mode.name) }
                        .onSuccess { detailPane = mode }
                        .onFailure { desktopScope.launch {
                            ToolSheets.notice(org.jetbrains.compose.resources.getString(Res.string.pc_failed))
                        } }
                },
                selectGlass = { mode ->
                    runCatching { glassFile.writeText(mode.name) }
                        .onSuccess { glassMode = mode }
                        .onFailure { desktopScope.launch {
                            ToolSheets.notice(org.jetbrains.compose.resources.getString(Res.string.pc_failed))
                        } }
                },
            )
            val openInbox: () -> Unit = {
                desktopScope.launch { DesktopInbox.open(orchestrator) { setupQueue.show() } }
            }
            val searchLabel = stringResource(Res.string.bottom_nav_search_title)
            val downloadsLabel = stringResource(Res.string.zentra_queue_title)
            val inboxLabel = stringResource(Res.string.sn_inbox)
            val unread = DesktopInbox.history.unread
            MenuBar {
                if (DesktopOs.isWindows) {
                    Menu(text = "") {
                        Item(text = stringResource(Res.string.menubar_help_about), onClick = { deepLinkUri = "githubstore://tweaks/app-info" })
                        Item(text = stringResource(Res.string.tweaks_title), onClick = { deepLinkUri = "githubstore://tweaks" })
                        Separator()
                        Item(text = stringResource(Res.string.favourites), onClick = { deepLinkUri = "githubstore://favourites" })
                        Item(text = stringResource(Res.string.recently_viewed), onClick = { deepLinkUri = "githubstore://recent" })
                        Separator()
                        Item(text = stringResource(Res.string.menubar_file_quit), onClick = requestQuit)
                    }
                } else {
                    Menu(text = stringResource(Res.string.menubar_file_menu)) {
                        if (!DesktopOs.isMac) {
                            Item(
                                text = stringResource(Res.string.zentra_setup_list),
                                onClick = commands.tools.getValue(Res.string.zentra_setup_list),
                            )
                        }
                        Item(
                            text = stringResource(Res.string.tweaks_title),
                            onClick = { deepLinkUri = "githubstore://tweaks" },
                        )
                        Separator()
                        Item(
                            text = stringResource(Res.string.menubar_file_quit),
                            onClick = requestQuit,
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
                            text = stringResource(Res.string.sn_privacy),
                            onClick = {
                                desktopScope.launch {
                                    ToolSheets.show(
                                        org.jetbrains.compose.resources.getString(Res.string.sn_privacy),
                                        listOf(org.jetbrains.compose.resources.getString(Res.string.close)),
                                    ) { ToolNote(stringResource(Res.string.sn_privacy_note)) }
                                }
                            },
                        )
                    }
                }
            }
            LaunchedEffect(window, resolvedDark, glassMode, chromeTint, searchLabel, downloadsLabel, inboxLabel) {
                val dark = resolvedDark ?: return@LaunchedEffect
                if (DesktopOs.isWindows) {
                    applyWindowsImmersiveDarkMode(window, dark, glassMode == GlassMode.FULL)
                    DesktopGlass.install(
                        window, dark, glassMode, chromeTint,
                        listOf(
                            searchLabel to { deepLinkUri = "githubstore://search" },
                            downloadsLabel to commands.tools.getValue(Res.string.zentra_queue_title),
                            inboxLabel to openInbox,
                        ),
                    )
                }
                applyMacosWindowAppearance(window, dark)
            }
            LaunchedEffect(owner, unread, inboxLabel) {
                if (DesktopOs.isWindows) DesktopGlass.updateInbox(owner, inboxLabel, unread)
            }
            CompositionLocalProvider(
                LocalGlassMode provides glassMode,
                zed.rainxch.core.presentation.components.surfaces.LocalDesktopAppearance provides
                    appearance.takeIf { DesktopOs.isWindows || DesktopOs.isMac },
                LocalGlassWallpaper provides wallpaper,
                zed.rainxch.core.presentation.components.surfaces.LocalDesktopCommands provides commands.takeIf { DesktopOs.isWindows },
            ) {
                App(
                    deepLinkUri = deepLinkUri,
                    onDeepLinkConsumed = { deepLinkUri = null },
                    onResolvedDarkTheme = { resolvedDark = it },
                    onChromeTint = { chromeTint = it },
                    desktopOverlay = {
                        if (DesktopOs.isWindows && windowState.placement == androidx.compose.ui.window.WindowPlacement.Floating) {
                            zed.rainxch.core.presentation.utils.BottomResizeHandles(
                                bounds = { owner.bounds },
                                minimum = { owner.minimumSize },
                                resize = { next ->
                                    if (owner.isShowing && owner.extendedState == javax.swing.JFrame.NORMAL &&
                                        owner.isResizable && owner.bounds != next
                                    ) {
                                        owner.bounds = next
                                    }
                                },
                            )
                        }
                        ToolSheets.Host()
                        if (DesktopOs.isWindows && !ToolSheets.busy) DesktopInbox.Toast(openInbox)
                    },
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

internal fun detectAgentTools(path: String = System.getenv("PATH").orEmpty()): List<zed.rainxch.core.presentation.components.surfaces.AgentLauncher> {
    val dirs = path.split(java.io.File.pathSeparator).map { java.io.File(it.trim('"')) }.filter { it.isAbsolute }
    return listOf("codex", "claude", "opencode", "openclaw").mapNotNull { name ->
        val executable = dirs.asSequence().map { it.resolve("$name.exe") }.firstOrNull { it.isFile } ?: return@mapNotNull null
        zed.rainxch.core.presentation.components.surfaces.AgentLauncher(name, executable.absolutePath) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val process = ProcessBuilder(executable.absolutePath, "--version")
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start()
                    try {
                        process.outputStream.close()
                        process.waitFor(6, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() == 0
                    } finally {
                        if (process.isAlive) process.destroyForcibly()
                    }
                }.getOrDefault(false)
            }
        }
    }
}
