package olenastudy.app.ui.screens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.Spacer
import android.Manifest
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.data.account.AccountRuntime
import olenastudy.app.data.account.FriendStreakPair
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.account.SocialFeedData
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.notifications.NoticeNotifier
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag
import olenastudy.app.domain.english.EnglishPartCatalog
import olenastudy.app.domain.math.MathBank
import olenastudy.app.domain.notifications.FeedActivity
import olenastudy.app.domain.notifications.Milestones
import olenastudy.app.domain.notifications.NotificationRules
import olenastudy.app.domain.notifications.SocialActivity
import olenastudy.app.domain.notifications.SocialNotice
import olenastudy.app.domain.notifications.SystemUpdate
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel

private const val READ_FILE = "helena.systemUpdates"
private const val READ_KEY = "read"

private fun readUpdates(context: Context): Set<String> =
    context.getSharedPreferences(READ_FILE, Context.MODE_PRIVATE).getStringSet(READ_KEY, emptySet()).orEmpty().toSet()

/** O que o sino sabe, já filtrado pelas configurações. [feed] nulo é sem conta, carregando ou sem conexão. */
internal class BellState(
    val feed: SocialFeedData?,
    val updates: List<SystemUpdate>?,
    val read: Set<String>,
    val signedIn: Boolean,
    val loading: Boolean,
    val show: (SocialFeedData) -> Unit,
    val markUpdates: () -> Unit,
    val reload: () -> Unit,
    val followersOn: Boolean = true,
    val activityOn: Boolean = true,
    val newsOn: Boolean = true,
) {
    val notices: List<SocialNotice> get() = NotificationRules.allowed(feed?.notifications.orEmpty(), followersOn, activityOn)
    val unreadUpdates: Int get() = if (newsOn) updates.orEmpty().count { it.id.toString() !in read } else 0
    val unreadSocial: Int get() = NotificationRules.unread(notices)
    val unread: Int get() = unreadUpdates + unreadSocial
}

/** Última consulta, compartilhada pelo sino, pela faixa de aviso e pela tela (o servidor limita por minuto). */
internal object BellCache {
    var uid by mutableStateOf<String?>(null)
    var feed by mutableStateOf<SocialFeedData?>(null)
    var updates by mutableStateOf<List<SystemUpdate>?>(null)
    var at = 0L

    fun put(account: String?, value: SocialFeedData?) {
        if (uid != account) updates = updates.takeIf { account == null }
        uid = account
        feed = value
    }
}

@Composable
internal fun rememberBell(): BellState {
    val context = LocalContext.current
    val runtime: AccountRuntime? = LocalAccountRuntime.current
    val session = runtime?.session?.state?.collectAsStateWithLifecycle()?.value
    val uid = (session as? AccountState.SignedIn)?.uid
    val prefs by remember { AppPreferences(context.applicationContext).snapshot }.collectAsState(initial = null)
    var read by remember { mutableStateOf(readUpdates(context)) }
    var loading by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(runtime, uid, revision) {
        if (runtime == null) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (revision == 0 && BellCache.uid == uid && now - BellCache.at < 60_000L) return@LaunchedEffect
        BellCache.at = now
        loading = true
        runtime.systemUpdates()?.let { BellCache.updates = NotificationRules.recent(it, now) }
        if (uid != null) (runtime.readPublicDirectory() as? AccountResult.Ok)?.let { BellCache.put(uid, it.value) }
        loading = false
    }
    return BellState(
        BellCache.feed.takeIf { uid != null && BellCache.uid == uid }, BellCache.updates, read, uid != null, loading,
        show = { BellCache.put(uid, it) },
        markUpdates = {
            val next = (read + BellCache.updates.orEmpty().map { it.id.toString() }).toList().takeLast(200).toSet()
            context.getSharedPreferences(READ_FILE, Context.MODE_PRIVATE).edit().putStringSet(READ_KEY, next).apply()
            read = next
        },
        reload = { revision++ },
        followersOn = prefs?.flag(SettingFlags.NotifyFollowers) ?: true,
        activityOn = prefs?.flag(SettingFlags.NotifyActivity) ?: true,
        newsOn = prefs?.flag(SettingFlags.NotifyNews) ?: true,
    )
}

