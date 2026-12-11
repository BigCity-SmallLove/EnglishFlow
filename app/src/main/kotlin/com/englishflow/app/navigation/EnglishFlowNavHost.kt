package com.englishflow.app.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.englishflow.core.ui.R as UiR
import com.englishflow.feature.ai_tutor.AiTutorRoute
import com.englishflow.feature.home.HomeRoute
import com.englishflow.feature.listening.ListeningRoute
import com.englishflow.feature.movies.MoviesRoute
import com.englishflow.feature.reading.ReaderRoute
import com.englishflow.feature.reading.ReadingRoute
import com.englishflow.feature.settings.AiProviderEditorRoute
import com.englishflow.feature.settings.AiProviderListRoute
import com.englishflow.feature.settings.ContentSourcesRoute
import com.englishflow.feature.settings.MyRoute
import com.englishflow.feature.settings.SettingsRoute
import com.englishflow.feature.statistics.StatisticsRoute
import com.englishflow.feature.vocabulary.VocabularyReviewRoute
import com.englishflow.feature.vocabulary.VocabularyRoute

object EnglishFlowRoutes {
    const val HOME = "home"
    const val MOVIES = "movies"
    const val READING = "reading"
    const val LISTENING = "listening"
    const val VOCABULARY = "vocabulary"
    const val MY = "my"
    const val AI_TUTOR = "ai_tutor"
    const val STATISTICS = "statistics"
    const val SETTINGS = "settings"
    const val AI_PROVIDERS = "ai_providers"
    const val AI_PROVIDER_EDITOR = "ai_provider_editor"
    const val AI_PROVIDER_ID_ARG = "providerId"
    const val AI_PROVIDER_EDITOR_PATTERN = "$AI_PROVIDER_EDITOR?$AI_PROVIDER_ID_ARG={$AI_PROVIDER_ID_ARG}"
    const val CONTENT_SOURCES = "content_sources"

    const val READER = "reader"
    const val READER_CONTENT_ID_ARG = "contentId"
    const val READER_PATTERN = "$READER/{$READER_CONTENT_ID_ARG}"

    const val VOCABULARY_REVIEW = "vocabulary_review"
    const val EXTRA_PRACTICE_ARG = "extraPractice"
    const val VOCABULARY_REVIEW_PATTERN = "$VOCABULARY_REVIEW?$EXTRA_PRACTICE_ARG={$EXTRA_PRACTICE_ARG}"

    fun aiProviderEditorRoute(providerId: String? = null): String =
        if (providerId.isNullOrBlank()) AI_PROVIDER_EDITOR else "$AI_PROVIDER_EDITOR?$AI_PROVIDER_ID_ARG=$providerId"

    fun readerRoute(contentId: String): String = "$READER/${Uri.encode(contentId)}"

    fun vocabularyReviewRoute(extraPractice: Boolean = false): String =
        "$VOCABULARY_REVIEW?$EXTRA_PRACTICE_ARG=$extraPractice"
}

enum class BottomNavTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(EnglishFlowRoutes.HOME, UiR.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    MOVIES(EnglishFlowRoutes.MOVIES, UiR.string.nav_movies, Icons.Filled.Movie, Icons.Outlined.Movie),
    READING(EnglishFlowRoutes.READING, UiR.string.nav_reading, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    LISTENING(EnglishFlowRoutes.LISTENING, UiR.string.nav_listening, Icons.Filled.Headphones, Icons.Outlined.Headphones),
    VOCABULARY(EnglishFlowRoutes.VOCABULARY, UiR.string.nav_vocabulary, Icons.Filled.School, Icons.Outlined.School),
    MY(EnglishFlowRoutes.MY, UiR.string.nav_my, Icons.Filled.Person, Icons.Outlined.Person),
}

@Composable
fun EnglishFlowApp(
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelRoutes = BottomNavTab.entries.map { it.route }.toSet()
    val showBottomBar = currentDestination?.route in topLevelRoutes

    val navigateToTopTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                EnglishFlowBottomBar(
                    currentRoute = currentDestination?.route,
                    isRouteSelected = { tabRoute ->
                        currentDestination?.hierarchy?.any { it.route == tabRoute } == true
                    },
                    onSelectTab = navigateToTopTab,
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            EnglishFlowNavHost(
                navController = navController,
                onNavigateToTab = navigateToTopTab,
            )
        }
    }
}

