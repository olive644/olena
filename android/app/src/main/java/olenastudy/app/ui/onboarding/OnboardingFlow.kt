package olenastudy.app.ui.onboarding

import androidx.activity.compose.BackHandler
import olenastudy.app.data.onboarding.RememberedAccount
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.stringResource
import olenastudy.app.ui.screens.CustomizerCategory
import olenastudy.app.ui.screens.AvatarEditor
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.domain.profile.AvatarComposition
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.IntrinsicSize
import olenastudy.app.ui.components.paperPanel
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.domain.onboarding.Institution
import olenastudy.app.domain.onboarding.OnboardingAnswer
import olenastudy.app.domain.onboarding.OnboardingConfiguration
import olenastudy.app.domain.onboarding.OnboardingConfigurations
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.screens.ProfileNameLettering

/** O que o onboarding entrega ao terminar: respostas, a configuração que elas geram e os detalhes digitados. */
class OnboardingResult(val answers: List<OnboardingAnswer>, val configuration: OnboardingConfiguration?, val details: Map<String, String>, val avatar: AvatarComposition? = null)

private enum class Phase { Entry, WelcomeBack, SignIn, Welcome, School, Chat, Calculation, CreateAccount, CreateEmail }

private enum class Stage { Typing, Ask, Reacting }

private const val PRIVACY_URL = "https://www.olenastudy.com.br/politica-de-privacidade.html"
private const val TERMS_URL = "https://www.olenastudy.com.br/termos-de-uso.html"

private val Questions: List<Pair<String, List<String>>> =
    listOf(
        "Em que fase dos estudos você está?" to listOf("Ensino médio", "Ensino superior", "Estudo por conta própria"),
        "Qual disciplina você mais tem dificuldade?" to OnboardingConfigurations.OPTIONS[1].filter { it != "Artes e tecnologia" },
        "Qual idioma você quer praticar?" to OnboardingConfigurations.OPTIONS[2].filter { it != "Outro idioma" },
        "O que você quer conquistar?" to OnboardingConfigurations.OPTIONS[3],
        "Como você prefere aprender?" to OnboardingConfigurations.OPTIONS[4],
        "Como você gosta de organizar o estudo?" to OnboardingConfigurations.OPTIONS[5],
        "Qual ritmo combina mais com você?" to OnboardingConfigurations.OPTIONS[6],
        "Quer incluir programação na sua jornada?" to OnboardingConfigurations.OPTIONS[7].filter { it != "Python e JavaScript" },
        "Quanto tempo cabe no seu dia?" to OnboardingConfigurations.OPTIONS[8],
    )

/** Ícones de cada pergunta, na ordem das opções mostradas (a primeira pergunta usa os três últimos do site). */
private val QuestionIcons: List<List<String>> =
    listOf(
        listOf("book", "graduate", "compass"),
        listOf("chat", "grammar", "calculator", "chemistry", "biology", "science", "globe", "code", "compass"),
        listOf("flag-us", "flag-br", "flag-es", "flag-jp", "flag-cn", "pause"),
        listOf("calendar", "exam", "bulb", "group"),
        listOf("visual", "audio", "writing", "practice"),
        listOf("steps", "overview"),
        listOf("focus", "breaks"),
        listOf("python", "javascript", "code-pair", "later"),
        listOf("clock-5", "clock-15", "clock-30", "calendar"),
    )

private val IntroLines = listOf("Olá! Eu sou a Olena.", "Obrigada por nos escolher para seus estudos.", "Vou te fazer algumas perguntas rápidas para personalizar seu espaço pessoal.")

internal val BlackWordmark = GlyphColors(Color(0xFF17131D), Color(0xFF0F0F14), Color(0xFF51465D), Color(0xFF211B29))
private val BrandViolet = GlyphColors(Color(0xFF7935E9), Color(0xFF4B209B), Color(0xFFA879EF), Color(0xFF562C98))

private fun optionLabel(step: Int, option: String) =
    when {
        step == 0 && option == "Ensino médio" -> "Estudante do ensino secundário"
        step == 0 && option == "Ensino superior" -> "Estudante universitário"
        option == "História e geografia" -> "História"
        else -> option
    }

private fun List<String>.toAnswers(): List<OnboardingAnswer?> =
    mapIndexed { index, value ->
        when {
            value.isEmpty() -> null
            index == OnboardingConfigurations.MULTIPLE_STEP -> OnboardingAnswer.Many(value.split("|").filter { it.isNotEmpty() })
            else -> OnboardingAnswer.One(value)
        }
    }