/** O contador vermelho de papel em cima do sino. */
@Composable
internal fun BellBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.clearAndSetSemantics {}
            .paperPanel(Color(0xFFC92738), Color(0xFF8E1729), Color(0xFFE0455A), Color.Transparent, Color(0xFF8E1729),
                RoundedCornerShape(5.dp, 9.dp, 6.dp, 8.dp), radius = 9.dp, facet = 6.dp, shift = 2.dp)
            .widthIn(min = 20.dp).padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 99) "99+" else count.toString(), color = Color(0xFFFFF9EF), fontFamily = ManropeFamily,
            fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, lineHeight = 14.sp)
    }
}

/** Entradas dos catálogos usados para escrever e desenhar as atividades. */
internal class ActivityNames(
    val bank: MathBank? = null,
    val cards: Map<String, ArcanaCard> = emptyMap(),
    val achievements: Map<String, AchievementEntry> = emptyMap(),
)

@Composable
private fun rememberActivityNames(): ActivityNames {
    val context = LocalContext.current
    var names by remember { mutableStateOf(ActivityNames()) }
    LaunchedEffect(Unit) {
        names = withContext(Dispatchers.IO) {
            ActivityNames(
                runCatching { MathBank.parse(context.assets.open("math/bank.json").bufferedReader().use { it.readText() }) }.getOrNull(),
                runCatching { ArcanaCatalog.load(context).associateBy { it.id } }.getOrDefault(emptyMap()),
                AchievementTotals.load(context)?.achievements.orEmpty().associateBy { it.id },
            )
        }
    }
    return names
}

/** Os números da própria conta. Nulo é o que ainda não chegou: nunca vira zero inventado. */
internal data class MyMilestones(
    val streak: Int? = null,
    val record: Int? = null,
    val level: Int? = null,
    val rounds: Int? = null,
    val stardust: Int? = null,
    val cards: Int? = null,
    val achievements: Int? = null,
    val friends: List<FriendStreakPair>? = null,
)

@Composable
internal fun rememberMilestones(): MyMilestones {
    val runtime = LocalAccountRuntime.current
    val daily = rememberDaily(emptyList()).firstOrNull()
    val stardust = rememberStardust()
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    val data = (snapshot as? Loadable.Ready)?.value
    var friends by remember { mutableStateOf<List<FriendStreakPair>?>(null) }
    LaunchedEffect(runtime, data?.uid) {
        if (data != null) (runtime?.friendStreaks(java.time.LocalDate.now()) as? AccountResult.Ok)?.let { reply ->
            friends = reply.value.friendStreaks?.pairs?.filter { it.status == "active" }?.sortedByDescending { it.count }
        }
    }
    val record = daily?.record
    return MyMilestones(
        streak = daily?.days,
        record = record?.let { Milestones.longestRun(it.days, it.frozen) },
        level = (data?.xp as? AccountResult.Ok)?.value?.level?.level?.toInt(),
        rounds = (data?.practiceXp as? AccountResult.Ok)?.value?.sumOf { it.rounds },
        stardust = stardust,
        cards = (data?.cards as? AccountResult.Ok)?.value?.earned?.size,
        achievements = (data?.achievements as? AccountResult.Ok)?.value?.collection?.earned?.size,
        friends = friends,
    )
}

