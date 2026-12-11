package com.englishflow.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.UiState
import com.englishflow.core.model.UserSettings
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.LoadingStateView

@Composable
fun SettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GeneralSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        feedbackMessage = feedback,
        onClearFeedback = viewModel::clearFeedback,
        onNavigateBack = onNavigateBack,
        onSaveDailyGoal = viewModel::updateDailyGoalMinutes,
        onSaveReviewTarget = viewModel::updateDailyReviewTarget,
        onSelectThemeMode = viewModel::updateThemeMode,
        onSelectLanguage = viewModel::updateLanguage,
        modifier = modifier,
    )
}

@Composable
fun SettingsScreen(
    uiState: UiState<UserSettings>,
    feedbackMessage: String?,
    onClearFeedback: () -> Unit,
    onNavigateBack: () -> Unit,
    onSaveDailyGoal: (Int) -> Unit,
    onSaveReviewTarget: (Int) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        if (!feedbackMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedbackMessage)
            onClearFeedback()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = stringResource(UiR.string.settings_title),
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (uiState) {
            is UiState.Loading -> LoadingStateView(modifier = Modifier.padding(innerPadding))
            is UiState.Error -> ErrorStateView(message = uiState.message, modifier = Modifier.padding(innerPadding))
            is UiState.Empty -> Unit
            is UiState.Success -> {
                val settings = uiState.data
                var goalText by remember(settings.dailyGoalMinutes) {
                    mutableStateOf(settings.dailyGoalMinutes.toString())
                }
                var reviewText by remember(settings.dailyReviewTarget) {
                    mutableStateOf(settings.dailyReviewTarget.toString())
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(UiR.string.settings_daily_goal),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                OutlinedTextField(
                                    value = goalText,
                                    onValueChange = { goalText = it.filter { ch -> ch.isDigit() } },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        goalText.toIntOrNull()?.let(onSaveDailyGoal)
                                    },
                                ) {
                                    Text(stringResource(UiR.string.action_save))
                                }
                            }
                        }
                    }

                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(UiR.string.settings_daily_review),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                OutlinedTextField(
                                    value = reviewText,
                                    onValueChange = { reviewText = it.filter { ch -> ch.isDigit() } },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        reviewText.toIntOrNull()?.let(onSaveReviewTarget)
                                    },
                                ) {
                                    Text(stringResource(UiR.string.action_save))
                                }
                            }
                        }
                    }

                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(UiR.string.settings_theme),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = settings.themeMode == AppThemeMode.SYSTEM,
                                        onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                                        label = { Text(stringResource(UiR.string.settings_theme_system)) },
                                    )
                                    FilterChip(
                                        selected = settings.themeMode == AppThemeMode.LIGHT,
                                        onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                                        label = { Text(stringResource(UiR.string.settings_theme_light)) },
                                    )
                                    FilterChip(
                                        selected = settings.themeMode == AppThemeMode.DARK,
                                        onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                                        label = { Text(stringResource(UiR.string.settings_theme_dark)) },
                                    )
                                }
                            }
                        }
                    }

                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(UiR.string.settings_language),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = settings.appLanguage == AppLanguage.SYSTEM,
                                        onClick = { onSelectLanguage(AppLanguage.SYSTEM) },
                                        label = { Text("System") },
                                    )
                                    FilterChip(
                                        selected = settings.appLanguage == AppLanguage.ZH_CN,
                                        onClick = { onSelectLanguage(AppLanguage.ZH_CN) },
                                        label = { Text("中文") },
                                    )
                                    FilterChip(
                                        selected = settings.appLanguage == AppLanguage.EN,
                                        onClick = { onSelectLanguage(AppLanguage.EN) },
                                        label = { Text("English") },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
