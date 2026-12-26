package olenastudy.app.data.account

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.data.practice.PracticeQueue
import olenastudy.app.data.practice.practiceStorage

import android.content.Context
import olenastudy.app.BuildConfig
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import kotlinx.serialization.json.*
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
    private val auth = FirebaseAuthApi(config, transport)
    val session = AccountSessionManager(config, auth, DataStoreSessionVault(context.applicationContext))
    val access = AccountAccessApi(config, transport, session, auth, PreferencesDiscordAttempts(context))
    val social = ProfileSocialApi(config, transport, session)
    val support = SupportApi(config, transport, session)
    val suggestions = SuggestionApi(config, transport, session)
    val study = OlenaStudyApi(config, transport, session, context.applicationContext.getSharedPreferences("olena-ia", Context.MODE_PRIVATE))
    /** O que já foi baixado da conta: uma cópia só para todas as leituras e sincronizações. */
    val stateCache = AccountStateCache(java.io.File(context.applicationContext.filesDir, "account-state"))
    private val state = AccountStateApi(config, transport, session, stateCache)
    private val workspaceStreaks = AccountWorkspaceStreakApi(config, session)
    private val localStore = MathLocalStore(context.applicationContext)
    private val practiceQueue = PracticeQueue(localStore.practiceStorage())
    /** Dias estudados e descongelados neste aparelho que a conta ainda não confirmou. */
    val studyDays = olenastudy.app.data.practice.StudyDays(localStore.practiceStorage())
    val data = AccountDataRepository(session, social, state, ::readStudyHistory, practiceQueue::pending,
        localLedger = { uid -> if (localStore.syncOwner() == uid) localStore.raw(MathLocalStore.XP_LEDGER_KEY) else null }) { uid, record -> keepStreak(uid, record) }
    val favoriteEdits = AccountProfileEdits.create(context.applicationContext, config, transport, session)
    val mathRewards: MathRewardsRemote = FirebaseMathRewardsRemote(config, transport, session, cache = stateCache)
    val dailyStreak by lazy { DailyStreakAccount(mathRewards) }

    /** Grava a sequência na conta e avisa a sequência em dupla. */
    suspend fun keepStreak(uid: String, record: olenastudy.app.domain.profile.DailyStreak): Boolean {
        val saved = dailyStreak.save(uid, record)
        social.syncStreak(record, java.time.LocalDate.now())
        return saved
    }
    /** O espaço de estudos, só para acrescentar práticas: é o único item com teto de 20 milhões de caracteres. */
    val workspace: MathRewardsRemote = FirebaseMathRewardsRemote(
        config, UrlConnectionTransport(maxResponseBytes = 24_000_000, maxErrorResponseBytes = UrlConnectionTransport.MAX_RESPONSE_BYTES), session,
        allowedKeys = setOf(AccountProfileStreaks.WORKSPACE_KEY, AccountProfileStreaks.AGENDA_ZONE_KEY), maxItemChars = 20_000_000, cache = stateCache,
    )

    /** O progresso de xadrez da conta, num registro só dele. */
    val chessProgress: MathRewardsRemote = FirebaseMathRewardsRemote(
        config, transport, session, allowedKeys = setOf(olenastudy.app.domain.chess.ChessRecord.KEY), cache = stateCache,
    )
    val chessMatches = ChessMatchApi(config, transport, session)

    /** O histórico para as sequências, da mesma cópia que a Agenda usa. Grande demais para ela: a leitura própria, sem guardar. */
    private suspend fun readStudyHistory(): AccountResult<String?> {
        val uid = (session.state.value as? AccountState.SignedIn)?.uid ?: return AccountResult.Err(AccountFailure.NotSignedIn)
        return when (val read = workspace.read(uid, AccountProfileStreaks.WORKSPACE_KEY)) {
            is AccountResult.Ok -> projectStudyHistory(read.value.text)
            is AccountResult.Err -> if (read.failure == AccountFailure.InvalidResponse) workspaceStreaks.read() else read
        }
    }
    suspend fun readFavoriteBaseline(uid: String) = readAccountFavoriteBaseline(uid, session, state)
}

/** Só os registros de sequência do espaço de estudos, como a leitura direta do banco entrega. */
internal suspend fun projectStudyHistory(text: String?): AccountResult<String?> = withContext(Dispatchers.Default) {
    if (text == null) return@withContext AccountResult.Ok(null)
    try {
        AccountResult.Ok(WorkspaceStreakProjection.readRest(JsonPrimitive(text).toString().byteInputStream()))
    } catch (_: java.io.IOException) {
        AccountResult.Err(AccountFailure.InvalidResponse)
    }
}

/** Private stored fields, not effective/suggested favorites or the public social projection. */
data class AccountFavoriteBaseline(val cardFavorites: List<String>?, val achievementFavorites: List<String>?)

internal suspend fun readAccountFavoriteBaseline(uid: String, session: AccountSessionManager, state: AccountStateApi): AccountResult<AccountFavoriteBaseline> {
    if ((session.state.value as? AccountState.SignedIn)?.uid != uid) return AccountResult.Err(AccountFailure.AccountChanged)
    val result = state.readItem(AccountStateKeys.PROFILE)
    if ((session.state.value as? AccountState.SignedIn)?.uid != uid) return AccountResult.Err(AccountFailure.AccountChanged)
    if (result is AccountResult.Err) return result
    return parseAccountFavoriteBaseline((result as AccountResult.Ok).value)
}

/** Absent field and [] are different; a malformed profile never becomes an empty baseline. Conta nova, sem perfil gravado, não tem campos. */
internal fun parseAccountFavoriteBaseline(text: String?): AccountResult<AccountFavoriteBaseline> {
    if (text == null) return AccountResult.Ok(AccountFavoriteBaseline(null, null))
    return try {
        val profile = (Json.parseToJsonElement(text) as? JsonObject)?.takeIf { it.isNotEmpty() }
            ?: return AccountResult.Err(AccountFailure.InvalidResponse)
        fun list(key: String): List<String>? {
            if (key !in profile) return null
            val array = profile[key] as? JsonArray ?: error("Invalid favorites")
            val ids = array.map { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content ?: error("Invalid id") }
            require(ids.size <= 3 && ids.distinct().size == ids.size && ids.all { it.length in 1..128 && Regex("^[A-Za-z0-9_-]+$").matches(it) })
            return ids
        }
        AccountResult.Ok(AccountFavoriteBaseline(list("cardFavorites"), list("achievementFavorites")))
    } catch (_: IllegalArgumentException) {
        AccountResult.Err(AccountFailure.InvalidResponse)
    } catch (_: IllegalStateException) {
        AccountResult.Err(AccountFailure.InvalidResponse)
    }
}
