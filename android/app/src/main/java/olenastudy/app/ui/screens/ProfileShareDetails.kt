package olenastudy.app.ui.screens

import olenastudy.app.domain.profile.ProfileTag


/** Fixed light-paper colors from profile-share-card.tsx LABEL_COLORS and profile-labels.css. */
data class ProfileShareLabel(val text: String, val face: Long, val ink: Long, val shade: Long) {
    companion object {
        val Creks = ProfileShareLabel("CREKS", 0xFF19171E, 0xFFFFFDF7, 0xFF514B5B)
        val Dev = ProfileShareLabel("DEV", 0xFF7C3AED, 0xFFFFF9EF, 0xFF51259B)
        val BetaTester = ProfileShareLabel("BETA TESTER", 0xFFFACC15, 0xFF292432, 0xFFB88C13)
        val Galaxia = ProfileShareLabel("GALAXIA", 0xFF25416C, 0xFFFFF9EF, 0xFF172A48)

        /** As fixas da conta e as que a equipe deu no Discord, sem repetir o mesmo texto. */
        fun of(username: String, tags: List<ProfileTag>): List<ProfileShareLabel> =
            (forAccountUsername(username) + tags.map { ProfileShareLabel(it.text, it.color.face, it.color.ink, it.color.shade) }).distinctBy { it.text }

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
