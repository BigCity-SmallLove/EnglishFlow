package com.englishflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.englishflow.app.navigation.EnglishFlowApp
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.ui.theme.EnglishFlowTheme
import com.englishflow.domain.session.LearningSessionTracker
import com.englishflow.domain.usecase.ObserveUserSettingsUseCase
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    observeUserSettingsUseCase: ObserveUserSettingsUseCase,
) : ViewModel() {
    val themeMode: StateFlow<AppThemeMode> = observeUserSettingsUseCase()
        .map { it.themeMode }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppThemeMode.SYSTEM,
        )
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var learningSessionTracker: LearningSessionTracker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            EnglishFlowTheme(themeMode = themeMode) {
                EnglishFlowApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            learningSessionTracker.onAppForegrounded()
        }
    }

    override fun onStop() {
        lifecycleScope.launch {
            learningSessionTracker.onAppBackgrounded()
        }
        super.onStop()
    }
}
