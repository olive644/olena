package olenastudy.app.ui.plan

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import olenastudy.app.R
import olenastudy.app.data.account.OlenaReply
import olenastudy.app.data.plan.readMaterial
import olenastudy.app.domain.plan.Material
import olenastudy.app.domain.plan.MaterialQuestion
import olenastudy.app.domain.plan.MaterialText
import olenastudy.app.domain.plan.PlanMaterial
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.profileAction

/** Pede algo à Olena: capacidade, parâmetros e os textos. */
internal typealias OlenaAsk = suspend (capability: String, prompt: String, sources: List<String>) -> OlenaReply

private const val READ_LIMIT = 90_000L
private const val ASK_LIMIT = 75_000L

private val Violet = Color(0xFF7C3AED)
private val Deep = Color(0xFF4B209B)
private val Fine = Color(0xFF1B8F55)
private val Warn = Color(0xFFB45309)
private val Ink = Color(0xFFFFF9EF)

/** Lê o material no aparelho, avisa quando a leitura ficou ruim e, com o consentimento, pede as perguntas à Olena. */
@Composable
internal fun MaterialScreen(
    materials: List<PlanMaterial>, ask: OlenaAsk?, onClose: () -> Unit, onQuestions: (List<MaterialQuestion>) -> Unit,
    preview: List<MaterialText>? = null, modifier: Modifier = Modifier,
    /** Dentro do assistente: segue para a montagem do plano, com ou sem perguntas. */
    onContinue: (() -> Unit)? = null,
    /** Quanto falta para a IA voltar; zero quando está liberada. */
    wait: () -> Long = { 0L },
    onText: (String) -> Unit = {},
    /** Leva aos assuntos prontos quando a IA já foi usada hoje. */
    onTopics: (() -> Unit)? = null,
) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var read by remember(materials) { mutableStateOf(preview ?: emptyList()) }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var made by remember { mutableStateOf(0) }
    LaunchedEffect(materials) {
        if (preview != null) return@LaunchedEffect
        read = emptyList()
        materials.forEach { material ->
            // A leitura roda solta: se um arquivo travar o leitor, a tela desiste dele e segue.
            val job = CoroutineScope(Dispatchers.IO).async { readMaterial(context, Uri.parse(material.uri)) }
            read = read + (withTimeoutOrNull(READ_LIMIT) { job.await() } ?: MaterialText("", "Demorei demais para ler este arquivo. Tente um menor."))
        }
    }
    val reading = read.size < materials.size
    var waited by remember { mutableStateOf(0) }
    LaunchedEffect(sending, reading) { waited = 0; while (sending || reading) { delay(1000); waited++ } }
    val pieces = if (reading) emptyList() else Material.chunks(read.map { it.text })
    BackHandler(onBack = onClose)
    Column(if (onContinue != null) modifier.fillMaxWidth() else modifier.fillMaxSize().background(colors.page).statusBarsPadding().navigationBarsPadding()) {
        if (onContinue == null) Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PaperHeading("SEU MATERIAL", Violet, Deep, 26.dp)
            materials.forEachIndexed { index, material ->
                val item = read.getOrNull(index)
                val tone = when {
                    item == null -> Violet
                    item.warning != null -> Warn
                    else -> Fine
                }
                Column(Modifier.fillMaxWidth().faceted(tone).padding(14.dp)) {
                    Text(material.name, color = Ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 2)
                    Text(
                        when {
                            item == null -> "Lendo no seu aparelho..."
                            item.text.isBlank() -> item.warning ?: "Não achei texto aqui."
                            else -> "${item.text.split(Regex("\\s+")).size} palavras lidas." + (item.warning?.let { " $it" } ?: "")
                        },
                        color = Ink, fontFamily = ManropeFamily, fontSize = 14.sp, lineHeight = 20.sp,
                    )
                    if (item?.warning != null && item.text.isNotBlank()) {
                        Text("Li assim: \"${item.text.take(160)}\"", color = Ink, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
            message?.let { Text(it, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 22.sp) }
            if (made == 0) Text(
                "Ao tocar em Criar perguntas, só o texto lido vai para a Olena, na nuvem. Os arquivos e as fotos ficam no aparelho. Não envie dados pessoais.",
                color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 19.sp,
            )
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (made > 0) PaperButton(if (onContinue != null) "Criar meu plano" else "Voltar ao plano", onContinue ?: onClose, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            // Contas simples são feitas no aparelho e não dependem do limite da IA.
            val blocked = if (made == 0 && !sending) wait() else 0L
            if (blocked > 0 && Material.arithmetic(pieces.joinToString("\n")).isEmpty()) {
                Text(olenastudy.app.domain.plan.AiLimit.message(blocked), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp)
                if (onTopics != null) PaperButton("Escolher assuntos prontos", onTopics, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            } else if (made == 0) PaperButton(
                when { reading -> "Lendo... $waited s"; sending -> "A Olena está criando... $waited s"; else -> "Criar perguntas" },
                {
                    val send = ask
                    if (send != null) {
                        sending = true; message = null
                        val source = pieces.joinToString("\n")
                        onText(source)
                        // Contas simples o aparelho faz sem errar: não precisam da IA.
                        val own = Material.arithmetic(source)
                        if (own.isNotEmpty()) {
                            made = own.size
                            onQuestions(own)
                            message = "Criei ${own.size} contas de adição e subtração aqui no aparelho, a partir do seu material."
                            sending = false
                        } else scope.launch {
                            val answer = withTimeoutOrNull(ASK_LIMIT) { send("quiz", "count=10;options=3;difficulty=medium", pieces) }
                                ?: OlenaReply.Failed("A Olena demorou demais. Toque para tentar de novo.")
                            when (val reply = answer) {
                                is OlenaReply.Ok -> {
                                    val questions = Material.questions(reply.answer).filter { Material.grounded(it, source) }
                                    if (questions.isEmpty()) message = "A Olena não conseguiu montar perguntas com este texto."
                                    else {
                                        made = questions.size
                                        onQuestions(questions)
                                        message = "${questions.size} perguntas do seu material entraram nas práticas e na prova. Confira o Por quê: a Olena pode errar."
                                    }
                                }
                                is OlenaReply.Failed -> message = reply.message
                            }
                            sending = false
                        }
                    }
                },
                Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = ask != null && !reading && !sending && pieces.sumOf { it.length } >= 80,
            )
            if (onContinue != null && made == 0) PaperButton("Criar o plano sem o material", onContinue, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
        }
    }
}
