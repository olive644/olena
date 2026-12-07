package olenastudy.app.ui.onboarding

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.GoogleSignInResult
import olenastudy.app.data.auth.requestGoogleSignIn
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.ui.screens.messageRes

private val CardYellow = Color(0xFFE5B80B)
private val Violet = Color(0xFFB794F6)

/**
 * O cartão "Vamos começar?" do site sobre a capa: papel escuro com borda amarela, X de papel, e-mail e senha com olho,
 * botão amarelo, Google e "Já passei por isso". O site também cria conta por e-mail e entra pelo Discord; aqui a
 * criação fica no site (nenhuma chamada de cadastro entra sem modelo de ameaça próprio) e o Discord não existe no app.
 */
@Composable
internal fun LoginCard(onDismiss: () -> Unit) {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    val dark = onbColors().isDark
    val card = if (dark) Color(0xFF201D26) else Color(0xFFFFFAF0)
    val ink = if (dark) Color(0xFFF4F2EE) else Color(0xFF292432)
    val muted = if (dark) Color(0xFFBDB6C5) else Color(0xFF6B6570)
    val field = if (dark) Color(0xFF201D26) else Color.White
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var returning by rememberSaveable { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AccountFailure?>(null) }
    var googleProblem by remember { mutableStateOf<Int?>(null) }
    val available = runtime != null && runtime.session.configured
    val submit = {
        if (runtime != null && !busy && email.isNotBlank() && password.isNotEmpty()) {
            busy = true
            failure = null
            val sent = password
            password = ""
            scope.launch {
                when (val result = runtime.signIn(email, sent)) {
                    is AccountResult.Ok -> onDismiss()
                    is AccountResult.Err -> { busy = false; failure = result.failure }
                }
            }
        }
        Unit
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(horizontal = 19.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 760.dp)
                    .onbPanel(card, if (dark) Color(0xFF17131D) else Color(0xFFD8C8AC), Color(0x33FFFFFF), Color(0x22000000), CardYellow, RoundedCornerShape(24.dp, 24.dp, 24.dp, 24.dp), 24.dp, 36.dp, 8.dp)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.align(Alignment.CenterEnd).size(48.dp).semantics { contentDescription = "Fechar" }.clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp)) }
                }
                Image(painterResource(R.drawable.art_onb_icon_profile_friend), null, Modifier.size(72.dp))
                Text(if (returning) "Boas-vindas de volta!" else "Vamos começar?", Modifier.semantics { heading() }, fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, color = ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                if (!available) {
                    Text(stringResource(R.string.account_unavailable), fontFamily = ManropeFamily, fontSize = 15.sp, color = muted, textAlign = TextAlign.Center)
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        CardField("E-mail", "eu@exemplo.com", email, { email = it.take(254) }, KeyboardType.Email, false, !busy, ImeAction.Next, ink, muted, field)
                        CardField("Senha", "Coloque sua senha", password, { password = it.take(256) }, KeyboardType.Password, !visible, !busy, ImeAction.Done, ink, muted, field, onDone = { submit() }) {
                            Box(Modifier.size(44.dp).semantics { contentDescription = if (visible) "Ocultar senha" else "Mostrar senha" }.clickable(role = Role.Button) { visible = !visible }, contentAlignment = Alignment.Center) {
                                Eye(visible)
                            }
                        }
                        failure?.let { Alert(stringResource(if (it == AccountFailure.InvalidCredentials) R.string.account_err_credentials else it.messageRes())) }
                    }
                    Spacer(Modifier.height(4.dp))
                    val ready = !busy && email.isNotBlank() && password.isNotEmpty()
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).alpha(if (ready) 1f else .55f).semantics { if (!ready) disabled() }
                            .onbPanel(Color(0xFFFACC15), Color(0xFFB88A00), Color(0x55FFFFFF), Color(0x22000000), Color(0xFFE5B80B), RoundedCornerShape(16.dp, 16.dp, 16.dp, 16.dp), 16.dp, 40.dp, 5.dp)
                            .clickable(enabled = ready, role = Role.Button) { submit() },
                        contentAlignment = Alignment.Center,
                    ) { Text(if (busy) "Entrando" else "Entrar com e-mail", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color(0xFF292432)) }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.size(78.dp, 64.dp).semantics { contentDescription = "Continuar com Google" }
                            .onbPanel(Color(0xFF7433E0), Color(0xFF4B209B), Color(0x33FFFFFF), Color(0x33000000), CardYellow, RoundedCornerShape(14.dp), 14.dp, 18.dp, 4.dp)
                            .clickable(enabled = !busy && activity != null, role = Role.Button) {
                                val host = activity ?: return@clickable
                                busy = true
                                failure = null
                                googleProblem = null
                                scope.launch {
                                    try {
                                        when (val credential = requestGoogleSignIn(host)) {
                                            is GoogleSignInResult.Token -> when (val result = runtime!!.signInWithGoogle(credential.value)) {
                                                is AccountResult.Ok -> onDismiss()
                                                is AccountResult.Err -> failure = result.failure
                                            }
                                            GoogleSignInResult.Cancelled -> Unit
                                            GoogleSignInResult.Failed -> googleProblem = R.string.account_google_failed
                                            GoogleSignInResult.NotConfigured -> googleProblem = R.string.account_google_unconfigured
                                        }
                                    } finally { busy = false }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(R.drawable.art_provider_google), null, Modifier.size(36.dp)) }
                    googleProblem?.let { Alert(stringResource(it)) }
                }
                Spacer(Modifier.height(14.dp))
                val terms = buildAnnotatedString {
                    append("Ao entrar, você concorda com nossos ")
                    withLink(androidx.compose.ui.text.LinkAnnotation.Url("https://www.olenastudy.com.br/termos-de-uso.html", androidx.compose.ui.text.TextLinkStyles(SpanStyle(color = Violet, textDecoration = TextDecoration.Underline)))) { append("Termos de Uso") }
                    append(". Leia nossa ")
                    withLink(androidx.compose.ui.text.LinkAnnotation.Url("https://www.olenastudy.com.br/politica-de-privacidade.html", androidx.compose.ui.text.TextLinkStyles(SpanStyle(color = Violet, textDecoration = TextDecoration.Underline)))) { append("Política de Privacidade") }
                    append(" para saber como coletamos, usamos e compartilhamos seus dados pessoais.")
                }
                Text(terms, fontFamily = ManropeFamily, fontSize = 14.sp, lineHeight = 21.sp, color = muted, textAlign = TextAlign.Center)
                Text(
                    if (returning) "Ainda não tenho conta" else "Já passei por isso", Modifier.clickable(role = Role.Button) { returning = !returning }.padding(horizontal = 12.dp, vertical = 14.dp),
                    fontFamily = ManropeFamily, fontSize = 22.sp, color = Violet, textDecoration = TextDecoration.Underline,
                )
            }
        }
    }
}

