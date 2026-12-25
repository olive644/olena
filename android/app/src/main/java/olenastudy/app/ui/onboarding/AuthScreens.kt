package olenastudy.app.ui.onboarding

import olenastudy.app.sound.OnboardingSounds
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableIntStateOf
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.plan.paperBar
import olenastudy.app.ui.plan.Lettering
import olenastudy.app.ui.OlenaWordmark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.GoogleSignInResult
import olenastudy.app.data.auth.requestGoogleSignIn
import olenastudy.app.data.onboarding.RememberedAccount
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.ui.screens.messageRes

private const val SITE = "https://www.olenastudy.com.br"

/** Cores das telas de conta. São sempre claras, como a entrada e as perguntas, também com o app no tema escuro. */
internal object AuthColors {
    val ink = Color(0xFF292432)
    val muted = Color(0xFF6B6570)
    val field = Color.White
    val line = Color(0xFFD8C8AC)
    val base = Color(0xFFD8C8AC)
    val link = Color(0xFF6A28D9)
    val error = Color(0xFFB3261E)
}

private val AuthPurple = Color(0xFF7433E0)

/** Barras do sistema legíveis sobre o fundo da tela, sem a faixa cinza de contraste. */
@Composable
@Suppress("DEPRECATION")
internal fun PaperSystemBars(dark: Boolean, navigationDark: Boolean = dark) {
    val activity = LocalActivity.current
    val view = LocalView.current
    DisposableEffect(activity, dark, navigationDark) {
        val window = activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val status = bars?.isAppearanceLightStatusBars
        val navigation = bars?.isAppearanceLightNavigationBars
        val statusColor = window?.statusBarColor
        val navigationColor = window?.navigationBarColor
        val statusContrast = if (Build.VERSION.SDK_INT >= 29) window?.isStatusBarContrastEnforced else null
        val contrast = if (Build.VERSION.SDK_INT >= 29) window?.isNavigationBarContrastEnforced else null
        bars?.isAppearanceLightStatusBars = !dark
        bars?.isAppearanceLightNavigationBars = !navigationDark
        window?.statusBarColor = android.graphics.Color.TRANSPARENT
        window?.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window?.isStatusBarContrastEnforced = false
        if (Build.VERSION.SDK_INT >= 29) window?.isNavigationBarContrastEnforced = false
        onDispose {
            if (status != null) bars.isAppearanceLightStatusBars = status
            if (navigation != null) bars.isAppearanceLightNavigationBars = navigation
            if (statusColor != null) window.statusBarColor = statusColor
            if (navigationColor != null) window.navigationBarColor = navigationColor
            if (Build.VERSION.SDK_INT >= 29 && statusContrast != null) window?.isStatusBarContrastEnforced = statusContrast
            if (Build.VERSION.SDK_INT >= 29 && contrast != null) window?.isNavigationBarContrastEnforced = contrast
        }
    }
}

/** Tela inteira sobre o creme facetado, com a seta de papel. Com [progress], a barra das lições; sem ele, o nome do app. */
@Composable
private fun AuthPage(c: AuthColors, progress: Float?, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    PaperSystemBars(dark = false)
    EntryFacets(Modifier.fillMaxSize())
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        PaperTopBar(progress, onBack)
        content()
    }
}

/**
 * O topo das telas de conta e das perguntas: a seta de papel e, com [progress], a barra amarela das lições (que cresce de uma etapa para
 * a outra); sem ele, o nome do app. Sem [onBack] o lugar da seta fica vazio, para a barra não pular.
 */
@Composable
internal fun PaperTopBar(progress: Float?, onBack: (() -> Unit)?, onSkip: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack == null) Spacer(Modifier.size(48.dp))
        else Box(Modifier.size(48.dp).semantics { contentDescription = "Voltar" }.clickable(role = Role.Button, onClick = onBack), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(32.dp).graphicsLayer { rotationZ = 180f })
        }
        if (progress != null) {
            val shown by animateFloatAsState(progress, if (LocalReduceMotion.current) snap() else spring(dampingRatio = .6f, stiffness = 120f), label = "progresso")
            Canvas(Modifier.weight(1f).padding(start = 8.dp, end = 12.dp).height(20.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }) {
                paperBar(shown, Color(0xFFEFE4CC), Color(0xFFD7CBB7))
            }
            if (onSkip != null) Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onSkip).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                Text("Pular", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFF292432))
            }
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { OlenaWordmark() }
            Spacer(Modifier.width(48.dp))
        }
    }
}

