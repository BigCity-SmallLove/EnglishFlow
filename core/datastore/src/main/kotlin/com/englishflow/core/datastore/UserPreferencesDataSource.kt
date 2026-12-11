package com.englishflow.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.englishflow.core.model.ReaderPreferences
import com.englishflow.core.model.ReaderTheme
import com.englishflow.core.model.ReviewAlgorithm
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.englishFlowDataStore: DataStore<Preferences> by preferencesDataStore(name = "englishflow_prefs")

data class UserPreferencesSnapshot(
    val dailyGoalMinutes: Int = 20,
    val dailyReviewTarget: Int = 20,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val preferredReviewAlgorithm: ReviewAlgorithm = ReviewAlgorithm.SM2,
    val onboardingCompleted: Boolean = false,
    val readerFontSizeSp: Float = 17f,
    val readerLineSpacing: Float = 1.6f,
    val readerTheme: ReaderTheme = ReaderTheme.SYSTEM,
) {
    fun toReaderPreferences(): ReaderPreferences = ReaderPreferences(
        fontSizeSp = readerFontSizeSp,
        lineSpacingMultiplier = readerLineSpacing,
        readerTheme = readerTheme,
    )
}

interface UserPreferencesDataSource {
    val preferencesFlow: Flow<UserPreferencesSnapshot>
    val slotAssignmentsFlow: Flow<List<AiSlotAssignment>>
    suspend fun updateDailyGoalMinutes(minutes: Int)
    suspend fun updateDailyReviewTarget(target: Int)
    suspend fun updateThemeMode(themeMode: AppThemeMode)
    suspend fun updateAppLanguage(language: AppLanguage)
    suspend fun markOnboardingCompleted()
    suspend fun setSlotAssignment(assignment: AiSlotAssignment)
    suspend fun clearSlotReferencesToProvider(providerId: String)
    suspend fun updateReaderPreferences(preferences: ReaderPreferences) = Unit
}

@Singleton
class DataStoreUserPreferencesDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : UserPreferencesDataSource {

    private val dataStore = context.englishFlowDataStore

    private val safeData: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    override val preferencesFlow: Flow<UserPreferencesSnapshot> = safeData.map { prefs ->
        UserPreferencesSnapshot(
            dailyGoalMinutes = prefs[KEY_DAILY_GOAL_MINUTES] ?: 20,
            dailyReviewTarget = prefs[KEY_DAILY_REVIEW_TARGET] ?: 20,
            themeMode = prefs[KEY_THEME_MODE]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.SYSTEM,
            appLanguage = prefs[KEY_APP_LANGUAGE]?.let { name ->
                AppLanguage.entries.firstOrNull { it.name == name }
            } ?: AppLanguage.SYSTEM,
            preferredReviewAlgorithm = prefs[KEY_REVIEW_ALGORITHM]?.let { name ->
                ReviewAlgorithm.entries.firstOrNull { it.name == name }
            } ?: ReviewAlgorithm.SM2,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            readerFontSizeSp = prefs[KEY_READER_FONT_SIZE] ?: 17f,
            readerLineSpacing = prefs[KEY_READER_LINE_SPACING] ?: 1.6f,
            readerTheme = prefs[KEY_READER_THEME]?.let { name ->
                ReaderTheme.entries.firstOrNull { it.name == name }
            } ?: ReaderTheme.SYSTEM,
        )
    }

    override val slotAssignmentsFlow: Flow<List<AiSlotAssignment>> = safeData.map { prefs ->
        AiFeatureSlot.entries.map { slot ->
            val raw = prefs[slotKey(slot)]
            if (raw.isNullOrBlank()) {
                AiSlotAssignment(slot = slot, providerId = null, modelIdOverride = null)
            } else {
                val parts = raw.split("|", limit = 2)
                AiSlotAssignment(
                    slot = slot,
                    providerId = parts.getOrNull(0)?.takeIf { it.isNotBlank() },
                    modelIdOverride = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    override suspend fun updateDailyGoalMinutes(minutes: Int) {
        dataStore.edit { it[KEY_DAILY_GOAL_MINUTES] = minutes }
    }

    override suspend fun updateDailyReviewTarget(target: Int) {
        dataStore.edit { it[KEY_DAILY_REVIEW_TARGET] = target }
    }

    override suspend fun updateThemeMode(themeMode: AppThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = themeMode.name }
    }

    override suspend fun updateAppLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    override suspend fun markOnboardingCompleted() {
        dataStore.edit { it[KEY_ONBOARDING_COMPLETED] = true }
    }

    override suspend fun setSlotAssignment(assignment: AiSlotAssignment) {
        dataStore.edit { prefs ->
            val key = slotKey(assignment.slot)
            val providerId = assignment.providerId
            if (providerId.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                val model = assignment.modelIdOverride?.trim().orEmpty()
                prefs[key] = "$providerId|$model"
            }
        }
    }

    override suspend fun clearSlotReferencesToProvider(providerId: String) {
        dataStore.edit { prefs ->
            AiFeatureSlot.entries.forEach { slot ->
                val key = slotKey(slot)
                val raw = prefs[key]
                if (raw != null && raw.substringBefore("|") == providerId) {
                    prefs.remove(key)
                }
            }
        }
    }

    override suspend fun updateReaderPreferences(preferences: ReaderPreferences) {
        dataStore.edit { prefs ->
            prefs[KEY_READER_FONT_SIZE] = preferences.fontSizeSp.coerceIn(13f, 28f)
            prefs[KEY_READER_LINE_SPACING] = preferences.lineSpacingMultiplier.coerceIn(1.2f, 2.4f)
            prefs[KEY_READER_THEME] = preferences.readerTheme.name
        }
    }

    private fun slotKey(slot: AiFeatureSlot) = stringPreferencesKey("ai_slot_${slot.name}")

    private companion object {
        val KEY_DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val KEY_DAILY_REVIEW_TARGET = intPreferencesKey("daily_review_target")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_REVIEW_ALGORITHM = stringPreferencesKey("review_algorithm")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_READER_FONT_SIZE = floatPreferencesKey("reader_font_size_sp")
        val KEY_READER_LINE_SPACING = floatPreferencesKey("reader_line_spacing")
        val KEY_READER_THEME = stringPreferencesKey("reader_theme")
    }
}
