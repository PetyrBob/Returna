package com.example.returna.navigation

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.returna.ui.screens.AuthScreen
import com.example.returna.ui.screens.ChatScreen
import com.example.returna.ui.screens.ConversationsScreen
import com.example.returna.ui.screens.HomeScreen
import com.example.returna.ui.screens.ItemDetailsScreen
import com.example.returna.ui.screens.NotificationsScreen
import com.example.returna.ui.screens.OnboardingScreen
import com.example.returna.ui.screens.ProfileScreen
import com.example.returna.ui.screens.ReportScreen
import com.example.returna.ui.screens.SearchScreen
import com.example.returna.ui.theme.ReturnaTheme
import com.example.returna.viewmodel.ReturnaViewModel
import com.example.returna.viewmodel.StartScreen

private val LIGHT_SCRIM = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)

/** Root composable: theme + app-wide Scaffold (bottom bar, snackbar) + navigation graph. */
@Composable
fun ReturnaApp(viewModel: ReturnaViewModel = viewModel()) {
    val startScreen by viewModel.startScreen.collectAsStateWithLifecycle()
    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()

    // Keep status/navigation bar icons readable when the in-app dark mode differs from the phone's.
    val activity = LocalContext.current as? ComponentActivity
    DisposableEffect(darkMode) {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkMode },
            navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkMode }
        )
        onDispose { }
    }

    // Only check the cloud for new alerts while the app is on screen.
    LifecycleStartEffect(Unit) {
        viewModel.setAppVisible(true)
        onStopOrDispose { viewModel.setAppVisible(false) }
    }

    ReturnaTheme(darkTheme = darkMode) {
        val start = startScreen
        if (start == null) {
            // The saved login is still loading; show a blank background for a split second.
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        } else {
            ReturnaNavigation(viewModel = viewModel, start = start)
        }
    }
}

@Composable
private fun ReturnaNavigation(viewModel: ReturnaViewModel, start: StartScreen) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val unreadCount by viewModel.unreadCount.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val signedIn = session != null
    val snackbarHostState = remember { SnackbarHostState() }

    // Decide the start screen once, so it doesn't change while the user is in the app.
    val startDestination = remember {
        when (start) {
            StartScreen.HOME -> Routes.HOME
            StartScreen.AUTH -> Routes.AUTH
            StartScreen.ONBOARDING -> Routes.ONBOARDING
        }
    }

    // Signed in → leave the login screen. Signed out (or session expired) → go to the login screen.
    LaunchedEffect(signedIn) {
        val route = navController.currentDestination?.route
        if (signedIn && route == Routes.AUTH) {
            navController.navigate(Routes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        } else if (!signedIn && route != null && route != Routes.AUTH && route != Routes.ONBOARDING) {
            navController.navigate(Routes.AUTH) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    // Cloud errors (no internet, upload failed, …) appear as a snackbar on any screen.
    LaunchedEffect(Unit) {
        viewModel.errors.collect { message -> snackbarHostState.showSnackbar(message) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
        bottomBar = {
            AnimatedVisibility(
                visible = currentRoute != null && currentRoute in Routes.topLevel,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                ReturnaBottomBar(
                    currentRoute = currentRoute,
                    unreadCount = unreadCount,
                    onNavigate = { route -> navController.navigateToTab(route) },
                    onReportClick = { navController.navigate(Routes.REPORT) { launchSingleTop = true } }
                )
            }
        }
    ) { innerPadding ->
        // The strip above the bar (where the round + button sticks up) is see-through,
        // so let screen content continue underneath it instead of leaving a blank band.
        val contentPadding = PaddingValues(
            bottom = (innerPadding.calculateBottomPadding() - ReportButtonOverlap).coerceAtLeast(0.dp)
        )
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onFinish = {
                        viewModel.completeOnboarding()
                        navController.navigate(Routes.AUTH) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.AUTH) {
                AuthScreen(viewModel = viewModel)
            }

            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = viewModel,
                    onItemClick = { navController.navigate(Routes.item(it)) },
                    onSearchClick = { navController.navigateToTab(Routes.SEARCH) }
                )
            }

            composable(Routes.SEARCH) {
                SearchScreen(
                    viewModel = viewModel,
                    onItemClick = { navController.navigate(Routes.item(it)) }
                )
            }

            composable(Routes.ALERTS) {
                NotificationsScreen(
                    viewModel = viewModel,
                    onOpenItem = { navController.navigate(Routes.item(it)) },
                    onOpenChat = { navController.navigate(Routes.chat(it)) }
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    viewModel = viewModel,
                    onItemClick = { navController.navigate(Routes.item(it)) },
                    onOpenMessages = { navController.navigate(Routes.MESSAGES) { launchSingleTop = true } }
                )
            }

            composable(Routes.MESSAGES) {
                ConversationsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenChat = { navController.navigate(Routes.chat(it)) }
                )
            }

            composable(Routes.REPORT) {
                ReportScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onSubmitted = {
                        // Only move on if the user is still on the Report screen
                        // (they may have pressed back while the post was saving).
                        if (navController.currentDestination?.route == Routes.REPORT) {
                            navController.popBackStack()
                            navController.navigateToTab(Routes.PROFILE)
                        }
                    }
                )
            }

            composable(
                route = Routes.ITEM,
                arguments = listOf(navArgument(Routes.ITEM_ID_ARG) { type = NavType.LongType })
            ) { entry ->
                val itemId = entry.arguments?.getLong(Routes.ITEM_ID_ARG) ?: 0L
                ItemDetailsScreen(
                    itemId = itemId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onContact = { userId -> navController.navigate(Routes.chat(userId)) },
                    // Like the design: after marking an item recovered, go to the profile.
                    onRecovered = {
                        navController.popBackStack()
                        navController.navigateToTab(Routes.PROFILE)
                    }
                )
            }

            composable(
                route = Routes.CHAT,
                arguments = listOf(navArgument(Routes.USER_ID_ARG) { type = NavType.StringType })
            ) { entry ->
                val userId = entry.arguments?.getString(Routes.USER_ID_ARG).orEmpty()
                ChatScreen(
                    userId = userId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

/**
 * Switch bottom-bar tabs without piling up copies of each screen.
 *
 * Home is always the bottom of the back stack, so going "to Home" simply pops back to it.
 * (Navigating to Home with restoreState = true would restore the state that was just saved
 * under Home, which put the previous tab straight back on top: the "stuck on Profile" bug.)
 */
private fun NavHostController.navigateToTab(route: String) {
    if (route == Routes.HOME) {
        if (currentDestination?.route == Routes.HOME) return
        // saveState keeps the tab you are leaving (scroll position, selected tab) for later.
        val wentBack = popBackStack(Routes.HOME, inclusive = false, saveState = true)
        if (!wentBack) {
            // Home isn't in the back stack (e.g. just after signing in), so start fresh from it.
            navigate(Routes.HOME) {
                popUpTo(graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
