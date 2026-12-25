package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.data.account.SocialProfileData
import olenastudy.app.data.account.SocialProfileStreaks
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.data.achievements.PracticeCrests
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.domain.profile.*
import olenastudy.app.ui.ManropeFamily

/** Somente dados publicados pela pessoa visitada, sem callbacks de editar destaques. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PublicProfileVisitContent(
    person: SocialProfileData,
    onConnections: (ConnectionKind) -> Unit,
    onFollow: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
    isSelf: Boolean = false,
    busy: Boolean = false,
    notice: String? = null,
    now: Long = remember { System.currentTimeMillis() },
) {
    val p = palette()
    val context = LocalContext.current
    val catalog = remember { AchievementTotals.load(context)?.achievements.orEmpty() }
    val cardCatalog = remember { ArcanaCatalog.load(context) }
    val achievements = remember(person) { AchievementCollection(
        earned = person.achievements.orEmpty().associateWith { person.achievementDates[it] },
        storedFavorites = person.achievementFavorites ?: emptyList()) }
    var showAchievements by remember(person.username) { mutableStateOf(false) }
    var achievement by remember(person.username) { mutableStateOf<String?>(null) }
    var card by remember(person.username) { mutableStateOf<String?>(null) }
    var safety by remember(person.username) { mutableStateOf(false) }
    val fresh = person.details?.freshStreaks(now)
    val practices = remember(person, catalog, fresh) { friendPractices(catalog, achievements, fresh) }
    val practiced = practices.firstOrNull()?.subject
    var practicesOpen by remember(person.username) { mutableStateOf(false) }
    val streaks = fresh?.let { listOf(ProfileStreak(StreakKind.Pomodoro, it.pomodoro),
        ProfileStreak(StreakKind.Timer, it.timer), ProfileStreak(StreakKind.Mathematics, it.islands),
        ProfileStreak(StreakKind.English, it.english ?: 0)) }.orEmpty()
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        // Topo da visita: o header da pessoa de fundo e o avatar grande apoiado na borda de baixo.
        Box(Modifier.fillMaxWidth().height(260.dp).clip(VisitHeroShape).testTag("visit-hero")) {
            Image(painterResource(coverArt(person.coverId ?: "helena")), "Header de ${person.name}",
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            PersonAvatar(person.username, Modifier.align(Alignment.BottomCenter).height(220.dp), "Avatar de ${person.name}", AvatarFraming.Bust, person.avatar)
            // O mesmo balão do perfil de cada um, ao lado da cabeça: fogo, Elo e troféu das Olenas.
            person.showcase?.takeIf { !person.blocked }?.let {
                ProfileBubble(BubbleInfo(it.streak, it.streak > 0, it.elo, it.xp), Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 22.dp))
            }
            person.level?.let { level ->
                LevelBadge(Modifier.align(Alignment.BottomEnd).padding(12.dp), XpDisplay(level, "Nível $level", "", null, "Nível $level"))
            }
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text(person.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp, color = p.text,
                modifier = Modifier.semantics { heading() })
            ProfileStreakBadges(streaks)
        }
        ProfileAccountLabels(ProfileShareLabel.forAccountUsername(person.username))
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("@${person.username}", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = .6.sp, color = p.placeholder)
            if (person.followsYou) Text("· Segue você", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = .6.sp, color = p.placeholder)
        }
        // Mesma linha do perfil do próprio usuário: Praticando, Seguidores e Seguindo, com os mesmos ícones.
        Row(Modifier.fillMaxWidth().padding(top = 14.dp).testTag("visit-counts"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Só aparece para quem já praticou uma ilha (conquista de rodadas publicada ou sequência recente).
            if (practiced != null) PracticeChip(practiced, Modifier.weight(1f).height(44.dp).testTag("visit-practice"), "Abrir práticas de ${person.name}") { practicesOpen = true }
            CountChip(Modifier.weight(1f).height(44.dp), R.drawable.ic_profile_followers, "${person.followers} Seguidores") {
                if (!busy) onConnections(ConnectionKind.Followers)
            }
            CountChip(Modifier.weight(1f).height(44.dp), R.drawable.ic_profile_following, "${person.following} Seguindo") {
                if (!busy) onConnections(ConnectionKind.Following)
            }
        }
        if (!isSelf && !person.blocked) {
            Spacer(Modifier.height(16.dp))
            SocialButton(onClick = onFollow, enabled = !busy, primary = true, modifier = Modifier.fillMaxWidth()) {
                Image(painterResource(R.drawable.ic_profile_friend), null, Modifier.size(24.dp))
                ButtonLabel(if (person.followed) "Seguindo" else if (person.followsYou) "Seguir de volta" else "Seguir", color = androidx.compose.ui.graphics.Color.White)
            }
        }
        if (!person.blocked) {
            Spacer(Modifier.height(22.dp))
            if (person.achievements != null) {
                SectionHeader("Conquistas", 30.dp, 0.dp, catalog.size.takeIf { it > 0 },
                    person.achievements.count { id -> catalog.any { it.id == id } }, onClick = { showAchievements = true })
                AchievementHighlightsRow(achievements, onInspect = { achievement = it; showAchievements = true })
            } else SocialAlert("Esta pessoa ainda não publicou suas conquistas.")
            if (!person.cardFavorites.isNullOrEmpty()) {
                Spacer(Modifier.height(22.dp))
                Text("Arcano", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold,
                    fontSize = 18.4.sp, color = p.text, modifier = Modifier.align(Alignment.Start))
                val visibleCards = person.cardFavorites.mapNotNull { id -> cardCatalog.firstOrNull { it.id == id } }
                BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                  if (visibleCards.isNotEmpty()) {
                    val tileWidth = minOf(130.dp, (maxWidth - 16.dp * (visibleCards.size - 1)) / visibleCards.size)
                    val artWidth = minOf(100.dp, tileWidth - 8.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Top) {
                    visibleCards.forEach { highlighted ->
                        Column(Modifier.width(tileWidth).profileAction { card = highlighted.id }.padding(4.dp)
                            .semantics(mergeDescendants = true) { contentDescription = "Inspecionar carta ${highlighted.name}" },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            ArcanaCardView(highlighted, rememberArcanaArt(highlighted, full = false),
                                Modifier.width(artWidth).semantics { contentDescription = "Miniatura de ${highlighted.name}" }, thumbnail = true, describe = false)
                            Text(highlighted.name, fontFamily = ManropeFamily, fontSize = 11.52.sp, lineHeight = 15.sp,
                                color = p.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                            Image(painterResource(arcanaRarityIcon(highlighted.rarity)), highlighted.rarityLabel,
                                Modifier.padding(top = 4.dp).width(minOf(arcanaRarityWidth(highlighted.rarity), tileWidth - 8.dp)).height(20.dp))
                        }
                    }
                    }
                  }
                }
            }
        }
        if (person.blocked) SocialAlert("Você bloqueou este usuário.")
        if (!isSelf) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            Row(Modifier.padding(top = 12.dp).heightIn(min = 44.dp).profileAction { safety = !safety },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(R.drawable.art_settings_security), null, Modifier.size(26.dp))
                Text("Segurança do perfil", fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text)
            }
            if (safety) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                Box(Modifier.size(44.dp).profileAction(enabled = !busy, onClick = onBlock)
                    .semantics { contentDescription = if (person.blocked) "Desbloquear usuário" else "Bloquear usuário" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.ic_profile_block), null, Modifier.size(36.dp))
                }
                Box(Modifier.size(44.dp).profileAction(enabled = !busy, onClick = onReport)
                    .semantics { contentDescription = "Denunciar usuário" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.ic_profile_report), null, Modifier.size(36.dp))
                }
            }
        }
        notice?.let { SocialAlert(it) }
    }
    if (practicesOpen) SocialDialog("Praticando", "Fechar", { practicesOpen = false }) {
        FriendPracticesContent(practices)
    }
    if (showAchievements) AchievementsScreen(onDismiss = { showAchievements = false; achievement = null },
        collection = achievements, initialSelected = achievement, ownerName = person.name)
    card?.let { id -> cardCatalog.firstOrNull { it.id == id }?.let { selected ->
        SocialDialog(selected.name, "Fechar", { card = null }) {
            ArcanaInspection(selected, owned = true, earnedAtMs = person.cardDates[id])
        }
    } }
}

private val VisitHeroShape = RoundedCornerShape(8.dp, 24.dp, 8.dp, 20.dp)


/**
 * Prática publicada de uma matéria: [rounds] é a meta da maior conquista de rodadas que a pessoa publicou (o total
 * real é pelo menos esse) e [days] a sequência de dias, quando foi publicada há menos de um dia.
 */
