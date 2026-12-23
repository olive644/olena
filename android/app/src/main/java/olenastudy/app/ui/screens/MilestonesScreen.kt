package olenastudy.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperPanel

private val Indigo = Color(0xFF4F46E5)

/** A montanha com bandeira: ícone e cor só dos marcos. */
@Composable
private fun SummitArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.width / 32f
        facet(Color(0xFF312E81), u, 1f, 30f, 14f, 9f, 27f, 30f)
        facet(Color(0xFF818CF8), u, 14f, 9f, 31f, 30f, 19f, 30f)
        facet(Color(0xFFE0E7FF), u, 14f, 9f, 19f, 17f, 15f, 15f, 12f, 18f, 9f, 17f)
        facet(Color(0xFFFFF9EF), u, 13f, 1f, 15f, 1f, 15f, 11f, 13f, 11f)
        facet(Color(0xFFFACC15), u, 15f, 1f, 26f, 4f, 15f, 8f)
    }
}

/** O botão que leva à tela dos marcos. */
@Composable
internal fun MilestonesButton(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .paperPanel(Indigo, Color(0xFF312E81), Color(0xFF6D66F0), Color.Transparent, Color(0xFF312E81),
                RoundedCornerShape(6.dp, 20.dp, 8.dp, 16.dp), radius = 20.dp, facet = 28.dp, shift = 4.dp)
            .profileAction(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.paperPanel(Color(0xFFFFF9EF), Color(0xFFC7D2FE), Color(0xFFE0E7FF), Color.Transparent, Color(0xFFC7D2FE),
                RoundedCornerShape(5.dp, 12.dp, 6.dp, 9.dp), radius = 12.dp, facet = 9.dp, shift = 3.dp).padding(8.dp),
        ) { SummitArt(Modifier.size(32.dp)) }
        Column(Modifier.weight(1f)) {
            Text("Seus marcos", color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text("Veja e compartilhe", color = Color(0xFFE0E7FF), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(26.dp))
    }
}

/** Cartão que vira imagem: cores fixas de papel claro, para sair igual nos dois temas. */
@Composable
internal fun MilestonesShareCard(mine: MyMilestones, username: String, today: LocalDate, modifier: Modifier = Modifier) {
    OlenaTheme(darkTheme = false) {
        Column(
            modifier.background(Color(0xFFFFF9EF))
                .paperPanel(Color(0xFFFFF9EF), Color(0xFFFFF9EF), Color(0xFFE0E7FF), Color(0xFFF1E7D3), Color(0xFFD7CBB7),
                    RoundedCornerShape(10.dp, 30.dp, 14.dp, 26.dp), radius = 30.dp, facet = 60.dp, shift = 0.dp)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painterResource(R.drawable.ic_launcher_olena), null, Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
                PaperLine("OLENASTUDY", Color(0xFF17151C), Color(0xFFBDB3A2), 30.dp, Modifier.weight(1f, fill = false))
            }
            PaperLine("meus marcos", Indigo, Color(0xFF312E81), 26.dp, Modifier.fillMaxWidth())
            MilestoneRows(mine)
            PaperDate(today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), 26.dp, Indigo)
            if (username.isNotBlank()) Text("@$username", color = Color(0xFF6E6779), fontFamily = ManropeFamily, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun MilestonesScreen(mine: MyMilestones, onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val runtime = LocalAccountRuntime.current
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    val username = (((snapshot as? Loadable.Ready)?.value?.profile as? AccountResult.Ok)?.value?.username).orEmpty()
    val targets = remember { ShareTargets.installed(context) }
    val layer = rememberGraphicsLayer()
    val today = remember { LocalDate.now() }
    var status by remember { mutableStateOf("") }
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(.85f, Spring.StiffnessMediumLow)) }
    fun close() {
        scope.launch {
            if (!reduce) enter.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            onClose()
        }
    }
    fun withCard(use: suspend (Bitmap) -> Unit) {
        // Sem os números ainda não há o que mostrar: a imagem nunca sai com reticências.
        if (listOf(mine.streak, mine.level, mine.rounds, mine.cards, mine.achievements).any { it == null }) {
            status = "Aguarde os marcos carregarem (é preciso estar na conta)."
            return
        }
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
        val uri = withContext(Dispatchers.IO) { ShareFiles.write(context, bitmap, "marcos.png") }
        context.startActivity(ShareTargets.intent(uri, "Compartilhar marcos", "Meus marcos no OlenaStudy", packageName))
    }
    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { close() }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = (1f - enter.value) * size.height * .35f
                alpha = enter.value.coerceIn(0f, 1f)
            }.background(colors.page),
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).profileAction(role = Role.Button) { close() }.semantics { contentDescription = "Voltar" },
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(30.dp).graphicsLayer { scaleX = -1f }) }
                    Text("Seus marcos", Modifier.weight(1f).padding(start = 6.dp).semantics { heading() }, color = colors.text,
                        fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 24.sp)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MilestonesShareCard(mine, username, today, Modifier.widthIn(max = 420.dp).fillMaxWidth().drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    })
                    ShareTargetsRow(targets, { send(it.packageName) }, {
                        withCard { bitmap ->
                            status = if (saveCard(context, bitmap, "marcos-$today.png")) ""
                            else "Não foi possível salvar."
                        }
                    }, { send(null) }, colors.text)
                    if (status.isNotEmpty()) Text(status, color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp)
                }
            }
        }
    }
}
