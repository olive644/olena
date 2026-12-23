package olenastudy.app.ui.plan

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.plan.LOW_SCORE
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.screens.ShareFiles
import olenastudy.app.ui.screens.ShareTargets
import olenastudy.app.ui.screens.ShareTargetsRow
import olenastudy.app.ui.screens.saveCard

internal data class PlanResult(
    val step: PlanStep, val topic: String, val accuracy: Int, val combo: Int, val seconds: Int, val xp: Int, val earned: Boolean = false,
    /** Na escrita a primeira ficha conta as ideias em vez do combo. */
    val comboLabel: String = "COMBO",
    /** Nome da etapa quando não é o padrão, como "Partida" no xadrez. */
    val stepLabel: String? = null,
)

private val Cream = Color(0xFFFFF9EF)
private val Gold = Color(0xFFFACC15)
private val GoldDeep = Color(0xFFB45309)
private val Blue = Color(0xFF2563EB)
private val Green = Color(0xFF1FA862)
private val Purple = Color(0xFF7C3AED)
private val Orange = Color(0xFFD9560B)

private fun titleOf(accuracy: Int) = when { accuracy == 100 -> "PERFEITO"; accuracy >= LOW_SCORE -> "MUITO BEM"; else -> "QUASE LÁ" }

@Composable
internal fun ColumnScope.ResultView(result: PlanResult, player: CuePlayer?, onRetry: () -> Unit, onFinished: () -> Unit) {
    val colors = OlenaTheme.colors
    var sharing by remember { mutableStateOf(false) }
    var burst by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { player?.play("practice-finish", PlanSounds::finish); if (result.accuracy >= LOW_SCORE) burst = 1 }
    if (sharing) {
        BackHandler { sharing = false }
        ResultShare(result) { player?.play("plan-back", PlanSounds::back); sharing = false }
        return
    }
    val low = result.accuracy < LOW_SCORE
    Box(Modifier.weight(1f).fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val room = maxHeight
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = room).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                FloatingOlena(if (low) R.drawable.art_olena_discovery_balance else R.drawable.art_olena_widget_welcome, 150.dp, Modifier.enter(0, "olena"))
                Spacer(Modifier.height(12.dp))
                PaperLine(titleOf(result.accuracy), Gold, GoldDeep, 40.dp, Modifier.fillMaxWidth().enter(1, "title"))
                Text(
                    when {
                        low -> "Refaça para subir a nota, ou pule e siga em frente."
                        result.step == PlanStep.Exam -> "Prova feita sem ajuda."
                        result.stepLabel != null -> "Você jogou contra a Poliana."
                        result.step == PlanStep.Write -> "Você explicou com suas palavras."
                        else -> "Você aprendeu e praticou."
                    },
                    Modifier.padding(top = 8.dp, bottom = 18.dp), color = colors.muted, textAlign = TextAlign.Center,
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                )
                Stats(result)
                if (result.earned) Text("Esta etapa já tinha rendido XP.", Modifier.padding(top = 10.dp), color = colors.muted,
                    fontFamily = ManropeFamily, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
        PaperBurst(burst, Modifier.fillMaxSize())
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PaperButton(if (low) "Melhorar minha nota" else "Continuar", if (low) onRetry else onFinished, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaperButton("Compartilhar", { player?.play("plan-sheet", PlanSounds::sheet); sharing = true }, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
            if (low) PaperButton("Pular", onFinished, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
        }
    }
}

@Composable
private fun Stats(result: PlanResult) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(result.comboLabel, "${result.combo}", Blue, Modifier.weight(1f).enter(3, "a"))
            Stat("ACERTOS", "${result.accuracy}", Green, Modifier.weight(1f).enter(4, "b"), percent = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("TEMPO", "%d:%02d".format(result.seconds / 60, result.seconds % 60), Purple, Modifier.weight(1f).enter(5, "c"))
            Stat("XP", "${if (result.earned) 0 else result.xp}", Orange, Modifier.weight(1f).enter(6, "d"))
        }
    }
}

/** Ficha de cor cheia, com o nome e o número em lettering de papel e a sombra na cor do fundo. */
@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier, percent: Boolean = false) {
    val depth = lerp(color, Color.Black, .5f)
    Column(
        modifier.faceted(color).semantics(mergeDescendants = true) { contentDescription = "$label $value${if (percent) "%" else ""}" }
            .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PaperLine(label, Cream, depth, 15.dp, Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            PaperLine(value, Cream, depth, 30.dp, Modifier.width((value.length * 18).dp))
            if (percent) PercentSign(Cream, depth, 26.dp)
        }
    }
}

