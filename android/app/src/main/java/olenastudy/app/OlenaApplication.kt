package olenastudy.app

import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.data.account.publishAchievements
import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import olenastudy.app.data.ReadState
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.focus.BalloonCoordinator
import olenastudy.app.focus.BalloonService
import olenastudy.app.focus.BiteLedger
import olenastudy.app.focus.FocusController
import olenastudy.app.focus.PreferencesBalloonFlagStore
import olenastudy.app.focus.ForegroundTracker
import olenastudy.app.focus.TimerNotificationCoordinator
import olenastudy.app.focus.TimerNotificationService
import android.content.Intent
import androidx.glance.appwidget.updateAll

/**
 * Runtime único do app. O controlador do Foco vive aqui, no escopo do processo, para que a tela, o
 * serviço do balão e o receptor da notificação usem a MESMA sessão: nada de segundo contador,
 * segunda gravação de histórico ou segundo alarme.
 */
class OlenaApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val foregroundTracker = ForegroundTracker()

    /** Mordidas já tocadas: um só livro para a tela do Foco e o serviço do balão (sem mordida repetida na troca). */
    val biteLedger = BiteLedger()

    val focusController: FocusController by lazy { FocusController(this, appScope) }

    /** Conta (login, amigos, XP, cartas): uma só por processo, para o isolamento por uid valer em todas as telas. */
    internal val accountServices by lazy { olenastudy.app.data.account.AccountServices(this) }

    val account: olenastudy.app.data.account.AccountRuntime by lazy {
        olenastudy.app.data.account.AccountRuntime(accountServices, appScope).also { runtime ->
            runtime.publicLook = olenastudy.app.data.account.DevicePublicLook(this)
            watchStudyDays(runtime)
            runtime.onDuo = { uid, count -> olenastudy.app.data.achievements.TrailLedger(this, uid).duo(count) }
        }
    }

    /** O estudo (e o descongelar) deste aparelho vai para a sequência da conta e sai da espera quando ela confirma. */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun watchStudyDays(runtime: olenastudy.app.data.account.AccountRuntime) {
        val days = accountServices.studyDays
        appScope.launch {
            kotlinx.coroutines.flow.combine(accountServices.session.state, olenastudy.app.data.math.MathLocalStore.rewardsRevision) { state, _ -> state }
                .debounce(1_500).collect { state ->
                    val uid = (state as? olenastudy.app.data.auth.AccountState.SignedIn)?.uid ?: return@collect
                    val waiting = days.pending(uid)
                    if (waiting.days.isEmpty() && waiting.frozen.isEmpty()) return@collect
                    val known = ((runtime.snapshot.value as? olenastudy.app.data.account.Loadable.Ready)?.value?.streaks as? olenastudy.app.data.auth.AccountResult.Ok)
                        ?.value?.dailyFor(uid, System.currentTimeMillis())
                    if (known != null && known + waiting == known) return@collect
                    if (accountServices.keepStreak(uid, waiting)) runtime.refresh()
                }
        }
        appScope.launch {
            runtime.snapshot.collect { state ->
                val snap = (state as? olenastudy.app.data.account.Loadable.Ready)?.value ?: return@collect
                val record = (snap.streaks as? olenastudy.app.data.auth.AccountResult.Ok)?.value?.dailyFor(snap.uid, System.currentTimeMillis()) ?: return@collect
                days.confirmed(snap.uid, record)
            }
        }
    }

    /** Pontos, Poeira cósmica e cartas da Ilha de Matemática enviados à conta: um só sincronizador por processo. */
    val mathSync: olenastudy.app.data.math.MathAccountSync by lazy {
        olenastudy.app.data.math.MathAccountSync(
            olenastudy.app.data.math.MathLocalStore(this),
            accountServices.mathRewards,
            accountServices.session.state,
        ).also { it.start(appScope, olenastudy.app.data.math.MathLocalStore.rewardsRevision) }
    }


    /** Cada resposta jogada vai para o histórico de práticas da conta, como no site. */
    val practice: olenastudy.app.data.practice.PracticeUploader by lazy {
        val store = olenastudy.app.data.math.MathLocalStore(this)
        val storage = store.practiceStorage()
        olenastudy.app.data.practice.PracticeUploader(
            olenastudy.app.data.practice.PracticeQueue(storage), storage, accountServices.workspace, accountServices.session.state,
            onSent = { account.refresh() }, onWaiting = { account.refresh() },
        ).also { it.start(appScope, olenastudy.app.data.math.MathLocalStore.rewardsRevision, foregroundTracker.resumed.drop(1).filter { on -> !on }.map { }) }
    }

    /** A Agenda da conta: o mesmo registro do site, com cache e fila neste aparelho. */
    val agenda: olenastudy.app.data.agenda.AgendaAccount by lazy {
        val events = olenastudy.app.data.agenda.AgendaRepository(this)
        val tasks = olenastudy.app.data.agenda.TaskRepository(this)
        olenastudy.app.data.agenda.AgendaAccount(
            object : olenastudy.app.data.agenda.AgendaCache {
                override suspend fun read() = olenastudy.app.domain.agenda.AgendaSnapshot(events.current(), tasks.current())
                override suspend fun write(snapshot: olenastudy.app.domain.agenda.AgendaSnapshot) {
                    events.replace(snapshot.events)
                    tasks.replace(snapshot.tasks)
                }
            },
            olenastudy.app.data.math.MathLocalStore(this).practiceStorage(),
            accountServices.workspace,
            accountServices.session.state,
            onProgress = { uid ->
                accountServices.keepStreak(uid, olenastudy.app.domain.profile.DailyStreak(setOf(java.time.LocalDate.now())))
            },
        ).also { it.start(appScope) }
    }

    /** Conquistas de Inglês calculadas no app e publicadas no perfil (só acrescenta; ver EnglishAchievementPublisher). */
    val englishAchievements: olenastudy.app.data.english.EnglishAchievementPublisher by lazy {
        val store = olenastudy.app.data.math.MathLocalStore(this)
        val rules = olenastudy.app.domain.english.EnglishRules(assets.open("english/rules.json").bufferedReader().use { it.readText() })
        val social = accountServices.social
        val remote = object : olenastudy.app.data.english.EnglishAchievementRemote {
            override suspend fun feed() = social.feed()
            override suspend fun publish(self: olenastudy.app.data.account.SocialProfileData, ids: Set<String>, dates: Map<String, Long>) =
                social.publishAchievements(self, ids, dates)
        }
        olenastudy.app.data.english.EnglishAchievementPublisher(
            olenastudy.app.data.english.EnglishAchievementDevice(olenastudy.app.data.english.EnglishLocalStore(store, rules)),
            remote, accountServices.session.state,
        ).also { it.start(appScope, olenastudy.app.data.math.MathLocalStore.rewardsRevision) }
    }
    /** Elo, partidas, conquistas e treinos de xadrez na conta: valem em qualquer aparelho. */
    val chessSync: olenastudy.app.data.account.ChessAccountSync by lazy {
        olenastudy.app.data.account.ChessAccountSync(
            accountServices.chessProgress, accountServices.session.state,
            local = {
                (accountServices.session.state.value as? olenastudy.app.data.auth.AccountState.SignedIn)?.let { olenastudy.app.ui.plan.ChessAccount.activate(this, it.uid) }
                olenastudy.app.ui.plan.ChessIslandStore(this)
            },
        ).also { it.start(appScope, olenastudy.app.ui.plan.ChessIslandStore.revision, foregroundTracker.resumed.drop(1).filter { on -> !on }.map { }) }
    }

    /** Conquistas de xadrez: mesmo caminho das de Inglês (só acrescenta, uma conta por vez, datas de quando foram obtidas). */
    val chessAchievements: olenastudy.app.data.english.EnglishAchievementPublisher by lazy {
        val social = accountServices.social
        val remote = object : olenastudy.app.data.english.EnglishAchievementRemote {
            override suspend fun feed() = social.feed()
            override suspend fun publish(self: olenastudy.app.data.account.SocialProfileData, ids: Set<String>, dates: Map<String, Long>) =
                social.publishAchievements(self, ids, dates)
        }
        olenastudy.app.data.english.EnglishAchievementPublisher(
            olenastudy.app.ui.plan.ChessAchievementDevice(this), remote, accountServices.session.state,
        ).also { it.start(appScope, olenastudy.app.data.math.MathLocalStore.rewardsRevision) }
    }

    /** Conquistas do fogo e das estradas: mesmo caminho das de Inglês e de xadrez. */
    val trailAchievements: olenastudy.app.data.english.EnglishAchievementPublisher by lazy {
        val social = accountServices.social
        val remote = object : olenastudy.app.data.english.EnglishAchievementRemote {
            override suspend fun feed() = social.feed()
            override suspend fun publish(self: olenastudy.app.data.account.SocialProfileData, ids: Set<String>, dates: Map<String, Long>) =
                social.publishAchievements(self, ids, dates)
        }
        val runtime = account
        val device = olenastudy.app.data.achievements.TrailAchievementDevice(this) { uid ->
            (runtime.snapshot.value as? olenastudy.app.data.account.Loadable.Ready)?.value?.takeIf { it.uid == uid }
                ?.let { (it.streaks as? olenastudy.app.data.auth.AccountResult.Ok)?.value?.dailyFor(uid, System.currentTimeMillis()) }
                ?.let { it + accountServices.studyDays.pending(uid) }
        }
        olenastudy.app.data.english.EnglishAchievementPublisher(device, remote, accountServices.session.state).also { publisher ->
            publisher.start(appScope, olenastudy.app.data.math.MathLocalStore.rewardsRevision)
            // A sequência da conta chega depois do login: aí as conquistas do fogo são conferidas.
            appScope.launch { runtime.snapshot.collect { if (it is olenastudy.app.data.account.Loadable.Ready) publisher.syncNow() } }
        }
    }
    val identityActions by lazy { olenastudy.app.data.account.AccountIdentityActions(this, account, appScope) }

    internal val timerNotifications by lazy {
        TimerNotificationCoordinator(
            scope = appScope,
            snapshots = focusController.state.map { (it as? ReadState.Ready)?.value },
            resumed = foregroundTracker.resumed,
            startService = { TimerNotificationService.start(this) },
            stopService = { stopService(Intent(this, TimerNotificationService::class.java)) },
        )
    }

    /** Balão do Pomodoro: só observa o controlador acima (criado sob demanda, só se o balão estiver ligado). */
    val balloon: BalloonCoordinator by lazy {
        BalloonCoordinator(
            scope = appScope,
            store = PreferencesBalloonFlagStore(AppPreferences(this)),
            canDrawOverlays = { Settings.canDrawOverlays(this) },
            snapshots = { focusController.state.map { (it as? ReadState.Ready)?.value } },
            appVisible = foregroundTracker.visible,
            clock = System::currentTimeMillis,
            startService = { BalloonService.start(this) },
            appResumed = foregroundTracker.resumed,
            isServiceAlive = { BalloonService.alive },
        )
    }

    override fun onCreate() {
        super.onCreate()
        balloon.start()
        timerNotifications.start()
        mathSync
        practice
        agenda
        chessSync
        // Cada conta com o seu progresso de xadrez, antes de qualquer tela abrir a ilha.
        appScope.launch {
            accountServices.session.state.collect {
                if (it is olenastudy.app.data.auth.AccountState.SignedIn) olenastudy.app.ui.plan.ChessAccount.activate(this@OlenaApplication, it.uid)
                if (it is olenastudy.app.data.auth.AccountState.SignedOut) kotlinx.coroutines.withContext(Dispatchers.IO) { accountServices.stateCache.clear() }
            }
        }
        appScope.launch(Dispatchers.IO) { olenastudy.app.ui.screens.ShareFiles.folder(this@OlenaApplication) }
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) = foregroundTracker.onActivityStarted()
                override fun onActivityStopped(activity: Activity) = foregroundTracker.onActivityStopped()
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityResumed(activity: Activity) = foregroundTracker.onActivityResumed()
                override fun onActivityPaused(activity: Activity) = foregroundTracker.onActivityPaused()
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }
}

/** O runtime do app a partir de qualquer contexto (atividade, serviço, receptor). */
val Context.olenaApp: OlenaApplication get() = applicationContext as OlenaApplication
