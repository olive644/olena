package olenastudy.app.data.account

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import olenastudy.app.domain.profile.ProfileCosmetics
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook

/** Identidade do item helena.profile.v1. A origem não inclui preferências de outra conta no aparelho. */
data class AccountIdentity(val info: ProfileInfo, val look: ProfileLook, val baseline: JsonObject) {
    companion object {
        private val avatarIds = mapOf("soso-estrelinha" to "soso", "anonha-panda" to "anonha", "moguel-porquinho" to "moguel")
        private val avatarFiles = setOf("poliana.webp", "oliver.webp", "andreyna.webp", "jairo.webp", "helena.webp", "alice.svg",
            "soso-estrelinha.svg", "nicolas.svg", "guilherme.svg", "erick.svg", "miau.svg", "luizao.svg", "anonha-panda.svg", "moguel-porquinho.svg", "leo.svg", "teco.webp")

        /** Ausência confirmada é perfil ainda não configurado; JSON inválido continua sendo erro. */
        fun parse(raw: String?): AccountIdentity? {
            val obj = if (raw == null) JsonObject(emptyMap()) else try {
                Json.parseToJsonElement(raw) as? JsonObject ?: return null
            } catch (_: SerializationException) { return null }
            fun text(key: String) = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
            val links = (obj["socialLinks"] as? JsonArray).orEmpty().mapNotNull {
                (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content
            }
            val photo = text("photoUrl")
            val file = photo.removePrefix("/profile-avatars/").takeIf { photo.startsWith("/profile-avatars/") && it in avatarFiles }
            val stem = file?.substringBeforeLast('.')
            val defaults = ProfileLook()
            val look = ProfileLook(
                avatarId = avatarIds[stem] ?: stem ?: defaults.avatarId,
                frameId = text("frame").takeIf { id -> ProfileCosmetics.frames.any { it.id == id } } ?: defaults.frameId,
                coverId = text("cover").takeIf { id -> ProfileCosmetics.covers.any { it.id == id } } ?: defaults.coverId,
                backgroundId = text("background").takeIf { id -> ProfileCosmetics.backgrounds.any { it.id == id } } ?: defaults.backgroundId,
            )
            return AccountIdentity(
                ProfileInfo(text("name").trim(), text("username"), text("bio"), text("pronouns"), links), look,
                JsonObject(obj.filterKeys { it in IdentityPatchRules.fields }),
            )
        }
    }
}
