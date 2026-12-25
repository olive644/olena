package olenastudy.app.data.account

import java.net.URLEncoder
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.auth.toAccountFailure
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException

/**
 * Leitura do estado sincronizado da conta no Realtime Database (`users/{uid}/stateV2/items/{k_base64url}`),
 * pela API REST com o ID token. As regras do banco já restringem `users/$uid` ao dono; o app só lê, nunca escreve.
 */
class AccountStateApi(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
    private val cache: AccountStateCache? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Valor de um item (texto JSON, como a web grava) ou nulo se a conta não tem esse item. */
    suspend fun readItem(localKey: String): AccountResult<String?> =
        if (cache == null) download(localKey) else cache.single(localKey) { download(localKey) }

    private suspend fun download(localKey: String): AccountResult<String?> =
        session.withToken { token ->
            if (!config.isComplete) return@withToken AccountResult.Err(AccountFailure.NotConfigured)
            // O uid vai no caminho: só o formato do Firebase passa, para nunca montar outro caminho.
            if (!UID.matches(token.uid)) return@withToken AccountResult.Err(AccountFailure.InvalidResponse)
            val base = "${config.databaseUrl.trimEnd('/')}/users/${token.uid}/stateV2"
            val auth = "auth=${URLEncoder.encode(token.idToken, "UTF-8")}"
            val url = "$base/items/${AccountStateKeys.wire(localKey)}.json?$auth"
            val stamp = try {
                cache?.stamp(token.uid) { AccountStateCache.fetchStamp(transport, base, auth) }
            } catch (failure: NetworkException) {
                return@withToken AccountResult.Err(failure.toAccountFailure())
            }
            if (stamp != null) cache?.get(token.uid, localKey, stamp)?.let { return@withToken AccountResult.Ok(it.text) }
            val headers = mapOf("Accept" to "application/json") + if (cache != null) mapOf("X-Firebase-ETag" to "true") else emptyMap()
            val response: HttpResponse =
                try {
                    transport.execute(HttpRequest("GET", url, headers))
                } catch (failure: NetworkException) {
                    return@withToken AccountResult.Err(failure.toAccountFailure())
                }
            when {
                response.status in 200..299 -> parseItem(response.body).also { result ->
                    if (stamp != null && result is AccountResult.Ok) cache?.put(token.uid, localKey, stamp, result.value, FirebaseMathRewardsRemote.etagOf(response))
                }
                // 401 do banco serve para token vencido e para regra que nega. Só o primeiro justifica renovar o login.
                response.status == 401 -> AccountResult.Err(if (response.body.contains("Permission denied", ignoreCase = true)) AccountFailure.Forbidden else AccountFailure.SessionExpired)
                response.status == 403 -> AccountResult.Err(AccountFailure.Forbidden)
                response.status == 429 -> AccountResult.Err(AccountFailure.RateLimited)
                response.status >= 500 -> AccountResult.Err(AccountFailure.Server)
                else -> AccountResult.Err(AccountFailure.InvalidResponse)
            }
        }

    private fun parseItem(body: String): AccountResult<String?> =
        try {
            when (val value = json.parseToJsonElement(body)) {
                is JsonNull -> AccountResult.Ok(null)
                is JsonPrimitive -> if (value.isString) AccountResult.Ok(value.content) else AccountResult.Err(AccountFailure.InvalidResponse)
                else -> AccountResult.Err(AccountFailure.InvalidResponse)
            }
        } catch (_: SerializationException) {
            AccountResult.Err(AccountFailure.InvalidResponse)
        }

    private companion object {
        val UID = Regex("^[A-Za-z0-9]{1,128}$")
    }
}

/** XP total da conta e o nível calculado com a mesma fórmula da web. */
data class XpSummary(val total: Long, val level: ProfileLevel)

/** Conquistas que a conta publicou no perfil. [published] falso = nunca publicou no site (não quer dizer "nenhuma"). */
data class PublishedAchievements(val published: Boolean, val collection: AchievementCollection)

/**
 * Tudo que o Perfil precisa da conta, cada seção com o próprio resultado: uma falha de rede no XP não esconde o
 * perfil, e nenhuma seção falha vira "vazio". Dados de outra conta nunca entram (`AccountChanged`).
 */
data class AccountSnapshot(
    val uid: String,
    val profile: AccountResult<SocialProfileData>,
    val xp: AccountResult<XpSummary>,
    val cards: AccountResult<ArcanaCollection>,
    val achievements: AccountResult<PublishedAchievements>,
    val streaks: AccountResult<AccountStreakData> = AccountResult.Err(AccountFailure.InvalidResponse),
    val identity: AccountResult<AccountIdentity> = AccountResult.Err(AccountFailure.InvalidResponse),
    /** Verdadeiro na publicação inicial: perfil, XP e cartas já chegaram, mas as sequências (histórico grande) ainda carregam. */
    val streaksPending: Boolean = false,
    /** XP e rodadas por matéria, da maior para a menor; chega junto com as sequências (usa o mesmo workspace). */
    val practiceXp: AccountResult<List<PracticeXpEntry>> = AccountResult.Err(AccountFailure.InvalidResponse),
)

