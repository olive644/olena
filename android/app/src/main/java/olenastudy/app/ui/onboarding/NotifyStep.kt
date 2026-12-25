package olenastudy.app.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.data.notifications.NoticeNotifier
import olenastudy.app.data.notifications.StudyReminder
import olenastudy.app.ui.ManropeFamily

/** O que a pessoa quer receber: tudo, só o lembrete de estudo, ou nada por enquanto. */
enum class NotifyChoice { All, StudyOnly, None }

/** O título conversa com o que ela disse que mais quer. */
internal fun notifyTitle(wish: String): String = when (wish) {
    "grades" -> "Quer notas melhores?"
    "college" -> "Quer entrar na faculdade?"
    "speed" -> "Quer aprender mais rápido?"
    "delay" -> "Quer parar de adiar?"
    else -> "Quer manter o ritmo?"
}

/** Pede a permissão do Android quando falta e segue com a escolha, tenha ela sido aceita ou não. */
@Composable
internal fun NotifyStep(wish: String, goal: Int, onDone: (NotifyChoice) -> Unit) {
    val context = LocalContext.current
    var waiting by rememberSaveable { mutableStateOf(NotifyChoice.None) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone(waiting) }
    NotifyScreen(wish, goal) { choice ->
        waiting = choice
        if (choice != NotifyChoice.None && NoticeNotifier.needsPermission(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else onDone(choice)
    }
}

/** Quando o celular começa a vibrar, em segundos: o mesmo instante de [phoneRing]. */
internal const val NOTIFY_S = .8

@Composable
internal fun NotifyScreen(wish: String, goal: Int, onChoose: (NotifyChoice) -> Unit) {
    val c = onbColors()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) { heading() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentText(notifyTitle(wish), 0, 32f, Modifier.fillMaxWidth(), weight = FontWeight.Black, textAlign = TextAlign.Center)
            Text("O segredo é voltar todo dia. E ter quem lembre você.", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 25.sp, color = c.muted, textAlign = TextAlign.Center)
        }
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // Ela em pé na beirada do celular, de olho no aviso que chega.
            val clock = sceneClock()
            var startled by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) { delay(900); startled = 1 }
            SoundOnce("onb-notify") { OnboardingSounds.notify(NOTIFY_S) }
            OlenaArt(Modifier.offset(x = 4.dp, y = 4.dp).size(132.dp), cheer = startled, moves = listOf(OlenaMove.Scan, OlenaMove.Startle, OlenaMove.Proud))
            // O celular vibra quando o aviso chega.
            Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { rotationZ = phoneRing(clock.floatValue) }) {
                PaperPhone(pop = { ReminderCard(goal) }) {
                    EntryFacets(Modifier.fillMaxSize())
                    Text("18:00", Modifier.fillMaxWidth().padding(top = 26.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 34.sp, color = Color(0xFF292432), textAlign = TextAlign.Center)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Um lembrete por dia, às 18h, só quando você ainda não estudou.", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, color = c.muted, textAlign = TextAlign.Center)
            OnbButton("Ativar notificações", Modifier.fillMaxWidth().heightIn(min = 58.dp), primary = true) { onChoose(NotifyChoice.All) }
            OnbButton("Só o lembrete de estudo", Modifier.fillMaxWidth().heightIn(min = 56.dp)) { onChoose(NotifyChoice.StudyOnly) }
            Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onChoose(NotifyChoice.None) }.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                Text("Agora não", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = c.muted)
            }
        }
    }
}

/** O mesmo texto que o celular vai mostrar ([StudyReminder.text]), num cartão de papel que passa por cima da moldura. */
@Composable
private fun ReminderCard(goal: Int) {
    val c = onbColors()
    val (title, text) = StudyReminder.text(goal - 1)
    Row(
        Modifier.offset(y = 92.dp).wrapContentWidth(unbounded = true).width(436.dp).popIn(delayMillis = 650, rise = (-46).dp, from = .8f, tilt = -5f, duration = 620)
            .onbPanel(c.field, Color(0xFFD9C7A3), c.bubbleFacet, Color(0xFFF7EAD2), c.chipLine, RoundedCornerShape(12.dp, 28.dp, 14.dp, 24.dp), 24.dp, 30.dp, 7.dp)
            .clearAndSetSemantics { contentDescription = "Exemplo do aviso: $title. $text" }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(painterResource(R.drawable.art_olena_favicon), null, Modifier.size(70.dp).clip(CutCornerShape(9.dp)))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("OlenaStudy", Modifier.weight(1f), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.muted)
                Text("agora", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.muted)
            }
            Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 21.sp, lineHeight = 26.sp, color = c.text)
            Text(text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 23.sp, color = c.text)
        }
    }
}