/** O título da entrada, em duas linhas de papel, com a frase de apoio embaixo. */
@Composable
private fun AuthTitle(c: AuthColors, top: String, bottom: String, support: String) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$top $bottom".replaceFirstChar { it.uppercase() }; heading() }) {
            Lettering(top, c.ink, Color(0xFFD9C7A3), 44.dp, Modifier.fillMaxWidth(), Alignment.Center)
            Lettering(bottom, Color(0xFF7C3AED), Color(0xFF4B209B), 44.dp, Modifier.fillMaxWidth(), Alignment.Center)
        }
        Text(support, Modifier.padding(top = 10.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = c.muted, textAlign = TextAlign.Center)
    }
}

/** O fundo lilás facetado atrás do avatar. */
@Composable
private fun AvatarTile(avatar: AvatarComposition, description: String?, modifier: Modifier) {
    Box(modifier.clip(ButtonShape).drawBehind {
        val w = size.width
        val h = size.height
        fun cut(color: Long, vararg p: Float) = drawPath(Path().apply { for (i in p.indices step 2) if (i == 0) moveTo(p[0] * w, p[1] * h) else lineTo(p[i] * w, p[i + 1] * h); close() }, Color(color))
        drawRect(Color(0xFFD9C8F8))
        cut(0xFFE9DFFC, 0f, 0f, .62f, 0f, .24f, .7f, 0f, .52f)
        cut(0xFFC9B1F4, 1f, .2f, 1f, 1f, .58f, 1f)
        cut(0xFFB797EF, 1f, .68f, 1f, 1f, .78f, 1f)
        cut(0xFFE1D3FA, .62f, 0f, 1f, 0f, 1f, .2f, .7f, .7f)
    }, contentAlignment = Alignment.BottomCenter) {
        AvatarView(avatar, Modifier.fillMaxHeight(.94f).aspectRatio(140f / 180f), AvatarFraming.Bust, description)
    }
}

/** "ou" entre dois caminhos, com os losangos do carrossel. */
@Composable
private fun OrLine(c: AuthColors) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f).height(2.dp).background(c.line))
        EntryMark(false)
        Text("ou com seu e-mail", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.muted)
        EntryMark(false)
        Box(Modifier.weight(1f).height(2.dp).background(c.line))
    }
}

/** Botão grande de papel. [primary] é o roxo; o outro acompanha o fundo. */
@Composable
internal fun AuthButton(c: AuthColors, label: String, primary: Boolean, enabled: Boolean = true, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val face = if (primary) AuthPurple else c.field
    val base = if (primary) Color(0xFF4B209B) else c.base
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).alpha(if (enabled) 1f else .5f).semantics { if (!enabled) disabled() }
            .onbPanel(
                face, base,
                facetLight = if (primary) Color(0xFF8A4CE5) else Color(0xFFFBF2E2),
                facetDark = if (primary) Color(0xFF5924B4) else Color(0xFFF1E6D0),
                border = if (primary) AuthPurple else c.line, shape = ButtonShape, radius = 13.dp, facet = 26.dp, shift = 5.dp,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(12.dp))
        }
        Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (primary) Color.White else c.ink)
    }
}

@Composable
private fun GoogleMark(size: Dp = 26.dp) {
    Image(painterResource(R.drawable.art_provider_google), null, Modifier.size(size))
}

@Composable
private fun MailMark(side: Dp = 26.dp) {
    Canvas(Modifier.size(side)) {
        val u = size.width / 24f
        drawRect(AuthPurple, Offset(2f * u, 5f * u), Size(20f * u, 14f * u))
        drawPath(Path().apply { moveTo(2f * u, 5f * u); lineTo(12f * u, 14f * u); lineTo(22f * u, 5f * u); close() }, Color(0xFFB88CF9))
    }
}

/** O cadeado do campo de senha. */
@Composable
private fun LockMark() {
    Canvas(Modifier.size(26.dp)) {
        val u = size.width / 24f
        fun cut(color: Long, vararg p: Float) = drawPath(Path().apply { for (i in p.indices step 2) if (i == 0) moveTo(p[0] * u, p[1] * u) else lineTo(p[i] * u, p[i + 1] * u); close() }, Color(color))
        cut(0xFF7433E0, 6f, 11f, 6f, 6f, 9f, 2f, 15f, 2f, 18f, 6f, 18f, 11f, 15f, 11f, 15f, 7f, 13.5f, 5f, 10.5f, 5f, 9f, 7f, 9f, 11f)
        cut(0xFFFACC15, 4f, 10f, 20f, 10f, 21f, 20f, 19f, 22f, 5f, 22f, 3f, 20f)
        cut(0xFFFFE680, 4f, 10f, 13f, 10f, 3.4f, 17f)
        cut(0xFFB88C13, 20f, 10f, 21f, 20f, 19f, 22f, 13f, 22f)
        cut(0xFF292432, 12f, 13f, 14f, 15f, 13f, 19f, 11f, 19f, 10f, 15f)
    }
}

