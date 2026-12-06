package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.account.AccountDevicesReply
import olenastudy.app.data.account.AccountProviders
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperCheckbox
import olenastudy.app.ui.components.paperPanel

private const val SITE_ACCOUNT_URL = "https://www.olenastudy.com.br/perfil"
private val GreenLine = Color(0xFF267B57)
private val DangerRed = Color(0xFFB3261E)

private fun openSite(context: android.content.Context) {
    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(SITE_ACCOUNT_URL)))
}

/** Estado da conta neste aparelho, para as Configurações: [AccountState.Restoring] enquanto o cofre é lido. */
@Composable
private fun rememberSettingsAccountState(): AccountState {
    val runtime = LocalAccountRuntime.current
    val flow = remember(runtime) { runtime?.session?.state ?: MutableStateFlow<AccountState>(AccountState.SignedOut) }
    val state by flow.collectAsState()
    return state
}

/**
 * Configurações > Conta, como `ProfileIdentity` do site: identidade, e-mail da conta (ou "Nenhum e-mail conectado"),
 * fuso e, logado, o botão "Sair desta conta" com a confirmação; sem conta, "Entrar com Google", que abre o mesmo
 * [AccountSignInDialog] do Perfil (Google pelo seletor do Android, ou e-mail e senha). Logado, seguem os painéis
 * "Segurança e acesso" e "Excluir conta".
 */
@Composable
internal fun AccountSettingsContent() {
    val colors = OlenaTheme.colors
    val state = rememberSettingsAccountState()
    val signedIn = state as? AccountState.SignedIn
    val info = LocalProfileInfo.current
    var signIn by rememberSaveable { mutableStateOf(false) }
    // Ao entrar, o diálogo fecha sozinho; se a sessão mudar por outro caminho, ele não fica aberto por cima da conta.
    if (signIn && signedIn == null) AccountSignInDialog(onDismiss = { signIn = false })
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "SUA IDENTIDADE", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, letterSpacing = 1.44.sp,
                    color = if (colors.isDark) Color(0xFF8B5CF6) else Color(0xFF6D28D9),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OwnAvatarImage(LocalProfileLook.current.avatarId, Modifier.size(48.dp))
                    Text(
                        if (signedIn == null) "Guest" else info.name.ifBlank { "Seu perfil" },
                        fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text,
                    )
                }
                Text("Informações", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.2.sp, color = colors.text)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("E-mail", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted, modifier = Modifier.width(90.dp))
                        Text(
                            if (signedIn == null) "Sessão de convidado" else signedIn.email?.takeIf { it.isNotBlank() } ?: "Nenhum e-mail conectado",
                            fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Fuso da conta", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted, modifier = Modifier.width(90.dp))
                        Text(java.time.ZoneId.systemDefault().id.replace('_', ' '), fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text)
                    }
                }
                if (signedIn != null) SignOutButton() else StButton("Entrar com Google") { signIn = true }
            }
        }
        if (signedIn != null) {
            AccessCard(signedIn.uid, signedIn.email?.takeIf { it.isNotBlank() })
            DeleteAccountCard()
        }
    }
}

/** Botão "Sair desta conta" e o diálogo "Sair da conta?" do site (`sign-out-button.tsx`). */
@Composable
internal fun SignOutButton(modifier: Modifier = Modifier) {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    StButton("Sair desta conta", modifier) { open = true }
    if (open) {
        AlertDialog(
            onDismissRequest = { if (!busy) open = false },
            containerColor = StSurface,
            title = { Text("Sair da conta?", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, color = OlenaTheme.colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StBody("Você precisará entrar novamente para acessar seus estudos. Sair não exclui sua conta.", 16f, muted = false)
                    StBody("Alterações ainda não enviadas precisam ser sincronizadas antes de sair.", 16f, muted = false)
                }
            },
            confirmButton = {
                StButton(if (busy) "Saindo…" else "Sair") {
                    if (busy) return@StButton
                    busy = true
                    scope.launch {
                        runtime?.session?.signOut()
                        busy = false
                        open = false
                    }
                }
            },
            dismissButton = { StButton("Cancelar") { if (!busy) open = false } },
        )
    }
}

