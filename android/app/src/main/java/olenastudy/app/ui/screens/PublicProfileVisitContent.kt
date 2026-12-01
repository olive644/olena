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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.data.account.SocialProfileData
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
    val streaks = fresh?.let { listOf(ProfileStreak(StreakKind.Pomodoro, it.pomodoro),
        ProfileStreak(StreakKind.Timer, it.timer), ProfileStreak(StreakKind.Mathematics, it.islands),
        ProfileStreak(StreakKind.English, it.english ?: 0)) }.orEmpty()
    Column(Modifier.fillMaxWidth().profileBackground(person.details?.backgroundId ?: "paper").padding(horizontal = 8.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            Image(painterResource(coverArt(person.coverId ?: "helena")), "Header de ${person.name}",
                Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(6.dp, 20.dp, 0.dp, 0.dp)),
                contentScale = ContentScale.Crop)
            Box(Modifier.align(Alignment.BottomCenter).size(140.dp)) {
                Image(painterResource(avatarArt(person.avatarId)), "Avatar de ${person.name}", Modifier.fillMaxSize())
                frameArt(person.details?.frameId ?: "none")?.let {
                    Image(painterResource(it), "Moldura do perfil", Modifier.align(Alignment.Center).requiredSize(173.6.dp))
                }
                person.level?.let { level ->
                    LevelBadge(Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 4.dp),
                        XpDisplay(level, "Nível $level", "", null, "Nível $level"))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(person.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 20.8.sp, color = p.text)
            ProfileStreakBadges(streaks)
        }
        ProfileAccountLabels(ProfileShareLabel.forAccountUsername(person.username))
        Text("@${person.username}", fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text,
            modifier = Modifier.padding(vertical = 12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialButton(onClick = { onConnections(ConnectionKind.Followers) }, enabled = !busy, primary = true) { ButtonLabel("${person.followers} Seguidores", color = androidx.compose.ui.graphics.Color.White) }
            SocialButton(onClick = { onConnections(ConnectionKind.Following) }, enabled = !busy, primary = true) { ButtonLabel("${person.following} Seguindo", color = androidx.compose.ui.graphics.Color.White) }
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
            ProfileNetworks(ProfileInfo(socialLinks = person.details?.socialLinks.orEmpty()), Modifier.padding(vertical = 10.dp))
        }
        if (person.followsYou) Text("Segue você", fontFamily = ManropeFamily, color = p.text)
        if (person.blocked) SocialAlert("Você bloqueou este usuário.")
        if (!isSelf && !person.blocked) {
            Spacer(Modifier.height(24.dp))
            SocialButton(onClick = onFollow, enabled = !busy, primary = true) {
                Image(painterResource(R.drawable.ic_profile_friend), null, Modifier.size(24.dp))
                ButtonLabel(if (person.followed) "Seguindo" else if (person.followsYou) "Seguir de volta" else "Seguir", color = androidx.compose.ui.graphics.Color.White)
            }
        }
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
    if (showAchievements) AchievementsScreen(onDismiss = { showAchievements = false; achievement = null },
        collection = achievements, initialSelected = achievement, ownerName = person.name)
    card?.let { id -> cardCatalog.firstOrNull { it.id == id }?.let { selected ->
        SocialDialog(selected.name, "Fechar", { card = null }) {
            ArcanaInspection(selected, owned = true, earnedAtMs = person.cardDates[id])
        }
    } }
}