/** O mesmo texto de `activityLabel` do site. */
private fun activityLabel(activity: SocialActivity, names: ActivityNames): String {
    val course = names.bank?.courses?.firstOrNull { it.id == activity.course }
    val level = activity.level ?: -1
    return when {
        activity.course == "english" && activity.kind == "module" ->
            "Concluiu ${EnglishPartCatalog.parts.getOrNull(level)?.title ?: "Inglês"} na ilha de Inglês."
        activity.course == "english" && activity.kind == "practice" -> "Avançou em Inglês: ${activity.value} respostas praticadas."
        activity.kind == "module" ->
            "Concluiu o módulo de ${course?.topics?.getOrNull(level) ?: "Matemática"} em ${course?.title ?: "Matemática"}!"
        activity.kind == "card" -> "Conquistou uma nova carta do Arcano."
        activity.kind == "achievement" -> "Desbloqueou uma nova conquista."
        activity.kind == "practice" -> "Avançou em Matemática: ${activity.value} respostas praticadas."
        activity.kind == "focus" -> "Completou ${activity.value} minutos de foco."
        activity.kind == "quiz" -> "Acertou ${activity.value} respostas em um questionário."
        else -> "Alcançou uma sequência de ${activity.value} dias de estudo!"
    }
}

private fun day(ms: Long, pattern: String = "dd/MM/yyyy"): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern))

@Composable
internal fun NotificationsScreen(state: BellState, onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val runtime = LocalAccountRuntime.current
    var tab by rememberSaveable { mutableStateOf(0) }
    var visiting by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    var failures by remember { mutableIntStateOf(0) }
    var phone by remember { mutableStateOf(NoticeNotifier.allowed(context)) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        phone = NoticeNotifier.allowed(context)
        permissionDenied = !phone
    }
    LifecycleResumeEffect(context) {
        phone = NoticeNotifier.allowed(context)
        onPauseOrDispose { }
    }
    val names = rememberActivityNames()
    val mine = rememberMilestones()
    val openStreak = LocalOpenStreak.current
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(.85f, Spring.StiffnessMediumLow)) }
    // Abrir o sino publica o próprio resumo (se compartilhado) e busca o que há de novo.
    LaunchedEffect(state.signedIn) {
        val on = AppPreferences(context.applicationContext).snapshot.first().flag(SettingFlags.ShareActivity)
        if (state.signedIn && on) (runtime?.publishActivities() as? AccountResult.Ok)?.let { state.show(it.value) }
        state.reload()
    }
    fun close(then: (() -> Unit)? = null) {
        scope.launch {
            if (!reduce) enter.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            onClose()
            then?.invoke()
        }
    }
    fun apply(failure: String, request: suspend AccountRuntime.() -> AccountResult<SocialFeedData>) {
        val account = runtime ?: return
        scope.launch {
            error = ""
            when (val result = account.request()) {
                is AccountResult.Ok -> state.show(result.value)
                is AccountResult.Err -> {
                    android.util.Log.w("OlenaBell", "$failure (${result.failure::class.simpleName})")
                    error = "$failure ${context.getString(result.failure.messageRes())}"
                    failures++
                }
            }
        }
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
                NotificationsHeader(state.updates?.firstOrNull()?.version) { close() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Atividades", "Novidades").forEachIndexed { index, name ->
                        PaperButton(name, { tab = index }, Modifier.weight(1f),
                            style = if (tab == index) PaperButtonStyle.Accent else PaperButtonStyle.Quiet)
                    }
                }
                AnimatedContent(
                    tab,
                    Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        val side = if (targetState > initialState) 1 else -1
                        if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { side * it } + fadeIn() togetherWith
                            slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -side * it } + fadeOut()
                    },
                    label = "notifications-tab",
                ) { page ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (page == 0) {
                            if (!phone) StCard {
                                StTitle("Avisos no celular")
                                StBody("Receba curtidas e novos seguidores mesmo com o app fechado.", size = 14f)
                                PaperButton(if (permissionDenied) "Abrir configurações" else "Permitir notificações", {
                                    if (!permissionDenied && NoticeNotifier.needsPermission(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    else NoticeNotifier.openSettings(context)
                                },
                                    Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
                            }
                            ActivitiesTab(state, mine, names,
                                onVisit = { visiting = it },
                                onFollow = { name -> apply("Não foi possível seguir agora.") { followBack(name) } },
                                onLike = { item, liked ->
                                    apply("Não foi possível atualizar a curtida.") {
                                        likeActivity(item.person.username, item.activity.id, liked)
                                    }
                                },
                                onStreak = openStreak?.let { open -> { close(open) } }, failures = failures)
                        } else UpdatesTab(state)
                    }
                }
                if (error.isNotEmpty()) Text(error, color = Color(0xFFD7263D), fontFamily = ManropeFamily, fontSize = 13.sp)
                val pending = if (tab == 1) state.unreadUpdates else state.unreadSocial
                PaperButton(
                    "Marcar como lidas",
                    {
                        if (pending > 0) {
                            if (tab == 1) state.markUpdates()
                            else apply("Não foi possível salvar a leitura.") { markNoticesRead() }
                        }
                    },
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).graphicsLayer { alpha = if (pending == 0) .45f else 1f },
                    style = PaperButtonStyle.Quiet,
                )
            }
        }
    }
    visiting?.let { name -> AccountPublicProfileDialog(name, onDismiss = { visiting = null }, onBack = { visiting = null }) }
}