@Composable
internal fun TermsLine(c: AuthColors, lead: String, modifier: Modifier = Modifier) {
    val link = TextLinkStyles(SpanStyle(color = c.link, textDecoration = TextDecoration.Underline))
    val text = buildAnnotatedString {
        append(lead)
        withLink(LinkAnnotation.Url("$SITE/termos-de-uso.html", link)) { append("Termos de Uso") }
        append(" e a ")
        withLink(LinkAnnotation.Url("$SITE/politica-de-privacidade.html", link)) { append("Política de Privacidade") }
        append(".")
    }
    Text(text, modifier.fillMaxWidth(), fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 19.sp, color = c.muted, textAlign = TextAlign.Center)
}

@Composable
private fun Notice(text: String?, color: Color) {
    if (text == null) return
    Text(
        text,
        Modifier.fillMaxWidth().padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp, color = color, textAlign = TextAlign.Center,
    )
}

@Composable
private fun LinkRow(c: AuthColors, lead: String, action: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        buildAnnotatedString {
            append(lead)
            pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = c.ink))
            append(action)
            pop()
        },
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(vertical = 14.dp),
        fontFamily = ManropeFamily, fontSize = 16.sp, color = c.muted, textAlign = TextAlign.Center,
    )
}

/** O pedido da conta Google. Quem decide se a conta é nova ou antiga é o Firebase; a tela só mostra o erro. */
private class GoogleAction(val busy: Boolean, val problem: String?, val start: () -> Unit)

@Composable
private fun rememberGoogleAction(): GoogleAction {
    val runtime = LocalAccountRuntime.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AccountFailure?>(null) }
    var problem by remember { mutableStateOf<Int?>(null) }
    val message = problem ?: failure?.messageRes()
    return GoogleAction(busy, message?.let { stringResource(it) }) {
        if (runtime != null && activity != null && !busy) {
            busy = true
            failure = null
            problem = null
            scope.launch {
                try {
                    when (val credential = requestGoogleSignIn(activity)) {
                        is GoogleSignInResult.Token -> {
                            val result = runtime.signInWithGoogle(credential.value)
                            if (result is AccountResult.Err) failure = result.failure
                        }
                        GoogleSignInResult.Cancelled -> Unit
                        GoogleSignInResult.Failed -> problem = R.string.account_google_failed
                        GoogleSignInResult.NotConfigured -> problem = R.string.account_google_unconfigured
                    }
                } finally {
                    busy = false
                }
            }
        }
    }
}

/** Quem já usou uma conta neste aparelho: o avatar, o nome, Entrar ou ir para outra conta. */
@Composable
internal fun WelcomeBackScreen(c: AuthColors, account: RememberedAccount, onPassword: () -> Unit, onSwitch: () -> Unit, onBack: () -> Unit) {
    val google = rememberGoogleAction()
    val name = account.name.ifBlank { account.email.substringBefore('@') }
    AuthPage(c, null, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AuthTitle(c, "boas-vindas", "de volta", "Esta é a última conta usada neste aparelho.")
            Box(Modifier.widthIn(max = 340.dp).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 74.dp)
                        .onbPanel(c.field, c.base, Color(0xFFFBF2E2), Color(0xFFF1E6D0), c.line, RoundedCornerShape(12.dp, 26.dp, 12.dp, 22.dp), 22.dp, 28.dp, 6.dp).padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AvatarTile(LocalOwnAvatar.current ?: AvatarComposition.Default, "Avatar de $name", Modifier.fillMaxWidth().height(172.dp))
                    Text(name, Modifier.padding(top = 12.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 24.sp, color = c.ink, textAlign = TextAlign.Center)
                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (account.google) GoogleMark(18.dp) else MailMark(18.dp)
                        Text(account.email, fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = c.muted)
                    }
                }
                // A Olena espia por cima do cartão.
                Image(painterResource(R.drawable.art_olena_discovery_peeking), null, Modifier.align(Alignment.TopCenter).size(96.dp))
            }
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Notice(google.problem, c.error)
            AuthButton(c, "Entrar", primary = true, enabled = !google.busy) { if (account.google) google.start() else onPassword() }
            AuthButton(c, "Entrar em outra conta", primary = false, enabled = !google.busy, onClick = onSwitch)
            TermsLine(c, "Ao usar o app, você aceita os ", Modifier.padding(bottom = 12.dp))
        }
    }
}

