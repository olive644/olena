package olenastudy.app.data.account

import olenastudy.app.domain.profile.AvatarComposition
import java.time.LocalDate

/** O resumo que as outras pessoas veem no balão: o fogo ([day] é o último dia coberto), o Elo de xadrez (zero: nunca jogou) e, na leitura, o XP. */
data class ProfileShowcase(val streak: Int, val elo: Int, val xp: Long = 0L, val day: LocalDate? = null)

/** O que este aparelho sabe do personagem e do Elo da conta. [avatar] é nulo quando não há o que enviar. */
data class PublicLook(val avatar: AvatarComposition?, val elo: Int)

/** Quem fornece o personagem e o Elo para o perfil público. */
interface PublicLookSource {
    suspend fun look(uid: String, published: AvatarComposition?): PublicLook
    suspend fun avatarSent(uid: String, avatar: AvatarComposition)
}

/** O que fazer com o personagem quando o do aparelho e o publicado na conta não são o mesmo. */
sealed interface AvatarChoice {
    data object Keep : AvatarChoice
    data class Publish(val avatar: AvatarComposition) : AvatarChoice
    data class Adopt(val avatar: AvatarComposition) : AvatarChoice
}

/**
 * [device] é o personagem deste aparelho e [sentUid]/[sent] o último que ele combinou com uma conta. Só publica o que mudou aqui: se o
 * aparelho não mexeu desde então, vale o da conta (trocado em outro celular), e o personagem de uma conta não vai para outra que já tem o seu.
 */
fun chooseAvatar(uid: String, device: AvatarComposition?, published: AvatarComposition?, sentUid: String?, sent: String?): AvatarChoice = when {
    published == null -> if (device == null) AvatarChoice.Keep else AvatarChoice.Publish(device)
    device == published -> AvatarChoice.Keep
    device == null -> AvatarChoice.Adopt(published)
    sentUid != null && (sentUid != uid || sent == device.encode()) -> AvatarChoice.Adopt(published)
    else -> AvatarChoice.Publish(device)
}

/**
 * O perfil como as outras pessoas devem ver: o nome, o personagem padrão e a capa gravados na conta valem sobre o que já foi publicado.
 * Só entra o que a pessoa gravou mesmo; o resto fica como está.
 */
internal fun publicSelf(published: SocialProfileData, own: AccountIdentity?): SocialProfileData {
    if (own == null) return published
    return published.copy(
        name = own.info.name.trim().take(80).ifBlank { published.name },
        avatarId = if ("photoUrl" in own.baseline) own.look.avatarId else published.avatarId,
        coverId = if ("cover" in own.baseline) own.look.coverId else published.coverId,
    )
}

/** O nome conhecido da conta para decidir se ele precisa ser perguntado: o do perfil ou, na falta, o publicado (o @ sozinho não é um nome). */
internal fun knownName(own: String?, shown: String, username: String): String? =
    if (own == null || own.isNotBlank()) own else shown.takeIf { it.isNotBlank() && it != username } ?: own
