package olenastudy.app.data.account

import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.profile.HandleIdeas

/** O balcão do @: acha um livre a partir do nome e já deixa reservado, para a conta não ficar sem nenhum se o app fechar. */
class HandleDesk(private val api: ProfileHandleApi, private val ideas: (String) -> List<String> = { HandleIdeas.of(it) }) {
    suspend fun suggest(name: String): AccountResult<String> {
        when (val own = api.read()) {
            is AccountResult.Err -> return own
            is AccountResult.Ok -> (own.value as? HandleReply.Claimed)?.username?.takeIf { it.isNotEmpty() }?.let { return AccountResult.Ok(it) }
        }
        val list = ideas(name)
        val free = when (val reply = api.free(list)) { is AccountResult.Err -> return reply; is AccountResult.Ok -> reply.value }
        // O servidor aceita poucas reservas por minuto: no máximo três tentativas, guardando as outras para a escolha da pessoa.
        val tries = if (free != null) list.filter { it in free }.take(3) else (list.take(2) + list.takeLast(1)).distinct()
        for (handle in tries) when (val reply = api.reserve(handle)) {
            is AccountResult.Err -> return reply
            is AccountResult.Ok -> if (reply.value is HandleReply.Claimed) return AccountResult.Ok(handle)
        }
        return AccountResult.Err(AccountFailure.NeedsHandle)
    }

    /** Nulo quando não dá para saber agora. */
    suspend fun isFree(handle: String): Boolean? = (api.free(listOf(handle)) as? AccountResult.Ok)?.value?.contains(handle)

    /** Verdadeiro: ficou com a pessoa. Falso: já tem dono. */
    suspend fun claim(handle: String): AccountResult<Boolean> = when (val reply = api.reserve(handle)) {
        is AccountResult.Err -> reply
        is AccountResult.Ok -> AccountResult.Ok(reply.value is HandleReply.Claimed)
    }
}
