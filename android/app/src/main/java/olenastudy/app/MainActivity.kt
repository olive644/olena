package olenastudy.app

import androidx.lifecycle.lifecycleScope
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import androidx.compose.foundation.layout.fillMaxSize
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import olenastudy.app.ui.screens.LocalAccountRuntime
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.stringResource
import olenastudy.app.data.agenda.AgendaRepository
import olenastudy.app.data.agenda.TaskRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import olenastudy.app.data.ReadState
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.agenda.AgendaReminderHost
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.data.settings.ThemeSettings
import olenastudy.app.ui.components.ReadStateContent
import olenastudy.app.ui.components.rememberReadState
import olenastudy.app.ui.AppShell
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.navigation.AppDestination
import olenastudy.app.ui.navigation.AppLinkRequest
import olenastudy.app.ui.navigation.AppLinkTarget
import olenastudy.app.ui.navigation.AppLinks
import olenastudy.app.ui.navigation.browserChooser

class MainActivity : ComponentActivity() {
    private var linkSequence = 0L
    private var appLinkRequest by mutableStateOf<AppLinkRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_OlenaStudy)
        super.onCreate(savedInstanceState)
        takeNoticeRequest(intent)
        setIntent(Intent(intent).replaceExtras(null as Bundle?))
        olenastudy.app.data.notifications.NoticeJobService.schedule(applicationContext)
        if (savedInstanceState == null) {
            if (!receiveLink(intent, closeAfterForward = true)) return
        } else {
            val pendingRoute = savedInstanceState.getString(PENDING_LINK_ROUTE)
            AppDestination.entries.firstOrNull { it.route == pendingRoute }?.let(::requestLink)
        }
        enableEdgeToEdge()
        val settings = ThemeSettings(applicationContext)
        val preferences = AppPreferences(applicationContext)
        // Mesmo controlador do serviço do balão e da notificação: uma só sessão por processo.
        val focusController = olenaApp.focusController
        val account = olenaApp.account
        val agendaRepository = AgendaRepository(applicationContext)
        val taskRepository = TaskRepository(applicationContext)
        val onboardingStore = olenastudy.app.data.onboarding.OnboardingStore(olenastudy.app.data.math.MathLocalStore(applicationContext))
        val onboardingApplier = olenastudy.app.data.onboarding.OnboardingApplier(preferences, focusController, onboardingStore)
        setContent {
            val scope = rememberCoroutineScope()
            val startup = rememberReadState(remember { combine(settings.snapshot, preferences.snapshot) { profile, prefs -> profile to prefs } })
            val loaded = (startup.state as? ReadState.Ready)?.value
            var lastLoaded by remember { mutableStateOf(loaded) }
            SideEffect { if (loaded != null) lastLoaded = loaded }
            val appearance = loaded ?: lastLoaded
            SideEffect {
                vibrationOn = appearance?.second?.flag(SettingFlags.Vibration) ?: true
                olenastudy.app.ui.Haptics.on = vibrationOn
            }
            val themeMode = appearance?.first?.themeMode ?: ThemeMode.System
            val dark =
                when (themeMode) {
                    ThemeMode.System -> isSystemInDarkTheme()
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
            OlenaTheme(
                darkTheme = dark,
                reduceMotion = appearance?.second?.flag(SettingFlags.ReduceMotion) ?: true,
                highlightSelections = appearance?.second?.flag(SettingFlags.HighlightSelections) ?: false,
            ) {
                // Conta: lê o cofre uma vez e fica disponível para o Perfil (XP, cartas, amigos) e a tela de entrada.
                val identityActions = (application as OlenaApplication).identityActions
                LaunchedEffect(Unit) { account.start(); identityActions.start(); olenaApp.mathSync; olenaApp.englishAchievements; olenaApp.chessAchievements; olenaApp.trailAchievements }
                CompositionLocalProvider(LocalAccountRuntime provides account, olenastudy.app.ui.screens.LocalIdentityActions provides identityActions) {
                    ReadStateContent(startup.state, startup.retry, stringResource(R.string.loading_app)) { (profile, _) ->
                        val identity = olenastudy.app.ui.screens.rememberAccountIdentity(profile.info, profile.look)
                        // O avatar montado por peças mora no aparelho e, com o perfil público, vai para a conta: é ele que os outros veem.
                        CompositionLocalProvider(
                            olenastudy.app.ui.components.LocalOwnAvatar provides (profile.avatar ?: olenastudy.app.domain.profile.AvatarComposition.Default),
                            olenastudy.app.ui.components.LocalOwnAvatarSetter provides { next -> scope.launch { settings.setAvatar(next); account.publishLook() } },
                        ) {
                        olenastudy.app.ui.onboarding.OnboardingHost(
                            store = onboardingStore,
                            applier = onboardingApplier,
                            syncAccount = { olenaApp.mathSync.syncNow() },
                            accountName = if (identity.uid != null) identity.info.name else "",
                            profileName = olenastudy.app.data.account.knownName(identity.identity?.info?.name, identity.info.name, identity.info.username),
                            saveName = { name ->
                                val next = identity.info.copy(name = name)
                                if (identity.uid != null && identity.identity != null) identityActions.saveInfo(identity.uid, identity.identity.copy(info = identity.info), next)
                                else scope.launch { settings.setInfo(next) }
                                true
                            },
                            saveAvatar = { look -> scope.launch { settings.setAvatar(look); account.publishLook() } },
                            profileUsername = identity.identity?.let { identity.info.username },
                            handleDesk = identityActions.handleDesk,
                            saveUsername = { handle -> if (identity.uid != null && identity.identity != null) identityActions.saveUsername(identity.uid, identity.identity, handle) },
                        ) {
                        olenastudy.app.ui.plan.BlackHoleHost {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        AppShell(
                            focusController = focusController,
                            agendaRepository = agendaRepository,
                            taskRepository = taskRepository,
                            themeMode = themeMode,
                            onThemeModeChange = { mode -> scope.launch { settings.setThemeMode(mode) } },
                            look = identity.look,
                            onLookChange = { next ->
                                if (identity.uid != null && identity.identity != null) identityActions.saveLook(identity.uid, identity.identity, next)
                                else if (identity.local) scope.launch { settings.setLook(next) }
                            },
                            info = identity.info,
                            onInfoChange = { next ->
                                if (identity.uid != null && identity.identity != null) identityActions.saveInfo(identity.uid, identity.identity.copy(info = identity.info), next)
                                else if (identity.local) scope.launch { settings.setInfo(next) }
                            },
                            appLinkRequest = appLinkRequest,
                            onAppLinkHandled = { id -> if (appLinkRequest?.id == id) appLinkRequest = null },
                        )
                        // Lembretes da Agenda enquanto o app está aberto, como AgendaReminders do site.
                        AgendaReminderHost(
                            repository = agendaRepository,
                            enabled = appearance?.second?.flag(SettingFlags.NotifyAgenda) ?: true,
                            scope = identity.uid ?: "guest",
                        )
                        }
                        }
                        }
                        }
                    }
                }
            }
            // Por cima de tudo, só na abertura.
            olenastudy.app.ui.OpeningOverlay(appearance?.second?.flag(SettingFlags.ReduceMotion))
        }
    }

    /** Toque numa notificação do sino abre a tela de Notificações. */
    private fun takeNoticeRequest(intent: Intent) {
        if (intent.getBooleanExtra(olenastudy.app.data.notifications.NoticeNotifier.EXTRA_OPEN, false))
            olenastudy.app.ui.screens.NoticeRequests.open = true
    }

    override fun onNewIntent(intent: Intent) {
        takeNoticeRequest(intent)
        val incoming = Intent(intent).replaceExtras(null as Bundle?)
        super.onNewIntent(incoming)
        receiveLink(incoming, closeAfterForward = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(PENDING_LINK_ROUTE, appLinkRequest?.destination?.route)
        super.onSaveInstanceState(outState)
    }

    private fun requestLink(destination: AppDestination) {
        appLinkRequest = AppLinkRequest(++linkSequence, destination)
    }

    private fun receiveLink(incoming: Intent, closeAfterForward: Boolean): Boolean {
        if (incoming.action != Intent.ACTION_VIEW) return true
        val data = incoming.data
        if (data?.scheme == "olenastudy" && data.host == "discord") {
            finishDiscord(data.getQueryParameter("code"), data.getQueryParameter("error"))
            return true
        }
        when (val target = AppLinks.resolve(incoming.dataString)) {
            is AppLinkTarget.Native -> {
                requestLink(target.destination)
                return true
            }
            is AppLinkTarget.Website -> {
                try {
                    startActivity(browserChooser(this, target.url))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.link_browser_unavailable, Toast.LENGTH_LONG).show()
                }
            }
            AppLinkTarget.Rejected -> Toast.makeText(this, R.string.link_not_supported, Toast.LENGTH_LONG).show()
        }
        if (closeAfterForward) finish()
        return !closeAfterForward
    }

    private fun finishDiscord(code: String?, error: String?) {
        val account = (application as OlenaApplication).account
        lifecycleScope.launch {
            account.session.restore()
            val result = code?.let { account.access?.finishDiscord(it) }
            val message = when {
                result is AccountResult.Ok -> if (result.value) R.string.discord_linked else R.string.discord_signed_in
                error == "discord-link" || (result as? AccountResult.Err)?.failure == AccountFailure.Conflict -> R.string.discord_needs_link
                else -> R.string.discord_failed
            }
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val PENDING_LINK_ROUTE = "pendingAppLinkRoute"
    }

    @Volatile private var vibrationOn = true
    private var downX = 0f
    private var downY = 0f
    private var tapCandidate = false

    /** Vibrações (`settings-haptics.ts`): um pulso curto no toque que termina sem arrasto, ligado pela opção Vibrações. */
    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; tapCandidate = true }
            android.view.MotionEvent.ACTION_MOVE -> if (tapCandidate && Math.hypot((event.x - downX).toDouble(), (event.y - downY).toDouble()) > android.view.ViewConfiguration.get(this).scaledTouchSlop) tapCandidate = false
            android.view.MotionEvent.ACTION_POINTER_DOWN -> tapCandidate = false
            android.view.MotionEvent.ACTION_UP -> { if (tapCandidate && vibrationOn) olenastudy.app.ui.pulseHaptic(this); tapCandidate = false }
            android.view.MotionEvent.ACTION_CANCEL -> tapCandidate = false
        }
        return super.dispatchTouchEvent(event)
    }
}
