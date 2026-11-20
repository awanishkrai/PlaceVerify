package com.placeverify.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.placeverify.ui.screens.AnalyzeScreen
import com.placeverify.ui.screens.HomeScreen
import com.placeverify.ui.screens.LoginScreen
import com.placeverify.ui.screens.OnboardingScreen
import com.placeverify.ui.screens.PostDetailScreen
import com.placeverify.ui.screens.ProfileScreen
import com.placeverify.ui.screens.ScamTipsScreen
import com.placeverify.ui.screens.SplashScreen
import com.placeverify.ui.screens.TrackerScreen

object NavRoutes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val TRACKER = "tracker"
    const val ANALYZE = "analyze"
    const val POST_DETAIL = "postDetail/{postId}"
    const val PROFILE = "profile"
    const val SCAM_TIPS = "scamTips"

    fun postDetail(postId: String) = "postDetail/$postId"
}

@Composable
fun NavGraph(
    navController: NavHostController,
    sharedText: String?,
    modifier: Modifier = Modifier,
    deepLinkPostId: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route

    LaunchedEffect(deepLinkPostId, currentRoute) {
        if (!deepLinkPostId.isNullOrBlank() &&
            currentRoute != null &&
            currentRoute != NavRoutes.SPLASH &&
            currentRoute != NavRoutes.LOGIN &&
            currentRoute != NavRoutes.ONBOARDING
        ) {
            navController.navigate(NavRoutes.postDetail(deepLinkPostId)) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = NavRoutes.SPLASH,
        modifier = modifier
    ) {
        composable(NavRoutes.SPLASH) {
            SplashScreen(
                onNavigateToLogin = {
                    navController.navigate(NavRoutes.LOGIN) {
                        popUpTo(NavRoutes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(NavRoutes.ONBOARDING) {
                        popUpTo(NavRoutes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(NavRoutes.HOME) {
                        popUpTo(NavRoutes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(NavRoutes.LOGIN) {
            LoginScreen(
                onLoginSuccess = { needsOnboarding ->
                    if (needsOnboarding) {
                        navController.navigate(NavRoutes.ONBOARDING) {
                            popUpTo(NavRoutes.LOGIN) { inclusive = true }
                        }
                    } else {
                        navController.navigate(NavRoutes.HOME) {
                            popUpTo(NavRoutes.LOGIN) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(NavRoutes.ONBOARDING) {
            OnboardingScreen(
                onOnboardingComplete = {
                    navController.navigate(NavRoutes.HOME) {
                        popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(NavRoutes.HOME) {
            HomeScreen(
                onNavigateToAnalyze = { navController.navigate(NavRoutes.ANALYZE) },
                onNavigateToPost = { postId ->
                    navController.navigate(NavRoutes.postDetail(postId))
                },
                onNavigateToProfile = { navController.navigate(NavRoutes.PROFILE) },
                onNavigateToScamTips = { navController.navigate(NavRoutes.SCAM_TIPS) },
                onNavigateToTracker = {
                    navController.navigate(NavRoutes.TRACKER) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(NavRoutes.TRACKER) {
            TrackerScreen(
                onNavigateToFeed = {
                    navController.navigate(NavRoutes.HOME) {
                        popUpTo(NavRoutes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToPost = { postId ->
                    navController.navigate(NavRoutes.postDetail(postId))
                },
                onNavigateToProfile = { navController.navigate(NavRoutes.PROFILE) },
                onNavigateToScamTips = { navController.navigate(NavRoutes.SCAM_TIPS) }
            )
        }

        composable(NavRoutes.ANALYZE) {
            AnalyzeScreen(
                sharedText = sharedText,
                onNavigateToPost = { postId ->
                    navController.navigate(NavRoutes.postDetail(postId))
                },
                onNavigateUp = { navController.navigateUp() },
                onNavigateToScamTips = { navController.navigate(NavRoutes.SCAM_TIPS) }
            )
        }

        composable(NavRoutes.SCAM_TIPS) {
            ScamTipsScreen(
                onNavigateUp = { navController.navigateUp() }
            )
        }

        composable(
            route = NavRoutes.POST_DETAIL,
            arguments = listOf(navArgument("postId") { type = NavType.StringType })
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId") ?: return@composable
            PostDetailScreen(
                postId = postId,
                onNavigateUp = { navController.navigateUp() }
            )
        }

        composable(NavRoutes.PROFILE) {
            ProfileScreen(
                onNavigateUp = { navController.navigateUp() },
                onSignOut = {
                    navController.navigate(NavRoutes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
