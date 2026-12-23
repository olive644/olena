package olenastudy.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle

/** Arquivos temporários das imagens de compartilhar, entregues por `FileProvider` (a pasta `share/` do cache). */
internal object ShareFiles {
    fun authority(context: Context): String = context.packageName + ".shareprovider"

    /** A pasta, já sem as imagens e fotos velhas: respostas fotografadas e cartões não ficam guardados para sempre. */
    fun folder(context: Context): File = File(context.cacheDir, "share").apply { mkdirs(); clean(this, System.currentTimeMillis()) }

    /** Apaga o que tem mais de um dia. O app que recebeu a imagem já teve tempo de ler. */
    fun clean(dir: File, now: Long) {
        dir.listFiles()?.forEach { if (it.isFile && now - it.lastModified() > KEEP_MS) it.delete() }
    }

    private const val KEEP_MS = 24 * 60 * 60 * 1000L

    /** Grava o PNG no cache e devolve o URI que só o app escolhido no seletor pode ler. */
    fun write(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val dir = folder(context)
        // O nome vem do id do catálogo; ainda assim só letras, números, ponto, hífen e sublinhado entram no caminho.
        val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(dir, safe)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    fun sendIntent(uri: Uri, title: String): Intent =
        Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TITLE, title)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            title,
        )
}

/**
 * Prévia do card de compartilhar, como o `arcana-share-preview` e o `achievement-share-preview` do site: mostra
 * "Preparando…" enquanto monta o PNG, depois a imagem com os botões de voltar, compartilhar (seletor do sistema) e salvar
 * (escolher onde gravar). [render] monta o bitmap fora da tela principal. Nada é enviado sem a pessoa tocar.
 */
@Composable
internal fun ShareImageDialog(
    title: String,
    previewDescription: String,
    preparingText: String,
    backLabel: String,
    fileName: String,
    onBack: () -> Unit,
    render: () -> Bitmap,
) {
    val context = LocalContext.current
    val colors = OlenaTheme.colors
    var bitmap by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    var error by remember(fileName) { mutableStateOf<String?>(null) }
    val prepareError = stringResource(R.string.share_prepare_error)
    val shareError = stringResource(R.string.share_failed)
    val saveError = stringResource(R.string.share_save_failed)
    LaunchedEffect(fileName) {
        try {
            bitmap = withContext(Dispatchers.Default) { render() }
        } catch (_: Exception) {
            error = prepareError
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val current = bitmap
        if (uri != null && current != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { current.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } catch (_: Exception) {
                error = saveError
            }
        }
    }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(colors.surface).statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onBack)
                        .semantics { contentDescription = backLabel },
                    contentAlignment = Alignment.Center,
                ) { Image(painterResource(R.drawable.art_arrow_prev), null, Modifier.size(28.dp)) }
                Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = colors.text, modifier = Modifier.padding(start = 8.dp))
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val ready = bitmap
                if (ready == null && error == null) {
                    Text(
                        preparingText,
                        fontFamily = ManropeFamily, fontSize = 14.sp, color = colors.muted,
                        modifier = Modifier.padding(top = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (ready != null) {
                    Image(
                        ready.asImageBitmap(), previewDescription,
                        Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(ready.width.toFloat() / ready.height),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        PaperButton(
                            text = stringResource(R.string.share_send),
                            onClick = {
                                try {
                                    context.startActivity(ShareFiles.sendIntent(ShareFiles.write(context, ready, fileName), title))
                                } catch (_: Exception) {
                                    error = shareError
                                }
                            },
                            style = PaperButtonStyle.Primary,
                        )
                        PaperButton(text = stringResource(R.string.share_save), onClick = { save.launch(fileName) }, style = PaperButtonStyle.Quiet)
                    }
                }
                error?.let {
                    Text(
                        it,
                        fontFamily = ManropeFamily, fontSize = 13.sp, color = colors.muted,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
            }
        }
    }
}
