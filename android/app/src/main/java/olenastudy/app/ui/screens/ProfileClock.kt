package olenastudy.app.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.SideEffect
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import olenastudy.app.data.practice.practiceStorage
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import olenastudy.app.domain.focus.FocusRecord
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import androidx.compose.ui.res.stringResource

/** Reavalia à meia-noite e ao retornar ao app, sem contador ativo em segundo plano. */
@Composable
internal fun rememberProfileStreaks(records: List<FocusRecord>): List<ProfileStreak> =
    rememberDaily(records).filter { it.days > 0 }

/** A sequência mesmo quando está em zero, para o topo e a tela da Sequência. */
@Composable
internal fun rememberDaily(records: List<FocusRecord>): List<ProfileStreak> {
    val owner = LocalLifecycleOwner.current
    val now by produceState(System.currentTimeMillis(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                value = System.currentTimeMillis()
                delay(60_000L - value % 60_000L)
            }
        }
    }
    // O que foi estudado ou descongelado agora vale na hora, antes de a conta confirmar.
    val context = LocalContext.current
    val revision by olenastudy.app.data.math.MathLocalStore.rewardsRevision.collectAsStateWithLifecycle()
    val waiting = remember(revision) { olenastudy.app.data.practice.StudyDays(olenastudy.app.data.math.MathLocalStore(context.applicationContext).practiceStorage()) }
    // Sem conta, só o que este aparelho registrou.
    fun local(): List<ProfileStreak> {
        val zone = ZoneId.systemDefault()
        fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        return daily(olenastudy.app.domain.profile.DailyStreak(records.filter { it.durationMinutes > 0 && it.completedAtMs <= now }.map { day(it.completedAtMs) }.toSet()) + waiting.pending(null), day(now))
    }
    val runtime = LocalAccountRuntime.current ?: return local()
    // Enquanto a conta carrega, vale a última sequência que ela mesma confirmou neste aparelho.
    fun cached(uid: String?): List<ProfileStreak> =
        StreakCache.load(context, uid)?.let { daily(it + waiting.pending(uid), java.time.LocalDate.now()) }.orEmpty()
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    return when (val account = session) {
        AccountState.SignedOut -> local()
        AccountState.Restoring -> cached(null)
        is AccountState.SignedIn -> {
            val ready = (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == account.uid }
            val data = (ready?.streaks as? AccountResult.Ok)?.value
            val record = data?.dailyFor(account.uid, now)?.let { it + waiting.pending(account.uid) }
            if (record == null) cached(account.uid)
            else {
                SideEffect { StreakCache.save(context, account.uid, record) }
                daily(record, data.today(now))
            }
        }
    }
}

/** O selo único. Sem nenhum dia na sequência, nada aparece. */
private fun daily(record: olenastudy.app.domain.profile.DailyStreak, today: java.time.LocalDate): List<ProfileStreak> {
    val status = record.status(today)
    return listOf(ProfileStreak(olenastudy.app.domain.profile.StreakKind.Daily, status.count, record, today))
}

/** Ausência de atividade confirmada não é a mesma coisa que falha de leitura. */
@Composable
internal fun accountStreakNotice(): String? {
    val runtime = LocalAccountRuntime.current ?: return null
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid ?: return null
    val current = snapshot
    val failure = when (current) {
        is Loadable.Failed -> current.failure
        is Loadable.Ready -> if (current.value.uid == uid) (current.value.streaks as? AccountResult.Err)?.failure else null
        else -> null
    }
    if (failure != null) return "Sequências: ${stringResource(failure.messageRes())}"
    return if (current !is Loadable.Ready || current.value.uid != uid || current.value.streaksPending) "Carregando sequências…" else null
}

/** Cópia local da sequência da conta, só para a tela não abrir zerada. Outra conta nunca a enxerga. */
internal object StreakCache {
    private fun preferences(context: Context) = context.getSharedPreferences("helena.streak.cache", Context.MODE_PRIVATE)

    fun save(context: Context, uid: String, record: olenastudy.app.domain.profile.DailyStreak) {
        val text = olenastudy.app.data.account.DailyStreakJson.encode(record).toString()
        val saved = preferences(context)
        if (saved.getString("uid", null) == uid && saved.getString("record", null) == text) return
        saved.edit().putString("uid", uid).putString("record", text).apply()
    }

    /** [uid] nulo é a sessão ainda sendo restaurada: a conta é a mesma que gravou. */
    fun load(context: Context, uid: String?): olenastudy.app.domain.profile.DailyStreak? {
        val saved = preferences(context)
        if (uid != null && saved.getString("uid", null) != uid) return null
        val text = saved.getString("record", null) ?: return null
        return runCatching {
            olenastudy.app.data.account.DailyStreakJson.parse(kotlinx.serialization.json.Json.parseToJsonElement(text))
        }.getOrNull()
    }
}
