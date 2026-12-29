package zed.rainxch.githubstore

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import zed.rainxch.core.presentation.components.surfaces.GlassMode
import zed.rainxch.core.presentation.components.surfaces.LocalGlassMode
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.starnexus
import zed.rainxch.githubstore.core.presentation.res.app_name
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.koin.compose.koinInject
import zed.rainxch.core.domain.getSystemLocaleTag
import zed.rainxch.core.domain.repository.TweaksRepository
import zed.rainxch.core.presentation.components.cards.LocalSummaryTranslator
import zed.rainxch.core.presentation.components.cards.SummaryTranslator
import zed.rainxch.core.presentation.components.cards.summaryLanguage
import zed.rainxch.details.domain.repository.TranslationRepository
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.setSingletonImageLoaderFactory
import coil3.request.ImageRequest
import coil3.svg.SvgDecoder
import kotlinx.coroutines.channels.Channel
import org.koin.compose.viewmodel.koinViewModel
import zed.rainxch.core.domain.model.appearance.AccentId
import zed.rainxch.core.domain.model.appearance.AppPersonality
import zed.rainxch.core.presentation.ProfileAvatarSpec
import zed.rainxch.core.presentation.personality.classic.systemWallpaperColorScheme
import zed.rainxch.core.presentation.personality.classicPersonality
import zed.rainxch.core.presentation.personality.mangaPersonality
import zed.rainxch.core.presentation.personality.toMangaAccent
import zed.rainxch.core.presentation.personality.toMangaPaper
import zed.rainxch.core.presentation.personality.utils.PersonalityTheme
import zed.rainxch.core.presentation.utils.ObserveTimeZoneChanges
import zed.rainxch.githubstore.app.components.RateLimitDialog
import zed.rainxch.githubstore.app.components.SessionExpiredDialog
import zed.rainxch.githubstore.app.navigation.AppNavigation
import zed.rainxch.githubstore.app.navigation.GithubStoreGraph
import zed.rainxch.githubstore.app.navigation.getCurrentScreen
import zed.rainxch.githubstore.app.whatsnew.WhatsNewSheet
import zed.rainxch.githubstore.utils.HandleDesktopToolbarDeeplinks
import zed.rainxch.githubstore.utils.HandleKeyboardEvents
import zed.rainxch.profile.presentation.whatsnew.WhatsNewViewModel

