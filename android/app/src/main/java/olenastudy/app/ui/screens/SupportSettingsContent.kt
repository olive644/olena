package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import olenastudy.app.data.account.SupportMessage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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

@Composable
internal fun SupportSettingsContent(modifier: Modifier = Modifier) {
    val runtime = LocalAccountRuntime.current
    val api = runtime?.support
    if (runtime == null || api == null) { Body("Entre na sua conta para conversar com o time."); return }
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid
    if (uid == null) { Body("Entre na sua conta para conversar com o time."); return }
    // Remonta toda a conversa na troca de conta, inclusive o rascunho.
    key(uid) {
        val owner = LocalLifecycleOwner.current
        val scope = rememberCoroutineScope()
        var feed by remember { mutableStateOf<SupportFeed?>(null) }
        var text by remember { mutableStateOf("") }
        var revision by remember { mutableIntStateOf(0) }
        var loading by remember { mutableStateOf(true) }
        var busy by remember { mutableStateOf<SupportAction?>(null) }
        var failure by remember { mutableStateOf<AccountFailure?>(null) }
        var requestId by remember { mutableStateOf<String?>(null) }
        fun active() = (runtime.session.state.value as? AccountState.SignedIn)?.uid == uid
        LaunchedEffect(uid, owner) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    if (busy == null) {
                        val expected = revision
                        when (val result = api.read()) {
                            is AccountResult.Ok -> if (active() && busy == null && revision == expected) { feed = result.value; failure = null }
                            is AccountResult.Err -> if (active() && busy == null && revision == expected) { failure = result.failure }
                        }
                        loading = false
                    }
                    delay(20000)
                }
            }
        }
        // Uma ação por vez: o segundo toque é ignorado e leituras antigas são descartadas pela revisão.
        fun act(action: SupportAction, call: suspend () -> AccountResult<SupportFeed>, onDone: () -> Unit = {}) {
            if (busy != null) return
            busy = action
            revision++
            scope.launch {
                try {
                    when (val result = call()) {
                        is AccountResult.Ok -> if (active()) { feed = result.value; failure = null; onDone() }
                        is AccountResult.Err -> if (active()) {
                            failure = result.failure
                            // 409: a conversa mudou (encerrada pela equipe, por exemplo). Só relê; o rascunho fica e nada é reenviado.
                            if (result.failure == AccountFailure.Conflict) {
                                val fresh = api.read()
                                if (fresh is AccountResult.Ok && active()) {
                                    feed = fresh.value
                                    if (fresh.value.conversation?.closed == true) failure = null
                                }
                            }
                        }
                    }
                } finally { busy = null }
            }
        }
        SupportConversationBody(feed, text, loading, busy, failure, modifier,
            onTextChange = { if (it.length <= 2000) { text = it; requestId = null } },
            onSend = {
                val value = text
                val id = requestId ?: UUID.randomUUID().toString().also { requestId = it }
                act(SupportAction.Send, { api.send(value, id) }) { text = ""; requestId = null }
            },
            onOpen = { act(SupportAction.Open, api::open) },
            onClose = { act(SupportAction.Close, api::close) })
    }
}

/** A ação em andamento, para travar os botões e dizer o que está acontecendo. */
internal enum class SupportAction { Send, Open, Close }

/** Só as mensagens rolam. O campo e os botões ficam presos embaixo. */
@Composable
internal fun SupportConversationBody(feed: SupportFeed?, text: String, loading: Boolean, busy: SupportAction?, failure: AccountFailure?, modifier: Modifier = Modifier, onTextChange: (String) -> Unit, onSend: () -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    val conversation = feed?.conversation
    val scroll = rememberScrollState()
    // Mensagem nova ou teclado aberto levam ao fim. Quem subiu para reler não é puxado sem novidade.
    LaunchedEffect(conversation?.messages?.size, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (conversation == null) Body("Conte o que aconteceu. Não envie senhas, códigos de acesso ou documentos pessoais. O time responderá nesta conversa.")
            if (loading) Body("Carregando conversa...")
            conversation?.messages?.forEach { message -> SupportBubble(message) }
            if (feed?.deliveryPending == true) Body("Mensagem salva no OlenaStudy. A entrega ao Discord está pendente e será tentada novamente.")
        }
        failure?.let {
            // As mensagens gerais de servidor falam de amigos; aqui o problema é o atendimento.
            val message = if (it == AccountFailure.Server || it == AccountFailure.Forbidden) "Não foi possível conectar ao atendimento. Tente novamente." else stringResource(it.messageRes())
            Text(message, color = colors.text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (feed == null) return@Column
        if (conversation == null || conversation.closed) {
            if (conversation?.closed == true) {
                Text(
                    "Atendimento encerrado. Para falar de novo, abra um novo atendimento.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.text,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (feed.discordAvailable) Body("Ao abrir o atendimento e enviar mensagens, você concorda com o encaminhamento ao canal privado de suporte da equipe no Discord.")
            val label = if (conversation == null) "Abrir atendimento" else "Abrir novo atendimento"
            PaperButton(if (busy == SupportAction.Open) "Abrindo..." else label, onOpen, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = busy == null)
        } else {
            val full = conversation.messages.size >= 100
            if (full) Body("Esta conversa atingiu o limite de 100 mensagens.")
            BasicTextField(
                value = text, onValueChange = onTextChange, enabled = busy == null, maxLines = 4,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.text), cursorBrush = SolidColor(colors.text),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).background(colors.surface).padding(12.dp).semantics { contentDescription = "Sua mensagem ao suporte" },
                decorationBox = { field ->
                    if (text.isEmpty()) Text("Sua mensagem", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    field()
                },
            )
            PaperButton(if (busy == SupportAction.Send) "Enviando..." else "Enviar mensagem", onSend, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = busy == null && !full && text.isNotBlank())
            PaperButton(if (busy == SupportAction.Close) "Fechando..." else "Fechar atendimento", onClose, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet, enabled = busy == null)
        }
    }
}

/** Minha mensagem à direita, a do time à esquerda, aviso de abertura ou encerramento no meio. */
@Composable
private fun SupportBubble(message: SupportMessage) {
    val colors = OlenaTheme.colors
    val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(message.at))
    if (message.event) {
        Text("${message.text} $time", style = MaterialTheme.typography.labelSmall, color = colors.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        return
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = if (message.fromTeam) Alignment.CenterStart else Alignment.CenterEnd) {
        Column(Modifier.fillMaxWidth(0.85f).background(if (message.fromTeam) colors.surface else colors.soft).padding(12.dp)) {
            Text(if (message.fromTeam) "Time OlenaStudy" else "Você", style = MaterialTheme.typography.labelLarge, color = colors.text)
            Text(message.text, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text(time, style = MaterialTheme.typography.labelSmall, color = colors.muted)
        }
    }
}