/**
 * Entrar numa conta que já existe: Google, e-mail e senha, recuperação da senha e o caminho para o cadastro. Com [openGoogle] (quem
 * veio trocar de conta) a escolha de contas do Google abre sozinha, uma vez; se a pessoa fechar, a tela continua aqui.
 */
@Composable
internal fun SignInScreen(c: AuthColors, initialEmail: String, notice: String?, onRegister: () -> Unit, onBack: () -> Unit, openGoogle: Boolean = false, onGoogleOpened: () -> Unit = {}) {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    val google = rememberGoogleAction()
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AccountFailure?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val available = runtime != null && runtime.session.configured
    LaunchedEffect(openGoogle) {
        if (!openGoogle) return@LaunchedEffect
        onGoogleOpened()
        if (available) google.start()
    }
    val working = busy || google.busy
    val ready = available && !working && email.isNotBlank() && password.isNotEmpty()
    val submit: () -> Unit = {
        if (ready && runtime != null) {
            busy = true
            failure = null
            info = null
            val sent = password
            scope.launch {
                val result = runtime.signIn(email, sent)
                if (result is AccountResult.Err) failure = result.failure
                busy = false
            }
        }
    }
    AuthPage(c, null, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AuthTitle(c, "vamos voltar", "a estudar", "Entre e continue de onde parou.")
            Notice(notice, c.link)
            if (!available) Notice(stringResource(R.string.account_unavailable), c.muted)
            AuthButton(c, "Continuar com o Google", primary = true, enabled = available && !working, icon = { GoogleMark() }, onClick = google.start)
            OrLine(c)
            AuthField(c, "E-mail", email, { email = it.take(254) }, KeyboardType.Email, !working, ImeAction.Next, leading = { MailMark() })
            PasswordField(c, "Senha", password, { password = it.take(256) }, !working, submit)
            val problem = failure?.let { stringResource(if (it == AccountFailure.InvalidCredentials) R.string.account_err_credentials else it.messageRes()) }
            Notice(problem ?: google.problem, c.error)
            Notice(info, c.link)
            AuthButton(c, if (busy) "Aguarde" else "Entrar com e-mail", primary = false, enabled = ready, onClick = submit)
            LinkRow(c, "Esqueceu a senha? ", "Redefina aqui", !working) {
                failure = null
                if (email.isBlank()) {
                    info = "Escreva seu e-mail acima e toque de novo."
                } else if (runtime != null) {
                    busy = true
                    scope.launch {
                        when (val result = runtime.sendPasswordReset(email)) {
                            is AccountResult.Ok -> info = "Se houver uma conta para este e-mail, você receberá instruções para redefinir a senha."
                            is AccountResult.Err -> failure = result.failure
                        }
                        busy = false
                    }
                }
            }
            LinkRow(c, "Novo por aqui? ", "Cadastre-se", !working, onRegister)
        }
    }
}

/** Fim do onboarding de quem está criando a conta: escolher como. O cartão mostra o que a pessoa montou, com os ícones ([picks]) das respostas. */
@Composable
internal fun CreateAccountScreen(c: AuthColors, name: String, avatar: AvatarComposition, picks: List<PickOption>, onEmail: () -> Unit, onBack: () -> Unit) {
    val google = rememberGoogleAction()
    // Quem vem do nome ou da busca da escola pode chegar aqui com o teclado aberto.
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.clearFocus()
        keyboard?.hide()
    }
    AuthPage(c, OnbPath.ACCOUNT, onBack) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AuthTitle(c, "comece", "de graça", "Falta só a conta para guardar o que você montou.")
            val clock = sceneClock()
            SoundOnce("onb-account", render = OnboardingSounds::account)
            Spacer(Modifier.height(10.dp))
            // Ela sobe de trás do cartão da pessoa e apoia as patas na borda dele.
            PeekingOlena(168.dp, Modifier.size(190.dp, 160.dp))
            Row(
                Modifier.widthIn(max = 340.dp).fillMaxWidth().popIn(delayMillis = 160, rise = 26.dp, from = .84f, tilt = -3f, duration = 560)
                    .onbPanel(c.field, c.base, Color(0xFFFBF2E2), Color(0xFFF1E6D0), c.line, RoundedCornerShape(12.dp, 26.dp, 12.dp, 22.dp), 22.dp, 24.dp, 5.dp).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AvatarTile(avatar, null, Modifier.size(76.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (name.isBlank()) "Tudo pronto!" else "Tudo pronto, $name!", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp, lineHeight = 22.sp, color = c.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { picks.forEachIndexed { i, pick -> Box(Modifier.popIn(delayMillis = 520 + 140 * i, rise = 0.dp, from = .2f, tilt = -30f, duration = 420).idle(motionOf(pick.id), 5f) { clock.floatValue - 2f - i * .5f }) { PickArt(pick, 32.dp) } } }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Notice(google.problem, c.error)
            AuthButton(c, "Continuar com o Google", primary = true, enabled = !google.busy, icon = { GoogleMark() }, onClick = google.start)
            AuthButton(c, "Continuar com e-mail", primary = false, enabled = !google.busy, icon = { MailMark() }, onClick = onEmail)
            TermsLine(c, "Ao criar a conta, você aceita os ", Modifier.padding(bottom = 12.dp))
        }
    }
}

