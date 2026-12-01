package olenastudy.app.data.account

import kotlinx.serialization.json.*
import olenastudy.app.domain.profile.ProfileCosmetics
import olenastudy.app.domain.profile.ProfileRules

data class SocialProfileStreaks(val pomodoro: Int, val timer: Int, val islands: Int, val english: Int? = null)

/** Metadados publicados pelo dono. Nunca autorizam recompensas nem acesso a dados privados. */
data class SocialProfileDetails(
    val level: Int,
    val frameId: String? = null,
    val backgroundId: String? = null,
    val streaks: SocialProfileStreaks,
    val socialLinks: List<String> = emptyList(),
    val updatedAt: Long? = null,
) {
    fun freshStreaks(now: Long): SocialProfileStreaks? =
        updatedAt?.takeIf { now - it in 0 until 86_400_000L }?.let { streaks }

    companion object {
        internal fun parse(element: JsonElement): SocialProfileDetails? {
            val obj = element as? JsonObject ?: return null
            fun number(source: JsonObject, key: String, range: IntRange): Int? =
                (source[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it in range }
            val level = number(obj, "level", 1..1_000_000) ?: return null
            fun choice(key: String, ids: Set<String>): String? =
                (obj[key] as? JsonPrimitive)?.takeIf { it.isString && it.content in ids }?.content
            val frame = choice("frame", ProfileCosmetics.frames.map { it.id }.toSet())
            val background = choice("background", ProfileCosmetics.backgrounds.map { it.id }.toSet())
            if ("frame" in obj && frame == null || "background" in obj && background == null) return null
            val streaks = obj["streaks"] as? JsonObject ?: return null
            val pomodoro = number(streaks, "pomodoro", 0..100_000) ?: return null
            val timer = number(streaks, "timer", 0..100_000) ?: return null
            val islands = number(streaks, "islands", 0..100_000) ?: return null
            val english = number(streaks, "english", 0..100_000)
            if ("english" in streaks && english == null) return null
            // O Realtime Database omite arrays vazios, como publicProfileDetails na web.
            val links = if ("socialLinks" !in obj) emptyList() else {
                val array = obj["socialLinks"] as? JsonArray ?: return null
                if (array.size > 5) return null
                array.map { value ->
                    (value as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?.takeIf { ProfileRules.recognizeSocialLink(it) != null } ?: return null
                }
            }
            val updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
            return SocialProfileDetails(level, frame, background,
                SocialProfileStreaks(pomodoro, timer, islands, english), links, updatedAt)
        }
    }
}