/**
 * Entrada e onboarding do app. Sem conta: tela de entrada, que leva a entrar ([remembered] abre "Boas-vindas de volta")
 * ou a criar conta. Criar conta passa por nome, avatar, escola e as nove perguntas, e só no fim pede o cadastro: as
 * respostas ficam em [onAnswersReady] até a conta nova existir. Com [signedIn] (conta recém-criada que ainda não
 * respondeu) são as mesmas perguntas, e [onFinish] as grava.
 */
@Composable
fun OnboardingFlow(
    signedIn: Boolean,
    saveName: suspend (String) -> Boolean,
    saveAvatar: (AvatarComposition) -> Unit,
    search: suspend (university: Boolean, name: String, city: String) -> List<Institution>,
    onFinish: (OnboardingResult) -> Unit,
    modifier: Modifier = Modifier,
    remembered: RememberedAccount? = null,
    onAnswersReady: (OnboardingResult) -> Unit = {},
) {
    // As perguntas só existem no modo claro, como no site; as telas de conta seguem o tema do app.
    val account = AuthColors(OlenaTheme.colors.isDark)
    OlenaTheme(darkTheme = false, reduceMotion = LocalReduceMotion.current, highlightSelections = LocalHighlightSelections.current) {
        OnboardingFlowContent(signedIn, remembered, account, saveName, saveAvatar, search, onAnswersReady, onFinish, modifier)
    }
}

