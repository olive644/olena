package olenastudy.app.data.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountEntryTest {
    @Test fun existingAccountNeverReceivesAnswers() {
        // Respondeu tudo antes de descobrir que já tinha conta: abre o app e as respostas são descartadas.
        listOf(true, false).forEach { answered ->
            listOf(true, false).forEach { completed ->
                assertEquals(AccountEntry.OpenApp, AccountEntry.decide(newAccount = false, hasAnswers = answered, onboardingDue = false, completed = completed))
            }
        }
    }

    @Test fun newAccountUsesTheAnswers() {
        assertEquals(AccountEntry.UseAnswers, AccountEntry.decide(newAccount = true, hasAnswers = true, onboardingDue = false, completed = false))
    }

    @Test fun newAccountWithoutAnswersIsAsked() {
        assertEquals(AccountEntry.AskQuestions, AccountEntry.decide(newAccount = true, hasAnswers = false, onboardingDue = false, completed = false))
        // O app fechou no meio das perguntas: elas voltam na próxima abertura.
        assertEquals(AccountEntry.AskQuestions, AccountEntry.decide(newAccount = false, hasAnswers = false, onboardingDue = true, completed = false))
        assertEquals(AccountEntry.OpenApp, AccountEntry.decide(newAccount = false, hasAnswers = false, onboardingDue = true, completed = true))
    }
}
