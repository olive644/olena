package olenastudy.app.ui.onboarding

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
import androidx.compose.foundation.shape.CircleShape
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

/** Cores das telas de conta: o creme da tela de entrada no claro e o papel escuro do app no escuro. */
internal class AuthColors(val dark: Boolean) {
    val page = if (dark) Color(0xFF17131D) else Color(0xFFFDF6EB)
    val ink = if (dark) Color(0xFFF4F2EE) else Color(0xFF292432)
    val muted = if (dark) Color(0xFFBDB6C5) else Color(0xFF6B6570)
    val field = if (dark) Color(0xFF292432) else Color.White
    val line = if (dark) Color(0xFF51465D) else Color(0xFFD8C8AC)
    val base = if (dark) Color(0xFF0F0C14) else Color(0xFFD8C8AC)
    val link = if (dark) Color(0xFFC4A5FF) else Color(0xFF6A28D9)
    val error = if (dark) Color(0xFFFF9C9C) else Color(0xFFB3261E)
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

/** Tela inteira com a seta de voltar e a barra de caminho no alto. */
@Composable
private fun AuthPage(c: AuthColors, progress: Float, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    PaperSystemBars(c.dark)
    Column(Modifier.fillMaxSize().background(c.page).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 24.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).semantics { contentDescription = "Voltar" }.clickable(role = Role.Button, onClick = onBack), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(24.dp)) {
                    val u = size.width / 24f
                    val arrow = Path().apply {
                        moveTo(2f * u, 12f * u); lineTo(12f * u, 3f * u); lineTo(12f * u, 9f * u); lineTo(22f * u, 9f * u)
                        lineTo(22f * u, 15f * u); lineTo(12f * u, 15f * u); lineTo(12f * u, 21f * u); close()
                    }
                    drawPath(arrow, c.ink)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(12.dp).clip(CircleShape).background(c.line)) {
                Box(Modifier.fillMaxWidth(progress).height(12.dp).background(AuthPurple, CircleShape))
            }
        }
        content()
    }
}

/** Botão grande de papel. [primary] é o roxo; o outro acompanha o fundo. */
@Composable
internal fun AuthButton(c: AuthColors, label: String, primary: Boolean, enabled: Boolean = true, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val face = if (primary) AuthPurple else c.field
    val base = if (primary) Color(0xFF4B209B) else c.base
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).alpha(if (enabled) 1f else .5f).semantics { if (!enabled) disabled() }
            .onbPanel(face, base, Color(0x22FFFFFF), Color(0x14000000), if (primary) base else c.line, RoundedCornerShape(16.dp), 16.dp, 40.dp, 5.dp)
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
private fun GoogleMark() {
    Image(painterResource(R.drawable.art_provider_google), null, Modifier.size(26.dp))
}

@Composable
private fun MailMark() {
    Canvas(Modifier.size(26.dp)) {
        val u = size.width / 24f
        drawRect(AuthPurple, Offset(2f * u, 5f * u), Size(20f * u, 14f * u))
        drawPath(Path().apply { moveTo(2f * u, 5f * u); lineTo(12f * u, 14f * u); lineTo(22f * u, 5f * u); close() }, Color(0xFFB88CF9))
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

/** Quem já usou uma conta neste aparelho: o avatar, o nome, Entrar ou trocar de conta. */
@Composable
internal fun WelcomeBackScreen(c: AuthColors, account: RememberedAccount, onPassword: () -> Unit, onSwitch: () -> Unit, onBack: () -> Unit) {
    val google = rememberGoogleAction()
    val name = account.name.ifBlank { account.email.substringBefore('@') }
    AuthPage(c, 1f, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                OlenaArt(Modifier.size(96.dp), talking = false)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Boas-vindas de volta!",
                    Modifier.weight(1f).semantics { heading() }
                        .onbPanel(c.field, c.base, Color.Transparent, Color.Transparent, c.line, RoundedCornerShape(18.dp), 18.dp, 0.dp, 4.dp)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 28.sp, color = c.ink,
                )
            }
            Spacer(Modifier.height(40.dp))
            Box(Modifier.size(200.dp).clip(CircleShape).background(c.field), contentAlignment = Alignment.BottomCenter) {
                AvatarView(LocalOwnAvatar.current ?: AvatarComposition.Default, Modifier.width(140.dp).height(180.dp), AvatarFraming.Bust, "Avatar de $name")
            }
            Spacer(Modifier.height(16.dp))
            Text(name, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = c.ink, textAlign = TextAlign.Center)
            Text(account.email, fontFamily = ManropeFamily, fontSize = 14.sp, color = c.muted, textAlign = TextAlign.Center)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Notice(google.problem, c.error)
            AuthButton(c, "Entrar", primary = true, enabled = !google.busy) { if (account.google) google.start() else onPassword() }
            Text(
                "Trocar para outra conta existente",
                Modifier.fillMaxWidth().clickable(enabled = !google.busy, role = Role.Button, onClick = onSwitch).padding(vertical = 18.dp),
                fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = c.ink, textAlign = TextAlign.Center,
            )
            TermsLine(c, "Ao usar o app, você aceita os ", Modifier.padding(bottom = 12.dp))
        }
    }
}

