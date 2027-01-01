package com.sayanthrock.githubrock.ui.navigation

import android.net.Uri
import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.sayanthrock.githubrock.core.navigation.NativeProfileDestination
import com.sayanthrock.githubrock.core.navigation.gitHubInAppRoute
import com.sayanthrock.githubrock.core.navigation.NativeProfileSection
import com.sayanthrock.githubrock.core.navigation.nativeProfileDestination
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.MainUiState
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotionConfig
import com.sayanthrock.githubrock.ui.screens.*
import com.sayanthrock.githubrock.feature.automatch.AutoMatchScreen
import com.sayanthrock.githubrock.feature.installer.AdvancedInstallerSettings
import androidx.compose.ui.Alignment
import androidx.activity.compose.LocalActivity
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.ui.theme.ProvideLoadingLocation

sealed class TopDestinationV2(
    val route: String,
    val label: String,
    val rockIcon: RockIcon,
    val accessibilityLabel: String = label
) {
    val icon: ImageVector get() = rockIcon.vector()
    val selectedIcon: ImageVector get() = rockIcon.vector(selected = true)
    data object Home : TopDestinationV2("home", "Home", RockIcon.Home)
    data object Explore : TopDestinationV2("explore", "Explore", RockIcon.Explore)
    data object Repositories : TopDestinationV2("repositories", "Repos", RockIcon.Repositories, "Repositories")
    data object Builds : TopDestinationV2("builds", "Builds", RockIcon.Builds)
    data object Downloads : TopDestinationV2("downloads", "Downloads", RockIcon.Downloads)
    data object Profile : TopDestinationV2("profile", "Profile", RockIcon.Profile)
    data object Options : TopDestinationV2("settings", "Settings", RockIcon.Settings)
}

private const val FEATURES_PREVIEW_ROUTE = "features-preview"
private const val SETTINGS_ROUTE = "settings"
private const val APP_CUSTOMIZATION_ROUTE = "app-customization"
private const val APP_CUSTOMIZATION_NAVIGATION_ROUTE = "app-customization/navigation"
private const val APP_INFORMATION_ROUTE = "app-information"
private const val ACCOUNT_SWITCHER_ROUTE = "accounts-organizations"
private const val NOTIFICATIONS_ROUTE = "notifications"
private const val MORE_OPTIONS_ROUTE = "more-options"
private const val BUILD_DETAILS_ROUTE = "build-details/{owner}/{repo}/{runId}"
private const val BUILD_JOB_DETAILS_ROUTE = "build-details/{owner}/{repo}/{runId}/job/{jobId}"
private const val BUILD_ARTIFACT_DETAILS_ROUTE = "build-details/{owner}/{repo}/{runId}/artifact/{artifactId}"
private const val BUILD_STATUS_ROUTE = "builds/status/{filter}"
private const val NATIVE_PROFILE_ROUTE = "native-profile/{login}/{section}"
private const val INSTALLABLE_APPS_ROUTE = "installable-apps"
private const val CURATED_COLLECTIONS_ROUTE = "curated-collections"
private const val REPOSITORY_COMPARE_ROUTE = "repository-compare"
private const val ACTIVITY_ROUTE = "activity"
private const val AUTO_MATCH_ROUTE = "auto-match"
private const val FORGE_CONNECTIONS_ROUTE = "forge-connections"
private const val DIAGNOSTICS_ROUTE = "diagnostics"
private const val ADVANCED_INSTALLER_ROUTE = "advanced-installer"
private const val CUSTOM_PROPERTIES_ROUTE = "custom-properties"
private const val TRANSLATOR_ROUTE = "translator-settings"
private const val MARKET_ROUTE = "market/{packageId}"
private const val UNIFIED_SEARCH_ROUTE = "search?query={query}"

/**
 * Bottom-bar destinations. Switching between them is a lateral move, so a quick
 * cross-fade reads better (and is cheaper) than a horizontal push animation.
 */
