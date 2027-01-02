package com.sayanthrock.githubrock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.net.Uri
import com.sayanthrock.githubrock.MainActivity
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.navigation.GitHubUrlPolicy
import com.sayanthrock.githubrock.core.navigation.NativeProfileDestination
import com.sayanthrock.githubrock.core.navigation.NativeProfileSection
import com.sayanthrock.githubrock.data.auth.FirebaseGitHubAuthClient
import com.sayanthrock.githubrock.data.auth.findActivity
import com.sayanthrock.githubrock.ui.components.LocalOpenGitHubProfile
import com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset
import com.sayanthrock.githubrock.ui.navigation.MainNavigationV2
import com.sayanthrock.githubrock.ui.navigation.RockNavigationChrome
import com.sayanthrock.githubrock.ui.navigation.navigationBarFootprint
import com.sayanthrock.githubrock.ui.navigation.navigationDestinationsFor
import com.sayanthrock.githubrock.ui.navigation.installNavigationDiagnostics
import com.sayanthrock.githubrock.ui.navigation.safeNavigate
import com.sayanthrock.githubrock.ui.layout.contentMaxWidthDp
import com.sayanthrock.githubrock.ui.layout.curvedEdgeGuardDp
import com.sayanthrock.githubrock.ui.motion.ProvideRockMotion
import com.sayanthrock.githubrock.ui.motion.rememberRockMotionConfig
import com.sayanthrock.githubrock.ui.screens.AppearanceViewModel
import com.sayanthrock.githubrock.ui.screens.LoginScreenV2
import com.sayanthrock.githubrock.ui.screens.PremiumSetupScreen
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.ui.theme.ProvideLoadingLocation
import kotlinx.coroutines.Job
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
    val appearanceLoaded = appearanceLoadedRaw
    val setupComplete by setupViewModel.setupComplete.collectAsStateWithLifecycle()
    val pendingAppUpdateCount by pendingUpdatesBadgeViewModel.pendingBadgeCount.collectAsStateWithLifecycle()
    val activeDownloadCount by pendingUpdatesBadgeViewModel.activeDownloadCount.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    // Simplest stable navigation (v0.3.6 crash revert): one standard
    // controller for the whole session. No account/generation keying, so
    // login/profile loading can never tear down and recreate the NavHost
    // under the user's tap.
    val navController = rememberNavController()
    LaunchedEffect(context) { installNavigationDiagnostics(context) }
    val scope = rememberCoroutineScope()
    val motionConfig = rememberRockMotionConfig(
        reduceMotion = appearanceState.reduceMotion,
        style = appearanceState.animationStyle,
        speed = appearanceState.animationSpeed,
    )
    val verificationUri = state.auth.code?.verificationUri
    LaunchedEffect(state.auth.code?.deviceCode) {
        if (state.auth.code != null) GitHubExternalLinkLauncher.prepareAuthentication(context)
    }
    val authorizationUrl = state.auth.authorizationUrl
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    // Reserve the full floating-bar footprint (search pill + bar + system
    // inset) below every screen at the root, so the last item/button of
    // any scrollable screen is fully visible above the bar instead of
    // hiding behind it. The bar container itself stays transparent.
    val navigationFontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val navigationContentBottomPadding = if (isTv) 0.dp else navigationBarFootprint(
        appearanceState.navigationBarStyle,
        navigationFontScale
    ) + navigationBarPadding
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
    // Returning from the GitHub Custom Tab does not always recreate the
    // activity, so the one-shot effect above can miss Firebase's pending
    // result and leave login stuck. Retry on every resume; the client
    // guards against duplicate delivery, so this is a no-op otherwise.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context, viewModel) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val activity = context.findActivity()
                if (activity != null) {
                    runCatching {
                        FirebaseGitHubAuthClient.consumePendingResult(
                            activity = activity,
                            onSuccess = viewModel::completeFirebaseGitHubSignIn,
                            onError = viewModel::failFirebaseGitHubSignIn
                        )
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
    // No launchSingleTop: navigating to the same destination pattern with
    // a different login must stack the new profile, not reuse the current
    // one (that made follower rows look dead).
    val openNativeProfile = remember(navController) { { login: String -> if (login.isNotBlank()) navController.safeNavigate(NativeProfileDestination(login, NativeProfileSection.Repositories).route) { }; Unit } }
    val currentRoute by navController.currentBackStackEntryAsState()
    // Tapped system notification / deep link: navigate to the exact item
    // even when the app was already running. Wait until signed in and the
    // NavHost exists; the flow replays the link when those become ready.
    LaunchedEffect(navController, state.mode, appearanceLoaded) {
        if (state.mode == null || !appearanceLoaded) return@LaunchedEffect
        MainActivity.pendingDeepLink.collect { link ->
            if (link.isNullOrBlank()) return@collect
            val route = deepLinkRoute(link)
            if (route != null) {
                val current = navController.currentBackStackEntry
                val pattern = current?.destination?.route
                val concrete = pattern?.split('/')?.joinToString("/") { segment ->
                    if (segment.startsWith("{") && segment.endsWith("}")) {
                        current.arguments?.getString(
                            segment.removeSurrounding("{", "}")
                        ).orEmpty()
                    } else segment
                }
                if (concrete != route) {
                    // Stack the exact target even if the same destination
                    // pattern is already open with different arguments.
                    navController.safeNavigate(route) { }
                }
            }
            MainActivity.pendingDeepLink.value = null
        }
    }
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
            CompositionLocalProvider(LocalOpenGitHubProfile provides openNativeProfile) {
                // While the user is scrolling, only the navigation bar
                // stays on screen: the search row collapses into it.
                // When scrolling stops (idle for a short moment, which
                // includes reaching the top), the search row returns.
                val navCompactState = remember { mutableStateOf(false) }
                val navScrollScope = rememberCoroutineScope()
                val navIdleJob = remember { mutableStateOf<Job?>(null) }
                val navScrollConnection = remember {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (kotlin.math.abs(available.y) > 2f) {
                                navCompactState.value = true
                                navIdleJob.value?.cancel()
                                navIdleJob.value = navScrollScope.launch {
                                    delay(400)
                                    navCompactState.value = false
                                }
                            }
                            return Offset.Zero
                        }
                    }
                }
                Box(Modifier.fillMaxSize().nestedScroll(navScrollConnection)) {
                    ProvideRockMotion(motionConfig) {
                        com.sayanthrock.githubrock.ui.motion.ProvideTiltSpecular(
                            enabled = !motionConfig.reduceMotion && !motionConfig.lowPerformance
                        ) {
                        com.sayanthrock.githubrock.ui.motion.ProvideLiveIsland {
                        CompositionLocalProvider(LocalNavigationBottomInset provides navigationContentBottomPadding) {
                            if (!appearanceLoaded) {
                                // Brief gate so the NavHost start tab is the stored
                                // start-tab preference, not the Home default (#1048).
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            // Let content fill the full screen behind the transparent floating bar;
                            // scrollable screens add LocalNavigationBottomInset to their contentPadding.
                            } else NavigationContent(navController = navController, bottomContentPadding = 0.dp) {
                                // Freeze the start tab once appearance first
                                // loads: changing NavHost startDestination
                                // later (timeout -> stored value) resets the
                                // graph under the user.
                                MainNavigationV2(navController, state, viewModel::searchRepositories, viewModel::loadMoreRepositories, viewModel::inspectProfile, viewModel::rememberRepository, openGitHubUrl, viewModel::refresh, viewModel::logout, startDestination = appearanceState.startTab, onReauthorizeNotifications = viewModel::startDeviceCodeLogin)
                            }
                            if (appearanceLoaded) RockNavigationChrome(modifier = Modifier.align(Alignment.BottomCenter), navController = navController, destinations = navigationDestinations, style = appearanceState.navigationBarStyle, animationStyle = appearanceState.animationStyle, reduceMotion = motionConfig.reduceMotion, animationSpeed = motionConfig.speed, lowPerformance = motionConfig.lowPerformance, profileBadgeCount = state.unreadNotificationCount, downloadsBadgeCount = pendingAppUpdateCount, activeDownloadCount = activeDownloadCount, compactOnScroll = navCompactState.value)
                        }
                        }
                        }
                    }
                }
            }
        }
        // Re-authorization while already signed in (for example the
        // notifications classic-OAuth fix): the device code must be visible
        // here, not only on the signed-out login screen.
        val reauthCode = state.auth.code
        if (state.mode != null && reauthCode != null) {
            AlertDialog(
                onDismissRequest = viewModel::cancelBrowserLogin,
                title = { Text("Sign in again") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Enter this one-time code on GitHub to finish signing in again. Your saved account stays; only its access is refreshed.")
                        Text(reauthCode.userCode, style = MaterialTheme.typography.headlineMedium)
                        state.auth.status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        state.auth.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        GitHubExternalLinkLauncher.openAuthenticationUrl(context, reauthCode.directVerificationUri)
                    }) { Text("Open GitHub") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = viewModel::checkLoginStatus) { Text("I entered the code") }
                        TextButton(onClick = viewModel::cancelBrowserLogin) { Text("Cancel") }
                    }
                }
            )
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

/** Maps a githubrock:// deep link to its in-app navigation route. */
private fun deepLinkRoute(link: String): String? {
    val uri = runCatching { Uri.parse(link) }.getOrNull() ?: return null
    if (!uri.scheme.equals("githubrock", true)) return null
    val segments = uri.pathSegments.filter { it.isNotBlank() }
        .map { Uri.encode(it) }
    return when (uri.host?.lowercase()) {
        "repo" -> if (segments.isEmpty()) null
            else "repo/" + segments.joinToString("/")
        "notifications" -> "notifications"
        "home", "explore", "repositories", "builds", "downloads",
        "settings", "more-options" -> uri.host?.lowercase()
        "profile" -> if (segments.size >= 2) {
            "native-profile/" + segments.joinToString("/")
        } else "profile"
        "build" -> if (segments.isEmpty()) null
            else "build/" + segments.joinToString("/")
        "custom-properties" -> "custom-properties"
        "translator" -> "translator-settings"
        else -> null
    }
}
