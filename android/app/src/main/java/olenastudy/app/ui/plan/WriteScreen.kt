package olenastudy.app.ui.plan

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import olenastudy.app.data.account.OlenaReply
import olenastudy.app.data.plan.readMaterial
import olenastudy.app.domain.plan.AiGrade
import olenastudy.app.domain.plan.Material
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.domain.plan.Lesson
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.WritingGrade
import olenastudy.app.domain.plan.gradeWriting
import olenastudy.app.domain.plan.planXp
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.ShareFiles
import olenastudy.app.ui.screens.profileAction

internal enum class WritePage { Choose, Type, Photo, Check, Done }

private val Violet = Color(0xFF7C3AED)
private val Deep = Color(0xFF4B209B)
private val Green = Color(0xFF1B8F55)
private val Red = Color(0xFFC73B40)
private val Pink = Color(0xFFBE185D)
private val Blue = Color(0xFF2563EB)

/**
 * Escrever: a pessoa explica o assunto digitando ou fotografa o caderno. A foto é lida no aparelho e não sai dele; o
 * texto, que a pessoa pode consertar, vai para a Olena corrigir. Sem a Olena, a conferência é pelas palavras principais.
 */
@Composable
internal fun WriteScreen(
    lessons: List<Lesson>, player: CuePlayer?, onClose: () -> Unit, onFinished: (xp: Int) -> Unit, onRetry: () -> Unit, earned: Boolean = false,
    start: WritePage = WritePage.Choose, grader: Grader? = null,
) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val topic = lessons.joinToString(" e ") { it.topic }
    val concept = lessons.joinToString(" ") { it.concept }
    val started = remember { System.currentTimeMillis() }
    var page by rememberSaveable { mutableStateOf(start) }
    var text by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var grade by remember { mutableStateOf<WritingGrade?>(null) }
    var ai by remember { mutableStateOf<AiGrade?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var warning by rememberSaveable { mutableStateOf<String?>(null) }
    var readFrom by rememberSaveable { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var checks by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var result by remember { mutableStateOf<PlanResult?>(null) }
    // Na foto, a pessoa marca o que a resposta dela tem.
    val ideas = remember(lessons) { lessons.flatMap { it.concept.split(". ").map { part -> part.trim().trimEnd('.') } }.filter { it.length > 3 } + "Dei um exemplo" + "Escrevi com minhas palavras" }
    fun go(value: WritePage) { player?.play("plan-next", PlanSounds::next); page = value }
    fun finish(score: Int, found: Int) {
        result = PlanResult(PlanStep.Write, topic, score, found, ((System.currentTimeMillis() - started) / 1000).toInt(), planXp(PlanStep.Write, score), earned, "IDEIAS")
        page = WritePage.Done
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { photo = it.toString(); go(WritePage.Photo) } }
    var taking by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> if (taken) taking?.let { photo = it; go(WritePage.Photo) } }
    fun shoot() {
        runCatching {
            val file = File(ShareFiles.folder(context), "resposta-${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, ShareFiles.authority(context), file)
            taking = uri.toString()
            camera.launch(uri)
        }
    }
    fun pick() { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(photo) {
        val address = photo ?: return@LaunchedEffect
        if (address == readFrom) return@LaunchedEffect
        reading = true; text = ""; warning = null
        val found = readMaterial(context, Uri.parse(address))
        text = found.text.take(1500); warning = found.warning; readFrom = address; reading = false
    }
    fun correct() {
        val written = text
        notice = null; ai = null
        fun local() { grade = gradeWriting(written, concept); go(WritePage.Check) }
        val send = grader
        if (send == null) local()
        else {
            sending = true
            scope.launch {
                val (result, problem) = send(written.take(Material.MAX_ANSWER), concept.take(Material.MAX_ANSWER))
                sending = false
                if (result != null) { ai = result; grade = null; go(WritePage.Check) }
                else { notice = problem; local() }
            }
        }
    }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(colors.page).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
        }
        val done = result
        if (page == WritePage.Done && done != null) {
            ResultView(done, player, onRetry) { onFinished(done.xp) }
            return@Column
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (page) {
                WritePage.Choose -> {
                    OlenaBubble("Explique com suas palavras: $topic. Dê um exemplo seu.", R.drawable.art_olena_discoveries)
                    Choice("Digitar", "Escreva aqui no celular", Violet, 1) { go(WritePage.Type) }
                    Choice("Fotografar o caderno", "Escreva no papel e tire uma foto", Pink, 2, ::shoot)
                    Choice("Escolher da galeria", "Use uma foto que você já tirou", Blue, 3, ::pick)
                }
                WritePage.Type -> {
                    PaperHeading("SUA VEZ", Violet, Deep, 26.dp)
                    Text("Explique $topic e dê um exemplo.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Field(text, 190) { text = it }
                }
                WritePage.Photo -> {
                    PaperHeading("SUA FOTO", Violet, Deep, 26.dp)
                    val image by produceState<ImageBitmap?>(null, photo) {
                        value = photo?.let { address -> withContext(Dispatchers.IO) { decode(context, Uri.parse(address)) } }
                    }
                    image?.let { Image(it, "Foto da sua resposta", Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(10.dp, 26.dp, 10.dp, 22.dp)), contentScale = ContentScale.Fit) }
                    PaperButton("Tirar outra", ::shoot, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                    warning?.let { Note(it, Color(0xFFB45309)) }
                    if (reading) Text("Lendo sua letra no aparelho...", color = colors.muted, fontFamily = ManropeFamily, fontSize = 15.sp)
                    else {
                        Text("Li assim. Conserte o que saiu errado antes de corrigir.", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Field(text, 120) { text = it }
                        PaperButton("Conferir eu mesmo", { grade = null; ai = null; notice = null; go(WritePage.Check) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                    }
                }
                WritePage.Check -> {
                    val typed = grade
                    PaperHeading("GABARITO", Violet, Deep, 26.dp)
                    lessons.forEach { lesson ->
                        Box(Modifier.fillMaxWidth().faceted(Violet).padding(16.dp)) {
                            Text("${lesson.concept}\n\nExemplo: ${lesson.example}", color = inkOn(Violet), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp)
                        }
                    }
                    notice?.let { Note("$it Conferi só pelas palavras principais.", Color(0xFFB45309)) }
                    val smart = ai
                    if (smart != null) {
                        Note("Nota da Olena: ${smart.score} de 100. ${smart.comment}".trim(), Violet)
                        if (smart.right.isNotEmpty()) Words("Você acertou", smart.right, Green)
                        if (smart.missing.isNotEmpty()) Words("Faltou ou está errado", smart.missing, Red)
                        Text("Correção feita por IA, que pode errar. Compare com o gabarito.", color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 19.sp)
                    } else if (typed != null) {
                        if (typed.found.isNotEmpty()) Words("Você usou", typed.found, Green)
                        if (typed.missing.isNotEmpty()) Words("Faltou falar de", typed.missing, Red)
                        Text("A nota compara palavras principais, não o sentido da frase. Leia o gabarito e compare.", color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 19.sp)
                    } else {
                        Text("Toque no que a sua resposta tem.", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        ideas.forEachIndexed { number, idea ->
                            val on = number in checks
                            val tone = if (on) Green else if (colors.isDark) Color(0xFF3B3548) else Color(0xFF6E6779)
                            Box(Modifier.fillMaxWidth().faceted(tone).profileAction { player?.play("plan-tap", PlanSounds::tap); checks = if (on) checks - number else checks + number }
                                .semantics(mergeDescendants = true) { selected = on }.heightIn(min = 52.dp).padding(14.dp)) {
                                Text("${if (on) "✓  " else ""}$idea", color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }
                    }
                }
                WritePage.Done -> Unit
            }
            Box(Modifier.height(4.dp))
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (page) {
                WritePage.Type, WritePage.Photo -> {
                    if (grader != null) Text("Ao corrigir, o texto vai para a Olena, na nuvem. A foto fica no aparelho.", color = colors.muted, fontFamily = ManropeFamily, fontSize = 12.sp, lineHeight = 17.sp)
                    PaperButton(if (sending) "A Olena está lendo..." else "Corrigir", ::correct, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = !sending && !reading && text.isNotBlank())
                }
                WritePage.Check -> PaperButton("Ver resultado", {
                    val typed = grade
                    val smart = ai
                    when {
                        smart != null -> finish(smart.score, smart.right.size)
                        typed != null -> finish(typed.score, typed.found.size)
                        else -> finish(checks.size * 100 / ideas.size, checks.size)
                    }
                }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
                else -> Unit
            }
        }
    }
}

/** Corrige com a Olena: devolve a correção ou o motivo de não ter dado. */
internal typealias Grader = suspend (answer: String, expected: String) -> Pair<AiGrade?, String?>

internal fun olenaGrader(ask: OlenaAsk): Grader = { answer, expected ->
    when (val reply = ask("grade", "corrigir resposta", listOf(answer, expected))) {
        is OlenaReply.Ok -> Material.grade(reply.answer).let { it to if (it == null) "A Olena respondeu fora do formato." else null }
        is OlenaReply.Failed -> null to reply.message
    }
}

@Composable
private fun Field(text: String, height: Int, onText: (String) -> Unit) {
    val colors = OlenaTheme.colors
    val surface = if (colors.isDark) Color(0xFF26222F) else Color.White
    val line = if (colors.isDark) Color(0xFF3B3548) else Color(0xFFE6DDC9)
    BasicTextField(
        text, { onText(it.take(1500)) },
        Modifier.fillMaxWidth().paperPanel(surface, line, surface, Color.Transparent, line, RoundedCornerShape(10.dp, 24.dp, 10.dp, 20.dp), 16.dp, 24.dp, 4.dp)
            .heightIn(min = height.dp).padding(16.dp).semantics { contentDescription = "Sua explicação" },
        textStyle = TextStyle(color = colors.text, fontFamily = ManropeFamily, fontSize = 17.sp, lineHeight = 26.sp),
        cursorBrush = SolidColor(Violet),
        decorationBox = { field ->
            Box { if (text.isEmpty()) Text("Comece a escrever...", color = colors.muted, fontFamily = ManropeFamily, fontSize = 17.sp); field() }
        },
    )
}

@Composable
private fun Note(text: String, color: Color) {
    Box(Modifier.fillMaxWidth().faceted(color).padding(14.dp)) {
        Text(text, color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun ColumnScope.Choice(title: String, help: String, color: Color, order: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().enter(order, title).faceted(color).profileAction(onClick = onClick).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(title, color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
        Text(help, color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontSize = 14.sp)
    }
}

@Composable
private fun Words(title: String, words: List<String>, color: Color) {
    Box(Modifier.fillMaxWidth().faceted(color).padding(14.dp)) {
        Text("$title: ${words.joinToString(", ")}.", color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 22.sp)
    }
}

/** Reduz a foto antes de abrir, para não estourar a memória. */
private fun decode(context: android.content.Context, uri: Uri): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
}.getOrNull()