/** Seta amarela à esquerda, nome e versão à direita. */
@Composable
internal fun NotificationsHeader(version: String?, onBack: () -> Unit) {
    val colors = OlenaTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).profileAction(role = Role.Button) { onBack() }.semantics { contentDescription = "Voltar" },
            contentAlignment = Alignment.Center,
        ) { Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(30.dp).graphicsLayer { scaleX = -1f }) }
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text("Notificações", Modifier.semantics { heading() }, color = colors.text, fontFamily = ManropeFamily,
                fontWeight = FontWeight.Black, fontSize = 26.sp)
            Text("OlenaStudy" + if (version != null) " · Versão $version" else "", color = colors.muted,
                fontFamily = ManropeFamily, fontSize = 12.sp)
        }
    }
}

/** Data e hora no lettering de papel: algarismos na tinta do tema, barras e pontos na cor de destaque. */
@Composable
internal fun PaperDate(text: String, height: Dp = 19.dp, accent: Color = Color(0xFFF59E0B)) {
    val dark = OlenaTheme.colors.isDark
    val ink = if (dark) Color(0xFFFFF9EF) else Color(0xFF17151C)
    val depth = if (dark) Color(0xFF77707F) else Color(0xFFBDB3A2)
    Row(Modifier.clearAndSetSemantics { contentDescription = text }, verticalAlignment = Alignment.CenterVertically) {
        Regex("\\d+|\\D").findAll(text).forEach { part ->
            val piece = part.value
            when {
                piece == " " -> Spacer(Modifier.width(height * .45f))
                piece[0].isDigit() -> PaperLine(piece, ink, depth, height, Modifier)
                else -> PaperLine(piece, accent, lerp(accent, Color.Black, .45f), height, Modifier)
            }
        }
    }
}

/** Etiqueta amarela de papel para o que ainda não foi lido. */
@Composable
private fun NewTag() {
    Box(
        Modifier.paperPanel(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFFFDE68A), Color.Transparent, Color(0xFFB45309),
            RoundedCornerShape(3.dp, 8.dp, 4.dp, 7.dp), radius = 8.dp, facet = 5.dp, shift = 2.dp)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) { Text("NOVO", color = Color(0xFF2B1D00), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 10.sp) }
}

@Composable
private fun NoticeCard(unread: Boolean, content: @Composable () -> Unit) {
    StCard(Modifier.animateContentSize()) {
        if (unread) NewTag()
        content()
    }
}

@Composable
private fun Section(text: String) = Text(text, Modifier.padding(top = 6.dp).semantics { heading() }, color = OlenaTheme.colors.text,
    fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 19.sp)

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth().padding(vertical = 10.dp), color = OlenaTheme.colors.muted,
    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)

@Composable
private fun Small(text: String) = Text(text, color = OlenaTheme.colors.muted, fontFamily = ManropeFamily, fontSize = 12.sp)

