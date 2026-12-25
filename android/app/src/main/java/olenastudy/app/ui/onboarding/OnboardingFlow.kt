package olenastudy.app.ui.onboarding

import androidx.compose.runtime.mutableIntStateOf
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
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.ui.screens.valueOf
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.plan.Lettering
import androidx.compose.foundation.layout.ColumnScope

/** O que o onboarding entrega ao terminar: respostas, a configuração que elas geram e os detalhes digitados. */
class OnboardingResult(val answers: List<OnboardingAnswer>, val configuration: OnboardingConfiguration?, val details: Map<String, String>, val avatar: AvatarComposition? = null)

private enum class Phase { Entry, WelcomeBack, SignIn, Questions, CreateAccount, CreateEmail }

private const val PRIVACY_URL = "https://www.olenastudy.com.br/politica-de-privacidade.html"
private const val TERMS_URL = "https://www.olenastudy.com.br/termos-de-uso.html"

/** As perguntas que montam o espaço, com quantas palavras vêm em destaque. */
private val Questions: Map<OnbStep, Pair<String, Int>> =
    mapOf(
        OnbStep.Learn to ("Como você prefere aprender?" to 2),
        OnbStep.Subject to ("Em qual disciplina você tem mais dificuldade?" to 3),
        OnbStep.Language to ("Qual idioma você quer praticar?" to 2),
        OnbStep.Start to ("Por onde você quer começar?" to 2),
        OnbStep.Organize to ("Como você gosta de organizar o estudo?" to 1),
        OnbStep.Rhythm to ("Qual ritmo combina mais com você?" to 2),
        OnbStep.Code to ("Quer incluir programação na sua jornada?" to 3),
        OnbStep.Time to ("Quanto tempo cabe no seu dia?" to 2),
    )

private val PhaseIds = listOf("Ensino médio", "Ensino superior", "Estudo por conta própria")

/** Em cada frase da apresentação ela se mexe de um jeito. */
private val IntroMoves = listOf(listOf(OlenaMove.Rock, OlenaMove.Proud), listOf(OlenaMove.Think, OlenaMove.Curious))

private val IntroLines = listOf("Olá! Eu sou a Olena.", "Obrigada por nos escolher para seus estudos.", "Vou te fazer algumas perguntas rápidas para personalizar seu espaço pessoal.")


private fun phaseLabel(option: String) = when (option) { "Ensino médio" -> "Estudante do ensino secundário"; "Ensino superior" -> "Estudante universitário"; else -> option }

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
 * ou a criar conta. Criar conta passa pelas telas de [OnbPath], e só no fim pede o cadastro: as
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
    onNotify: (NotifyChoice) -> Unit = {},
) {
    // Da entrada ao fim do cadastro tudo é claro, também com o app no tema escuro.
    OlenaTheme(darkTheme = false, reduceMotion = LocalReduceMotion.current, highlightSelections = LocalHighlightSelections.current) {
        OnbSoundStage { OnboardingFlowContent(signedIn, remembered, saveName, saveAvatar, search, onAnswersReady, onFinish, onNotify, modifier) }
    }
}

