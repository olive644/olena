package olenastudy.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import olenastudy.app.R
import olenastudy.app.focus.BalloonStatus
import olenastudy.app.olenaApp

/** Mensagem sob os controles: só quando algo impede ou desfez o balão. Ligado/desligado normais não têm texto. */
@StringRes
internal fun balloonMessage(status: BalloonStatus): Int? = when (status) {
    BalloonStatus.Denied -> R.string.focus_balloon_denied
    BalloonStatus.Revoked -> R.string.focus_balloon_revoked
    BalloonStatus.Unsupported -> R.string.focus_balloon_unsupported
    BalloonStatus.Failed -> R.string.focus_balloon_failed
    BalloonStatus.Off, BalloonStatus.On, BalloonStatus.AwaitingPermission -> null
}

/**
 * O que a tela do Foco usa do balão do Pomodoro: a mensagem de situação e o gesto de iniciar/retomar a contagem.
 * [onPomodoroStart] devolve true se abriu a tela de permissão do sistema.
 */
class BalloonActivation(@StringRes val message: Int?, val onPomodoroStart: () -> Boolean)

/**
 * Liga a tela ao coordenador do balão. O balão liga sozinho ao INICIAR ou RETOMAR a contagem do Pomodoro; não há botão
 * nem ícone. A permissão de sobreposição só é pedida nesse gesto explícito, pela tela do sistema, e na volta só o estado
 * real da permissão decide: negar não repete o pedido sozinho e a contagem segue sem balão. Nenhuma permissão é
 * concedida por código.
 */
@Composable
internal fun rememberBalloonActivation(): BalloonActivation {
    val context = LocalContext.current
    val coordinator = remember { context.olenaApp.balloon }
    val state by coordinator.state.collectAsStateWithLifecycle()
    val permissionScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        coordinator.onPermissionResult()
    }
    return BalloonActivation(
        message = balloonMessage(state.status),
        onPomodoroStart = {
            if (coordinator.onPomodoroStartGesture()) {
                try {
                    permissionScreen.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                    true
                } catch (_: ActivityNotFoundException) {
                    coordinator.onPermissionScreenMissing()
                    false
                }
            } else {
                false
            }
        },
    )
}