/**
 * Configurações > Segurança, como `SecuritySettings` do site: logado mostra a conta conectada (rótulo sobre o valor), o
 * acesso, o aviso do que "Sair" encerra e o botão de largura inteira; sem conta, o texto pedindo para entrar.
 */
@Composable
internal fun SecuritySettingsContent() {
    val state = rememberSettingsAccountState()
    val signedIn = state as? AccountState.SignedIn
    val info = LocalProfileInfo.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card("SEGURANÇA", "Esta sessão") {
            if (signedIn != null) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SecurityRow("Conta conectada", signedIn.email?.takeIf { it.isNotBlank() } ?: info.name.takeIf { it.isNotBlank() } ?: "Conta Google")
                    SecurityRow("Acesso", "Login com Google")
                }
                StBody("Sair encerra o acesso neste aparelho. Não encerra sessões em outros aparelhos nem exclui seus estudos.", 16f, muted = false)
                SignOutButton(Modifier.fillMaxWidth())
            } else {
                StBody("Entre na sua conta para consultar e encerrar esta sessão.", 16f, muted = false)
            }
        }
        if (signedIn != null) ConnectedDevicesCard(signedIn.uid)
    }
}

/** `<dt>` de 12,8 sobre `<dd>` de 16, como a lista de informações do site. */
@Composable
private fun SecurityRow(label: String, value: String) {
    val colors = OlenaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted)
        Text(value, fontFamily = ManropeFamily, fontSize = 16.sp, color = colors.text)
    }
}

/** Cartão "Dispositivos conectados" (`connected-devices.tsx`): mostra os aparelhos que acessaram a conta nos últimos 90 dias. */
@Composable
private fun ConnectedDevicesCard(uid: String) {
    val colors = OlenaTheme.colors
    val actions = LocalIdentityActions.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable(uid) { mutableStateOf(false) }
    var loading by remember(uid) { mutableStateOf(false) }
    var failed by remember(uid) { mutableStateOf(false) }
    var reply by remember(uid) { mutableStateOf<AccountDevicesReply?>(null) }
    fun load() {
        val api = actions?.devices ?: return
        open = true
        loading = true
        failed = false
        scope.launch {
            when (val result = api.list()) {
                is AccountResult.Ok -> reply = result.value
                is AccountResult.Err -> { reply = null; failed = true }
            }
            loading = false
        }
    }
    StCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.art_settings_security), null, Modifier.size(32.dp))
            StTitle("Dispositivos conectados")
        }
        StBody("Veja os navegadores que acessaram sua conta neste aplicativo nos últimos 90 dias.", 16f, muted = false)
        StButton(if (open) "Ocultar dispositivos" else "Mostrar dispositivos", Modifier.fillMaxWidth()) { if (open) open = false else load() }
        if (open) {
            StBody("Aparelhos usados antes desta atualização aparecem quando você acessar o app neles novamente. Último acesso não significa que o aparelho está online.", 13.33f)
            if (loading) HelenaLoading(modifier = Modifier.fillMaxWidth())
            if (failed) {
                StBody("Não foi possível carregar os dispositivos. Tente novamente.", 16f, muted = false)
                StButton("Tentar novamente") { load() }
            }
            val current = reply
            if (!loading && current != null) {
                if (current.devices.isEmpty()) StBody("Nenhum dispositivo registrado neste período.", 16f, muted = false)
                val format = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
                current.devices.forEach { device ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            (if (device.browser == "Browser") "Navegador" else device.browser) + " · " + (if (device.system == "Other") "Sistema não identificado" else device.system),
                            fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.text,
                        )
                        Text("Último acesso ao app", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted)
                        Text(format.format(java.util.Date(device.lastSeen)), fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text)
                        if (device.id == current.currentId) {
                            Text("Este dispositivo", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = if (colors.isDark) Color(0xFF8B5CF6) else Color(0xFF6D28D9))
                        }
                    }
                }
            }
        }
    }
}