/** Entrar numa conta que já existe: e-mail e senha, recuperação da senha, Google e o caminho para o cadastro. */
@Composable
internal fun SignInScreen(c: AuthColors, initialEmail: String, notice: String?, onRegister: () -> Unit, onBack: () -> Unit) {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    val google = rememberGoogleAction()
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AccountFailure?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val available = runtime != null && runtime.session.configured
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
    AuthPage(c, 1f, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Vamos voltar a estudar", Modifier.padding(top = 28.dp).semantics { heading() }, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, color = c.ink, textAlign = TextAlign.Center)
            Text("Boas-vindas de volta!", Modifier.padding(top = 4.dp, bottom = 24.dp), fontFamily = ManropeFamily, fontSize = 18.sp, color = c.muted)
            Notice(notice, c.link)
            if (!available) Notice(stringResource(R.string.account_unavailable), c.muted)
            AuthField(c, "E-mail", email, { email = it.take(254) }, KeyboardType.Email, !working, ImeAction.Next)
            PasswordField(c, "Senha", password, { password = it.take(256) }, !working, submit)
            val problem = failure?.let { stringResource(if (it == AccountFailure.InvalidCredentials) R.string.account_err_credentials else it.messageRes()) }
            Notice(problem ?: google.problem, c.error)
            Notice(info, c.link)
            AuthButton(c, if (busy) "Aguarde" else "Entrar", primary = true, enabled = ready, onClick = submit)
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
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(c.line))
            Spacer(Modifier.height(12.dp))
            AuthButton(c, "Continuar com o Google", primary = false, enabled = available && !working, icon = { GoogleMark() }, onClick = google.start)
            LinkRow(c, "Novo por aqui? ", "Cadastre-se", !working, onRegister)
        }
    }
}

/** Fim do onboarding de quem está criando a conta: escolher como. */
@Composable
internal fun CreateAccountScreen(c: AuthColors, onEmail: () -> Unit, onBack: () -> Unit) {
    val google = rememberGoogleAction()
    // Quem vem do nome ou da busca da escola pode chegar aqui com o teclado aberto.
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.clearFocus()
        keyboard?.hide()
    }
    AuthPage(c, .9f, onBack) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Comece a estudar do seu jeito, de graça.", Modifier.semantics { heading() }, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 37.sp, color = c.ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            OlenaArt(Modifier.size(220.dp), talking = false)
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
    AuthPage(c, .95f, onBack) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Crie sua conta", Modifier.padding(top = 28.dp).semantics { heading() }, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, color = c.ink, textAlign = TextAlign.Center)
            Text("Vamos enviar um e-mail para confirmar.", Modifier.padding(top = 4.dp, bottom = 24.dp), fontFamily = ManropeFamily, fontSize = 16.sp, color = c.muted, textAlign = TextAlign.Center)
            AuthField(c, "E-mail", email, { email = it.take(254) }, KeyboardType.Email, !busy, ImeAction.Next)
            PasswordField(c, "Senha (8 caracteres ou mais)", password, { password = it.take(128) }, !busy, submit)
            Notice(failure?.let { stringResource(it.messageRes()) }, c.error)
            AuthButton(c, if (busy) "Criando" else "Criar conta", primary = true, enabled = ready, onClick = submit)
            TermsLine(c, "Ao criar a conta, você aceita os ", Modifier.padding(vertical = 16.dp))
        }
    }
}

@Composable
private fun PasswordField(c: AuthColors, label: String, value: String, onChange: (String) -> Unit, enabled: Boolean, onDone: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    AuthField(c, label, value, onChange, KeyboardType.Password, enabled, ImeAction.Done, secret = !visible, onDone = onDone) {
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
    trailing: @Composable () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).heightIn(min = 58.dp)
            .onbPanel(c.field, c.base, Color.Transparent, Color.Transparent, c.line, RoundedCornerShape(16.dp), 16.dp, 0.dp, 3.dp)
            .padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