/** Cadastro por e-mail. E-mail que já tem conta nunca é alterado: [onExisting] leva à tela de entrar. */
@Composable
internal fun CreateEmailScreen(c: AuthColors, name: String, onExisting: (String) -> Unit, onBack: () -> Unit) {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AccountFailure?>(null) }
    val emailOk = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val ready = runtime != null && runtime.session.configured && !busy && emailOk && password.length >= AccountSessionManager.MIN_PASSWORD
    val submit: () -> Unit = {
        if (ready && runtime != null) {
            busy = true
            failure = null
            scope.launch {
                val result = runtime.createAccount(email, password, name)
                if (result is AccountResult.Err) {
                    if (result.failure == AccountFailure.EmailInUse) onExisting(email.trim()) else failure = result.failure
                }
                busy = false
            }
        }
    }
    AuthPage(c, .97f, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AuthTitle(c, "crie sua", "conta", "Vamos enviar um e-mail para confirmar.")
            AuthField(c, "E-mail", email, { email = it.take(254) }, KeyboardType.Email, !busy, ImeAction.Next, leading = { MailMark() })
            PasswordField(c, "Senha (mínimo 8 caracteres)", password, { password = it.take(128) }, !busy, submit)
            Notice(failure?.let { stringResource(it.messageRes()) }, c.error)
            AuthButton(c, if (busy) "Criando" else "Criar conta", primary = true, enabled = ready, onClick = submit)
            TermsLine(c, "Ao criar a conta, você aceita os ", Modifier.padding(vertical = 16.dp))
        }
    }
}

@Composable
private fun PasswordField(c: AuthColors, label: String, value: String, onChange: (String) -> Unit, enabled: Boolean, onDone: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    AuthField(c, label, value, onChange, KeyboardType.Password, enabled, ImeAction.Done, secret = !visible, onDone = onDone, leading = { LockMark() }) {
        Box(
            Modifier.size(48.dp).semantics { contentDescription = if (visible) "Ocultar senha" else "Mostrar senha" }.clickable(role = Role.Button) { visible = !visible },
            contentAlignment = Alignment.Center,
        ) { Eye(visible) }
    }
}

@Composable
private fun AuthField(
    c: AuthColors,
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType,
    enabled: Boolean,
    ime: ImeAction,
    secret: Boolean = false,
    onDone: () -> Unit = {},
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).heightIn(min = 58.dp)
            .onbPanel(c.field, c.base, Color(0xFFFBF2E2), Color.Transparent, c.line, ButtonShape, 13.dp, 18.dp, 4.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(label, fontFamily = ManropeFamily, fontSize = 17.sp, color = c.muted)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                enabled = enabled,
                textStyle = TextStyle(fontFamily = ManropeFamily, fontSize = 17.sp, color = c.ink),
                cursorBrush = SolidColor(c.ink),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
                keyboardActions = KeyboardActions(onDone = { onDone() }, onNext = { focus.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
        trailing()
    }
}

/** O olho do site (`email-auth__eye`): losango dourado com miolo escuro, riscado quando a senha está visível. */
@Composable
private fun Eye(visible: Boolean) {
    Canvas(Modifier.size(26.dp)) {
        fun p(vararg v: Float) = Path().apply {
            for (i in v.indices step 2) {
                val x = size.width * v[i] / 24f
                val y = size.height * v[i + 1] / 24f
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(p(1f, 12f, 7f, 6f, 12f, 4f, 17f, 6f, 23f, 12f, 17f, 18f, 12f, 20f, 7f, 18f), Color(0xFFFACC15))
        drawPath(p(12f, 7f, 16f, 10f, 16f, 14f, 12f, 17f, 8f, 14f, 8f, 10f), Color(0xFF292432))
        if (visible) drawLine(Color(0xFFFFF9EF), Offset(size.width * 4f / 24f, size.height * 20f / 24f), Offset(size.width * 20f / 24f, size.height * 4f / 24f), strokeWidth = size.width / 12f)
    }
}
