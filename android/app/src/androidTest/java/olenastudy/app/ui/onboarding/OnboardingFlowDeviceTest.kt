package olenastudy.app.ui.onboarding

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.account.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.domain.onboarding.OnboardingAnswer
import olenastudy.app.domain.onboarding.OnboardingConfigurations
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * O onboarding no aparelho, do começo ao fim: sem conta (capa, perguntas, cálculo e convite para entrar) e com conta
 * (nome, avatar e a escola). Com movimento reduzido as pausas da conversa somem, mas as trocas de tela são as reais.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class OnboardingFlowDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val runtime by lazy { sampleRuntime() }
    private var result: OnboardingResult? = null
    private var savedName: String? = null
    private var savedAvatar: olenastudy.app.domain.profile.AvatarComposition? = null

    /** Conta de exemplo, sem rede, sem Google e sem cofre real. O cadastro responde como um e-mail que já tem conta. */
    private fun sampleRuntime(): AccountRuntime {
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                val code = if ("accounts:signUp" in request.url) "EMAIL_EXISTS" else "INVALID_LOGIN_CREDENTIALS"
                return HttpResponse(400, """{"error":{"message":"$code"}}""")
            }
        }
        val config = AccountConfig("example-key", "example-project", "https://example.firebaseio.com")
        val vault = object : SessionVault {
            override suspend fun load(): StoredSession? = null
            override suspend fun save(session: StoredSession) = error("nada")
            override suspend fun clear() = Unit
        }
        val session = AccountSessionManager(config, FirebaseAuthApi(config, transport), vault)
        val social = ProfileSocialApi(config, transport, session)
        return AccountRuntime(session, social, AccountDataRepository(session, social, AccountStateApi(config, transport, session)), CoroutineScope(SupervisorJob() + Dispatchers.Main))
    }

    private var ready: OnboardingResult? = null

    /** Cada abertura é uma tela nova: sem isso a anterior devolveria o passo salvo. */
    private var openings = 0

    private fun open(dark: Boolean, signedIn: Boolean, reduceMotion: Boolean = true, remembered: olenastudy.app.data.onboarding.RememberedAccount? = null) {
        val opening = ++openings
        compose.activity.runOnUiThread {
            compose.activity.setContent {
              androidx.compose.runtime.key(opening) {
                OlenaTheme(darkTheme = dark, reduceMotion = reduceMotion) {
                  CompositionLocalProvider(LocalAccountRuntime provides runtime) {
                    OnboardingFlow(
                        signedIn = signedIn,
                        saveName = { savedName = it; true },
                        saveAvatar = { savedAvatar = it },
                        search = { university, name, city -> searchInstitutions(context, university, name, city) },
                        onFinish = { result = it },
                        remembered = remembered,
                        onAnswersReady = { ready = it },
                    )
                  }
                }
              }
            }
        }
    }

    private fun click(text: String) {
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText(text), 10_000)
        compose.onNodeWithText(text).performClick()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val folder = File(context.getExternalFilesDir(null), "onboarding-proof").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shotWindow(name: String) {
        val folder = File(context.getExternalFilesDir(null), "onboarding-proof").apply { mkdirs() }
        Thread.sleep(900)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText(text, substring = true), 20_000)

    private fun clickPart(text: String) {
        waitFor(text)
        compose.onNode(androidx.compose.ui.test.hasText(text, substring = true) and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick()
    }

    private fun signInScreens(dark: Boolean) {
        val theme = if (dark) "dark" else "light"
        open(dark = dark, signedIn = false)
        waitFor("Criar nova conta")
        shotWindow("entry-$theme")
        click("Entrar")
        waitFor("Vamos voltar a estudar")
        shotWindow("sign-in-$theme")
    }

    @Test fun enter_without_a_remembered_account_opens_the_full_sign_in_screen() {
        signInScreens(dark = false)
    }

    @Test fun enter_with_a_remembered_account_welcomes_it_back() {
        for (dark in listOf(false, true)) {
            open(dark = dark, signedIn = false, remembered = olenastudy.app.data.onboarding.RememberedAccount("Maria", "maria@example.com", false))
            waitFor("Criar nova conta")
            click("Entrar")
            waitFor("Trocar para outra conta existente")
            shotWindow("welcome-back-" + if (dark) "dark" else "light")
            click("Entrar")
            // Conta de e-mail: vai ao formulário com o e-mail já preenchido.
            waitFor("maria@example.com")
        }
        open(dark = true, signedIn = false, remembered = olenastudy.app.data.onboarding.RememberedAccount("Maria", "maria@example.com", false))
        waitFor("Criar nova conta")
        click("Entrar")
        click("Trocar para outra conta existente")
        waitFor("Vamos voltar a estudar")
        shotWindow("sign-in-dark")
        assertEquals(0, compose.onAllNodesWithText("maria@example.com").fetchSemanticsNodes().size)
    }

    @Test fun creating_an_account_asks_everything_first_and_never_touches_an_existing_one() {
        open(dark = false, signedIn = false)
        click("Criar nova conta")
        click("Prosseguir")
        waitFor("Como devo te chamar?")
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Maria")
        click("Avançar")
        waitFor("Personalize seu visual!")
        click("Avançar")
        click("Estudo por conta própria"); click("Avançar")
        answerRest()
        waitFor("Continuar com e-mail")
        shotWindow("create-account-light")
        compose.waitUntil(5_000) { ready != null }
        assertEquals("Maria", ready!!.details["name"])
        assertEquals(OnboardingAnswer.One("15 minutos"), ready!!.answers[8])
        // Antes de a conta existir nada é salvo nela.
        assertEquals(null, savedName)
        assertEquals(null, result)
        click("Continuar com e-mail")
        waitFor("Crie sua conta")
        compose.onNodeWithContentDescription("E-mail").performTextInput("maria@example.com")
        compose.onNodeWithContentDescription("Senha (8 caracteres ou mais)").performTextInput("senha-de-teste")
        shotWindow("create-email-light")
        clickPart("Criar conta")
        waitFor("Já existe uma conta com este e-mail")
        shotWindow("email-taken-light")
        assertEquals(null, result)
    }

    @Test fun olena_is_animated_with_rive_when_motion_is_allowed() {
        open(dark = false, signedIn = true, reduceMotion = false)
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Prosseguir"), 60_000)
        shotWindow("olena-rive-chat")
        click("Prosseguir")
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Como devo te chamar?"), 20_000)
        Thread.sleep(1500)
        shotWindow("olena-rive-a")
        Thread.sleep(700)
        shotWindow("olena-rive-b")
    }

    private fun answerRest() {
        // Perguntas 2 a 9, sempre uma opção e Avançar.
        for (option in listOf("Matemática", "Inglês", "Criar uma rotina")) { click(option); click("Avançar") }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Praticando"), 10_000); shot("question-5")
        click("Visual"); click("Praticando"); click("Avançar")
        for (option in listOf("Passo a passo", "Foco contínuo", "Python", "15 minutos")) { click(option); click("Avançar") }
    }

    @Test fun with_an_account_the_name_the_avatar_and_the_school_are_collected_in_light_even_when_the_app_is_dark() {
        open(dark = true, signedIn = true)
        click("Prosseguir")
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Como devo te chamar?"), 10_000)
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Maria")
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Prazer em te conhecer,", substring = true), 10_000)
        shot("name-dark")
        click("Avançar")
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Personalize seu visual!"), 10_000)
        assertEquals("Maria", savedName)
        shot("avatar-dark")
        compose.onNodeWithContentDescription("Cabelo").performClick()
        compose.waitForIdle()
        shot("avatar-hair-dark")
        click("Avançar")
        assertTrue(savedAvatar != null)
        // Ensino médio: modalidade, ano e a busca de escola com resultado real do catálogo.
        click("Estudante do ensino secundário")
        shot("question-1-dark")
        click("Avançar")
        click("Ensino médio"); click("Avançar")
        click("1º ano do médio"); shot("year-dark"); click("Avançar")
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Onde você estuda?"), 10_000)
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Recomendadas"), 20_000)
        shot("school-dark")
        compose.onAllNodesWithText(" · ", substring = true)[0].performClick()
        click("Avançar")
        answerRest()
        compose.waitUntil(20_000) { result != null }
        val done = result!!
        assertEquals("Maria", done.details["name"])
        assertEquals("custom", done.details["avatar"])
        assertEquals("Ensino médio", done.details["schoolLevel"])
        assertEquals("1º ano do médio", done.details["schoolYear"])
        assertTrue(done.details["institution"].orEmpty().isNotEmpty())
        assertEquals(OnboardingAnswer.One("Ensino médio"), done.answers[0])
    }
}