@Composable
private fun OnboardingFlowContent(
    signedIn: Boolean,
    remembered: RememberedAccount?,
    saveName: suspend (String) -> Boolean,
    saveAvatar: (AvatarComposition) -> Unit,
    search: suspend (university: Boolean, name: String, city: String) -> List<Institution>,
    onAnswersReady: (OnboardingResult) -> Unit,
    onFinish: (OnboardingResult) -> Unit,
    onNotify: (NotifyChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val account = AuthColors
    val scope = rememberCoroutineScope()
    var phase by rememberSaveable { mutableStateOf(if (signedIn) Phase.Questions else Phase.Entry) }
    var step by rememberSaveable { mutableStateOf(OnbStep.Intro) }
    var name by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("") }
    var avatar by rememberSaveable { mutableStateOf("") }
    var nameError by rememberSaveable { mutableStateOf(false) }
    var savingName by rememberSaveable { mutableStateOf(false) }
    var wish by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("") }
    var schoolLevel by rememberSaveable { mutableStateOf("") }
    var schoolYear by rememberSaveable { mutableStateOf("") }
    var schoolName by rememberSaveable { mutableStateOf("") }
    var schoolCity by rememberSaveable { mutableStateOf("") }
    var signInEmail by rememberSaveable { mutableStateOf("") }
    var emailTaken by rememberSaveable { mutableStateOf(false) }
    var openGoogle by rememberSaveable { mutableStateOf(false) }
    val answers = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf(*Array(9) { "" }) }
    val university = answers[0] == "Ensino superior"

    fun result(): OnboardingResult {
        val parsed = OnboardingConfigurations.parse(answers.toAnswers())
        val details =
            mapOf("name" to name.trim(), "gender" to genderDetail(gender), "avatar" to (if (avatar.isEmpty()) "" else "custom"), "schoolLevel" to schoolLevel, "schoolYear" to schoolYear, "wish" to wish, "streakGoal" to goal, "institution" to schoolName.trim(), "municipality" to schoolCity.trim())
                .filterValues { it.isNotEmpty() }
        return OnboardingResult(parsed ?: emptyList(), parsed?.let { OnboardingConfigurations.prepare(it) }, details, AvatarComposition.decode(avatar))
    }

    fun startCreating() {
        step = OnbStep.Intro
        phase = Phase.Questions
    }
    fun signInInstead(email: String = "", taken: Boolean = false) {
        signInEmail = email
        emailTaken = taken
        phase = Phase.SignIn
    }
    fun backToQuestions() {
        phase = Phase.Questions
        step = OnbStep.Time
    }
    // Fica pronto enquanto a pessoa escolhe como criar a conta (e volta a ficar se a tela for recriada).
    LaunchedEffect(phase) {
        if (!signedIn && phase in listOf(Phase.CreateAccount, Phase.CreateEmail, Phase.SignIn) && answers.all { it.isNotEmpty() }) onAnswersReady(result())
    }
    // Conta que já entrou não tem para onde voltar antes da primeira tela.
    val canGoBack = phase != Phase.Entry && step != OnbStep.Prepare && !(signedIn && phase == Phase.Questions && step == OnbStep.Intro)
    val sounds = LocalOnbSounds.current
    // A nota da melodia acompanha a barra, e as cenas têm o som pronto uma tela antes.
    sounds?.place = OnbPath.note(step, answers[0])
    LaunchedEffect(step) {
        when (step) {
            OnbStep.Commit -> sounds?.warm("onb-torch", OnboardingSounds::torch)
            OnbStep.Torch -> sounds?.warm("onb-notify") { OnboardingSounds.notify(NOTIFY_S) }
            OnbStep.Prepare -> sounds?.warm("onb-account", OnboardingSounds::account)
            else -> Unit
        }
    }
    fun goBack() {
        sounds?.stop()
        sounds?.play("onb-back", OnboardingSounds::back)
        when (phase) {
            Phase.CreateEmail -> phase = Phase.CreateAccount
            Phase.CreateAccount -> backToQuestions()
            Phase.Questions -> OnbPath.back(step, answers[0]).let { if (it == null) phase = Phase.Entry else step = it }
            else -> phase = Phase.Entry
        }
    }
    fun goNext() {
        val next = OnbPath.next(step, answers[0])
        if (next != null) step = next else if (signedIn) onFinish(result()) else phase = Phase.CreateAccount
    }
    fun choosePhase(picked: String) {
        // Trocar de fase apaga o que só valia para a outra.
        if (picked != "Ensino médio") { schoolLevel = ""; schoolYear = "" }
        if (picked != answers[0]) { schoolName = ""; schoolCity = "" }
        answers[0] = picked
    }
    BackHandler(enabled = canGoBack) { goBack() }

    when (phase) {
        Phase.Entry -> EntryScreen(onSignIn = { if (remembered != null) phase = Phase.WelcomeBack else signInInstead() }, onCreate = { startCreating() })
        Phase.WelcomeBack ->
            if (remembered != null) WelcomeBackScreen(account, remembered, onPassword = { signInInstead(remembered.email) }, onSwitch = { openGoogle = true; signInInstead() }, onBack = { phase = Phase.Entry })
        Phase.SignIn ->
            SignInScreen(account, signInEmail, if (emailTaken) stringResource(R.string.account_err_email_in_use) else null, onRegister = { startCreating() }, onBack = { phase = Phase.Entry },
                openGoogle = openGoogle, onGoogleOpened = { openGoogle = false })
        Phase.CreateAccount -> CreateAccountScreen(account, name.trim(), AvatarComposition.decode(avatar) ?: AvatarComposition.Default, pickedOptions(answers), onEmail = { phase = Phase.CreateEmail }, onBack = { backToQuestions() })
        Phase.CreateEmail -> CreateEmailScreen(account, name.trim(), onExisting = { signInInstead(it, taken = true) }, onBack = { phase = Phase.CreateAccount })
        Phase.Questions -> OnboardingPage(modifier, OnbPath.progress(step, answers[0]), onBack = if (canGoBack) ::goBack else null,
            onSkip = if (step == OnbStep.School || step == OnbStep.FindSchool) ({ schoolName = ""; schoolCity = ""; step = OnbStep.Subject }) else null) {
            Box(Modifier.weight(1f).fillMaxWidth().popIn(key = step, rise = 16.dp, from = .97f, tilt = 0f, duration = 380, peak = 1.1f)) {
                // Cada tela nasce do zero: sem a chave, duas perguntas seguidas dividiriam o mesmo estado.
                androidx.compose.runtime.key(step) { when (step) {
                    OnbStep.Intro, OnbStep.Name, OnbStep.Avatar -> WelcomeScreen(
                        step = when (step) { OnbStep.Intro -> "intro"; OnbStep.Name -> "name"; else -> "avatar" },
                        name = name, onName = { name = it; nameError = false }, avatar = AvatarComposition.decode(avatar) ?: LocalOwnAvatar.current ?: AvatarComposition.Default, onAvatar = { avatar = it.encode() }, saving = savingName, error = nameError,
                        onNext = {
                            if (step == OnbStep.Name && signedIn) {
                                savingName = true
                                scope.launch {
                                    val saved = saveName(name.trim())
                                    savingName = false
                                    if (saved) goNext() else nameError = true
                                }
                            } else {
                                if (step == OnbStep.Avatar) {
                                    val look = AvatarComposition.decode(avatar) ?: AvatarComposition.Default
                                    avatar = look.encode()
                                    if (signedIn) saveAvatar(look)
                                }
                                goNext()
                            }
                        },
                    )
                    OnbStep.Greet -> GreetScreen(name.trim(), onNext = ::goNext)
                    OnbStep.Gender -> GenderScreen(gender, onPick = { gender = it }, onNext = ::goNext)
                    OnbStep.Phase -> PhaseScreen(answers[0], onPick = ::choosePhase, onNext = ::goNext)
                    OnbStep.Level -> PickScreen("Qual modalidade você cursa?", 2, LevelOptions, schoolLevel, onPick = {
                        if (schoolLevel != it) schoolYear = ""
                        schoolLevel = it
                        answers[0] = if (it == "Ensino fundamental") it else "Ensino médio"
                    }, onNext = ::goNext, moves = movesOf(OnbStep.Level))
                    OnbStep.Year -> PickScreen("Em que ano você está?", 3, remember(schoolLevel) { yearOptions(schoolLevel) }, schoolYear, onPick = { schoolYear = it }, onNext = ::goNext, moves = movesOf(OnbStep.Year))
                    OnbStep.Wish -> PickScreen("O que você mais quer?", 2, WishOptions, wish, onPick = { wish = it }, onNext = ::goNext, moves = movesOf(OnbStep.Wish))
                    OnbStep.Commit -> CommitScreen(goal, onPick = { goal = it }, onNext = ::goNext)
                    OnbStep.Torch -> TorchScreen(goal, onNext = ::goNext)
                    OnbStep.Notify -> NotifyStep(wish, goal.toIntOrNull() ?: GoalDays[0]) { onNotify(it); goNext() }
                    OnbStep.School -> SchoolIntroScreen(university, onNext = ::goNext)
                    OnbStep.FindSchool -> FindSchoolScreen(university, schoolName, schoolCity, onName = { schoolName = it }, onCity = { schoolCity = it }, search = search, onNext = ::goNext)
                    OnbStep.Prepare -> PrepareScreen(name.trim(), remember { islesFor(answers[1], answers[2]) }, remember { listOfNotNull(GoalOptions.firstOrNull { it.id == goal }) + pickedOptions(answers) }, onDone = ::goNext)
                    else -> QuestionScreen(step, answers[step.answer], onPick = { answers[step.answer] = it }, onNext = ::goNext)
                } }
            }
        }
    }
}

