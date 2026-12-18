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
import androidx.navigation.compose.rememberNavController
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.navigation.GitHubUrlPolicy
import com.sayanthrock.githubrock.core.navigation.NativeProfileDestination
import com.sayanthrock.githubrock.core.navigation.NativeProfileSection
import com.sayanthrock.githubrock.data.auth.FirebaseGitHubAuthClient
import com.sayanthrock.githubrock.data.auth.findActivity
import com.sayanthrock.githubrock.ui.components.LocalOpenGitHubProfile
import com.sayanthrock.githubrock.ui.navigation.MainNavigationV2
import com.sayanthrock.githubrock.ui.navigation.RockNavigationChrome
import com.sayanthrock.githubrock.ui.navigation.navigationDestinationsFor
import com.sayanthrock.githubrock.ui.layout.contentMaxWidthDp
import com.sayanthrock.githubrock.ui.layout.curvedEdgeGuardDp
import com.sayanthrock.githubrock.ui.motion.ProvideRockMotion
import com.sayanthrock.githubrock.ui.motion.rememberRockMotionConfig
import com.sayanthrock.githubrock.ui.screens.AppearanceViewModel
import com.sayanthrock.githubrock.ui.screens.LoginScreenV2
import com.sayanthrock.githubrock.ui.screens.PremiumSetupScreen
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.ui.theme.ProvideLoadingLocation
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
    val setupComplete by setupViewModel.setupComplete.collectAsStateWithLifecycle()
    val pendingAppUpdateCount by pendingUpdatesBadgeViewModel.pendingBadgeCount.collectAsStateWithLifecycle()
    val activeDownloadCount by pendingUpdatesBadgeViewModel.activeDownloadCount.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motionConfig = rememberRockMotionConfig(
        reduceMotion = appearanceState.reduceMotion,
        style = appearanceState.animationStyle,
        speed = appearanceState.animationSpeed,
    )
    if (!setupComplete) {
        val setupIsTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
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
        return
    }
    val verificationUri = state.auth.code?.verificationUri
    val authorizationUrl = state.auth.authorizationUrl
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val navigationContentBottomPadding = if (isTv) 0.dp else navigationContentInset(appearanceState.navigationBarStyle, navigationBarPadding)
    val navigationDestinations = remember(appearanceState.navigationItems) { navigationDestinationsFor(appearanceState.navigationItems) }
    // Browser authorization is user-initiated. Do not launch an external browser merely
    // because the backend returned an authorization URL; this keeps login inside the app
    // until the user explicitly chooses "Open GitHub authorization".
    LaunchedEffect(Unit) { AccountContextRefreshBus.events.collect { viewModel.refresh() } }
    LaunchedEffect(Unit) { AccountContextRefreshBus.guestEvents.collect { viewModel.switchToGuest() } }
    LaunchedEffect(Unit) { AccountContextRefreshBus.connectedEvents.collect { viewModel.activateSavedAccount() } }
    LaunchedEffect(Unit) { AccountContextRefreshBus.gitLabLoginEvents.collect { viewModel.startGitLabLogin() } }
    LaunchedEffect(Unit) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        FirebaseGitHubAuthClient.consumePendingResult(
            activity = activity,
            onSuccess = viewModel::completeFirebaseGitHubSignIn,
            onError = viewModel::failFirebaseGitHubSignIn
        )
    }
    val gitLabAuthorizationUrl = state.auth.gitLabAuthorizationUrl
    LaunchedEffect(gitLabAuthorizationUrl) {
        // GitLab login opens the browser authorization page directly.
        if (gitLabAuthorizationUrl != null) {
            val opened = GitHubExternalLinkLauncher.openGitLabOAuthUrl(context, gitLabAuthorizationUrl)
            if (!opened) snackbar.showSnackbar("Unable to open GitLab authorization in a browser.", actionLabel = "Retry").let { result ->
                if (result == SnackbarResult.ActionPerformed) {
                    GitHubExternalLinkLauncher.openGitLabOAuthUrl(context, gitLabAuthorizationUrl)
                }
            }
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
            val result = snackbar.showSnackbar(
                if (isAuthenticationUrl) "Unable to open GitHub authentication in a browser tab." else "Unable to open GitHub.",
                actionLabel = "Retry"
            )
            if (result == SnackbarResult.ActionPerformed) {
                if (isAuthenticationUrl) {
                    if (isBackendOAuth) GitHubExternalLinkLauncher.openOAuthUrl(context, url, backendEndpoint)
                    else GitHubExternalLinkLauncher.openAuthenticationUrl(context, url)
                } else GitHubExternalLinkLauncher.open(context, url)
            }
        }
    } }
    val openNativeProfile = remember(navController) { { login: String -> navController.navigate(NativeProfileDestination(login, NativeProfileSection.Repositories).route) { launchSingleTop = true } } }
    val currentRoute by navController.currentBackStackEntryAsState()
    LaunchedEffect(currentRoute?.destination?.route) {
        // Returning from Notifications (mark read / mark all read) refreshes the badge.
        if (currentRoute?.destination?.route in setOf("home", "profile", "settings")) {
            viewModel.refreshUnreadNotificationCount()
        }
    }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.dismissMessage() } }
    // Safe-drawing insets cover status bar, display cutout and side gesture
    // areas; the extra guard keeps content off curved glass that reports no
    // inset. Background still fills the whole screen behind the padding.
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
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
                onGitLabLogin = viewModel::startGitLabLogin,
                onCancelGitLabLogin = viewModel::cancelGitLabLogin,
                onCancelBrowserLogin = viewModel::cancelBrowserLogin,
                onTokenLogin = viewModel::loginWithPersonalAccessToken,
                onOpenGitLabUrl = { url -> GitHubExternalLinkLauncher.openGitLabOAuthUrl(context, url) }
            )
            }
        } else {
            CompositionLocalProvider(LocalOpenGitHubProfile provides openNativeProfile) {
                Box(Modifier.fillMaxSize()) {
                    ProvideRockMotion(motionConfig) {
                        NavigationContent(navController = navController, bottomContentPadding = navigationContentBottomPadding) {
                            MainNavigationV2(navController, state, viewModel::searchRepositories, viewModel::loadMoreRepositories, viewModel::inspectProfile, viewModel::rememberRepository, openGitHubUrl, viewModel::refresh, viewModel::logout)
                        }
                        RockNavigationChrome(navController = navController, destinations = navigationDestinations, style = appearanceState.navigationBarStyle, animationStyle = appearanceState.animationStyle, reduceMotion = motionConfig.reduceMotion, profileBadgeCount = state.unreadNotificationCount, downloadsBadgeCount = pendingAppUpdateCount, activeDownloadCount = activeDownloadCount)
                    }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp)
                .padding(start = 16.dp, end = 16.dp, bottom = (if (state.mode == null) navigationBarPadding else navigationContentBottomPadding) + 12.dp)
        )
    }
}

/** Reserve the exact bottom footprint of the overlay navigation plus the system navigation inset. */
private fun navigationContentInset(
    @Suppress("UNUSED_PARAMETER") style: NavigationBarStyle,
    systemBottomInset: androidx.compose.ui.unit.Dp
): androidx.compose.ui.unit.Dp {
    // Keep content clear of the selected dock height plus its outer spacing.
    val chromeFootprint = when (style) {
        NavigationBarStyle.Premium, NavigationBarStyle.GlassDock,
        NavigationBarStyle.NeonGlow, NavigationBarStyle.PillLabel -> 88.dp
        NavigationBarStyle.Classic, NavigationBarStyle.GradientBar -> 84.dp
        NavigationBarStyle.DotIndicator -> 76.dp
        NavigationBarStyle.Signature -> 92.dp
        NavigationBarStyle.Compact, NavigationBarStyle.IconOnly -> 72.dp
    }
    return chromeFootprint + systemBottomInset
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
                .then(if (isTv) Modifier.padding(start = 220.dp, end = 40.dp, top = 24.dp) else Modifier)
        ) { content() }
    }
}
