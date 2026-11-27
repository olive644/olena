package olenastudy.app.data.account

import android.content.Context
import olenastudy.app.BuildConfig
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.DataStoreSessionVault
import olenastudy.app.data.auth.FirebaseAuthApi
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.UrlConnectionTransport

/** Lê a configuração do build. Sem as propriedades do Gradle, [AccountConfig.isComplete] é falso e a conta não tenta rede. */
object AccountConfigProvider {
    fun fromBuildConfig(): AccountConfig =
        AccountConfig(
            apiKey = BuildConfig.FIREBASE_API_KEY,
            projectId = BuildConfig.FIREBASE_PROJECT_ID,
            databaseUrl = BuildConfig.FIREBASE_DATABASE_URL,
        )
}

/**
 * Ponto único para o app montar a camada de conta: uma instância só por processo (o mesmo
 * [AccountSessionManager] para todas as telas, para o isolamento por uid valer). Quem integra chama
 * `services.session.restore()` ao abrir o app e usa `services.data.load()` no Perfil.
 */
class AccountServices(
    context: Context,
    config: AccountConfig = AccountConfigProvider.fromBuildConfig(),
    transport: HttpTransport = UrlConnectionTransport(),
) {
    val session = AccountSessionManager(config, FirebaseAuthApi(config, transport), DataStoreSessionVault(context.applicationContext))
    val social = ProfileSocialApi(config, transport, session)
    val data = AccountDataRepository(session, social, AccountStateApi(config, transport, session))
}