/** A disciplina, o jeito de aprender e o tempo que a pessoa escolheu, para a tela que monta o espaço e para o cartão do fim. */
internal fun pickedOptions(answers: List<String>): List<PickOption> =
    listOf(1, 4, 8).mapNotNull { step -> StepOptions[step].firstOrNull { it.id == answers.getOrNull(step) } }

/** A folha das perguntas: o creme facetado da entrada com a seta e a barra no alto. Sem [progress], só o nome do app. */
@Composable
internal fun OnboardingPage(modifier: Modifier = Modifier, progress: Float? = null, onBack: (() -> Unit)? = null, onSkip: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    PaperSystemBars(dark = false)
    EntryFacets(Modifier.fillMaxSize())
    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        PaperTopBar(progress, onBack, onSkip)
        content()
    }
}

/** Conta que entrou sem passar pelo onboarding e está sem nome: a mesma pergunta, sozinha, antes de abrir o app. */
@Composable
internal fun NameRequest(onName: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    OlenaTheme(darkTheme = false, reduceMotion = LocalReduceMotion.current, highlightSelections = LocalHighlightSelections.current) {
        OnbSoundStage { OnboardingPage {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                WelcomeScreen(step = "name", name = name, onName = { name = it }, avatar = LocalOwnAvatar.current ?: AvatarComposition.Default, onAvatar = {},
                    saving = false, error = false, onNext = { if (!olenastudy.app.domain.profile.ProfileRules.needsName(name)) onName(name.trim()) })
            }
        } }
    }
}

