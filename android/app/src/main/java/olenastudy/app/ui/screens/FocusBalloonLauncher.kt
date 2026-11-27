package olenastudy.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import olenastudy.app.R
import olenastudy.app.focus.BalloonStatus
import olenastudy.app.olenaApp

/** O que o Foco precisa para mostrar o botão do balão e a mensagem de situação. */
data class BalloonLauncher(val on: Boolean, @StringRes val message: Int?, val onToggle: () -> Unit)

/** Mensagem sob o botão: só quando algo impede ou desfez o balão. Ligado/desligado normais não têm texto. */
@StringRes
internal fun balloonMessage(status: BalloonStatus): Int? = when (status) {
    BalloonStatus.Denied -> R.string.focus_balloon_denied
    BalloonStatus.Revoked -> R.string.focus_balloon_revoked
    BalloonStatus.Unsupported -> R.string.focus_balloon_unsupported
    BalloonStatus.Failed -> R.string.focus_balloon_failed
    BalloonStatus.Off, BalloonStatus.On, BalloonStatus.AwaitingPermission -> null
}

/** Botão de ligar/desligar o balão (mesma área de toque de 48 dp e ícones de expandir/recolher do site). */
@Composable
internal fun BalloonToggle(on: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (on) R.string.focus_balloon_disable else R.string.focus_balloon_enable)
    Box(
        Modifier.size(48.dp).semantics { contentDescription = label; selected = on }
            .clickable(role = Role.Button, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(if (on) R.drawable.art_icon_collapse else R.drawable.art_icon_expand), null, Modifier.size(24.dp))
    }
}

/**
 * Liga a tela ao coordenador do balão. A permissão de sobreposição só é pedida aqui, ao ATIVAR: abre a
 * tela de permissão do sistema e, na volta, só o estado real da permissão decide (negar não repete o pedido).
 */
@Composable
internal fun rememberBalloonLauncher(): BalloonLauncher {
    val context = LocalContext.current
    val coordinator = remember { context.olenaApp.balloon }
    val state by coordinator.state.collectAsStateWithLifecycle()
    val dismissed by coordinator.overlayDismissed.collectAsStateWithLifecycle()
    val permissionScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        coordinator.onPermissionResult()
    }
    return BalloonLauncher(
        // Dispensado no X: serviço e notificação seguem ligados, mas o balão não está na tela. O botão aparece como
        // desligado e tocar nele mostra o balão de novo, sem pedir a permissão (já concedida).
        on = state.enabled && !dismissed,
        message = balloonMessage(state.status),
        onToggle = {
            if (state.enabled && dismissed) {
                coordinator.showOverlayAgain()
            } else if (state.enabled) {
                coordinator.requestDisable()
            } else if (coordinator.requestEnable()) {
                try {
                    permissionScreen.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                } catch (_: ActivityNotFoundException) {
                    coordinator.onPermissionScreenMissing()
                }
            }
        },
    )
}