private val TOP_LEVEL_ROUTES: Set<String> = setOf(
    TopDestinationV2.Home.route,
    TopDestinationV2.Explore.route,
    TopDestinationV2.Repositories.route,
    TopDestinationV2.Builds.route,
    TopDestinationV2.Downloads.route,
    TopDestinationV2.Profile.route,
    TopDestinationV2.Options.route,
)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTopLevelSwap(): Boolean {
    val from = initialState.destination.route ?: return false
    val to = targetState.destination.route ?: return false
    return from in TOP_LEVEL_ROUTES && to in TOP_LEVEL_ROUTES
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.rockNavEnter(motion: RockMotionConfig): EnterTransition =
    if (!motion.enabled) {
        EnterTransition.None
    } else if (isTopLevelSwap()) {
        fadeIn(tween(motion.duration(RockMotion.Fast), easing = FastOutSlowInEasing))
    } else {
        fadeIn(tween(motion.duration(RockMotion.ScreenOpen), easing = FastOutSlowInEasing)) +
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(motion.duration(RockMotion.ScreenOpen), easing = FastOutSlowInEasing)
            )
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.rockNavExit(motion: RockMotionConfig): ExitTransition =
    if (!motion.enabled) {
        ExitTransition.None
    } else if (isTopLevelSwap()) {
        fadeOut(tween(motion.duration(RockMotion.Fast)))
    } else {
        fadeOut(tween(motion.duration(RockMotion.ScreenClose))) +
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                animationSpec = tween(motion.duration(RockMotion.ScreenClose))
            )
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.rockNavPopEnter(motion: RockMotionConfig): EnterTransition =
    if (!motion.enabled) {
        EnterTransition.None
    } else if (isTopLevelSwap()) {
        fadeIn(tween(motion.duration(RockMotion.Fast), easing = FastOutSlowInEasing))
    } else {
        fadeIn(tween(motion.duration(RockMotion.ScreenOpen), easing = FastOutSlowInEasing)) +
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(motion.duration(RockMotion.ScreenOpen), easing = FastOutSlowInEasing)
            )
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.rockNavPopExit(motion: RockMotionConfig): ExitTransition =
    if (!motion.enabled) {
        ExitTransition.None
    } else if (isTopLevelSwap()) {
        fadeOut(tween(motion.duration(RockMotion.Fast)))
    } else {
        fadeOut(tween(motion.duration(RockMotion.ScreenClose))) +
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                animationSpec = tween(motion.duration(RockMotion.ScreenClose))
            )
    }