@Composable
internal fun WelcomeScreen(step: String, name: String, onName: (String) -> Unit, avatar: AvatarComposition, onAvatar: (AvatarComposition) -> Unit, saving: Boolean, error: Boolean, onNext: () -> Unit) {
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
                // A Olena no meio e a fala saindo de cima da cabeça dela. O balão cresce para cima, então ela não sai do lugar entre as frases.
                Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 200.dp).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.BottomCenter) {
                        if (step != "name") OlenaSpeech(text, typed, 4, key = line)
                        else "Como devo te chamar?".let { OlenaSpeech(it, it.length, 0, key = "nome") }
                    }
                    val moves = if (step == "name") movesOf(OnbStep.Name) else IntroMoves[line.coerceAtMost(IntroMoves.lastIndex)]
                    // No nome ela acompanha o que é escrito: o olhar corre com o texto e a cabeça marca cada letra.
                    var letters by remember { mutableStateOf(0) }
                    var before by remember { mutableStateOf(name) }
                    val sounds = LocalOnbSounds.current
                    LaunchedEffect(name) {
                        if (name == before) return@LaunchedEffect
                        before = name; letters += 1
                        val note = (name.length - 1).coerceAtLeast(0) % 10
                        sounds?.play("onb-letter-$note") { OnboardingSounds.letter(note) }
                    }
                    if (step == "intro") {
                        SoundOnce("onb-line-$line", line) { if (line == 0) OnboardingSounds.hello() else OnboardingSounds.line(line) }
                    }
                    Box(Modifier.offset(y = (-14).dp).fillMaxWidth().height(240.dp), contentAlignment = Alignment.TopCenter) {
                        OlenaArt(
                            Modifier.offset(x = 9.dp).size(240.dp), talking = step == "intro" && !complete, greeting = step == "intro" && line == 0, moves = moves,
                            look = if (step == "name" && letters > 0 && name.isNotEmpty()) androidx.compose.ui.geometry.Offset((-12f + name.length * 1.6f).coerceAtMost(12f), 17f) else null, nudge = letters,
                        )
                    }
                }
                if (step == "name") {
                    Spacer(Modifier.height(14.dp))
                    OnbField(name, onName, "Como devo te chamar?", Modifier.fillMaxWidth(), maxLength = 40, enabled = !saving, imeAction = ImeAction.Done, onDone = { if (name.isNotBlank() && !saving) onNext() })
                }
            } else {
                AvatarStep(avatar, onAvatar)
            }
            if (error) Text("Não foi possível salvar seu nome. Tente novamente.", Modifier.padding(top = 10.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFB3261E))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ready) OnbButton(if (step == "intro") "Prosseguir" else "Avançar", Modifier.weight(1f), primary = true, arrow = true, enabled = !saving && (step != "name" || name.isNotBlank()) && true, onClick = onNext)
        }
    }
}

