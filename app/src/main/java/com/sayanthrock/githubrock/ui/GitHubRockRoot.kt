package com.sayanthrock.githubrock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.navigation.GitHubUrlPolicy
import com.sayanthrock.githubrock.core.navigation.NativeProfileDestination
import com.sayanthrock.githubrock.core.navigation.NativeProfileSection
import com.sayanthrock.githubrock.data.auth.FirebaseGitHubAuthClient
import com.sayanthrock.githubrock.data.auth.findActivity
import com.sayanthrock.githubrock.ui.components.LocalOpenGitHubProfile
import com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset
import com.sayanthrock.githubrock.ui.navigation.MainNavigationV2
import com.sayanthrock.githubrock.ui.navigation.MultitaskBar
import com.sayanthrock.githubrock.ui.navigation.RockNavigationChrome
import com.sayanthrock.githubrock.ui.navigation.navigationBarFootprint
import com.sayanthrock.githubrock.ui.navigation.navigationDestinationsFor
import com.sayanthrock.githubrock.ui.navigation.navigateToTopLevel
import com.sayanthrock.githubrock.ui.navigation.clearNavigationSelfHeal
import com.sayanthrock.githubrock.ui.navigation.installNavigationSelfHeal
import com.sayanthrock.githubrock.ui.navigation.safeNavigate
import com.sayanthrock.githubrock.ui.navigation.swipeDestination
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import com.sayanthrock.githubrock.ui.layout.contentMaxWidthDp
import com.sayanthrock.githubrock.ui.layout.curvedEdgeGuardDp
import com.sayanthrock.githubrock.ui.motion.ProvideRockMotion
import com.sayanthrock.githubrock.ui.motion.rememberRockMotionConfig
import com.sayanthrock.githubrock.ui.screens.AppearanceViewModel
import com.sayanthrock.githubrock.ui.screens.LoginScreenV2
import com.sayanthrock.githubrock.ui.screens.PremiumSetupScreen
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.ui.theme.ProvideLoadingLocation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GitHubRockRoot(
    viewModel: MainViewModel = hiltViewModel(),
    appearanceViewModel: AppearanceViewModel = hiltViewModel(),
    setupViewModel: GitHubRockSetupViewModel = hiltViewModel(),
    pendingUpdatesBadgeViewModel: com.sayanthrock.githubrock.ui.screens.PendingUpdatesBadgeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val appearanceState by appearanceViewModel.state.collectAsStateWithLifecycle()
    val appearanceLoadedRaw by appearanceViewModel.appearanceLoaded.collectAsStateWithLifecycle()
    // Never gate the whole app on the settings store forever: if it does
    // not emit promptly (corrupt/slow DataStore on a real phone), show the
    // app with default appearance instead of an endless spinner with no
    // navigation bar. The stored values still apply when they arrive.
    var appearanceTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(1_500); appearanceTimedOut = true }
    val appearanceLoaded = appearanceLoadedRaw || appearanceTimedOut
    val setupComplete by setupViewModel.setupComplete.collectAsStateWithLifecycle()
    val pendingAppUpdateCount by pendingUpdatesBadgeViewModel.pendingBadgeCount.collectAsStateWithLifecycle()
    val activeDownloadCount by pendingUpdatesBadgeViewModel.activeDownloadCount.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    // Self-heal generation: bumped when safeNavigate cannot move even with
    // its plain fallback, recreating the NavHost from Home.
    val navGenerationState = remember { mutableIntStateOf(0) }
    val navGeneration = navGenerationState.intValue
    val recreateNavHost: () -> Unit = remember { { navGenerationState.intValue++ } }
    DisposableEffect(recreateNavHost) {
        installNavigationSelfHeal(context, recreateNavHost)
        onDispose { clearNavigationSelfHeal(recreateNavHost) }
    }
    // Post-login navigation is keyed by mode/account, so a previous
    // account's (or guest's) back stack can never leak into this session.
    val navAccountKey = if (state.mode == null) "signed-out"
        else "${state.mode}:${state.profile?.login?.lowercase() ?: "pending"}"
    // Deliberately NOT the saveable remember-nav-controller: that restores the saved
    // back stack across process death / app upgrades, and a poisoned
    // restored stack from an older build left repo/nav/top buttons dead
    // or crashing after login. A plain remember() controller always
    // starts fresh at the start destination; nothing is restored.
    val navController = remember(navGeneration, navAccountKey) {
        NavHostController(context).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            navigatorProvider.addNavigator(DialogNavigator())
        }
    }
    val frozenStartTab = remember(appearanceLoaded) { appearanceState.startTab }
    val scope = rememberCoroutineScope()
    val motionConfig = rememberRockMotionConfig(
        reduceMotion = appearanceState.reduceMotion,
        style = appearanceState.animationStyle,
        speed = appearanceState.animationSpeed,
    )
    val verificationUri = state.auth.code?.verificationUri
    val authorizationUrl = state.auth.authorizationUrl
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    // Content fills the whole screen and scrolls under the transparent
    // floating bar; scrollable screens reserve this inset at their end via
    // StandardScreenPadding so the last item can still scroll clear.
    val navigationContentBottomPadding = if (isTv) 0.dp else navigationBarFootprint(appearanceState.navigationBarStyle) + navigationBarPadding
    val navigationDestinations = remember(appearanceState.navigationItems) { navigationDestinationsFor(appearanceState.navigationItems) }
    // Browser authorization is user-initiated. Do not launch an external browser merely
    // because the backend returned an authorization URL; this keeps login inside the app
    // until the user explicitly chooses "Open GitHub authorization".
    LaunchedEffect(Unit) { try { AccountContextRefreshBus.events.collect { runCatching { viewModel.refresh() } } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { } }
    LaunchedEffect(Unit) { try { AccountContextRefreshBus.guestEvents.collect { runCatching { viewModel.switchToGuest() } } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { } }
    LaunchedEffect(Unit) { try { AccountContextRefreshBus.connectedEvents.collect { runCatching { viewModel.activateSavedAccount() } } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { } }
    LaunchedEffect(Unit) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        runCatching {
            FirebaseGitHubAuthClient.consumePendingResult(
                activity = activity,
                onSuccess = viewModel::completeFirebaseGitHubSignIn,
                onError = viewModel::failFirebaseGitHubSignIn
            )
        }
    }
    val openGitHubUrl = remember(context, snackbar, scope, verificationUri, viewModel.configuredBackendEndpoint) { { url: String ->
        val backendEndpoint = viewModel.configuredBackendEndpoint
        val isBackendOAuth = GitHubUrlPolicy.isBackendOAuthStartUrl(url, backendEndpoint)
        val isAuthenticationUrl = url == verificationUri || GitHubUrlPolicy.isGitHubDeviceVerificationUrl(url) || isBackendOAuth
        val opened = if (isAuthenticationUrl) {
            if (isBackendOAuth) GitHubExternalLinkLauncher.openOAuthUrl(context, url, backendEndpoint)
            else GitHubExternalLinkLauncher.openAuthenticationUrl(context, url)
        } else {
            GitHubExternalLinkLauncher.open(context, url)
        }
        if (!opened) scope.launch {
            val result = try { snackbar.showSnackbar(
                if (isAuthenticationUrl) "Unable to open GitHub authentication in a browser tab." else "Unable to open GitHub.",
                actionLabel = "Retry"
            ) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { SnackbarResult.Dismissed }
            if (result == SnackbarResult.ActionPerformed) {
                if (isAuthenticationUrl) {
                    if (isBackendOAuth) GitHubExternalLinkLauncher.openOAuthUrl(context, url, backendEndpoint)
                    else GitHubExternalLinkLauncher.openAuthenticationUrl(context, url)
                } else GitHubExternalLinkLauncher.open(context, url)
            }
        }
    } }
    val openNativeProfile = remember(navController) { { login: String -> if (login.isNotBlank()) navController.safeNavigate(NativeProfileDestination(login, NativeProfileSection.Repositories).route) { launchSingleTop = true }; Unit } }
    val currentRoute by navController.currentBackStackEntryAsState()
    LaunchedEffect(currentRoute?.destination?.route) {
        // Returning from Notifications (mark read / mark all read) refreshes the badge.
        if (currentRoute?.destination?.route in setOf("home", "profile", "settings")) {
            viewModel.refreshUnreadNotificationCount()
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            try { snackbar.showSnackbar(it) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
            runCatching { viewModel.dismissMessage() }
        }
    }
    // Every hook above runs unconditionally, before this early return:
    // setup and main are separate keyed subtrees, so finishing setup or
    // signing in never changes hook order in this composition.
    if (!setupComplete) {
        key("setup") {
        val setupIsTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
        Box(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = curvedEdgeGuardDp(LocalConfiguration.current.screenWidthDp, setupIsTv).dp)
        ) {
        ProvideLoadingLocation(LoadingLocation.Setup) {
        PremiumSetupScreen(
            appearance = appearanceState,
            onThemeMode = appearanceViewModel::setThemeMode,
            onThemeStyle = appearanceViewModel::setThemeStyle,
            onTrueBlack = appearanceViewModel::setTrueBlack,
            onSetupComplete = setupViewModel::completeSetup,
            auth = state.auth,
            connected = state.mode == AppMode.Connected,
            profileLogin = state.profile?.login,
            loginConfigured = viewModel.loginConfigured,
            authLoading = state.isLoading,
            onConnectGitHub = viewModel::startDeviceCodeLogin,
            onCancelConnect = viewModel::cancelBrowserLogin,
            onCheckAuthorization = viewModel::checkLoginStatus,
            onOpenGitHubUrl = { url -> GitHubExternalLinkLauncher.openAuthenticationUrl(context, url) },
            onSurfaceStyle = appearanceViewModel::setSurfaceStyle,
            onNavigationStyle = appearanceViewModel::setNavigationBarStyle
        )
        }
        }
        }
        return
    }
    // Safe-drawing insets cover status bar, display cutout and side gesture
    // areas; the extra guard keeps content off curved glass that reports no
    // inset. Background still fills the whole screen behind the padding.
    Box(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = curvedEdgeGuardDp(LocalConfiguration.current.screenWidthDp, isTv).dp)
    ) {
        if (state.mode == null) {
            ProvideLoadingLocation(LoadingLocation.Login) {
            LoginScreenV2(
                configured = viewModel.loginConfigured,
                loading = state.isLoading,
                auth = state.auth,
                onLogin = viewModel::startLogin,
                onDeviceCodeLogin = viewModel::startDeviceCodeLogin,
                onOpenGitHubUrl = openGitHubUrl,
                onCheckAuthorization = viewModel::checkLoginStatus,
                onGuest = viewModel::continueAsGuest,
                onBrowserLogin = {
                    if (viewModel.backendWebOAuthConfigured) {
                        viewModel.startBrowserLogin()
                    } else if (viewModel.firebaseGitHubConfigured) {
                        val activity = context.findActivity()
                        if (activity == null) {
                            viewModel.failFirebaseGitHubSignIn("Unable to open GitHub browser sign-in from this screen.")
                        } else {
                            viewModel.startFirebaseGitHubSignIn()
                            FirebaseGitHubAuthClient.startSignIn(
                                activity = activity,
                                onSuccess = viewModel::completeFirebaseGitHubSignIn,
                                onError = viewModel::failFirebaseGitHubSignIn
                            )
                        }
                    } else {
                        viewModel.startDeviceCodeLogin()
                    }
                },
                browserLoginConfigured = viewModel.browserLoginConfigured,
                onCancelBrowserLogin = viewModel::cancelBrowserLogin,
                onTokenLogin = viewModel::loginWithPersonalAccessToken
            )
            }
        } else {
            key("main", navAccountKey, navGeneration) {
            CompositionLocalProvider(LocalOpenGitHubProfile provides openNativeProfile) {
                Box(Modifier.fillMaxSize()) {
                    ProvideRockMotion(motionConfig) {
                        CompositionLocalProvider(LocalNavigationBottomInset provides navigationContentBottomPadding) {
                            if (!appearanceLoaded) {
                                // Brief gate so the NavHost start tab is the stored
                                // start-tab preference, not the Home default (#1048).
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else NavigationContent(navController = navController, bottomContentPadding = 0.dp) {
                                // Freeze the start tab once appearance first
                                // loads: changing NavHost startDestination
                                // later (timeout -> stored value) resets the
                                // graph under the user.
                                MainNavigationV2(navController, state, viewModel::searchRepositories, viewModel::loadMoreRepositories, viewModel::inspectProfile, viewModel::rememberRepository, openGitHubUrl, viewModel::refresh, viewModel::logout, startDestination = if (navGeneration > 0) com.sayanthrock.githubrock.ui.navigation.TopDestinationV2.Home.route else frozenStartTab)
                            }
                            if (appearanceLoaded && !isTv) MultitaskBar(navController, Modifier.align(Alignment.BottomCenter).padding(bottom = navigationContentBottomPadding + 8.dp))
                            if (appearanceLoaded) RockNavigationChrome(modifier = Modifier.align(Alignment.BottomCenter), navController = navController, destinations = navigationDestinations, style = appearanceState.navigationBarStyle, animationStyle = appearanceState.animationStyle, reduceMotion = motionConfig.reduceMotion, animationSpeed = motionConfig.speed, lowPerformance = motionConfig.lowPerformance, profileBadgeCount = state.unreadNotificationCount, downloadsBadgeCount = pendingAppUpdateCount, activeDownloadCount = activeDownloadCount)
                        }
                    }
                    // Side-swipe lives on narrow middle edge strips only —
                    // never a whole-screen pointerInput over the content,
                    // top buttons or bottom chrome.
                    if (appearanceLoaded && !isTv) {
                        Box(
                            Modifier.align(Alignment.CenterStart).width(20.dp).fillMaxHeight(0.55f)
                                .sideSwipeNavigation(navigationDestinations, currentRoute?.destination?.route, true) { destination -> navigateToTopLevel(navController, destination) }
                        )
                        Box(
                            Modifier.align(Alignment.CenterEnd).width(20.dp).fillMaxHeight(0.55f)
                                .sideSwipeNavigation(navigationDestinations, currentRoute?.destination?.route, true) { destination -> navigateToTopLevel(navController, destination) }
                        )
                    }
                }
            }
            }
        }
        if (snackbar.currentSnackbarData != null) {
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp)
                    .padding(start = 16.dp, end = 16.dp, bottom = (if (state.mode == null) navigationBarPadding else navigationContentBottomPadding) + 12.dp)
            )
        }
    }
}