/** Botão do método de acesso: 68 x 60, branco; verde com o visto quando associado (`.account-access__provider-button`). */
@Composable
private fun ProviderButton(icon: Int, linked: Boolean, enabled: Boolean, description: String, onClick: () -> Unit) {
    val off = if (OlenaTheme.colors.isDark) Color(0xFF423D4C) else Color(0xFFD3C7AC)
    Box(Modifier.size(width = 68.dp, height = 60.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 68.dp, height = 60.dp)
                .alpha(if (enabled) 1f else 0.55f)
                .semantics { contentDescription = description }
                .paperPanel(
                    fill = if (linked) Color(0xFFBDE8CB) else StSurface,
                    base = if (linked) GreenLine else off,
                    facetLight = Color.Transparent,
                    facetDark = Color.Transparent,
                    border = if (linked) GreenLine else off,
                    shape = StButtonShape,
                    radius = 13.dp,
                    facet = 0.dp,
                    shift = 4.dp,
                )
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Image(painterResource(icon), null, Modifier.size(32.dp)) }
        if (linked) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-7).dp)
                    .size(25.dp)
                    .paperPanel(StSurface, GreenLine, Color.Transparent, Color.Transparent, GreenLine, RoundedCornerShape(4.dp, 8.dp, 4.dp, 6.dp), 8.dp, 0.dp, 2.dp),
                contentAlignment = Alignment.Center,
            ) { StCheck() }
        }
    }
}

/** Painel "Segurança e acesso" (`account-access-panel.tsx`), com as medidas e cores do site. */
@Composable
private fun AccessCard(uid: String, email: String?) {
    val colors = OlenaTheme.colors
    val actions = LocalIdentityActions.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("account_access", android.content.Context.MODE_PRIVATE) }
    var consent by remember(uid) { mutableStateOf(prefs.getBoolean("consent:$uid", false)) }
    var providers by remember(uid) { mutableStateOf<AccountProviders?>(null) }
    var failed by remember(uid) { mutableStateOf(false) }
    var sitePrompt by rememberSaveable { mutableStateOf<String?>(null) }
    var resetNotice by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sentAt by remember(uid) { mutableStateOf(prefs.getLong("reset:$uid", 0L)) }
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uid) {
        when (val result = actions?.providers?.read()) {
            is AccountResult.Ok -> providers = result.value
            else -> failed = true
        }
    }
    LaunchedEffect(sentAt) {
        while (sentAt > 0 && System.currentTimeMillis() - sentAt < 60_000) {
            clock = System.currentTimeMillis()
            delay(1000)
        }
        clock = System.currentTimeMillis()
    }
    val cooling = sentAt > 0 && clock - sentAt < 60_000
    val google = providers?.google == true
    val discord = providers?.discordLinked == true
    val muted12 = TextAlign.Center
    StCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Segurança e acesso", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
            StBody("Adicione um método à conta atual para manter os mesmos estudos e conquistas.", 16f, muted = false)
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { consent = !consent; prefs.edit().putBoolean("consent:$uid", consent).apply() }.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PaperCheckbox(consent)
                Text("Autorizo associar novos métodos de acesso à minha conta.", fontFamily = ManropeFamily, fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProviderButton(R.drawable.art_provider_google, google, providers != null && (google || consent), if (google) "Google associado" else "Associar Google") { sitePrompt = "Google" }
                    Text("Google", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
                    Text(if (google) (email ?: "Associado") else if (providers != null) "Não associado" else if (failed) "Não foi possível conferir a associação." else "Verificando associação…", fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted, textAlign = muted12)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProviderButton(R.drawable.art_provider_discord, discord, failed || (providers != null && (discord || consent)), if (discord) "Discord associado" else "Associar Discord") { sitePrompt = "Discord" }
                    Text("Discord", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
                    Text(
                        when {
                            discord -> providers?.discordName?.let { "@$it" } ?: "Associado"
                            failed -> "Não foi possível conferir a associação."
                            providers != null -> "Não associado"
                            else -> "Verificando associação…"
                        },
                        fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted, textAlign = muted12,
                    )
                }
            }
            if (providers?.password == true) {
                Column(
                    Modifier.fillMaxWidth().paperPanel(
                        Color(if (colors.isDark) 0xFF262230 else 0xFFFBF2E2), StLine, Color.Transparent, Color.Transparent, StLine,
                        RoundedCornerShape(6.dp, 16.dp, 6.dp, 12.dp), 16.dp, 0.dp, 0.dp,
                    ).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Senha", fontFamily = ManropeFamily, fontSize = 16.sp, color = colors.text)
                    Text("********", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = colors.text)
                    Text("Senha cadastrada", fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted)
                }
                if (email != null) {
                    PaperButton(
                        "Redefinir minha senha por e-mail",
                        {
                            busy = true
                            message = ""
                            scope.launch {
                                when (actions?.providers?.sendPasswordReset(email)) {
                                    is AccountResult.Ok -> {
                                        val now = System.currentTimeMillis()
                                        prefs.edit().putLong("reset:$uid", now).apply()
                                        sentAt = now
                                        resetNotice = true
                                    }
                                    else -> message = "Não foi possível enviar agora. Tente novamente em instantes."
                                }
                                busy = false
                            }
                        },
                        Modifier.fillMaxWidth(), enabled = !busy && !cooling,
                    )
                    if (cooling) Text("Aguarde um minuto antes de reenviar.", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted)
                }
            }
            if (busy) HelenaLoading(modifier = Modifier.fillMaxWidth())
            if (message.isNotEmpty()) StBody(message, 16f, muted = false)
            PaperButton("Sair de todos os aparelhos", { sitePrompt = "sessions" }, Modifier.fillMaxWidth(), enabled = !busy)
        }
    }
    sitePrompt?.let { what ->
        AlertDialog(
            onDismissRequest = { sitePrompt = null },
            containerColor = StSurface,
            title = { Text("Confirme que é você", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, color = colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StBody(
                        if (what == "sessions") "Isto encerra todas as sessões desta conta, inclusive neste aparelho. Seus estudos continuam salvos."
                        else "Por segurança, confirme seu acesso antes de associar ou desvincular o método $what.",
                        16f, muted = false,
                    )
                    StBody("No app, essa confirmação de identidade ainda é feita no site.", 13.33f)
                }
            },
            confirmButton = { StButton("Abrir no site") { sitePrompt = null; openSite(context) } },
            dismissButton = { StButton("Cancelar") { sitePrompt = null } },
        )
    }
    if (resetNotice) {
        AlertDialog(
            onDismissRequest = { resetNotice = false },
            containerColor = StSurface,
            title = { Text("Confira seu e-mail", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, color = colors.text) },
            text = { StBody("Solicitação de recuperação enviada. Se o e-mail não aparecer, confira Spam ou Lixo eletrônico. Aguarde um minuto antes de reenviar.", 16f, muted = false) },
            confirmButton = { StButton("Fechar") { resetNotice = false } },
        )
    }
}