internal data class FriendPractice(val subject: PracticeSubject, val rounds: Int, val days: Int)

/**
 * Matérias que a pessoa visitada já praticou, da que tem mais rodadas para a de menos. O XP por matéria não é
 * publicado. Matéria sem nenhuma rodada nem sequência fica de fora; lista vazia quer dizer que nunca praticou uma ilha.
 */
internal fun friendPractices(catalog: List<AchievementEntry>, published: AchievementCollection, fresh: SocialProfileStreaks?): List<FriendPractice> =
    PracticeSubject.entries.map { subject ->
        val days = when (subject) { PracticeSubject.Mathematics -> fresh?.islands ?: 0; PracticeSubject.English -> fresh?.english ?: 0; PracticeSubject.Chess -> 0 }
        FriendPractice(subject, PracticeCrests.rounds(subject, catalog, published), days)
    }.filter { it.rounds > 0 || it.days > 0 }
        .sortedWith(compareByDescending<FriendPractice> { it.rounds }.thenByDescending { it.days })

@Composable
private fun FriendPracticesContent(practices: List<FriendPractice>) {
    val p = palette()
    Column(Modifier.fillMaxWidth().testTag("visit-practices"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        practices.forEach { practice ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(practice.subject.topicIcon()), null, Modifier.size(44.dp))
                Column(Modifier.weight(1f)) {
                    Text(practice.subject.label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = p.text)
                    if (practice.rounds > 0) Text(if (practice.rounds == 1) "Pelo menos 1 rodada" else "Pelo menos ${practice.rounds} rodadas",
                        fontFamily = ManropeFamily, fontSize = 14.sp, color = p.placeholder)
                    if (practice.days > 0) Text(if (practice.days == 1) "1 dia seguido" else "${practice.days} dias seguidos",
                        fontFamily = ManropeFamily, fontSize = 14.sp, color = p.placeholder)
                }
            }
        }
        Text("Rodadas contadas pelas conquistas que a pessoa publicou. O XP de prática fica na conta dela e não é publicado.",
            fontFamily = ManropeFamily, fontSize = 12.sp, color = p.placeholder)
    }
}