@Composable
fun EnglishFlowBottomBar(
    currentRoute: String?,
    isRouteSelected: (String) -> Boolean = { it == currentRoute },
    onSelectTab: (String) -> Unit,
) {
    NavigationBar {
        BottomNavTab.entries.forEach { tab ->
            val selected = isRouteSelected(tab.route)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = stringResource(tab.labelRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
fun EnglishFlowNavHost(
    navController: NavHostController,
    onNavigateToTab: (String) -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = EnglishFlowRoutes.HOME,
    ) {
        composable(EnglishFlowRoutes.HOME) {
            HomeRoute(
                onOpenAiTutor = { navController.navigate(EnglishFlowRoutes.AI_TUTOR) },
                onOpenAiProviders = { navController.navigate(EnglishFlowRoutes.AI_PROVIDERS) },
                onOpenStatistics = { navController.navigate(EnglishFlowRoutes.STATISTICS) },
                onOpenContentSources = { navController.navigate(EnglishFlowRoutes.CONTENT_SOURCES) },
                onOpenReading = { onNavigateToTab(EnglishFlowRoutes.READING) },
                onOpenVocabulary = { onNavigateToTab(EnglishFlowRoutes.VOCABULARY) },
                onOpenReader = { id -> navController.navigate(EnglishFlowRoutes.readerRoute(id)) },
            )
        }
        composable(EnglishFlowRoutes.MOVIES) {
            MoviesRoute()
        }
        composable(EnglishFlowRoutes.READING) {
            ReadingRoute(
                onOpenReader = { id -> navController.navigate(EnglishFlowRoutes.readerRoute(id)) },
            )
        }
        composable(EnglishFlowRoutes.LISTENING) {
            ListeningRoute()
        }
        composable(EnglishFlowRoutes.VOCABULARY) {
            VocabularyRoute(
                onStartDailyReview = { extra ->
                    navController.navigate(EnglishFlowRoutes.vocabularyReviewRoute(extra))
                },
            )
        }
        composable(
            route = EnglishFlowRoutes.READER_PATTERN,
            arguments = listOf(
                navArgument(EnglishFlowRoutes.READER_CONTENT_ID_ARG) {
                    type = NavType.StringType
                },
            ),
        ) {
            ReaderRoute(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = EnglishFlowRoutes.VOCABULARY_REVIEW_PATTERN,
            arguments = listOf(
                navArgument(EnglishFlowRoutes.EXTRA_PRACTICE_ARG) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) {
            VocabularyReviewRoute(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(EnglishFlowRoutes.MY) {
            MyRoute(
                onOpenStatistics = { navController.navigate(EnglishFlowRoutes.STATISTICS) },
                onOpenAiTutor = { navController.navigate(EnglishFlowRoutes.AI_TUTOR) },
                onOpenAiProviders = { navController.navigate(EnglishFlowRoutes.AI_PROVIDERS) },
                onOpenSettings = { navController.navigate(EnglishFlowRoutes.SETTINGS) },
                onOpenContentSources = { navController.navigate(EnglishFlowRoutes.CONTENT_SOURCES) },
            )
        }
        composable(EnglishFlowRoutes.AI_TUTOR) {
            AiTutorRoute(
                onNavigateBack = { navController.popBackStack() },
                onOpenAiProviders = { navController.navigate(EnglishFlowRoutes.AI_PROVIDERS) },
            )
        }
        composable(EnglishFlowRoutes.STATISTICS) {
            StatisticsRoute(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(EnglishFlowRoutes.SETTINGS) {
            SettingsRoute(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(EnglishFlowRoutes.AI_PROVIDERS) {
            AiProviderListRoute(
                onNavigateBack = { navController.popBackStack() },
                onAddProvider = { navController.navigate(EnglishFlowRoutes.aiProviderEditorRoute(null)) },
                onEditProvider = { id -> navController.navigate(EnglishFlowRoutes.aiProviderEditorRoute(id)) },
            )
        }
        composable(
            route = EnglishFlowRoutes.AI_PROVIDER_EDITOR_PATTERN,
            arguments = listOf(
                navArgument(EnglishFlowRoutes.AI_PROVIDER_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val providerId = entry.arguments?.getString(EnglishFlowRoutes.AI_PROVIDER_ID_ARG)
            AiProviderEditorRoute(
                providerId = providerId,
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(EnglishFlowRoutes.CONTENT_SOURCES) {
            ContentSourcesRoute(
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