class AccountDataRepository(
    private val session: AccountSessionManager,
    private val social: ProfileSocialApi,
    private val state: AccountStateApi,
    private val readWorkspace: (suspend () -> AccountResult<String?>)? = null,
    /** Práticas jogadas neste aparelho que a conta ainda não recebeu: contam na tela desde já. */
    private val pendingPractice: (uid: String) -> List<kotlinx.serialization.json.JsonObject> = { emptyList() },
    /** O livro de XP deste aparelho, quando é da mesma conta: o que ainda não subiu já conta no total e nos rankings. */
    private val localLedger: (uid: String) -> String? = { null },
    private val saveStreak: suspend (uid: String, record: olenastudy.app.domain.profile.DailyStreak) -> Unit = { _, _ -> },
) {
    /**
     * [onCore] recebe perfil, XP, cartas e conquistas assim que chegam (com `streaksPending`), sem esperar o histórico
     * do workspace, que é a leitura mais pesada. O retorno é o snapshot completo.
     */
    suspend fun load(onCore: (suspend (AccountSnapshot) -> Unit)? = null): AccountResult<AccountSnapshot> {
        val uid = (session.state.value as? AccountState.SignedIn)?.uid ?: return AccountResult.Err(AccountFailure.NotSignedIn)
        return coroutineScope {
            val feed = async { social.feed() }
            val room = async { state.readItem(AccountStateKeys.XP_LEDGER) }
            val profileRecord = async { state.readItem(AccountStateKeys.PROFILE) }
            val math = async { state.readItem(AccountStateKeys.MATH_REWARDS) }
            val english = async { state.readItem(AccountStateKeys.ENGLISH_REWARDS) }
            val workspace = async { readWorkspace?.invoke() ?: state.readItem(AccountProfileStreaks.WORKSPACE_KEY) }
            val days = async { state.readItem(AccountProfileStreaks.POMODORO_DAYS_KEY) }
            val zone = async { state.readItem(AccountProfileStreaks.AGENDA_ZONE_KEY) }
            val feedResult = feed.await()
            val self = (feedResult as? AccountResult.Ok)?.value?.self
            val profileResult = profileRecord.await()
            val core = AccountSnapshot(
                uid = uid,
                profile = when (feedResult) {
                    is AccountResult.Ok -> AccountResult.Ok(feedResult.value.self)
                    is AccountResult.Err -> feedResult
                },
                xp = both(room.await(), profileResult) { a, b ->
                    val total = AccountXp.total(a, b, localLedger(uid))
                    XpSummary(total, AccountXp.level(total))
                },
                cards = both(math.await(), english.await()) { a, b ->
                    ArcanaCollection(earned = AccountCards.earned(a, b), storedFavorites = self?.cardFavorites)
                },
                achievements = when (feedResult) {
                    is AccountResult.Err -> feedResult
                    is AccountResult.Ok -> AccountResult.Ok(publishedAchievements(feedResult.value.self))
                },
                identity = when (profileResult) {
                    is AccountResult.Err -> profileResult
                    is AccountResult.Ok -> AccountIdentity.parse(profileResult.value)?.let { AccountResult.Ok(it) }
                        ?: AccountResult.Err(AccountFailure.InvalidResponse)
                },
                streaksPending = true,
            )
            onCore?.invoke(core)
            val workspaceResult = workspace.await()
            val computed = both(both(room.await(), profileResult) { a, b -> AccountXp.ledger(a, b, localLedger(uid))?.rewards.orEmpty() }, workspaceResult) { rewards, text ->
                AccountPracticeXp.compute(rewards, text, pendingPractice(uid))
            }
            val practiceXp: AccountResult<List<PracticeXpEntry>> = when (computed) {
                is AccountResult.Err -> computed
                is AccountResult.Ok -> computed.value?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
            }
            val streaks = parseStreaks(uid, workspaceResult, days.await(), zone.await(), (profileResult as? AccountResult.Ok)?.value)
            (streaks as? AccountResult.Ok)?.value?.let { data ->
                data.dailyFor(uid, System.currentTimeMillis())?.takeIf { it.days.isNotEmpty() }?.let { saveStreak(uid, it) }
            }
            AccountResult.Ok(core.copy(streaks = streaks, streaksPending = false,
                practiceXp = practiceXp))
        }
    }

    internal fun parseStreaks(uid: String, workspace: AccountResult<String?>, days: AccountResult<String?>, zone: AccountResult<String?>, profile: String? = null): AccountResult<AccountStreakData> {
        listOf(workspace, days, zone).filterIsInstance<AccountResult.Err>().firstOrNull()?.let { return it }
        val parsed = AccountProfileStreaks.parse(
            AccountStreakItems(uid, (workspace as AccountResult.Ok).value, (days as AccountResult.Ok).value, (zone as AccountResult.Ok).value, profile),
            java.time.ZoneId.systemDefault().id,
            EnglishStreakAcceptance::accepted,
        )
        return parsed?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
    }

    /** Só vale se as duas leituras deram certo: metade de um livro de XP ou de cartas seria um número errado. */
    private inline fun <A, B, R> both(first: AccountResult<A>, second: AccountResult<B>, build: (A, B) -> R): AccountResult<R> =
        when {
            first is AccountResult.Err -> first
            second is AccountResult.Err -> second
            else -> AccountResult.Ok(build((first as AccountResult.Ok).value, (second as AccountResult.Ok).value))
        }

    internal fun publishedAchievements(self: SocialProfileData): PublishedAchievements {
        val ids = self.achievements ?: return PublishedAchievements(false, AchievementCollection.Empty)
        // Progresso parcial (ex.: 7 de 25) não existe na fonte publicada: o contador usa a meta inteira só nas obtidas.
        val earned = ids.associateWith { self.achievementDates[it] }
        return PublishedAchievements(true, AchievementCollection(earned = earned, storedFavorites = self.achievementFavorites))
    }
}
