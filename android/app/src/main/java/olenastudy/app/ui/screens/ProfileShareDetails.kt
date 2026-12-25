package olenastudy.app.ui.screens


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

/** O que o cartão do perfil mostra além do nome, do personagem e do QR: as etiquetas da conta e o nível. */
class ProfileShareDetails(labels: List<ProfileShareLabel> = emptyList(), level: Int? = null) {
    val labels: List<ProfileShareLabel> = labels.distinct()
    val level: Int? = level?.takeIf { it > 0 }

    companion object { val Empty = ProfileShareDetails() }
}
