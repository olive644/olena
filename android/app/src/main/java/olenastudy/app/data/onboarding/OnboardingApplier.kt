package olenastudy.app.data.onboarding

import olenastudy.app.data.ReadState
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingChoices
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.onboarding.OnboardingChoices
import olenastudy.app.domain.onboarding.OnboardingConfiguration
import olenastudy.app.focus.FocusController

/**
 * Aplica a configuração do onboarding no app (`onboarding/configured` da web): meta diária, matéria inicial, jeito de
 * estudar e o tempo do Pomodoro. Só roda uma vez por configuração: a marca de pendente do registro garante isso.
 */
class OnboardingApplier(
    private val preferences: AppPreferences,
    private val focus: FocusController?,
    private val store: OnboardingStore,
) {
    suspend fun applyPending() {
        val record = store.read() ?: return
        val configuration = record.configuration ?: return
        if (!record.pending) return
        apply(configuration)
        store.markApplied()
    }

    suspend fun apply(configuration: OnboardingConfiguration) {
        val choices = OnboardingChoices.from(configuration)
        preferences.setChoice(SettingChoices.DailyGoal, choices.dailyGoal)
        preferences.setChoice(SettingChoices.StartSubject, choices.startSubject)
        preferences.setChoice(SettingChoices.Learn, choices.learn)
        preferences.setChoice(SettingChoices.Organize, choices.organize)
        preferences.setChoice(SettingChoices.Rhythm, choices.rhythm)
        preferences.setChoice(SettingChoices.Programming, choices.programming)
        val snapshot = (focus?.state?.value as? ReadState.Ready)?.value
        focus?.setConfig((snapshot?.config ?: PomodoroConfig()).copy(focusMinutes = choices.pomodoroMinutes))
    }
}