@Composable
fun MainNavigationV2(
    navController: NavHostController,
    state: MainUiState,
    onSearch: (com.sayanthrock.githubrock.core.model.RepositorySearchOptions) -> Unit,
    onLoadMoreRepositories: () -> Unit = {},
    onInspectProfile: (String) -> Unit,
    onRememberRepository: (com.sayanthrock.githubrock.core.model.GitHubRepositoryModel) -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    startDestination: String = TopDestinationV2.Home.route,
    onReauthorizeNotifications: () -> Unit = {}
) {
    val recentViewModel: RecentRepositoriesViewModel = hiltViewModel()
    // Installable Apps / Curated Collections download+track actions; outcomes
    // are surfaced via the snackbar below, never dropped silently.
    val feedActions: FeedActionsViewModel = hiltViewModel()
    val feedMessage by feedActions.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedMessage) {
        feedMessage?.let {
            snackbarHostState.showSnackbar(it)
            feedActions.dismissMessage()
        }
    }
    val recentRepositories by recentViewModel.repositories.collectAsStateWithLifecycle()
    // Recomputed only when the underlying lists change; the previous O(n^2)
    // de-duplication ran on every recomposition of the whole navigation graph.
    val buildRepositories = remember(state.repositories, recentRepositories, state.profile?.login) {
        val login = state.profile?.login
        val byId = LinkedHashMap<Long, com.sayanthrock.githubrock.core.model.GitHubRepositoryModel>()
        recentRepositories.forEach { byId.putIfAbsent(it.id, it) }
        state.repositories.forEach { repo ->
            if (login != null && repo.owner.login.equals(login, ignoreCase = true)) byId.putIfAbsent(repo.id, repo)
        }
        byId.values.toList()
    }
    val currentOnRememberRepository by rememberUpdatedState(onRememberRepository)
    // Guard against double-taps pushing the same detail screen twice, while
    // still allowing a different repository/profile to stack normally so Back
    // returns to the previous one (launchSingleTop would reuse the old
    // back-stack entry and its ViewModel arguments).
    val openRepo: (com.sayanthrock.githubrock.core.model.GitHubRepositoryModel) -> Unit = remember(navController) { { repo ->
        val current = navController.currentBackStackEntry
        val alreadyOpen = current?.destination?.route == "repo/{owner}/{repo}" &&
            current.arguments?.getString("owner") == repo.owner.login &&
            current.arguments?.getString("repo") == repo.name
        if (!alreadyOpen && repo.owner.login.isNotBlank() && repo.name.isNotBlank()) {
            currentOnRememberRepository(repo)
            // Stack, never singleTop: a different repository opened from
            // a repository screen must replace the visible content.
            runCatching { navController.safeNavigate("repo/${Uri.encode(repo.owner.login)}/${Uri.encode(repo.name)}") { } }
        }
    } }
    val selectBuildRepository: (com.sayanthrock.githubrock.core.model.GitHubRepositoryModel) -> Unit = remember(navController) { { repo -> currentOnRememberRepository(repo) } }
    val openNativeProfile: (String, NativeProfileSection) -> Unit = remember(navController) { { login, section ->
        val current = navController.currentBackStackEntry
        val alreadyOpen = current?.destination?.route == NATIVE_PROFILE_ROUTE &&
            current.arguments?.getString("login") == login &&
            current.arguments?.getString("section") == section.routeValue
        // Stack, never singleTop: tapping a follower while already on a
        // native-profile screen must open that follower's profile; singleTop
        // reused the current destination and the tap looked dead.
        if (!alreadyOpen && login.isNotBlank()) runCatching {
            navController.safeNavigate(NativeProfileDestination(login, section).route) { }
        }
    } }
    val openAccountProfile: (String) -> Unit = remember(openNativeProfile) { { login -> openNativeProfile(login, NativeProfileSection.Repositories) } }
    // Stay inside the application: a github.com link with a real native
    // screen opens that screen; only GitHub web-only pages (security,
    // billing, Codespaces, Copilot, Marketplace) leave for the website.
    val openGitHubUrlInApp: (String) -> Unit = remember(navController, onOpenGitHubUrl) { { url ->
        val route = gitHubInAppRoute(url)
        if (route == null || !navController.safeNavigate(route) { launchSingleTop = true }) {
            onOpenGitHubUrl(url)
        }
    } }
    // Top-level destinations swap laterally instead of stacking on top of the
    // current tab, so Back behaviour and the bottom bar stay consistent no
    // matter which button opened them.
    val openTopLevel: (String) -> Unit = remember(navController) { { route ->
        if (navController.currentBackStackEntry?.destination?.route != route) {
            // Main buttons (Explore, Downloads, Settings) must open a real
            // screen or stay put, never close the app on a stale route.
            // No saveState/restoreState (see RockNavigationChrome):
            // saved-state handling runs in composition, unguardable.
            // safeNavigate logs to Diagnostics, retries plain
            // launchSingleTop without popUpTo, then recreates the
            // NavHost generation — a main button is never silently dead.
            navController.safeNavigate(route) {
                popUpTo(navController.graph.startDestinationId)
                launchSingleTop = true
            }
        }
    } }
    val openSettings: () -> Unit = remember(openTopLevel) { { openTopLevel(SETTINGS_ROUTE) } }
    val openBuildDetails: (com.sayanthrock.githubrock.core.model.GitHubRepositoryModel, com.sayanthrock.githubrock.core.model.WorkflowRun) -> Unit =
        remember(navController) { { repo, run ->
            val current = navController.currentBackStackEntry
            val alreadyOpen = current?.destination?.route == BUILD_DETAILS_ROUTE &&
                current.arguments?.getString("owner") == repo.owner.login &&
                current.arguments?.getString("repo") == repo.name &&
                current.arguments?.getLong("runId") == run.id
            if (!alreadyOpen && repo.owner.login.isNotBlank() && repo.name.isNotBlank()) {
                runCatching { navController.safeNavigate("build-details/${Uri.encode(repo.owner.login)}/${Uri.encode(repo.name)}/${run.id}") }
            }
        } }

    val motion = LocalRockMotion.current
    val currentEntry by navController.currentBackStackEntryAsState()
    // Hooks above run unconditionally; only now may we bail out signed-out.
    val mode = state.mode ?: return
    Box(Modifier.fillMaxSize()) {
        ProvideLoadingLocation(loadingLocationForRoute(currentEntry?.destination?.route)) {
        NavHost(
            navController,
            startDestination.takeIf { it in TOP_LEVEL_ROUTES } ?: TopDestinationV2.Home.route,
            Modifier.fillMaxSize().widthIn(max = 1200.dp),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            composable(TopDestinationV2.Home.route, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://home" })) { HomeScreen(state.repositories, openRepo, state.profile?.login, state.isLoading, state.isRefreshing, onRefresh, publicRepositories = state.publicRepositories.ifEmpty { state.repositories }, organizationLogins = state.organizationLogins, onOpenExplore = { openTopLevel(TopDestinationV2.Explore.route) }, onOpenActivity = { navController.safeNavigate(ACTIVITY_ROUTE) { launchSingleTop = true } }) }
            composable(TopDestinationV2.Explore.route) { ExploreScreen(onOpenRepo = openRepo, onOpenProfile = { login -> openNativeProfile(login, NativeProfileSection.Repositories) }, onBack = navController::safeNavigateUp,
                onOpenInstallableApps = { navController.safeNavigate(INSTALLABLE_APPS_ROUTE) { launchSingleTop = true } },
                onOpenCollections = { navController.safeNavigate(CURATED_COLLECTIONS_ROUTE) { launchSingleTop = true } },
                onOpenCompare = { navController.safeNavigate(REPOSITORY_COMPARE_ROUTE) { launchSingleTop = true } },
                onOpenUnifiedSearch = { navController.safeNavigate("search") { launchSingleTop = true } }) }
            composable(
                UNIFIED_SEARCH_ROUTE,
                arguments = listOf(navArgument("query") { type = NavType.StringType; defaultValue = "" }),
                deepLinks = listOf(navDeepLink { uriPattern = "githubrock://search" })
            ) { entry ->
                UnifiedSearchScreen(
                    initialQuery = entry.arguments?.getString("query").orEmpty(),
                    onBack = navController::safeNavigateUp,
                    onOpenRepository = openRepo,
                    onOpenOwner = { login -> openNativeProfile(login, NativeProfileSection.Repositories) },
                    onOpenRepoSection = { owner, repo, section ->
                        navController.safeNavigate("repo/${Uri.encode(owner)}/${Uri.encode(repo)}/${Uri.encode(section)}") { launchSingleTop = true }
                    },
                    currentLogin = state.profile?.login
                )
            }
            composable(REPOSITORY_COMPARE_ROUTE) {
                RepositoryCompareScreen(
                    onBack = navController::safeNavigateUp,
                    onOpenRepo = openRepo,
                )
            }
            composable(ACTIVITY_ROUTE, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://activity" })) {
                ActivityScreen(onBack = navController::safeNavigateUp, onOpenRepo = openRepo)
            }
            composable(INSTALLABLE_APPS_ROUTE) {
                InstallableAppsScreen(onOpenRepo = openRepo, onDownload = feedActions::download,
                    onTrack = feedActions::track, onBack = navController::safeNavigateUp)
            }
            composable(CURATED_COLLECTIONS_ROUTE) {
                CuratedCollectionsScreen(onOpenRepo = openRepo, onDownload = feedActions::download,
                    onTrack = feedActions::track, onBack = navController::safeNavigateUp)
            }
            composable(AUTO_MATCH_ROUTE) { AutoMatchScreen(onBack = navController::safeNavigateUp) }
            composable(FORGE_CONNECTIONS_ROUTE) { ForgeConnectionsScreen(navController::safeNavigateUp) }
            composable(DIAGNOSTICS_ROUTE) { DiagnosticsScreen(navController::safeNavigateUp) }
            composable(ADVANCED_INSTALLER_ROUTE) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp + LocalNavigationBottomInset.current),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = navController::safeNavigateUp) {
                            Icon(RockIcon.Back.vector(), contentDescription = tr("Back"))
                        }
                        Text(tr("Installation"), style = MaterialTheme.typography.headlineSmall)
                    }
                    AdvancedInstallerSettings()
                }
            }
            composable(TopDestinationV2.Repositories.route, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://repositories" })) { RepositoriesScreen(state.repositories, state.isLoading, onSearch, mode == AppMode.Connected, openRepo, state.profile?.login, onLoadMore = onLoadMoreRepositories, loadingMore = state.loadingMoreRepositories, endReached = state.repositoriesEndReached) }
            composable(TopDestinationV2.Builds.route, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://builds" })) {
                BuildsScreen(mode, buildRepositories, state.workflowRuns, selectBuildRepository, onOpenRepository = openRepo,
                    onOpenRun = openBuildDetails)
            }
            composable(BUILD_STATUS_ROUTE, arguments = listOf(navArgument("filter") { type = NavType.StringType })) { e ->
                BuildStatusPage(mode, buildRepositories, state.workflowRuns, e.arguments?.getString("filter").orEmpty(), openRepo,
                    openBuildDetails, state.profile?.login)
            }
            composable(BUILD_DETAILS_ROUTE, arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("runId") { type = NavType.LongType })) { e ->
                val owner = e.arguments?.getString("owner").orEmpty(); val repo = e.arguments?.getString("repo").orEmpty(); val runId = e.arguments?.getLong("runId") ?: 0L
                val repository = buildRepositories.firstOrNull { it.owner.login.equals(owner, true) && it.name == repo }
                if (repository != null && runId > 0) BuildDetailsScreen(mode, repository, runId, navController::safeNavigateUp,
                    { id, jobId -> navController.safeNavigate("build-details/${Uri.encode(owner)}/${Uri.encode(repo)}/$id/job/$jobId") },
                    { id, artifactId -> navController.safeNavigate("build-details/${Uri.encode(owner)}/${Uri.encode(repo)}/$id/artifact/$artifactId") })
                else Column(Modifier.fillMaxSize().padding(24.dp)) { Text(tr("Build unavailable")); Button(onClick = navController::safeNavigateUp) { Text(tr("Back to Builds")) } }
            }
            composable(BUILD_JOB_DETAILS_ROUTE, arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("runId") { type = NavType.LongType }, navArgument("jobId") { type = NavType.LongType })) { e ->
                val owner = e.arguments?.getString("owner").orEmpty(); val repo = e.arguments?.getString("repo").orEmpty(); val runId = e.arguments?.getLong("runId") ?: 0L; val jobId = e.arguments?.getLong("jobId") ?: 0L
                buildRepositories.firstOrNull { it.owner.login.equals(owner, true) && it.name == repo }?.let { BuildJobDetailsScreen(mode, it, runId, jobId, navController::safeNavigateUp) }
                    ?: Column(Modifier.fillMaxSize().padding(24.dp)) { Text(tr("Repository unavailable")); Button(onClick = navController::safeNavigateUp) { Text(tr("Back to Builds")) } }
            }
            composable(BUILD_ARTIFACT_DETAILS_ROUTE, arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("runId") { type = NavType.LongType }, navArgument("artifactId") { type = NavType.LongType })) { e ->
                val owner = e.arguments?.getString("owner").orEmpty(); val repo = e.arguments?.getString("repo").orEmpty(); val runId = e.arguments?.getLong("runId") ?: 0L; val artifactId = e.arguments?.getLong("artifactId") ?: 0L
                buildRepositories.firstOrNull { it.owner.login.equals(owner, true) && it.name == repo }?.let { BuildArtifactDetailsScreen(it, runId, artifactId, navController::safeNavigateUp) }
                    ?: Column(Modifier.fillMaxSize().padding(24.dp)) { Text(tr("Repository unavailable")); Button(onClick = navController::safeNavigateUp) { Text(tr("Back to Builds")) } }
            }
            composable(TopDestinationV2.Downloads.route, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://downloads" })) {
                // Update notifications open githubrock://downloads with this extra;
                // consume it once so later tab visits are not forced to App updates.
                val activity = LocalActivity.current
                val openTrackedApps = remember {
                    val requested = activity?.intent?.getBooleanExtra("open_tracked_apps", false) == true
                    if (requested) activity?.intent?.removeExtra("open_tracked_apps")
                    requested
                }
                DownloadsHubScreen(
                    onOpenProfile = openAccountProfile,
                    onOpenRepository = { owner, repo -> if (owner.isNotBlank() && repo.isNotBlank()) navController.safeNavigate("repo/${Uri.encode(owner)}/${Uri.encode(repo)}") { } },
                    openTrackedApps = openTrackedApps
                )
            }
            composable(TopDestinationV2.Profile.route, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://profile" })) {
                ProfileScreenWithMetricNavigation(mode, state.profile, state.profileExplorer, onInspectProfile,
                    { openTopLevel(TopDestinationV2.Downloads.route) }, { navController.safeNavigate(FEATURES_PREVIEW_ROUTE) { launchSingleTop = true } },
                    { navController.safeNavigate(ACCOUNT_SWITCHER_ROUTE) { launchSingleTop = true } }, openSettings, { navController.safeNavigate(APP_INFORMATION_ROUTE) { launchSingleTop = true } },
                    openGitHubUrlInApp, openRepo, onLogout,
                    { state.profile?.login?.let { openNativeProfile(it, NativeProfileSection.Repositories) } },
                    { state.profile?.login?.let { openNativeProfile(it, NativeProfileSection.Followers) } },
                    { state.profile?.login?.let { openNativeProfile(it, NativeProfileSection.Following) } },
                    onOpenRepositoryByName = { owner, repo -> if (owner.isNotBlank() && repo.isNotBlank()) navController.safeNavigate("repo/${Uri.encode(owner)}/${Uri.encode(repo)}") { launchSingleTop = true } })
            }
            composable(TopDestinationV2.Options.route) { GitHubSettingsScreen(state.profile, { login -> openNativeProfile(login, NativeProfileSection.Repositories) },
                { navController.safeNavigate(ACCOUNT_SWITCHER_ROUTE) { launchSingleTop = true } }, { navController.safeNavigate(APP_CUSTOMIZATION_ROUTE) { launchSingleTop = true } },
                { openTopLevel(TopDestinationV2.Downloads.route) }, { navController.safeNavigate(APP_INFORMATION_ROUTE) { launchSingleTop = true } }, openGitHubUrlInApp, navController::safeNavigateUp,
                onOpenNotifications = { navController.safeNavigate(NOTIFICATIONS_ROUTE) { launchSingleTop = true } },
                onOpenForgeConnections = { navController.safeNavigate(FORGE_CONNECTIONS_ROUTE) { launchSingleTop = true } },
                onOpenAdvancedInstaller = { navController.safeNavigate(ADVANCED_INSTALLER_ROUTE) { launchSingleTop = true } },
                onOpenDiagnostics = { navController.safeNavigate(DIAGNOSTICS_ROUTE) { launchSingleTop = true } },
                onOpenCustomProperties = { navController.safeNavigate(CUSTOM_PROPERTIES_ROUTE) { launchSingleTop = true } },
                onOpenTranslator = { navController.safeNavigate(TRANSLATOR_ROUTE) { launchSingleTop = true } },
                onOpenNavigationBar = { navController.safeNavigate(APP_CUSTOMIZATION_NAVIGATION_ROUTE) { launchSingleTop = true } }) }
            composable(MORE_OPTIONS_ROUTE, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://more-options" })) {
                LaunchedEffect(Unit) {
                    navController.safeNavigate(TopDestinationV2.Options.route) {
                        popUpTo(MORE_OPTIONS_ROUTE) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            composable(NOTIFICATIONS_ROUTE, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://notifications" })) {
                ProfileUpdatesScreen(
                    section = ProfileUpdateSection.Announcements,
                    onBack = navController::safeNavigateUp,
                    onOpenRepository = { owner, repo -> if (owner.isNotBlank() && repo.isNotBlank()) navController.safeNavigate("repo/${Uri.encode(owner)}/${Uri.encode(repo)}") { } },
                    onReauthorizeNotifications = onReauthorizeNotifications,
                    onOpenNotificationTarget = { owner, repo, section, targetId ->
                        val route = if (targetId.isNullOrBlank()) {
                            "repo/${Uri.encode(owner)}/${Uri.encode(repo)}/${Uri.encode(section)}"
                        } else {
                            "repo/${Uri.encode(owner)}/${Uri.encode(repo)}/${Uri.encode(section)}/${Uri.encode(targetId)}"
                        }
                        navController.safeNavigate(route) { }
                    }
                )
            }
            composable(ACCOUNT_SWITCHER_ROUTE) { AccountSwitcherScreen(mode, state.profile, navController::safeNavigateUp, openAccountProfile, com.sayanthrock.githubrock.ui.AccountContextRefreshBus::requestRefresh, onLogout, openGitHubUrlInApp) }
            composable(NATIVE_PROFILE_ROUTE, arguments = listOf(navArgument("login") { type = NavType.StringType }, navArgument("section") { type = NavType.StringType }), deepLinks = listOf(navDeepLink { uriPattern = "githubrock://profile/{login}/{section}" })) {
                NativeProfileScreen(
                    mode = mode,
                    ownLogin = state.profile?.login,
                    onBack = navController::safeNavigateUp,
                    onOpenRepository = openRepo,
                    onOpenProfile = { login -> openNativeProfile(login, NativeProfileSection.Repositories) }
                )
            }
            composable(CUSTOM_PROPERTIES_ROUTE, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://custom-properties" })) { CustomPropertiesScreen(navController::safeNavigateUp) }
            composable(TRANSLATOR_ROUTE, deepLinks = listOf(navDeepLink { uriPattern = "githubrock://translator" })) { TranslatorSettingsScreen(onBack = navController::safeNavigateUp) }
            composable(APP_CUSTOMIZATION_ROUTE) { AppearanceScreen(navController::safeNavigateUp) }
            composable(APP_CUSTOMIZATION_NAVIGATION_ROUTE) { AppearanceScreen(navController::safeNavigateUp, startAtNavigation = true) }
            composable(APP_INFORMATION_ROUTE) {
                AppInformationScreen(
                    onBack = navController::safeNavigateUp,
                    profile = state.profile,
                    onOpenDiagnostics = { navController.safeNavigate(DIAGNOSTICS_ROUTE) { launchSingleTop = true } },
                    onOpenGitHubUrl = openGitHubUrlInApp
                )
            }
            composable(FEATURES_PREVIEW_ROUTE) { FeaturePreviewScreen(state.profile?.login, openGitHubUrlInApp, navController::safeNavigateUp) }
            composable("repo/{owner}/{repo}", arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }), deepLinks = listOf(navDeepLink { uriPattern = "githubrock://repo/{owner}/{repo}" }, navDeepLink { uriPattern = "https://github.com/{owner}/{repo}" })) { e ->
                RepositoryHubScreen(buildRepositories.firstOrNull { it.owner.login == e.arguments?.getString("owner") && it.name == e.arguments?.getString("repo") }, navController::safeNavigateUp)
            }
            composable("repo/{owner}/{repo}/{section}", arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("section") { type = NavType.StringType }), deepLinks = listOf(navDeepLink { uriPattern = "githubrock://repo/{owner}/{repo}/{section}" })) { e ->
                RepositoryHubScreen(
                    buildRepositories.firstOrNull { it.owner.login == e.arguments?.getString("owner") && it.name == e.arguments?.getString("repo") },
                    navController::safeNavigateUp,
                    initialSectionName = e.arguments?.getString("section")
                )
            }
            composable("repo/{owner}/{repo}/{section}/{target}", arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("section") { type = NavType.StringType }, navArgument("target") { type = NavType.StringType }), deepLinks = listOf(navDeepLink { uriPattern = "githubrock://repo/{owner}/{repo}/{section}/{target}" })) { e ->
                RepositoryHubScreen(
                    buildRepositories.firstOrNull { it.owner.login == e.arguments?.getString("owner") && it.name == e.arguments?.getString("repo") },
                    navController::safeNavigateUp,
                    initialSectionName = e.arguments?.getString("section"),
                    initialTargetId = e.arguments?.getString("target")
                )
            }
            composable("build/{owner}/{repo}/{runId}", arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("runId") { type = NavType.LongType }), deepLinks = listOf(navDeepLink { uriPattern = "githubrock://build/{owner}/{repo}/{runId}" })) { e ->
                BuildsScreen(mode, buildRepositories, state.workflowRuns, selectBuildRepository, onOpenRepository = openRepo,
                    initialRepository = buildRepositories.firstOrNull { it.owner.login == e.arguments?.getString("owner") && it.name == e.arguments?.getString("repo") }, initialRunId = e.arguments?.getLong("runId"))
            }
            composable(
                MARKET_ROUTE,
                arguments = listOf(navArgument("packageId") { type = NavType.StringType }),
                deepLinks = listOf(
                    navDeepLink { uriPattern = "market://details?id={packageId}" },
                    navDeepLink { uriPattern = "https://play.google.com/store/apps/details?id={packageId}" }
                )
            ) { e ->
                val packageId = e.arguments?.getString("packageId").orEmpty()
                MarketLinkScreen(
                    packageId = packageId,
                    onBack = navController::safeNavigateUp,
                    onOpenRepository = { owner, repo ->
                        navController.safeNavigate("repo/${Uri.encode(owner)}/${Uri.encode(repo)}") { launchSingleTop = true }
                    },
                    onSearchPackage = { id ->
                        onSearch(com.sayanthrock.githubrock.core.model.RepositorySearchOptions(query = id))
                        openTopLevel(TopDestinationV2.Repositories.route)
                    },
                    onOpenDownloads = { openTopLevel(TopDestinationV2.Downloads.route) }
                )
            }
            composable("release/{owner}/{repo}/{tag}", arguments = listOf(navArgument("owner") { type = NavType.StringType }, navArgument("repo") { type = NavType.StringType }, navArgument("tag") { type = NavType.StringType })) { e ->
                RepositoryHubScreen(buildRepositories.firstOrNull { it.owner.login == e.arguments?.getString("owner") && it.name == e.arguments?.getString("repo") }, navController::safeNavigateUp, e.arguments?.getString("tag"))
            }
        }
        }
        // Host only while a snackbar exists, so an empty host never sits
        // over the bottom of the screen swallowing taps.
        if (snackbarHostState.currentSnackbarData != null) {
            SnackbarHost(
                snackbarHostState,
                Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp).padding(start = 16.dp, end = 16.dp, bottom = 12.dp + LocalNavigationBottomInset.current)
            )
        }
    }
}

/** Maps a navigation route to its loading-animation location. */
internal fun loadingLocationForRoute(route: String?): LoadingLocation = when {
    route == null -> LoadingLocation.Home
    route == TopDestinationV2.Home.route -> LoadingLocation.Home
    route == TopDestinationV2.Explore.route -> LoadingLocation.Explore
    route == TopDestinationV2.Repositories.route -> LoadingLocation.Repositories
    route == TopDestinationV2.Downloads.route -> LoadingLocation.Downloads
    route == TopDestinationV2.Profile.route || route.startsWith("native-profile/") -> LoadingLocation.Profile
    route == TopDestinationV2.Builds.route || route.startsWith("builds/") || route.startsWith("build-details/") || route.startsWith("build/") -> LoadingLocation.Builds
    route.startsWith("repo/") || route.startsWith("release/") -> LoadingLocation.Repository
    route == ACCOUNT_SWITCHER_ROUTE -> LoadingLocation.Account
    route == NOTIFICATIONS_ROUTE -> LoadingLocation.Notifications
    else -> LoadingLocation.Settings
}

