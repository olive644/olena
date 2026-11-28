package olenastudy.app.data.account

import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.WorkspaceStreakTransport

/**
 * Leitura dedicada, sem guardar o workspace completo. Reutiliza autenticação, uid, renovação,
 * classificação HTTP e null versus erro de AccountStateApi, sem modificar seus outros clientes.
 */
class AccountWorkspaceStreakApi(
    config: AccountConfig,
    session: AccountSessionManager,
    transport: HttpTransport = WorkspaceStreakTransport(),
) {
    private val state = AccountStateApi(config, transport, session)

    /** Texto com somente os registros de streak; nunca substituir o workspace completo por esta projeção. */
    suspend fun read(): AccountResult<String?> = state.readItem(AccountProfileStreaks.WORKSPACE_KEY)
}