/** O lettering não tem o sinal de porcentagem: recortado aqui no mesmo jeito. */
@Composable
internal fun PercentSign(face: Color, depth: Color, height: Dp) {
    Canvas(Modifier.size(height * .72f, height)) {
        val w = size.width
        val h = size.height
        fun quad(color: Color, down: Float, vararg p: Float) = drawPath(Path().apply {
            moveTo(p[0] * w, p[1] * h + down)
            for (i in 2 until p.size step 2) lineTo(p[i] * w, p[i + 1] * h + down)
            close()
        }, color)
        listOf(depth to 2.dp.toPx(), face to 0f).forEach { (color, down) ->
            quad(color, down, .72f, .06f, .98f, .06f, .28f, .9f, .02f, .9f)
            quad(color, down, .02f, .08f, .4f, .06f, .38f, .36f, .04f, .38f)
            quad(color, down, .6f, .6f, .98f, .58f, .96f, .9f, .62f, .92f)
        }
    }
}

@Composable
internal fun ResultShareCard(result: PlanResult, username: String, today: LocalDate, modifier: Modifier) {
    val ink = Color(0xFF17151C)
    val shade = Color(0xFFBDB3A2)
    Column(
        modifier.background(Cream)
            .paperPanel(Cream, Cream, Color(0xFFEDE3FF), Color(0xFFF1E7D3), Color(0xFFD7CBB7),
                RoundedCornerShape(10.dp, 30.dp, 14.dp, 26.dp), radius = 30.dp, facet = 60.dp, shift = 0.dp)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.ic_launcher_olena), null, Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
            PaperLine("OLENASTUDY", ink, shade, 30.dp, Modifier.weight(1f, fill = false))
        }
        Image(painterResource(R.drawable.art_olena_widget_welcome), null, Modifier.size(140.dp))
        PaperLine(titleOf(result.accuracy), Color(0xFFE8A200), Color(0xFF9A4A06), 34.dp, Modifier.fillMaxWidth())
        Text("${result.stepLabel ?: if (result.step == PlanStep.Exam) "Prova" else stepName(result.step)}: ${result.topic}", color = ink, textAlign = TextAlign.Center,
            fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 2)
        Stats(result)
        PaperLine(today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), ink, shade, 24.dp, Modifier.fillMaxWidth())
        if (username.isNotBlank()) Text("@$username", color = Color(0xFF6E6779), fontFamily = ManropeFamily, fontSize = 12.sp)
    }
}

@Composable
private fun ColumnScope.ResultShare(result: PlanResult, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = OlenaTheme.colors
    val scope = rememberCoroutineScope()
    val runtime = olenastudy.app.ui.screens.LocalAccountRuntime.current
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    val username = (((snapshot as? Loadable.Ready)?.value?.profile as? AccountResult.Ok)?.value?.username).orEmpty()
    val targets = remember { ShareTargets.installed(context) }
    val layer = rememberGraphicsLayer()
    var status by remember { mutableStateOf("") }
    val today = remember { LocalDate.now() }
    val text = "${result.accuracy}% de acertos em ${result.topic} no OlenaStudy"
    fun withCard(use: suspend (Bitmap) -> Unit) {
        scope.launch {
            try {
                use(layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false))
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                status = "Não foi possível compartilhar. Tente de novo."
            }
        }
    }
    fun send(packageName: String?) = withCard { bitmap ->
        val uri = withContext(Dispatchers.IO) { ShareFiles.write(context, bitmap, "resultado.png") }
        context.startActivity(ShareTargets.intent(uri, "Compartilhar resultado", text, packageName))
    }
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ResultShareCard(result, username, today, Modifier.widthIn(max = 300.dp).fillMaxWidth().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        })
        ShareTargetsRow(targets, { send(it.packageName) }, {
            withCard { bitmap -> status = if (saveCard(context, bitmap, "resultado-$today-${result.step.name}.png")) "" else "Não foi possível salvar." }
        }, { send(null) }, colors.text)
        if (status.isNotEmpty()) Text(status, color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp)
    }
    Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
        PaperButton("Voltar", onBack, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
    }
}