/** O olho do site (`email-auth__eye`): losango dourado com miolo escuro, riscado quando a senha está visível. */
@Composable
private fun Eye(visible: Boolean) {
    androidx.compose.foundation.Canvas(Modifier.size(26.dp)) {
        fun p(vararg v: Float) = androidx.compose.ui.graphics.Path().apply { for (i in v.indices step 2) { val x = size.width * v[i] / 24f; val y = size.height * v[i + 1] / 24f; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
        drawPath(p(1f, 12f, 7f, 6f, 12f, 4f, 17f, 6f, 23f, 12f, 17f, 18f, 12f, 20f, 7f, 18f), Color(0xFFFACC15))
        drawPath(p(12f, 7f, 16f, 10f, 16f, 14f, 12f, 17f, 8f, 14f, 8f, 10f), Color(0xFF292432))
        if (visible) drawLine(Color(0xFFFFF9EF), androidx.compose.ui.geometry.Offset(size.width * 4f / 24f, size.height * 20f / 24f), androidx.compose.ui.geometry.Offset(size.width * 20f / 24f, size.height * 4f / 24f), strokeWidth = size.width / 12f)
    }
}

@Composable
private fun Alert(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(bottom = 8.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFFF8A8A))
}

@Composable
private fun CardField(
    label: String, hint: String, value: String, onChange: (String) -> Unit, keyboard: KeyboardType, secret: Boolean, enabled: Boolean, ime: ImeAction,
    ink: Color, muted: Color, fill: Color, onDone: () -> Unit = {}, trailing: @Composable () -> Unit = {},
) {
    Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = ink)
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp).heightIn(min = 52.dp)
            .onbPanel(fill, CardYellow, Color.Transparent, Color.Transparent, CardYellow, RoundedCornerShape(16.dp, 16.dp, 16.dp, 16.dp), 16.dp, 0.dp, 4.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, fontFamily = ManropeFamily, fontSize = 18.sp, color = muted)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true, enabled = enabled,
                textStyle = TextStyle(fontFamily = ManropeFamily, fontSize = 18.sp, color = ink), cursorBrush = SolidColor(ink),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
                keyboardActions = KeyboardActions(onDone = { onDone() }, onNext = { onDone() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
        trailing()
    }
}
