package olenastudy.app.ui.screens

import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCollection

/** Fixed light-paper colors from profile-share-card.tsx LABEL_COLORS and profile-labels.css. */
enum class ProfileShareLabel(val text: String, val face: Long, val ink: Long, val shade: Long) {
    Creks("CREKS", 0xFF19171E, 0xFFFFFDF7, 0xFF514B5B),
    Dev("DEV", 0xFF7C3AED, 0xFFFFF9EF, 0xFF51259B),
    BetaTester("BETA TESTER", 0xFFFACC15, 0xFF292432, 0xFFB88C13),
    Galaxia("GALAXIA", 0xFF25416C, 0xFFFFF9EF, 0xFF172A48);

    companion object {
        /** Exact profileLabelNames(username, username === "oliver644") contract. Pass the verified account handle. */
        fun forAccountUsername(username: String): List<ProfileShareLabel> = when (username) {
            "bizzok", "lilice", "spyei" -> listOf(BetaTester)
            "dreyxnn" -> listOf(Galaxia, BetaTester)
            "eito", "pranksterbrain" -> listOf(Creks, BetaTester)
            "oliver644" -> listOf(Creks, Dev, BetaTester, Galaxia)
            "miauyw" -> listOf(Creks)
            else -> emptyList()
        }
    }
}

/**
 * Explicit account inputs shared by preview and PNG. Labels come from the caller's real role data, never
 * inferred from a display name. Catalog entries alone cannot grant cards, achievements or a level.
 */
class ProfileShareDetails private constructor(
    val cards: List<ArcanaCard>,
    val achievements: List<AchievementEntry>,
    val labels: List<ProfileShareLabel>,
    val level: Int?,
    val unavailableHighlights: Boolean,
) {
    val pngHeight: Int get() = if (cards.isEmpty()) 960 else 1160

    companion object {
        val Empty = fromCollections()

        fun fromCollections(
            cards: ArcanaCollection = ArcanaCollection.Empty,
            arcanaCatalog: List<ArcanaCard> = emptyList(),
            achievements: AchievementCollection = AchievementCollection.Empty,
            achievementCatalog: List<AchievementEntry> = emptyList(),
            labels: List<ProfileShareLabel> = emptyList(),
            level: Int? = null,
        ): ProfileShareDetails {
            val cardById = arcanaCatalog.associateBy { it.id }
            val achievementById = achievementCatalog.associateBy { it.id }
            val requestedCards = (cards.storedFavorites ?: if (arcanaCatalog.isEmpty()) cards.earned.keys.toList() else cards.favorites(arcanaCatalog.map { it.id }))
                .filter(cards::owns).distinct().take(3)
            val requestedAchievements = (achievements.storedFavorites ?: if (achievementCatalog.isEmpty()) achievements.earnedIds.toList() else achievements.favorites(achievementCatalog))
                .filter(achievements::owns).distinct().take(3)
            return ProfileShareDetails(
                cards.favorites(arcanaCatalog.map { it.id }).distinct().filter(cards::owns).mapNotNull(cardById::get).take(3),
                achievements.favorites(achievementCatalog).distinct().filter(achievements::owns).mapNotNull(achievementById::get).take(3),
                labels.distinct().toList(), level?.takeIf { it > 0 },
                requestedCards.any { it !in cardById } || requestedAchievements.any { it !in achievementById },
            )
        }
    }
}
