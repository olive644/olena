package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.account.AccountDevicesReply
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading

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
 * fuso e, logado, o botão "Sair desta conta" com a confirmação; sem conta, "Entrar com Google".
 */
@Composable
internal fun AccountSettingsContent(onSignIn: () -> Unit) {
    val colors = OlenaTheme.colors
    val state = rememberSettingsAccountState()
    val signedIn = state as? AccountState.SignedIn
    val info = LocalProfileInfo.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    StCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "SUA IDENTIDADE", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, letterSpacing = 1.44.sp,
                color = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF8B5CF6) else androidx.compose.ui.graphics.Color(0xFF6D28D9),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Image(painterResource(avatarArt(LocalProfileLook.current.avatarId)), null, Modifier.size(48.dp))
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
                        when {
                            signedIn == null -> "Sessão de convidado"
                            else -> signedIn.email?.takeIf { it.isNotBlank() } ?: "Nenhum e-mail conectado"
                        },
                        fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Fuso da conta", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted, modifier = Modifier.width(90.dp))
                    Text(java.time.ZoneId.systemDefault().id.replace('_', ' '), fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text)
                }
            }
            if (signedIn != null) SignOutButton() else StButton("Entrar com Google", onClick = onSignIn)
        }
    }
    if (signedIn != null) {
        AccessCard(signedIn.uid)
        DeleteAccountCard()
    }
    }
}

/** Botão "Sair desta conta" e o diálogo "Sair da conta?" do site (`sign-out-button.tsx`). */
@Composable
internal fun SignOutButton() {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    StButton("Sair desta conta") { open = true }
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
 * Configurações > Segurança, como `SecuritySettings` do site: logado mostra a conta conectada, o acesso, o aviso do que
 * "Sair" encerra e o botão; sem conta, o texto pedindo para entrar. Logado, também a lista de dispositivos conectados.
 */
@Composable
internal fun SecuritySettingsContent() {
    val colors = OlenaTheme.colors
    val state = rememberSettingsAccountState()
    val signedIn = state as? AccountState.SignedIn
    val info = LocalProfileInfo.current
    StCard {
        StEyebrow("Segurança")
        StTitle("Esta sessão")
        if (signedIn != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Conta conectada", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted, modifier = Modifier.width(90.dp))
                    Text(
                        signedIn.email?.takeIf { it.isNotBlank() } ?: info.name.takeIf { it.isNotBlank() } ?: "Conta Google",
                        fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Acesso", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted, modifier = Modifier.width(90.dp))
                    Text("Login com Google", fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.text)
                }
            }
            StBody("Sair encerra o acesso neste aparelho. Não encerra sessões em outros aparelhos nem exclui seus estudos.", 16f, muted = false)
            SignOutButton()
        } else {
            StBody("Entre na sua conta para consultar e encerrar esta sessão.", 16f, muted = false)
        }
    }
    if (signedIn != null) ConnectedDevicesCard(signedIn.uid)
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
            Image(painterResource(R.drawable.art_settings_security), null, Modifier.size(28.dp))
            StTitle("Dispositivos conectados")
        }
        StBody("Veja os navegadores que acessaram sua conta neste aplicativo nos últimos 90 dias.", 16f, muted = false)
        StButton(if (open) "Ocultar dispositivos" else "Mostrar dispositivos") { if (open) open = false else load() }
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
                            Text("Este dispositivo", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF8B5CF6) else androidx.compose.ui.graphics.Color(0xFF6D28D9))
                        }
                    }
                }
            }
        }
    }
}

private const val SITE_ACCOUNT_URL = "https://www.olenastudy.com.br/perfil"

private fun openSite(context: android.content.Context) {
    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(SITE_ACCOUNT_URL)))
}

/**
 * "Segurança e acesso" (`account-access-panel.tsx`): como a conta entra. O app lê os métodos associados (Google, senha) e o
 * estado do e-mail. Associar, desvincular, redefinir senha e "Sair de todos os aparelhos" mudam o login e continuam no site.
 */
@Composable
private fun AccessCard(uid: String) {
    val colors = OlenaTheme.colors
    val actions = LocalIdentityActions.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var providers by remember(uid) { mutableStateOf<olenastudy.app.data.account.AccountProviders?>(null) }
    var failed by remember(uid) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(uid) {
        when (val result = actions?.providers?.read()) {
            is AccountResult.Ok -> providers = result.value
            is AccountResult.Err -> failed = true
            null -> failed = true
        }
    }
    StCard {
        StTitle("Segurança e acesso")
        StBody("Adicione um método à conta atual para manter os mesmos estudos e conquistas.", 16f, muted = false)
        val rows = listOf(
            "Google" to (providers?.let { if (it.google) (it.googleLabel ?: "Associado") else "Não associado" } ?: if (failed) "Não foi possível conferir a associação." else "Verificando associação…"),
            "Senha" to (providers?.let { if (it.password) "Senha cadastrada" else "Não cadastrada" } ?: if (failed) "Não foi possível conferir a associação." else "Verificando associação…"),
            "E-mail" to (providers?.let { if (it.emailVerified) "E-mail confirmado." else "E-mail ainda não confirmado." } ?: if (failed) "Não foi possível conferir a associação." else "Verificando associação…"),
        )
        rows.forEach { (name, status) ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.text)
                Text(status, fontFamily = ManropeFamily, fontSize = 12.8.sp, color = colors.muted)
            }
        }
        StBody("Associar ou desvincular métodos, redefinir a senha e sair de todos os aparelhos são feitos no site, onde confirmamos que é você.", 13.33f)
        StButton("Gerenciar acesso no site") { openSite(context) }
    }
}

/** Zona de perigo "Excluir conta" (`delete-account-panel.tsx`): mesmo aviso; a exclusão em si é concluída no site, com a confirmação de identidade. */
@Composable
private fun DeleteAccountCard() {
    val colors = OlenaTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    StCard {
        StTitle("Excluir conta")
        StBody("Apaga para sempre a sua conta e os estudos guardados na nuvem, e limpa os dados deste aparelho. Não dá para desfazer.", 16f, muted = false)
        StButton("Excluir minha conta") { open = true }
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
                    StBody("Por segurança, a exclusão é concluída no site: lá você digita o nome da conta e confirmamos sua identidade novamente antes de apagar.", 13.33f)
                }
            },
            confirmButton = { StButton("Abrir no site") { open = false; openSite(context) } },
            dismissButton = { StButton("Cancelar") { open = false } },
        )
    }
}