@Composable
private fun NavigationContent(navController: androidx.navigation.NavHostController, bottomContentPadding: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val isTv = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .widthIn(max = contentMaxWidthDp(configuration.screenWidthDp, isTv).dp)
                .fillMaxSize()
                .padding(bottom = bottomContentPadding)
                .consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .then(if (isTv) Modifier.padding(start = 220.dp, end = 40.dp, top = 24.dp) else Modifier)
        ) { content() }
    }
}

/**
 * Side-sliding between main tabs: a horizontal swipe that starts at either
 * screen edge moves to the next/previous bottom-bar destination. It only
 * observes touches in the initial pass and fires after a clear horizontal
 * distance, so vertical scrolling, horizontal lists, sliders and the README
 * screenshot pager keep working everywhere else.
 */
@Composable
private fun Modifier.sideSwipeNavigation(
    destinations: List<com.sayanthrock.githubrock.ui.navigation.TopDestinationV2>,
    currentRoute: String?,
    enabled: Boolean,
    onDestination: (com.sayanthrock.githubrock.ui.navigation.TopDestinationV2) -> Unit
): Modifier {
    // Stable modifier identity: this used to return `this` when disabled and
    // key pointerInput on (destinations, currentRoute), so the gesture
    // detector was torn down and recreated on every navigation and whenever
    // appearance finished loading - cancelling in-flight touches and
    // changing the modifier chain under the whole screen. Now the detector
    // is installed once and reads the latest values via rememberUpdatedState.
    val destinationsNow by rememberUpdatedState(destinations)
    val currentRouteNow by rememberUpdatedState(currentRoute)
    val enabledNow by rememberUpdatedState(enabled)
    val onDestinationNow by rememberUpdatedState(onDestination)
    return pointerInput(Unit) {
        val edgePx = 32.dp.toPx()
        val thresholdPx = 72.dp.toPx()
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(PointerEventPass.Initial).changes
                    .firstOrNull { it.changedToDown() } ?: continue
                if (!enabledNow || destinationsNow.size < 2) continue
                val fromEdge = down.position.x <= edgePx || down.position.x >= size.width - edgePx
                var last = down.position
                var totalX = 0f
                var totalY = 0f
                var fired = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    totalX += change.position.x - last.x
                    totalY += change.position.y - last.y
                    last = change.position
                    if (fromEdge && !fired && abs(totalX) > thresholdPx &&
                        abs(totalX) > abs(totalY) * 1.5f
                    ) {
                        fired = true
                        // Guarded: a swipe racing a tap/navigation must
                        // never close the app.
                        runCatching {
                            swipeDestination(currentRouteNow, destinationsNow, if (totalX < 0) -1 else 1)
                                ?.let(onDestinationNow)
                        }
                        change.consume()
                    }
                    if (!change.pressed) break
                }
            }
        }
    }
}
