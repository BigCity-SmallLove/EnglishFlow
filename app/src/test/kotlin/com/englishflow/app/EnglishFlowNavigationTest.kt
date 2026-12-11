package com.englishflow.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.englishflow.app.navigation.BottomNavTab
import com.englishflow.app.navigation.EnglishFlowBottomBar
import com.englishflow.app.navigation.EnglishFlowRoutes
import com.englishflow.core.ui.theme.EnglishFlowTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w412dp-h1200dp")
class EnglishFlowNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom bar displays all six tabs and switches selected route`() {
        var latestRoute = EnglishFlowRoutes.HOME

        composeRule.setContent {
            var currentRoute by remember { mutableStateOf(EnglishFlowRoutes.HOME) }
            EnglishFlowTheme {
                EnglishFlowBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = { next ->
                        currentRoute = next
                        latestRoute = next
                    },
                )
            }
        }

        assertThat(BottomNavTab.entries).hasSize(6)

        composeRule.onNodeWithText("首页").assertIsDisplayed()
        composeRule.onNodeWithText("影视").assertIsDisplayed().performClick()
        assertThat(latestRoute).isEqualTo(EnglishFlowRoutes.MOVIES)

        composeRule.onNodeWithText("阅读").assertIsDisplayed().performClick()
        assertThat(latestRoute).isEqualTo(EnglishFlowRoutes.READING)

        composeRule.onNodeWithText("听力").assertIsDisplayed().performClick()
        assertThat(latestRoute).isEqualTo(EnglishFlowRoutes.LISTENING)

        composeRule.onNodeWithText("单词").assertIsDisplayed().performClick()
        assertThat(latestRoute).isEqualTo(EnglishFlowRoutes.VOCABULARY)

        composeRule.onNodeWithText("我的").assertIsDisplayed().performClick()
        assertThat(latestRoute).isEqualTo(EnglishFlowRoutes.MY)
    }

    @Test
    fun `navHost switches top tabs and navigates to secondary destinations and back`() {
        composeRule.setContent {
            EnglishFlowTheme {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val topLevelRoutes = BottomNavTab.entries.map { it.route }.toSet()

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
                    bottomBar = {
                        if (currentRoute in topLevelRoutes) {
                            EnglishFlowBottomBar(
                                currentRoute = currentRoute,
                                onSelectTab = navigateToTopTab,
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        NavHost(
                            navController = navController,
                            startDestination = EnglishFlowRoutes.HOME,
                        ) {
                            composable(EnglishFlowRoutes.HOME) {
                                Button(onClick = { navController.navigate(EnglishFlowRoutes.AI_TUTOR) }) {
                                    Text("GO_AI_TUTOR")
                                }
                            }
                            composable(EnglishFlowRoutes.MOVIES) { Text("SCREEN_MOVIES") }
                            composable(EnglishFlowRoutes.READING) { Text("SCREEN_READING") }
                            composable(EnglishFlowRoutes.LISTENING) { Text("SCREEN_LISTENING") }
                            composable(EnglishFlowRoutes.VOCABULARY) { Text("SCREEN_VOCABULARY") }
                            composable(EnglishFlowRoutes.MY) {
                                Button(onClick = { navController.navigate(EnglishFlowRoutes.SETTINGS) }) {
                                    Text("GO_SETTINGS")
                                }
                            }
                            composable(EnglishFlowRoutes.AI_TUTOR) {
                                Button(onClick = { navController.popBackStack() }) {
                                    Text("BACK_FROM_TUTOR")
                                }
                            }
                            composable(EnglishFlowRoutes.SETTINGS) {
                                Button(onClick = { navController.navigate(EnglishFlowRoutes.AI_PROVIDERS) }) {
                                    Text("GO_AI_PROVIDERS")
                                }
                            }
                            composable(EnglishFlowRoutes.AI_PROVIDERS) {
                                Button(onClick = { navController.popBackStack() }) {
                                    Text("BACK_FROM_PROVIDERS")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Start on Home -> AI Tutor -> Back
        composeRule.onNodeWithText("GO_AI_TUTOR").performClick()
        composeRule.onNodeWithText("BACK_FROM_TUTOR").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("GO_AI_TUTOR").assertIsDisplayed()

        // Switch across all remaining 5 bottom tabs
        composeRule.onNodeWithText("影视").performClick()
        composeRule.onNodeWithText("SCREEN_MOVIES").assertIsDisplayed()

        composeRule.onNodeWithText("阅读").performClick()
        composeRule.onNodeWithText("SCREEN_READING").assertIsDisplayed()

        composeRule.onNodeWithText("听力").performClick()
        composeRule.onNodeWithText("SCREEN_LISTENING").assertIsDisplayed()

        composeRule.onNodeWithText("单词").performClick()
        composeRule.onNodeWithText("SCREEN_VOCABULARY").assertIsDisplayed()

        composeRule.onNodeWithText("我的").performClick()
        composeRule.onNodeWithText("GO_SETTINGS").performClick()
        composeRule.onNodeWithText("GO_AI_PROVIDERS").performClick()
        composeRule.onNodeWithText("BACK_FROM_PROVIDERS").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("GO_AI_PROVIDERS").assertIsDisplayed()
    }
}
