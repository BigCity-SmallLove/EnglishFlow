package com.englishflow.core.datastore

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.AiSlotAssignment
import com.englishflow.core.model.AppLanguage
import com.englishflow.core.model.AppThemeMode
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataStoreUserPreferencesDataSourceTest {

    @Test
    fun `updates user preferences and AI slot assignments persistently`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataSource = DataStoreUserPreferencesDataSource(context)

        dataSource.updateDailyGoalMinutes(35)
        dataSource.updateDailyReviewTarget(40)
        dataSource.updateThemeMode(AppThemeMode.DARK)
        dataSource.updateAppLanguage(AppLanguage.EN)
        dataSource.markOnboardingCompleted()
        dataSource.setSlotAssignment(AiSlotAssignment(AiFeatureSlot.AI_TUTOR, "provider-1", "gpt-4o"))

        val prefs = dataSource.preferencesFlow.first()
        assertThat(prefs.dailyGoalMinutes).isEqualTo(35)
        assertThat(prefs.dailyReviewTarget).isEqualTo(40)
        assertThat(prefs.themeMode).isEqualTo(AppThemeMode.DARK)
        assertThat(prefs.appLanguage).isEqualTo(AppLanguage.EN)
        assertThat(prefs.onboardingCompleted).isTrue()

        val slots = dataSource.slotAssignmentsFlow.first()
        val tutorSlot = slots.first { it.slot == AiFeatureSlot.AI_TUTOR }
        assertThat(tutorSlot.providerId).isEqualTo("provider-1")
        assertThat(tutorSlot.modelIdOverride).isEqualTo("gpt-4o")

        dataSource.clearSlotReferencesToProvider("provider-1")
        val cleared = dataSource.slotAssignmentsFlow.first().first { it.slot == AiFeatureSlot.AI_TUTOR }
        assertThat(cleared.providerId).isNull()
    }
}
