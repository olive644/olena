package olenastudy.app.ui.screens

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.data.account.SupportFeed
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCheckbox

@Composable
internal fun SupportSettingsContent() {
    val runtime = LocalAccountRuntime.current
    val api = runtime?.support
    if (runtime == null || api == null) { Body("Entre na sua conta para conversar com o time."); return }
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid
    if (uid == null) { Body("Entre na sua conta para conversar com o time."); return }
    // Remonta toda a conversa na troca de conta, inclusive rascunho e consentimento.
    key(uid) {
        val owner = LocalLifecycleOwner.current
        val scope = rememberCoroutineScope()
        var feed by remember { mutableStateOf<SupportFeed?>(null) }
        var text by remember { mutableStateOf("") }
        var consent by remember { mutableStateOf(false) }
        var revision by remember { mutableIntStateOf(0) }
        var loading by remember { mutableStateOf(true) }
        var sending by remember { mutableStateOf(false) }
        var failure by remember { mutableStateOf<AccountFailure?>(null) }
        var requestId by remember { mutableStateOf<String?>(null) }
        fun active() = (runtime.session.state.value as? AccountState.SignedIn)?.uid == uid
        LaunchedEffect(uid, owner) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    if (!sending) {
                        val expected = revision
                        when (val result = api.read()) {
                            is AccountResult.Ok -> if (active() && !sending && revision == expected) { feed = result.value; failure = null }
                            is AccountResult.Err -> if (active() && !sending && revision == expected) { failure = result.failure }
                        }
                        loading = false
                    }
                    delay(20000)
                }
            }
        }
        SupportConversationBody(feed, text, consent, loading, sending, failure,
            onTextChange = { if (it.length <= 2000) { text = it; requestId = null } },
            onConsentChange = { consent = it },
            onSend = {
                    if (!sending) {
                        sending = true
                        revision++
                        val value = text
                        val id = requestId ?: UUID.randomUUID().toString().also { requestId = it }
                        scope.launch {
                            try {
                                when (val result = api.send(value, id, consent)) {
                                    is AccountResult.Ok -> if (active()) { feed = result.value; text = ""; requestId = null; failure = null }
                                    is AccountResult.Err -> if (active()) failure = result.failure
                                }
                            } finally { sending = false }
                        }
                    }
                })
    }
}

@Composable
internal fun SupportConversationBody(feed: SupportFeed?, text: String, consent: Boolean, loading: Boolean, sending: Boolean, failure: AccountFailure?, onTextChange: (String) -> Unit, onConsentChange: (Boolean) -> Unit, onSend: () -> Unit) {
    val colors = OlenaTheme.colors
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Body("Conte o que aconteceu. Não envie senhas, códigos de acesso ou documentos pessoais. O time responderá nesta conversa.")
            if (loading) Body("Carregando conversa...")
            failure?.let { Text(stringResource(it.messageRes()), color = colors.text) }
            feed?.let { current ->
                if (current.conversation?.messages.isNullOrEmpty()) Body("Como podemos ajudar?")
                current.conversation?.messages?.forEach { message ->
                    Column(Modifier.fillMaxWidth().background(if (message.fromTeam) colors.surface else colors.soft).padding(12.dp)) {
                        Text(if (message.fromTeam) "Time OlenaStudy" else "Você", style = MaterialTheme.typography.labelLarge, color = colors.text)
                        Text(message.text, style = MaterialTheme.typography.bodyMedium, color = colors.text)
                        Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(message.at)), style = MaterialTheme.typography.labelSmall, color = colors.text)
                    }
                }
                if (current.deliveryPending) Body("Mensagem salva no OlenaStudy. A entrega ao Discord está pendente e será tentada novamente.")
                if (current.discordAvailable) {
                    Row(Modifier.fillMaxWidth().toggleable(value = consent, enabled = !sending, role = Role.Checkbox, onValueChange = onConsentChange).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { PaperCheckbox(consent); Text("Concordo em enviar estas mensagens ao canal privado da equipe no Discord para receber atendimento.", color = colors.text) }
                }
                Text("Sua mensagem", color = colors.text)
                BasicTextField(
                    value = text, onValueChange = onTextChange, enabled = !sending,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.text), cursorBrush = SolidColor(colors.text),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp).background(colors.surface).padding(12.dp).semantics { contentDescription = "Sua mensagem ao suporte" },
                )
                Text("${text.length}/2000", color = colors.text, style = MaterialTheme.typography.labelSmall)
                val full = (current.conversation?.messages?.size ?: 0) >= 100
                if (full) Body("Esta conversa atingiu o limite de 100 mensagens.")
                PaperButton(if (sending) "Enviando..." else "Enviar mensagem", onSend, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = !sending && !full && text.isNotBlank() && (!current.discordAvailable || consent))
            }
        }
}
