package olenastudy.app.data.onboarding

/** Para onde vai quem acabou de ficar numa conta. */
enum class AccountEntry {
    /** Conta recém-criada no fim do onboarding: as respostas viram o perfil dela. */
    UseAnswers,

    /** Conta recém-criada sem respostas (Google pelo botão Entrar): faz o onboarding agora. */
    AskQuestions,

    /** Conta que já existia: abre o app. Nada do que foi respondido antes de entrar é gravado nela. */
    OpenApp;

    companion object {
        fun decide(newAccount: Boolean, hasAnswers: Boolean, onboardingDue: Boolean, completed: Boolean): AccountEntry =
            when {
                newAccount && hasAnswers -> UseAnswers
                (newAccount || onboardingDue) && !completed -> AskQuestions
                else -> OpenApp
            }
    }
}