/** Zona de perigo "Excluir conta" (`delete-account-panel.tsx`): título e texto de 12,8, botão com contorno e base vermelhos. */
@Composable
private fun DeleteAccountCard() {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    StCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Excluir conta", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
            Text("Apaga para sempre a sua conta e os estudos guardados na nuvem, e limpa os dados deste aparelho. Não dá para desfazer.", fontFamily = ManropeFamily, fontSize = 12.8.sp, lineHeight = 18.sp, color = colors.text)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    // Fundo do cartão por baixo (o site usa transparente sobre o cartão branco): com transparente o
                    // paperPanel deixaria a base vermelha à mostra no botão todo.
                    .paperPanel(StSurface, DangerRed, Color.Transparent, Color.Transparent, DangerRed, StButtonShape, 13.dp, 0.dp, 3.dp)
                    .clickable(role = Role.Button) { open = true }
                    .padding(9.6.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Excluir minha conta", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = DangerRed) }
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = StSurface,
            title = { Text("Tem certeza de que quer excluir a conta?", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, color = colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StBody("Isto vai apagar para sempre:", 16f, muted = false)
                    StBody("• a sua conta e o acesso com o Google;", 16f, muted = false)
                    StBody("• todos os estudos, cadernos e anotações guardados na nuvem;", 16f, muted = false)
                    StBody("• os dados deste aparelho.", 16f, muted = false)
                    StBody("Outros aparelhos com esta conta também deixam de ter acesso. Salas e cadernos compartilhados já abertos expiram sozinhos.", 16f, muted = false)
                    StBody("No app, a exclusão é concluída no site: lá você digita o nome da conta e confirmamos sua identidade novamente antes de apagar.", 13.33f)
                }
            },
            confirmButton = { StButton("Abrir no site") { open = false; openSite(context) } },
            dismissButton = { StButton("Cancelar") { open = false } },
        )
    }
}
