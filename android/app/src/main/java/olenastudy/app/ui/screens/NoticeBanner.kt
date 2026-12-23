package olenastudy.app.ui.screens

import olenastudy.app.domain.notifications.Milestones
import olenastudy.app.data.notifications.NoticeNotifier
import olenastudy.app.data.notifications.NoticeDelivery
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.notifications.NoticeStore
import olenastudy.app.domain.notifications.NotificationRules
import olenastudy.app.domain.notifications.SocialNotice
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme

/** Pedido vindo do toque numa notificação do celular. */
object NoticeRequests {
    var open by mutableStateOf(false)
}

/** Enquanto o app está na tela, avisa na hora em que chega uma curtida ou um seguidor. */
@Composable
internal fun NoticeBanner(state: BellState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val runtime = LocalAccountRuntime.current ?: return
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid
    val lifecycle = LocalLifecycleOwner.current
    val bell by rememberUpdatedState(state)
    var banner by remember { mutableStateOf<List<SocialNotice>>(emptyList()) }
    var visible by remember { mutableStateOf(false) }
    // Publica o que foi ganho para os amigos verem: ao entrar e a cada recompensa nova.
    val earned by MathLocalStore.rewardsRevision.collectAsStateWithLifecycle()
    var published by remember { mutableStateOf<Pair<String, Long>?>(null) }
    LaunchedEffect(uid, earned) {
        if (uid == null) return@LaunchedEffect
        // Espera a recompensa chegar à conta e junta várias em um pedido só (o servidor limita por minuto).
        // Cada publicação faz o servidor reler o histórico inteiro: numa sessão seguida, no máximo uma a cada dez minutos.
        delay(maxOf(20_000L, published?.takeIf { it.first == uid }?.let { 600_000L - (System.currentTimeMillis() - it.second) }?.coerceAtMost(600_000L) ?: 0L))
        published = uid to System.currentTimeMillis()
        if (AppPreferences(context.applicationContext).snapshot.first().flag(SettingFlags.ShareActivity))
            (runtime.publishActivities() as? AccountResult.Ok)?.let { BellCache.put(uid, it.value) }
    }
    LaunchedEffect(uid, lifecycle) {
        if (uid == null) return@LaunchedEffect
        val store = NoticeStore(context)
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(2_000L)
            var round = 0
            while (true) {
                // Convites e lances dos amigos no xadrez: uma consulta pequena a cada três minutos.
                if (bell.activityOn) olenastudy.app.data.notifications.ChessNotices.check(context, uid, store)
                round++
                (runtime.readPublicDirectory() as? AccountResult.Ok)?.value?.let { feed ->
                    BellCache.put(uid, feed)
                    val before = store.seen(uid)
                    val allowed = NotificationRules.allowed(feed.notifications, bell.followersOn, bell.activityOn)
                    store.remember(uid, feed.notifications.map { it.key })
                    val fresh = if (before == null) emptyList() else NotificationRules.fresh(allowed, before)
                    // Além da faixa dentro do app, o aviso fica na barra do celular.
                    NoticeDelivery.post(context, fresh)
                    NotificationRules.groupNotices(fresh.filter { it.kind != "activity" }).forEach { group ->
                        banner = group
                        visible = true
                        delay(6_000L)
                        visible = false
                        delay(400L)
                    }
                }
                delay(90_000L)
            }
        }
    }
    AnimatedVisibility(
        visible,
        modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
        enter = slideInVertically(spring(.6f, Spring.StiffnessMediumLow)) { -it * 2 } + fadeIn(),
        exit = slideOutVertically { -it * 2 } + fadeOut(),
    ) {
        if (banner.isNotEmpty()) NoticeBannerCard(banner) {
            visible = false
            onOpen()
        }
    }
}

/** Avisa no celular quando um marco novo é alcançado. */
@Composable
internal fun MilestoneWatcher() {
    val context = LocalContext.current
    val runtime = LocalAccountRuntime.current ?: return
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid ?: return
    val mine = rememberMilestones()
    LaunchedEffect(uid, mine) {
        val store = context.getSharedPreferences("helena.milestones.$uid", android.content.Context.MODE_PRIVATE)
        val saved = store.all.mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }.toMap()
        val (news, next) = Milestones.newlyReached(saved, mapOf(
            "dias de sequência" to (mine.streak to Milestones.streak),
            "de nível" to (mine.level to Milestones.level),
            "partidas praticadas" to (mine.rounds to Milestones.rounds),
            "de poeira estelar" to (mine.stardust to Milestones.stardust),
            "cartas ganhas" to (mine.cards to Milestones.cards),
            "conquistas" to (mine.achievements to Milestones.achievements),
        ))
        if (next != saved) store.edit().apply { next.forEach { (key, value) -> putInt(key, value) } }.apply()
        if (news.isNotEmpty() && AppPreferences(context.applicationContext).snapshot.first().flag(SettingFlags.NotifyXp))
            NoticeNotifier.show(context, 7005, "Marco alcançado!", news.entries.joinToString(", ") { (label, step) ->
                if (label == "de nível") "Nível $step" else "$step $label"
            })
    }
}

@Composable
internal fun NoticeBannerCard(group: List<SocialNotice>, onOpen: () -> Unit) {
    val colors = OlenaTheme.colors
    StCard(Modifier.profileAction(role = Role.Button, onClick = onOpen).semantics { liveRegion = LiveRegionMode.Polite }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AvatarStack(group.map { it.person.username }, size = 44)
            Column(Modifier.weight(1f)) {
                StEyebrow(if (group.first().kind == "like") "Nova curtida ♥" else "Novo seguidor")
                Text(NotificationRules.groupText(group), color = colors.text, fontFamily = ManropeFamily,
                    fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
        }
    }
}

/** Dono do plano de estudos neste aparelho: a conta logada, ou "guest". */
@Composable
internal fun rememberPlanOwner(): String {
    val runtime = LocalAccountRuntime.current ?: return "guest"
    val session by runtime.session.state.collectAsStateWithLifecycle()
    return (session as? AccountState.SignedIn)?.uid ?: "guest"
}