@Composable
private fun OnboardingFlowContent(
    signedIn: Boolean,
    remembered: RememberedAccount?,
    account: AuthColors,
    saveName: suspend (String) -> Boolean,
    saveAvatar: (AvatarComposition) -> Unit,
    search: suspend (university: Boolean, name: String, city: String) -> List<Institution>,
    onAnswersReady: (OnboardingResult) -> Unit,
    onFinish: (OnboardingResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = onbColors()
    val scope = rememberCoroutineScope()
    var phase by rememberSaveable { mutableStateOf(if (signedIn) Phase.Welcome else Phase.Entry) }
    var welcome by rememberSaveable { mutableStateOf("intro") }
    var name by rememberSaveable { mutableStateOf("") }
    var avatar by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableStateOf(false) }
    var savingName by rememberSaveable { mutableStateOf(false) }
    var schoolStep by rememberSaveable { mutableStateOf("") }
    var schoolLevel by rememberSaveable { mutableStateOf("") }
    var schoolYear by rememberSaveable { mutableStateOf("") }
    var schoolName by rememberSaveable { mutableStateOf("") }
    var schoolCity by rememberSaveable { mutableStateOf("") }
    var step by rememberSaveable { mutableStateOf(0) }
    var stage by rememberSaveable { mutableStateOf(Stage.Typing) }
    var signInEmail by rememberSaveable { mutableStateOf("") }
    var emailTaken by rememberSaveable { mutableStateOf(false) }
    val answers = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf(*Array(9) { "" }) }
    val university = answers[0] == "Ensino superior"

    fun result(): OnboardingResult {
        val parsed = OnboardingConfigurations.parse(answers.toAnswers())
        val details =
            mapOf("name" to name.trim(), "avatar" to (if (avatar.isEmpty()) "" else "custom"), "schoolLevel" to schoolLevel, "schoolYear" to schoolYear, "institution" to schoolName.trim(), "municipality" to schoolCity.trim())
                .filterValues { it.isNotEmpty() }
        return OnboardingResult(parsed ?: emptyList(), parsed?.let { OnboardingConfigurations.prepare(it) }, details, AvatarComposition.decode(avatar))
    }

    fun startCreating() {
        welcome = "intro"
        phase = Phase.Welcome
    }
    fun signInInstead(email: String = "", taken: Boolean = false) {
        signInEmail = email
        emailTaken = taken
        phase = Phase.SignIn
    }
    fun backToQuestions() {
        phase = Phase.Chat
        stage = Stage.Ask
    }
    // Fica pronto enquanto a pessoa escolhe como criar a conta (e volta a ficar se a tela for recriada).
    LaunchedEffect(phase) {
        if (!signedIn && phase in listOf(Phase.CreateAccount, Phase.CreateEmail, Phase.SignIn) && answers.all { it.isNotEmpty() }) onAnswersReady(result())
    }
    BackHandler(enabled = !signedIn && phase != Phase.Entry) {
        when (phase) {
            Phase.CreateEmail -> phase = Phase.CreateAccount
            Phase.CreateAccount -> backToQuestions()
            Phase.Chat -> if (step > 0) { step -= 1; stage = Stage.Ask } else { welcome = "avatar"; phase = Phase.Welcome }
            Phase.School -> { schoolStep = ""; backToQuestions() }
            Phase.Welcome -> when (welcome) { "avatar" -> welcome = "name"; "name" -> welcome = "intro"; else -> phase = Phase.Entry }
            else -> phase = Phase.Entry
        }
    }

    when (phase) {
        Phase.Entry -> EntryScreen(onSignIn = { if (remembered != null) phase = Phase.WelcomeBack else signInInstead() }, onCreate = { startCreating() })
        Phase.WelcomeBack ->
            if (remembered != null) WelcomeBackScreen(account, remembered, onPassword = { signInInstead(remembered.email) }, onSwitch = { signInInstead() }, onBack = { phase = Phase.Entry })
        Phase.SignIn ->
            SignInScreen(account, signInEmail, if (emailTaken) stringResource(R.string.account_err_email_in_use) else null, onRegister = { startCreating() }, onBack = { phase = Phase.Entry })
        Phase.CreateAccount -> CreateAccountScreen(account, onEmail = { phase = Phase.CreateEmail }, onBack = { backToQuestions() })
        Phase.CreateEmail -> CreateEmailScreen(account, name.trim(), onExisting = { signInInstead(it, taken = true) }, onBack = { phase = Phase.CreateAccount })
        else -> Column(modifier.fillMaxSize().background(c.page).windowInsetsPadding(WindowInsets.systemBars).imePadding()) {
        Header(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp))
        Box(Modifier.weight(1f).fillMaxWidth().popIn(key = phase.name + welcome + schoolStep, rise = 16.dp, from = .97f, tilt = 0f, duration = 380, peak = 1.1f)) {
            when (phase) {
                Phase.Welcome ->
                    WelcomeScreen(
                        step = welcome, name = name, onName = { name = it; nameError = false }, avatar = AvatarComposition.decode(avatar) ?: LocalOwnAvatar.current ?: AvatarComposition.Default, onAvatar = { avatar = it.encode() }, saving = savingName, error = nameError,
                        onBack = { welcome = if (welcome == "avatar") "name" else "intro" },
                        onNext = {
                            when (welcome) {
                                "intro" -> welcome = "name"
                                "name" -> if (!signedIn) welcome = "avatar" else {
                                    savingName = true
                                    scope.launch {
                                        val saved = saveName(name.trim())
                                        savingName = false
                                        if (saved) welcome = "avatar" else nameError = true
                                    }
                                }
                                else -> {
                                    val look = AvatarComposition.decode(avatar) ?: AvatarComposition.Default
                                    avatar = look.encode()
                                    if (signedIn) saveAvatar(look)
                                    phase = Phase.Chat; stage = Stage.Typing
                                }
                            }
                        },
                    )
                Phase.School ->
                    SchoolScreen(
                        step = schoolStep, university = university, level = schoolLevel, year = schoolYear, name = schoolName, city = schoolCity,
                        onLevel = { if (schoolLevel != it) schoolYear = ""; schoolLevel = it },
                        onYear = { schoolYear = it },
                        onName = { schoolName = it },
                        onCity = { schoolCity = it },
                        search = search,
                        onBack = {
                            if (schoolStep == "level" && schoolLevel == "Ensino fundamental") answers[0] = "Ensino médio"
                            when {
                                schoolStep == "school" && !university -> schoolStep = "year"
                                schoolStep == "year" -> schoolStep = "level"
                                else -> { schoolStep = ""; phase = Phase.Chat; stage = Stage.Ask }
                            }
                        },
                        onSkip = { schoolName = ""; schoolStep = ""; step = 1; stage = Stage.Typing; phase = Phase.Chat },
                        onNext = {
                            when (schoolStep) {
                                "level" -> { schoolName = ""; schoolCity = ""; answers[0] = if (schoolLevel == "Ensino fundamental") schoolLevel else "Ensino médio"; schoolStep = "year" }
                                "year" -> schoolStep = "school"
                                else -> { schoolStep = ""; step = 1; stage = Stage.Typing; phase = Phase.Chat }
                            }
                        },
                    )
                Phase.Chat ->
                    ChatScreen(
                        step = step, stage = stage, answers = answers, withIntro = false,
                        canGoBack = true,
                        onStage = { stage = it },
                        onChoose = { option ->
                            if (stage == Stage.Ask) {
                                if (step == OnboardingConfigurations.MULTIPLE_STEP) {
                                    val selected = answers[step].split("|").filter { it.isNotEmpty() }
                                    answers[step] = (if (option in selected) selected - option else selected + option).joinToString("|")
                                } else answers[step] = option
                            }
                        },
                        onBack = {
                            if (step > 0) { step -= 1; stage = Stage.Ask }
                            else { welcome = "avatar"; phase = Phase.Welcome }
                        },
                        onNext = {
                            when {
                                step == 0 && (answers[0] == "Ensino médio" || answers[0] == "Ensino fundamental") -> { schoolStep = "level"; phase = Phase.School }
                                step == 0 && university -> { schoolName = ""; schoolCity = ""; schoolStep = "school"; phase = Phase.School }
                                else -> stage = Stage.Reacting
                            }
                        },
                        onAdvance = { if (step >= Questions.lastIndex) phase = Phase.Calculation else { step += 1; stage = Stage.Typing } },
                    )
                Phase.Calculation -> CalculationScreen(onDone = { if (signedIn) onFinish(result()) else phase = Phase.CreateAccount })
                else -> Unit
            }
        }
    }
    }
}

