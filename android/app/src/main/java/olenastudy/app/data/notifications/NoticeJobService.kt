package olenastudy.app.data.notifications

import android.app.ActivityManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag
import olenastudy.app.domain.notifications.NotificationRules
import olenastudy.app.olenaApp

/**
 * Consulta o sino de tempos em tempos com o app fechado (o Android permite no mínimo 15 minutos e pode atrasar).
 * Não é envio em tempo real: isso exigiria um serviço de mensagens no servidor.
 */
class NoticeJobService : JobService() {
    private var scope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val work = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = work
        work.launch {
            // Com o app na tela, quem avisa é a faixa dentro dele.
            val process = ActivityManager.RunningAppProcessInfo().also { ActivityManager.getMyMemoryState(it) }
            if (process.importance != ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) withTimeoutOrNull(60_000L) { check() }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        scope?.cancel()
        return false
    }

    private suspend fun check() {
        val runtime = olenaApp.account
        runtime.start()
        val uid = (runtime.session.state.first { it !is AccountState.Restoring } as? AccountState.SignedIn)?.uid ?: return
        val prefs = AppPreferences(this).snapshot.first()
        if (prefs.flag(SettingFlags.NotifyStudy)) StudyReminder.check(this, uid)
        val store = NoticeStore(this)
        val before = store.seen(uid)
        val keys = mutableListOf<String>()
        (runtime.readPublicDirectory() as? AccountResult.Ok)?.value?.let { feed ->
            val notices = NotificationRules.allowed(
                feed.notifications, prefs.flag(SettingFlags.NotifyFollowers), prefs.flag(SettingFlags.NotifyActivity),
            )
            keys += feed.notifications.map { it.key }
            if (before != null) NoticeDelivery.post(this, NotificationRules.fresh(notices, before))
        }
        if (prefs.flag(SettingFlags.NotifyNews)) runtime.systemUpdates()?.let { updates ->
            val recent = NotificationRules.recent(updates, System.currentTimeMillis())
            val news = recent.filter { before != null && "update:${it.id}" !in before }
            keys += recent.map { "update:${it.id}" }
            if (news.isNotEmpty()) NoticeNotifier.show(this, 7004, "OlenaStudy atualizado", "Toque para ver as novidades.")
        }
        store.remember(uid, keys)
        if (prefs.flag(SettingFlags.NotifyActivity)) ChessNotices.check(this, uid, store)
    }

    companion object {
        private const val JOB = 4101

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(JOB) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB, ComponentName(context, NoticeJobService::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15 * 60_000L)
                    .setPersisted(true)
                    .build(),
            )
        }
    }
}
