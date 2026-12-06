package olenastudy.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import olenastudy.app.R
import olenastudy.app.ui.ManropeFamily

/** Um app instalado que recebe o cartão direto, com o nome e o ícone que o próprio Android informa. */
data class ShareTarget(val packageName: String, val label: String, val icon: ImageBitmap?)

/** Apps oferecidos direto embaixo do cartão, nesta ordem, como a folha de compartilhar do Duolingo. */
internal object ShareTargets {
    val preferred = listOf("com.instagram.android", "com.twitter.android", "com.whatsapp", "com.facebook.katana")

    /** Dos pacotes que aceitam imagem, só os preferidos, na ordem de [preferred] e sem repetir. */
    fun order(installed: Collection<String>): List<String> = preferred.filter { it in installed }

    /** Pergunta ao Android quais apps aceitam PNG; os pacotes consultados estão declarados em `<queries>`. */
    fun installed(context: Context): List<ShareTarget> = try {
        val pm = context.packageManager
        val probe = Intent(Intent.ACTION_SEND).setType("image/png")
        val accepting = pm.queryIntentActivities(probe, 0).map { it.activityInfo.packageName }.toSet()
        order(accepting).mapNotNull { pkg ->
            try {
                val info = pm.getApplicationInfo(pkg, 0)
                val icon: Drawable = pm.getApplicationIcon(info)
                ShareTarget(pkg, pm.getApplicationLabel(info).toString(), icon.toBitmap(96, 96).asImageBitmap())
            } catch (_: Exception) { null }
        }
    } catch (_: Exception) {
        emptyList()
    }

    /** Envia a imagem com o texto do convite; com [packageName] vai direto para aquele app, sem ele abre o seletor. */
    fun intent(uri: Uri, title: String, text: String, packageName: String?): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .putExtra(Intent.EXTRA_SUBJECT, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return if (packageName != null) send.setPackage(packageName) else Intent.createChooser(send, title)
    }
}

/**
 * Folha embaixo do cartão: os apps instalados mais usados para postar (Instagram, X, WhatsApp, Facebook), depois
 * Salvar e Mais (o seletor do sistema). Cada um é um círculo com o nome embaixo; quebram em linhas se não couberem.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ShareTargetsRow(targets: List<ShareTarget>, onTarget: (ShareTarget) -> Unit, onSave: () -> Unit, onMore: () -> Unit, textColor: androidx.compose.ui.graphics.Color) {
    val dark = palette().dark
    FlowRow(
        Modifier.fillMaxWidth().testTag("share-targets"),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        targets.forEach { target ->
            ShareTargetButton(target.label, textColor, { onTarget(target) }) {
                target.icon?.let { Image(it, null, Modifier.size(52.dp).clip(CircleShape)) }
            }
        }
        ShareTargetButton(androidx.compose.ui.res.stringResource(R.string.share_save_short), textColor, onSave) {
            PaperCircle(painterResource(if (dark) R.drawable.art_icon_download_dark else R.drawable.art_icon_download))
        }
        ShareTargetButton(androidx.compose.ui.res.stringResource(R.string.share_more), textColor, onMore) {
            PaperCircle(painterResource(if (dark) R.drawable.ic_nav_more_escuro else R.drawable.ic_nav_more_claro))
        }
    }
}

@Composable
private fun PaperCircle(icon: Painter) {
    val p = palette()
    Box(Modifier.size(52.dp).clip(CircleShape).background(p.button), contentAlignment = Alignment.Center) {
        Image(icon, null, Modifier.size(26.dp))
    }
}

@Composable
private fun ShareTargetButton(label: String, textColor: androidx.compose.ui.graphics.Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Column(
        Modifier.widthIn(min = 64.dp).alpha(if (focused) 0.85f else 1f)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = textColor, maxLines = 1,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}
