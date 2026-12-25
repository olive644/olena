package olenastudy.app.domain.profile

/**
 * Uma pessoa numa lista de seguidores ou seguindo. Os campos são os que a linha do site mostra
 * (`Person` em profile-social.tsx): nome, @, avatar e se segue o aluno. O app ainda não tem fonte
 * real desses dados (sem conta, sem permissão de rede), então nada aqui é preenchido sozinho.
 */
data class SocialPerson(
    val username: String,
    val name: String,
    val avatarId: String = "helena",
    val followsYou: Boolean = false,
    val followed: Boolean = false,
    val frameId: String = "none",
    /** O personagem que a pessoa publicou. Nulo: ela nunca montou um, e aparece o padrão. */
    val avatar: AvatarComposition? = null,
) {
    /** Mesma validação do site (isProfile): @ de 1 a 30 caracteres válidos e nome de até 80. */
    fun isValid(): Boolean = ProfileShare.isValidHandle(username) && name.isNotBlank() && name.length <= 80
}

/**
 * O que o app sabe sobre uma lista de conexões. A regra central: SEM CONTA a lista é desconhecida,
 * nunca "vazia". Só [Loaded] sem pessoas é uma lista realmente vazia.
 */
sealed interface ConnectionsState {
    /** Nenhuma conta conectada neste app: não há como consultar, então não se afirma nada sobre a lista. */
    data object SignedOut : ConnectionsState

    data object Loading : ConnectionsState

    /** A consulta falhou (rede, tempo esgotado ou resposta inválida). Não é lista vazia. */
    data object Failed : ConnectionsState

    /** A conta existe, mas ainda não tem nome de usuário (@): o servidor recusa amigos até definir (409 na web). */
    data object NeedsHandle : ConnectionsState

    /** Esta versão do app não tem conta configurada (sem as chaves do Firebase no build): não há como entrar. */
    data object Unavailable : ConnectionsState

    /** Resposta real do servidor. [hasMore] diz se há mais páginas ("Ver mais"). */
    data class Loaded(val people: List<SocialPerson>, val hasMore: Boolean = false) : ConnectionsState
}

/** O que a tela desenha para cada estado. Separado para poder ser testado sem Compose. */
enum class ConnectionsView { SignedOut, Loading, Failed, NeedsHandle, Unavailable, Empty, People }

fun ConnectionsState.view(): ConnectionsView =
    when (this) {
        ConnectionsState.SignedOut -> ConnectionsView.SignedOut
        ConnectionsState.Loading -> ConnectionsView.Loading
        ConnectionsState.Failed -> ConnectionsView.Failed
        ConnectionsState.NeedsHandle -> ConnectionsView.NeedsHandle
        ConnectionsState.Unavailable -> ConnectionsView.Unavailable
        is ConnectionsState.Loaded ->
            when {
                people.isEmpty() -> ConnectionsView.Empty
                // Resposta com pessoas, mas nenhuma no formato do site: dado inválido, não "lista vazia".
                people.none { it.isValid() } -> ConnectionsView.Failed
                else -> ConnectionsView.People
            }
    }

/** Só estas pessoas aparecem: dados fora do formato do site são descartados, não consertados. */
fun ConnectionsState.Loaded.validPeople(): List<SocialPerson> = people.filter { it.isValid() }

/** Ação do botão da linha, como no site: na lista dos SEUS seguidores remove; nas demais alterna seguir. */
enum class ConnectionAction { RemoveFollower, Unfollow, Follow }

fun connectionAction(inOwnFollowers: Boolean, person: SocialPerson): ConnectionAction =
    when {
        inOwnFollowers -> ConnectionAction.RemoveFollower
        person.followed -> ConnectionAction.Unfollow
        else -> ConnectionAction.Follow
    }