@Composable
internal fun NexusStartup(mode: GlassMode, dark: Boolean) {
    val progress = remember(mode) { androidx.compose.animation.core.Animatable(if (mode == GlassMode.FULL) 0f else 1f) }
    if (mode == GlassMode.FULL) {
        LaunchedEffect(progress) {
            progress.animateTo(1f, androidx.compose.animation.core.tween(620))
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().background(if (dark) Color(0xFF031712) else Color(0xFFF0FAF6)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (mode == GlassMode.FULL) {
            androidx.compose.foundation.Canvas(Modifier.size(480.dp, 200.dp)) {
                val p = progress.value
                val path = Path()
                for (side in listOf(-1f, 1f)) for (i in -14..14) {
                    val reach = center.x * side
                    val rise = center.y * (i / 15f)
                    path.moveTo(center.x + reach, center.y + rise)
                    path.cubicTo(
                        center.x + reach * .64f, center.y + rise,
                        center.x + reach * .48f, center.y + rise * (1f - p),
                        center.x + reach * .45f * (1f - p), center.y + rise * .32f * (1f - p),
                    )
                }
                drawPath(path, if (dark) Color(0x627AE6BC) else Color(0x5103755E),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(0.7.dp.toPx()))
            }
        }
        androidx.compose.foundation.Image(
            painterResource(Res.drawable.starnexus), stringResource(Res.string.app_name), Modifier.size(88.dp),
        )
    }
}

@Composable
fun App(
    deepLinkUri: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onResolvedDarkTheme: (Boolean) -> Unit = {},
    onChromeTint: (Int) -> Unit = {},
    desktopOverlay: @Composable () -> Unit = {},
    onContentPainted: () -> Unit = {},
) {
    val mainViewModel: MainViewModel = koinViewModel()
    val whatsNewViewModel: WhatsNewViewModel = koinViewModel()

    val mainState by mainViewModel.state.collectAsStateWithLifecycle()

    ObserveTimeZoneChanges()

    val navController = rememberNavController()

    val pendingDeepLinks = remember { Channel<String>(Channel.UNLIMITED) }
    LaunchedEffect(deepLinkUri) {
        deepLinkUri?.let { pendingDeepLinks.trySend(it) }
    }

    setSingletonImageLoaderFactory { context ->
        ImageLoader
            .Builder(context)
            .components { add(SvgDecoder.Factory()) }
            .build()
    }

    if (!mainState.isAppearanceLoaded) {
        NexusStartup(LocalGlassMode.current, isSystemInDarkTheme())
        return
    }

    LaunchedEffect(Unit) { onContentPainted() }

    val imageContext = LocalPlatformContext.current
    val avatarSizePx = with(LocalDensity.current) { ProfileAvatarSpec.Size.roundToPx() }
    LaunchedEffect(mainState.signedInAvatarUrl, avatarSizePx) {
        mainState.signedInAvatarUrl?.let { url ->
            runCatching {
                SingletonImageLoader.get(imageContext).enqueue(
                    ImageRequest
                        .Builder(imageContext)
                        .data(url)
                        .size(avatarSizePx)
                        .build(),
                )
            }
        }
    }

    val currentScreen = navController.currentBackStackEntryAsState().value.getCurrentScreen()

    HandleKeyboardEvents(navController)

    HandleDesktopToolbarDeeplinks(
        deepLinkUris = pendingDeepLinks,
        onDeepLinkConsumed = onDeepLinkConsumed,
        navController = navController,
    )

    val onAuthScreen = currentScreen is GithubStoreGraph.AuthenticationScreen
    LaunchedEffect(onAuthScreen, mainState.showRateLimitDialog) {
        if (onAuthScreen && mainState.showRateLimitDialog) {
            mainViewModel.onAction(MainAction.DismissRateLimitDialog)
        }
    }

    val resolvedDarkTheme = mainState.isDarkTheme ?: isSystemInDarkTheme()
    LaunchedEffect(resolvedDarkTheme) { onResolvedDarkTheme(resolvedDarkTheme) }

    val personality =
        when (mainState.personality) {
            AppPersonality.MANGA -> {
                mangaPersonality(
                    paper = mainState.mangaPaper.toMangaPaper(),
                    accent = mainState.accent.toMangaAccent(),
                )
            }

            AppPersonality.CLASSIC -> {
                val wallpaper = if (mainState.accent == AccentId.WALLPAPER) systemWallpaperColorScheme(resolvedDarkTheme) else null
                remember(resolvedDarkTheme, mainState.isAmoledTheme, mainState.accent, wallpaper) {
                    classicPersonality(
                        dark = resolvedDarkTheme,
                        amoled = mainState.isAmoledTheme,
                        accent = mainState.accent,
                        wallpaper = wallpaper,
                    )
                }
            }
        }

    val preferences = koinInject<TweaksRepository>()
    val repository = koinInject<TranslationRepository>()
    val summaries by remember(preferences) { preferences.translateSummaries() }.collectAsStateWithLifecycle(false)
    val provider by remember(preferences) { preferences.getTranslationProvider() }.collectAsStateWithLifecycle(null)
    val backups by remember(preferences) { preferences.translationBackups() }.collectAsStateWithLifecycle(null)
    val target = summaryLanguage(mainState.appLanguageTag ?: getSystemLocaleTag())
    val translator = remember(summaries, target, provider, backups, repository) {
        if (!summaries || provider == null || backups == null) null else SummaryTranslator(target, retryRequest = { text, language ->
            repository.translate(text, language, retry = true).translatedText
        }) { text, language ->
            repository.translate(text, language).translatedText
        }
    }
    CompositionLocalProvider(LocalSummaryTranslator provides translator) {
        PersonalityTheme(personality, languageTag = mainState.appLanguageTag) {
            val tint = personality.colors.primary.toArgb()
            LaunchedEffect(tint) { onChromeTint(tint) }
            CompositionLocalProvider(zed.rainxch.core.presentation.locals.LocalScrollbarEnabled provides mainState.isScrollbarEnabled) {
                desktopOverlay()
            }
            AppNavigation(
                navController = navController,
                isScrollbarEnabled = mainState.isScrollbarEnabled,
                contentWidth = mainState.contentWidth,
            )

            if (mainState.showRateLimitDialog && mainState.rateLimitInfo != null && !onAuthScreen) {
                RateLimitDialog(
                    rateLimitInfo = mainState.rateLimitInfo!!,
                    isAuthenticated = mainState.isLoggedIn,
                    onDismiss = {
                        mainViewModel.onAction(MainAction.DismissRateLimitDialog)
                    },
                    onSignIn = {
                        mainViewModel.onAction(MainAction.DismissRateLimitDialog)

                        navController.navigate(GithubStoreGraph.AuthenticationScreen)
                    },
                )
            }

            if (mainState.showSessionExpiredDialog) {
                SessionExpiredDialog(
                    onDismiss = {
                        mainViewModel.onAction(MainAction.DismissSessionExpiredDialog)
                    },
                    onSignIn = {
                        mainViewModel.onAction(MainAction.DismissSessionExpiredDialog)
                        navController.navigate(GithubStoreGraph.AuthenticationScreen)
                    },
                )
            }

            val pendingEntry by whatsNewViewModel.pendingEntry.collectAsStateWithLifecycle()

            pendingEntry?.let { entryToShow ->
                val onHomeScreen = currentScreen is GithubStoreGraph.ExploreScreen

                if (onHomeScreen && !mainState.showRateLimitDialog) {
                    val hasHistory by whatsNewViewModel.hasHistory.collectAsStateWithLifecycle()

                    WhatsNewSheet(
                        entry = entryToShow,
                        showHistoryAction = hasHistory,
                        onDismiss = { whatsNewViewModel.markSeen() },
                        onViewHistory = {
                            whatsNewViewModel.markSeen()
                            navController.navigate(GithubStoreGraph.WhatsNewHistoryScreen)
                        },
                    )
                }
            }
        }
    }
}