private enum class MarkIcon { Flame, Level, Rounds, Stardust, Cards, Achievements }

private val cardTint = Color(0xFF0EA5E9)

/** Um ícone recortado próprio por marco, cada um com a sua cor. */
@Composable
private fun MarkArt(icon: MarkIcon, lit: Boolean) {
    if (icon == MarkIcon.Flame) {
        PaperFlame(Modifier.size(22.dp, 28.dp), lit = lit)
        return
    }
    Canvas(Modifier.size(28.dp)) {
        val u = size.width / 32f
        when (icon) {
            MarkIcon.Level -> {
                facet(Color(0xFF8B5CF6), u, 16f, 1f, 29f, 8f, 29f, 24f, 16f, 31f, 3f, 24f, 3f, 8f)
                facet(Color(0xFFC4B5FD), u, 16f, 1f, 3f, 8f, 3f, 24f, 10f, 12f)
                facet(Color(0xFFFFF9EF), u, 16f, 8f, 23f, 17f, 19f, 17f, 19f, 24f, 13f, 24f, 13f, 17f, 9f, 17f)
            }
            MarkIcon.Rounds -> {
                facet(Color(0xFF10B981), u, 2f, 11f, 9f, 7f, 23f, 7f, 30f, 11f, 31f, 24f, 26f, 27f, 21f, 21f, 11f, 21f, 6f, 27f, 1f, 24f)
                facet(Color(0xFF6EE7B7), u, 2f, 11f, 9f, 7f, 15f, 7f, 5f, 17f)
                facet(Color(0xFF064E3B), u, 8f, 11f, 11f, 11f, 11f, 14f, 14f, 14f, 14f, 17f, 11f, 17f, 11f, 20f, 8f, 20f, 8f, 17f, 5f, 17f, 5f, 14f, 8f, 14f)
                facet(Color(0xFFFDE68A), u, 23f, 11f, 26f, 14f, 23f, 17f, 20f, 14f)
            }
            MarkIcon.Stardust -> {
                facet(Color(0xFFD946EF), u, 16f, 1f, 20f, 12f, 31f, 16f, 20f, 20f, 16f, 31f, 12f, 20f, 1f, 16f, 12f, 12f)
                facet(Color(0xFFF5D0FE), u, 16f, 1f, 16f, 16f, 1f, 16f, 12f, 12f)
                facet(Color(0xFF86198F), u, 16f, 16f, 31f, 16f, 20f, 20f, 16f, 31f)
            }
            MarkIcon.Cards -> {
                facet(Color(0xFF075985), u, 3f, 7f, 17f, 3f, 23f, 25f, 9f, 29f)
                facet(cardTint, u, 12f, 5f, 28f, 7f, 25f, 30f, 9f, 28f)
                facet(Color(0xFFE0F2FE), u, 19f, 11f, 23f, 17f, 18f, 23f, 14f, 17f)
            }
            MarkIcon.Achievements -> {
                facet(Color(0xFFF97316), u, 7f, 3f, 25f, 3f, 23f, 15f, 16f, 20f, 9f, 15f)
                facet(Color(0xFFFDBA74), u, 7f, 3f, 14f, 3f, 12f, 17f, 9f, 15f)
                facet(Color(0xFFEA580C), u, 1f, 6f, 7f, 6f, 8f, 13f, 2f, 11f)
                facet(Color(0xFFEA580C), u, 31f, 6f, 25f, 6f, 24f, 13f, 30f, 11f)
                facet(Color(0xFF9A3412), u, 13f, 19f, 19f, 19f, 18f, 25f, 23f, 29f, 9f, 29f, 14f, 25f)
            }
            MarkIcon.Flame -> Unit
        }
    }
}