@Composable
private fun Header(modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.art_olena_favicon), null, Modifier.size(26.dp))
        Spacer(Modifier.size(8.dp))
        ProfileNameLettering("OlenaStudy", Modifier, 20.dp, heading = false, colors = BlackWordmark)
    }
}

@Composable
private fun WelcomeScreen(step: String, name: String, onName: (String) -> Unit, avatar: AvatarComposition, onAvatar: (AvatarComposition) -> Unit, saving: Boolean, error: Boolean, onBack: () -> Unit, onNext: () -> Unit) {
    val c = onbColors()
    var line by rememberSaveable { mutableStateOf(0) }
    val text = IntroLines[line]
    val typed = typedLength(text, line)
    val complete = typed >= text.length
    LaunchedEffect(line, complete, step) {
        if (step != "intro" || line >= IntroLines.lastIndex || !complete) return@LaunchedEffect
        delay(1250)
        line += 1
    }
    val ready = step != "intro" || (line == IntroLines.lastIndex && complete)
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (step != "avatar") {
                OlenaArt(Modifier.size(190.dp), talking = true)
                Spacer(Modifier.height(12.dp))
                Box(Modifier.height(96.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.Center) {
                    OlenaBubble {
                        if (step == "name") {
                            val trimmed = name.trim()
                            if (trimmed.isEmpty()) AccentText("Como devo te chamar?", 0, 18f, weight = FontWeight.Bold, textAlign = TextAlign.Center)
                            else AccentText("Prazer em te conhecer, $trimmed!", 4, 18f, weight = FontWeight.Bold, textAlign = TextAlign.Center)
                        } else AccentText(text.take(typed), 4, 18f, weight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
                if (step == "name") {
                    Spacer(Modifier.height(14.dp))
                    OnbField(name, onName, "Como devo te chamar?", Modifier.fillMaxWidth(), maxLength = 40, enabled = !saving, imeAction = ImeAction.Done, onDone = { if (name.isNotBlank() && !saving) onNext() })
                }
            } else {
                AvatarStep(avatar, onAvatar)
            }
            if (error) Text("Não foi possível salvar seu nome. Tente novamente.", Modifier.padding(top = 10.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (c.isDark) Color(0xFFFF9C9C) else Color(0xFFB3261E))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step != "intro") OnbButton("Voltar", arrow = false, onClick = onBack)
            if (ready) OnbButton(if (step == "intro") "Prosseguir" else "Avançar", Modifier.weight(1f), primary = true, arrow = true, enabled = !saving && (step != "name" || name.isNotBlank()) && true, onClick = onNext)
        }
    }
}

/**
 * "Personalize seu visual!" com a personalização nova: o avatar montado por peças (pele, cabelo, expressão, roupa e
 * acessório), o mesmo editor do Perfil. Fica só neste aparelho; a conta ainda não guarda o avatar montado.
 */
@Composable
private fun AvatarStep(avatar: AvatarComposition, onAvatar: (AvatarComposition) -> Unit) {
    val c = onbColors()
    val categories = CustomizerCategory.entries.filter { it.avatarPart }
    var category by rememberSaveable { mutableStateOf(categories.first().name) }
    val current = categories.firstOrNull { it.name == category } ?: categories.first()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Personalize seu visual!", Modifier.semantics { heading() }.padding(vertical = 8.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 26.sp, color = c.text, textAlign = TextAlign.Center)
        val reduced = LocalReduceMotion.current
        val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(avatar) {
            if (reduced) return@LaunchedEffect
            bounce.snapTo(.93f)
            bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .35f, stiffness = 380f))
        }
        AvatarView(avatar, Modifier.height(150.dp).width(116.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }, AvatarFraming.Bust, "Seu avatar")
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { item ->
                val on = item == current
                val label = stringResource(item.label)
                Box(
                    Modifier.weight(1f).height(52.dp).semantics { contentDescription = label; this.selected = on }
                        .onbPanel(if (on) Color(0xFFFACC15) else c.chip, if (on) Color(0xFFB88C13) else c.chipBase, Color.Transparent, Color.Transparent, if (on) Color(0xFFE5B80B) else c.chipLine, RoundedCornerShape(6.dp, 14.dp, 7.dp, 12.dp), 12.dp, 0.dp, 3.dp)
                        .clickable(role = Role.Tab) { category = item.name },
                    contentAlignment = Alignment.Center,
                ) { Image(painterResource(item.icon), null, Modifier.size(30.dp)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.popIn(key = current, rise = 14.dp, from = .96f, tilt = 0f, duration = 360)) { AvatarEditor(avatar, onAvatar, current) }
    }
}

@Composable
private fun ChatScreen(
    step: Int, stage: Stage, answers: List<String>, withIntro: Boolean, canGoBack: Boolean,
    onStage: (Stage) -> Unit, onChoose: (String) -> Unit, onBack: () -> Unit, onNext: () -> Unit, onAdvance: () -> Unit,
) {
    val c = onbColors()
    val reduced = LocalReduceMotion.current
    val (title, options) = Questions[step]
    // Como `seen` do site: pergunta que já passou não espera a Olena digitar de novo ao voltar.
    val seen = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    val titled = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    LaunchedEffect(step, stage) {
        when (stage) {
            Stage.Typing -> { if (!reduced && step !in seen) delay(if (step == 0) 1500 else 650); if (step !in seen) seen.add(step); onStage(Stage.Ask) }
            Stage.Reacting -> { if (!reduced) delay(700); onAdvance() }
            Stage.Ask -> Unit
        }
    }
    val typed = typedLength(title, step, skip = step in titled)
    LaunchedEffect(step, typed) { if (typed >= title.length && step !in titled) titled.add(step) }
    val selected = answers[step].split("|").filter { it.isNotEmpty() }
    val ready = answers[step].isNotEmpty()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().leaving(stage == Stage.Reacting).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OlenaArt(Modifier.size(120.dp).align(Alignment.CenterHorizontally), talking = stage != Stage.Ask, description = "Olena lendo um livro roxo")
            if (step == 0 && withIntro) {
                OlenaBubble { Text("Oi! Eu sou a Olena, sua assistente de estudos.", fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp, color = c.text) }
                OlenaBubble { Text("Vou te fazer ${Questions.size} perguntas rápidas para deixar o OlenaStudy com o seu jeito.", fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp, color = c.text) }
            }
            if (stage == Stage.Ask) {
                OlenaBubble(Modifier.semantics { heading() }) { AccentText(title.take(typed), 3, 19f) }
                options.chunked(2).forEachIndexed { rowIndex, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEachIndexed { column, option ->
                            val index = rowIndex * 2 + column
                            OnbChoice(
                                optionLabel(step, option), option in selected || (step == 0 && answers[0] == "Ensino fundamental" && option == "Ensino médio"),
                                Modifier.weight(1f), icon = OnboardingArt.icon(QuestionIcons[step].getOrElse(index) { "compass" }), index = index, onClick = { onChoose(option) },
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(c.bar).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canGoBack) OnbButton("Voltar", enabled = stage != Stage.Reacting, arrow = false, onClick = onBack)
            Spacer(Modifier.weight(1f))
            if (stage == Stage.Ask) OnbButton("Avançar", primary = true, arrow = true, enabled = ready, onClick = onNext)
        }
    }
}

@Composable
private fun SchoolScreen(
    step: String, university: Boolean, level: String, year: String, name: String, city: String,
    onLevel: (String) -> Unit, onYear: (String) -> Unit, onName: (String) -> Unit, onCity: (String) -> Unit,
    search: suspend (Boolean, String, String) -> List<Institution>, onBack: () -> Unit, onSkip: () -> Unit, onNext: () -> Unit,
) {
    val c = onbColors()
    val title =
        when (step) {
            "level" -> "Qual modalidade você cursa?"
            "year" -> "Em que ano você está?"
            else -> if (university) "Em qual universidade você estuda?" else "Onde você estuda?"
        }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val tiles = step != "school"
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = if (tiles) Arrangement.spacedBy(24.dp, Alignment.CenterVertically) else Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, Modifier.semantics { heading() }.padding(top = if (tiles) 0.dp else 8.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 34.sp, color = c.text, textAlign = TextAlign.Center)
            if (step == "school") {
                val label = if (university) "Nome da universidade" else "Nome da escola"
                Column(Modifier.widthIn(max = 320.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OnbField(name, onName, label, Modifier.fillMaxWidth(), leading = { Image(painterResource(R.drawable.art_onb_icon_profile_search), null, Modifier.size(22.dp)) })
                    OnbField(city, onCity, "Município", Modifier.fillMaxWidth(), leading = { PinIcon() })
                }
                val matches by produceState(emptyList<Institution>(), name, city, university) {
                    delay(250)
                    value = search(university, name, city)
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (name.isBlank() && city.isBlank() && matches.isNotEmpty()) Text("Recomendadas", Modifier.semantics { heading() }, fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 22.sp, color = c.text)
                    matches.chunked(2).forEachIndexed { rowIndex, row ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEachIndexed { column, item ->
                                OnbChoice(
                                    item.title, name == item.name, Modifier.weight(1f).fillMaxHeight(), sub = "${item.city} · ${item.state}", onClick = { onName(item.name) },
                                    leading = { InstitutionIcon((rowIndex * 2 + column) % 5) },
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                val options =
                    if (step == "level") listOf("Ensino fundamental", "Ensino médio", "Bacharelado Internacional")
                    else (if (level != "Ensino médio") listOf("6º ano", "7º ano", "8º ano", "9º ano") else emptyList()) +
                        (if (level != "Ensino fundamental") listOf("1º ano do médio", "2º ano do médio", "3º ano do médio") else emptyList())
                options.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { option ->
                            val index = options.indexOf(option)
                            val icon = if (step == "level") listOf("school", "book", "graduate")[index] else "year-${option[0]}"
                            SchoolTile(option, option == (if (step == "level") level else year), Modifier.weight(1f), OnboardingArt.icon(icon)) { if (step == "level") onLevel(option) else onYear(option) }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(c.bar).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OnbButton("Voltar", arrow = false, onClick = onBack)
            Spacer(Modifier.weight(1f))
            if (step == "school") OnbButton("Ignorar", onClick = onSkip)
            OnbButton(
                "Avançar", primary = true, arrow = true,
                enabled = when (step) { "level" -> level.isNotEmpty(); "year" -> year.isNotEmpty(); else -> name.isNotBlank() }, onClick = onNext,
            )
        }
    }
}

/** Ladrilho quadrado do site (`onboarding__school-tiles`): rótulo no alto e o ícone de papel inclinado, cortado no canto de baixo. */
@Composable
private fun SchoolTile(label: String, selected: Boolean, modifier: Modifier, icon: Int, onClick: () -> Unit) {
    val c = onbColors()
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier.popIn(rise = 14.dp, from = .92f, tilt = 0f, duration = 400).pressable(source).aspectRatio(1f).semantics { this.selected = selected }
            .onbPanel(if (selected) c.chipSelected else c.chip, if (selected) c.chipSelectedBase else c.chipBase, Color.Transparent, Color.Transparent, if (selected) c.chipSelectedLine else c.chipLine, RoundedCornerShape(6.dp, 18.dp, 7.dp, 14.dp), 14.dp, 0.dp, 4.dp)
            .clip(RoundedCornerShape(6.dp, 18.dp, 7.dp, 14.dp))
            .clickable(source, null, role = Role.Button, onClick = onClick).padding(12.dp),
    ) {
        Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 17.sp, color = c.text)
        Image(painterResource(icon), null, Modifier.align(Alignment.BottomStart).offset(x = (-24).dp, y = 24.dp).size(64.dp).graphicsLayer { rotationZ = -22f })
    }
}

private val InstitutionColors = listOf(Color(0xFF7433E0), Color(0xFFA14826), Color(0xFFB32D65), Color(0xFF235DC1), Color(0xFF16806B))

/** O prédio do site (`onboarding__institution-icon`), na cor que cada posição da lista recebe. */
@Composable
private fun InstitutionIcon(color: Int) {
    androidx.compose.foundation.Canvas(Modifier.size(26.dp)) {
        val scale = size.width / 24f
        fun path(data: String) = androidx.compose.ui.graphics.vector.PathParser().parsePathString(data).toPath().also { it.transform(androidx.compose.ui.graphics.Matrix().apply { scale(scale, scale) }) }
        drawPath(path("m2 8 10-6 10 6v2H2zM3 20h18v3H3zM5 11h3v8H5zM10.5 11h3v8h-3zM16 11h3v8h-3z"), InstitutionColors[color])
        drawPath(path("m2 8 10-6v3L5 9H2z"), Color(0xA6FFF9EF))
    }
}

/** O alfinete do campo "Município", como o SVG do site. */
@Composable
private fun PinIcon() {
    androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
        val scale = size.width / 24f
        fun path(data: String) = androidx.compose.ui.graphics.vector.PathParser().parsePathString(data).toPath().also { it.transform(androidx.compose.ui.graphics.Matrix().apply { scale(scale, scale) }) }
        drawPath(path("m12 23-8-11 1-6 7-5 7 5 1 6Z"), Color(0xFF7433E0))
        drawPath(path("M12 1 5 6l-1 6 8 11V1Z"), Color(0xFFB88CF9))
        drawCircle(Color(0xFFFFF9EF), 3f * scale, androidx.compose.ui.geometry.Offset(12f * scale, 9f * scale))
    }
}

@Composable
private fun CalculationScreen(onDone: () -> Unit) {
    val c = onbColors()
    val reduced = LocalReduceMotion.current
    var progress by rememberSaveable { mutableStateOf(if (reduced) 100 else 0) }
    LaunchedEffect(Unit) {
        while (progress < 100) { delay(35); progress = (progress + 2).coerceAtMost(100) }
        delay(if (reduced) 0 else 850)
        onDone()
    }
    val label = "A Olena está preparando suas preferências"
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(200.dp).semantics { contentDescription = "$label: $progress%" }, contentAlignment = Alignment.Center) {
            val track = Color(0xFF6B4A99)
            val disc = if (c.isDark) Color(0xFF261F2D) else Color(0xFF261F2D)
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 16.dp.toPx()
                val arc = Size(size.width - stroke, size.height - stroke)
                drawCircle(disc, size.width / 2 - stroke, center)
                drawArc(track, 0f, 360f, false, Offset(stroke / 2, stroke / 2), arc, style = Stroke(stroke))
                drawArc(Color(0xFFFACC15), -90f, 360f * progress / 100f, false, Offset(stroke / 2, stroke / 2), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PaperDigits(progress.toString(), digitHeight = 46.dp, darkDigits = true)
                Text("%", Modifier.padding(start = 4.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = Color(0xFFFACC15))
            }
        }
        Spacer(Modifier.height(24.dp))
        AccentText("$label…", 2, 24f, Modifier.fillMaxWidth().semantics { heading() }, weight = FontWeight.SemiBold, textAlign = TextAlign.Start)
        Spacer(Modifier.height(16.dp))
        listOf("Respostas recebidas" to true, "Configurando seu espaço de estudos" to (progress >= 40), "Abrindo o OlenaStudy" to (progress == 100)).forEach { (text, done) ->
            OlenaBubble(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    AccentText(text, 2, 14f, Modifier.weight(1f), weight = FontWeight.Bold)
                    if (done) Image(painterResource(R.drawable.art_onb_check), null, Modifier.size(24.dp)) else Spacer(Modifier.size(24.dp))
                }
            }
        }
    }
}
