package com.englishflow.domain.usecase

import com.englishflow.core.common.AppError
import com.englishflow.core.common.AppResult
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.UserSettings
import com.englishflow.domain.repository.UserSettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveUserSettingsUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    operator fun invoke(): Flow<UserSettings> = repository.observeSettings()
}

class UpdateDailyGoalUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    suspend operator fun invoke(minutes: Int): AppResult<Unit> {
        if (minutes !in 5..360) {
            return AppResult.Error(AppError.Validation("Daily study goal must be between 5 and 360 minutes."))
        }
        return repository.updateDailyGoalMinutes(minutes)
    }
}

class UpdateDailyReviewTargetUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    suspend operator fun invoke(target: Int): AppResult<Unit> {
        if (target !in 5..500) {
            return AppResult.Error(AppError.Validation("Daily review target must be between 5 and 500 words."))
        }
        return repository.updateDailyReviewTarget(target)
    }
}

class UpdateThemeModeUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    suspend operator fun invoke(themeMode: AppThemeMode): AppResult<Unit> =
        repository.updateThemeMode(themeMode)
}

class UpdateLanguageUseCase @Inject constructor(
    private val repository: UserSettingsRepository,
) {
    suspend operator fun invoke(language: AppLanguage): AppResult<Unit> =
        repository.updateAppLanguage(language)
}