/** Linha baixa de um marco: ícone, nome, barra até o próximo e o número. */
@Composable
private fun Milestone(icon: MarkIcon, label: String, value: Int?, ladder: List<Int>, color: Color,
    extra: String? = null, onClick: (() -> Unit)? = null) {
    val colors = OlenaTheme.colors
    val line = StLine
    val step = value?.let { Milestones.step(it, ladder) }
    val fill by animateFloatAsState(value?.let { step?.fraction(it) } ?: 0f, tween(700, easing = FastOutSlowInEasing), label = "mark")
    Row(
        Modifier.fillMaxWidth()
            .paperPanel(StSurface, line, Color.Transparent, Color.Transparent, line,
                RoundedCornerShape(5.dp, 14.dp, 6.dp, 10.dp), radius = 14.dp, facet = 0.dp, shift = 3.dp)
            .then(if (onClick != null) Modifier.profileAction(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { MarkArt(icon, (value ?: 0) > 0) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Box(Modifier.fillMaxWidth().height(5.dp).background(color.copy(alpha = .22f), RoundedCornerShape(2.dp, 4.dp, 2.dp, 4.dp))) {
                Box(Modifier.fillMaxWidth(fill).height(5.dp).background(color, RoundedCornerShape(2.dp, 4.dp, 2.dp, 4.dp)))
            }
            val next = when {
                step == null -> "Carregando…"
                step.next == null -> "Topo alcançado!"
                else -> "Próximo: ${step.next}"
            }
            Small(if (extra == null) next else "$next · $extra")
        }
        // Os mesmos algarismos de papel do resto do app.
        if (value == null) Text("…", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp)
        else PaperLine(value.toString(), color, lerp(color, Color.Black, .45f), 27.dp, Modifier)
    }
}

@Composable
internal fun ActivitiesTab(
    state: BellState,
    mine: MyMilestones,
    names: ActivityNames,
    onVisit: (String) -> Unit,
    onFollow: (String) -> Unit,
    onLike: (FeedActivity, Boolean) -> Unit,
    onStreak: (() -> Unit)?,
    failures: Int = 0,
) {
    val colors = OlenaTheme.colors
    val feed = state.feed
    // Primeiro o que chegou para você: seguidores e curtidas.
    val groups = NotificationRules.groupNotices(state.notices.filter { it.kind != "activity" })
    if (groups.isNotEmpty()) {
        Section("Para você")
        groups.forEach { group -> NoticeGroup(group, names, onVisit, onFollow) }
    }

    var marks by rememberSaveable { mutableStateOf(false) }
    MilestonesButton { marks = true }
    if (marks) MilestonesScreen(mine) { marks = false }

    Section("Ofensivas com amigos")
    val friends = mine.friends
    StCard(if (onStreak != null) Modifier.profileAction(role = Role.Button, onClick = onStreak) else Modifier) {
        if (friends.isNullOrEmpty()) {
            StTitle("Estudem juntos")
            StBody(if (friends == null) "Suas duplas aparecem aqui quando a sequência com amigos estiver disponível na sua conta."
                else "Convide um amigo e mantenham a sequência juntos.", size = 14f)
        } else friends.forEach { pair ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PersonAvatar(pair.person.username, Modifier.size(40.dp), published = pair.person.avatar)
                Text(pair.person.name, Modifier.weight(1f), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                PaperFlame(Modifier.size(22.dp, 28.dp), lit = pair.meToday && pair.friendToday, days = pair.count)
                Text("${pair.count}", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        }
    }

    Section("Seus ganhos e dos amigos")
    when {
        !state.signedIn -> Note("Entre na conta para ver conquistas e conexões dos seus amigos.")
        !state.activityOn -> Note("Atividades e curtidas estão desligadas nas configurações de notificações.")
        feed == null -> if (state.loading) HelenaLoading("Abrindo as notificações…")
            else Note("Não foi possível carregar. Abra de novo quando estiver online.")
        else -> {
            val activities = NotificationRules.groupActivities(feed.activities)
            if (activities.isEmpty()) Note("Cartas e conquistas aparecem aqui quando você ou seus amigos ganharem.")
            activities.forEach { item ->
                ActivityCard(item, feed.self.username, feed.self.name, names, onVisit, onLike, failures)
            }
        }
    }
}

/** Avatares sobrepostos, como numa pilha de fotos. */
@Composable
internal fun AvatarStack(people: List<olenastudy.app.data.account.SocialProfileData>, size: Int = 40) {
    val shown = people.distinctBy { it.username }.take(3)
    Box(Modifier.size((size + (shown.size - 1) * size * 6 / 10).dp, size.dp)) {
        shown.forEachIndexed { index, person -> PersonAvatar(person.username, Modifier.offset(x = (index * size * 6 / 10).dp).size(size.dp), published = person.avatar) }
    }
}

@Composable
private fun NoticeGroup(notices: List<SocialNotice>, names: ActivityNames, onVisit: (String) -> Unit, onFollow: (String) -> Unit) {
    val colors = OlenaTheme.colors
    val first = notices.maxBy { it.at }
    var open by rememberSaveable(first.key) { mutableStateOf(false) }
    val single = notices.size == 1
    NoticeCard(notices.any { !it.read }) {
        Row(
            Modifier.fillMaxWidth().profileAction(role = Role.Button) { if (single) onVisit(first.person.username) else open = !open },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarStack(notices.map { it.person })
            Column(Modifier.weight(1f)) {
                Text(NotificationRules.groupText(notices), color = colors.text, fontFamily = ManropeFamily,
                    fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                PaperDate(day(first.at, "dd/MM HH:mm"))
                if (!single) Small(if (open) "Recolher" else "Ver quem são")
            }
        }
        first.activity?.let { if (first.kind == "like") Small(activityLabel(it, names)) }
        if (single) {
            if (first.kind == null) FollowBack(first, onFollow)
        } else if (open) notices.forEach { notice ->
            PersonRow(notice.person.toPerson(), { onVisit(notice.person.username) }, Modifier.fillMaxWidth())
            if (notice.kind == null) FollowBack(notice, onFollow)
        }
    }
}

@Composable
private fun FollowBack(notice: SocialNotice, onFollow: (String) -> Unit) {
    if (notice.person.followed) Small("Seguindo")
    else PaperButton("Seguir de volta", { onFollow(notice.person.username) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
}

@Composable
private fun ActivityCard(item: FeedActivity, selfUsername: String, selfName: String, names: ActivityNames,
    onVisit: (String) -> Unit, onLike: (FeedActivity, Boolean) -> Unit, failures: Int) {
    val colors = OlenaTheme.colors
    val own = item.person.username == selfUsername
    NoticeCard(false) {
        PersonRow(item.person.toPerson(), { onVisit(item.person.username) }, Modifier.fillMaxWidth())
        Text(activityLabel(item.activity, names), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        val card = item.activity.ref?.takeIf { item.activity.kind == "card" }?.let(names.cards::get)
        val achievement = item.activity.ref?.takeIf { item.activity.kind == "achievement" }?.let(names.achievements::get)
        if (card != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ArcanaCardView(card, rememberArcanaArt(card, false), Modifier.width(110.dp), thumbnail = true)
        }
        if (achievement != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AchievementArtView(achievement, rememberAchievementArt(achievement, false), Modifier.size(110.dp))
        }
        PaperDate(day(item.activity.at, "dd/MM/yyyy HH:mm"))
        // O coração responde na hora; a resposta da conta confirma ou desfaz.
        var chosen by remember(item.activity.id, item.liked, failures) { mutableStateOf(item.liked) }
        val others = if (item.liked) item.likes - selfName else item.likes
        val likes = if (chosen) others + selfName else others
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeartButton(chosen, likes.size, enabled = !own) {
                chosen = !chosen
                onLike(item, chosen)
            }
            Text(
                if (likes.isEmpty()) (if (own) "Seus amigos podem curtir esta atividade." else "Seja o primeiro a apoiar esta conquista.")
                else "Curtido por ${likes.take(3).joinToString(", ")}",
                Modifier.weight(1f), color = colors.muted, fontFamily = ManropeFamily, fontSize = 12.sp,
            )
        }
    }
}

/** Coração de papel que salta e solta estilhaços ao curtir. */
@Composable
private fun HeartButton(liked: Boolean, count: Int, enabled: Boolean, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val pop = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    Row(
        Modifier.height(48.dp).then(if (!enabled) Modifier else Modifier.profileAction(role = Role.Button) {
            val liking = !liked
            onClick()
            if (liking && !reduce) {
                scope.launch {
                    pop.snapTo(.5f)
                    pop.animateTo(1f, spring(.3f, Spring.StiffnessMedium))
                }
                scope.launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                }
            }
        }).semantics {
            contentDescription = when {
                !enabled -> "Sua atividade, curtidas dos amigos"
                liked -> "Descurtir conquista"
                else -> "Curtir conquista"
            }
            if (!enabled) disabled()
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(34.dp)) {
            val unit = size.width / 32f * .82f
            val inset = size.width * .09f
            if (burst.value < 1f) for (index in 0 until 8) {
                val angle = index * Math.PI / 4
                val reach = size.width * (.35f + .5f * burst.value)
                drawCircle(Color(if (index % 2 == 0) 0xFFE95576 else 0xFFFACC15), 2.5.dp.toPx() * (1f - burst.value),
                    center.copy(x = center.x + (kotlin.math.cos(angle) * reach).toFloat(), y = center.y + (kotlin.math.sin(angle) * reach).toFloat()))
            }
            drawContext.transform.translate(inset, inset)
            drawContext.transform.scale(pop.value, pop.value, center.copy(x = center.x - inset, y = center.y - inset))
            facet(if (liked) Color(0xFFE95576) else colors.muted, unit, 16f, 29f, 3f, 17f, 1f, 9f, 6f, 3f, 13f, 3f, 16f, 7f, 19f, 3f, 26f, 3f, 31f, 9f, 29f, 17f)
            facet(Color(0xFFFFB4C6), unit, 6f, 5f, 12f, 5f, 15f, 10f, 8f, 8f, 5f, 15f, 3f, 10f)
        }
        Text(count.toString(), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
internal fun UpdatesTab(state: BellState) {
    val updates = state.updates
    if (!state.newsOn) {
        Note("Novidades do aplicativo estão desligadas nas configurações de notificações.")
        return
    }
    if (updates == null) {
        if (state.loading) HelenaLoading("Buscando atualizações…")
        else Note("Não foi possível consultar as atualizações. Tente novamente quando estiver online.")
        return
    }
    if (updates.isEmpty()) Note("Nenhuma atualização publicada por aqui ainda.")
    updates.forEach { update ->
        NoticeCard(update.id.toString() !in state.read) {
            StEyebrow("Versão ${update.version}")
            PaperDate(day(update.date))
            StTitle("Atualização do sistema")
            StBody(update.title, size = 14f)
        }
    }
}

/** Os marcos em linhas, na tela própria e na imagem compartilhada. */
@Composable
internal fun MilestoneRows(mine: MyMilestones) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Milestone(MarkIcon.Flame, "Dias de sequência", mine.streak, Milestones.streak, Color(0xFFF97316),
            extra = mine.record?.let { "Recorde: $it" })
        Milestone(MarkIcon.Level, "Nível", mine.level, Milestones.level, Color(0xFF8B5CF6))
        Milestone(MarkIcon.Rounds, "Partidas praticadas", mine.rounds, Milestones.rounds, Color(0xFF10B981))
        Milestone(MarkIcon.Stardust, "Poeira estelar", mine.stardust, Milestones.stardust, Color(0xFFD946EF))
        Milestone(MarkIcon.Cards, "Cartas ganhas", mine.cards, Milestones.cards, cardTint)
        Milestone(MarkIcon.Achievements, "Conquistas", mine.achievements, Milestones.achievements, Color(0xFFF97316))
    }
}
