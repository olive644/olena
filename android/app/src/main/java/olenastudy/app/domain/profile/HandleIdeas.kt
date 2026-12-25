package olenastudy.app.domain.profile

import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

/** Sugestões de @ feitas só com o primeiro nome da pessoa. O e-mail nunca entra: ele é privado e o @ é público. */
object HandleIdeas {
    private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

    fun of(name: String, random: Random = Random.Default): List<String> {
        val first = plain(name).split(Regex("[^a-z0-9]+")).firstOrNull { it.any(Char::isLetter) }?.take(18)
        val base = first?.takeIf { it.length >= 2 } ?: "estudante"
        val short = random.nextInt(10, 100)
        return listOfNotNull(base.takeIf { first != null && it.length >= 3 }, "$base.estuda", "$base$short", "$base.${random.nextInt(100, 1000)}", "$base${random.nextInt(10_000, 100_000)}")
    }

    /** O que a pessoa digita vira um @ possível: sem acento, minúsculo, espaço no lugar de ponto. */
    fun clean(typed: String): String =
        plain(typed.removePrefix("@")).replace(Regex("\\s+"), ".").filter { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '_' }.take(ProfileRules.USERNAME_MAX)
}

/** O que ainda falta no perfil, na ordem em que o app pede. */
enum class ProfileGap { Username, Pronouns, Bio }

fun ProfileInfo.gaps(): List<ProfileGap> = listOfNotNull(
    ProfileGap.Username.takeIf { username.isBlank() },
    ProfileGap.Pronouns.takeIf { pronouns.isBlank() },
    ProfileGap.Bio.takeIf { bio.isBlank() },
)