/**
 * "Personalize seu visual!" com a personalização nova: o avatar montado por peças (pele, cabelo, expressão, roupa e
 * acessório), o mesmo editor do Perfil. É ele que as outras pessoas veem quando o perfil é público.
 */
private val AvatarTones = listOf(PaperTone.Orange, PaperTone.Purple, PaperTone.Yellow, PaperTone.Blue, PaperTone.Pink)

@Composable
private fun AvatarStep(avatar: AvatarComposition, onAvatar: (AvatarComposition) -> Unit) {
    val c = onbColors()
    val categories = CustomizerCategory.entries.filter { it.avatarPart }
    var category by rememberSaveable { mutableStateOf(categories.first().name) }
    val current = categories.firstOrNull { it.name == category } ?: categories.first()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Lettering("personalize seu visual", c.text, Color(0xFFD9C7A3), 32.dp, Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics { heading() }, Alignment.Center)
        val reduced = LocalReduceMotion.current
        val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(avatar) {
            if (reduced) return@LaunchedEffect
            bounce.snapTo(.93f)
            bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .35f, stiffness = 380f))
        }
        // A cada troca os recortes saltam de trás do personagem, na cor da aba. A Olena fica quieta: só espia.
        val sounds = LocalOnbSounds.current
        val snip = remember { androidx.compose.animation.core.Animatable(1f) }
        var last by remember { mutableStateOf(avatar) }
        LaunchedEffect(avatar) {
            if (avatar == last) return@LaunchedEffect
            last = avatar
            val part = categories.indexOf(current); val piece = avatar.valueOf(current).coerceAtLeast(0) % 10
            sounds?.play("onb-avatar-$part-$piece") { OnboardingSounds.avatar(part, piece) }
            if (!reduced) { snip.snapTo(0f); snip.animateTo(1f, androidx.compose.animation.core.tween(760, easing = androidx.compose.animation.core.LinearEasing)) }
        }
        Box(Modifier.fillMaxWidth().height(162.dp), contentAlignment = Alignment.TopCenter) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { scatter(center, AvatarTones[categories.indexOf(current).coerceAtLeast(0) % AvatarTones.size], snip.value) }
        PeekingOlena(72.dp, Modifier.align(Alignment.BottomEnd).offset(x = (-8).dp).size(84.dp, 74.dp))
        AvatarView(avatar, Modifier.height(150.dp).width(116.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }, AvatarFraming.Bust, "Seu avatar", acts = current == CustomizerCategory.Expression)
        }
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

/** A primeira pergunta. Quem escolheu a modalidade fundamental volta para cá com o ensino secundário marcado. */
@Composable
internal fun PhaseScreen(picked: String, onPick: (String) -> Unit, onNext: () -> Unit) =
    PickScreen("Em que fase dos estudos você está?", 3, remember { phaseOptions(PhaseIds, ::phaseLabel) }, if (picked == "Ensino fundamental") "Ensino médio" else picked, onPick, onNext, movesOf(OnbStep.Phase))

/** Uma das perguntas que montam o espaço. */
@Composable
internal fun QuestionScreen(step: OnbStep, picked: String, onPick: (String) -> Unit, onNext: () -> Unit) {
    val (question, strong) = Questions.getValue(step)
    PickScreen(question, strong, StepOptions[step.answer], picked, onPick, onNext, movesOf(step))
}
