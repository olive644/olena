package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import olenastudy.app.R
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.paperPanel

internal enum class ProfileSafetyMode { Block, Unblock, Report }

@Composable
internal fun ProfileSafetyDialog(mode: ProfileSafetyMode, username: String, onCancel: () -> Unit,
    onConfirm: () -> Unit, reason: String = "", onReasonChange: (String) -> Unit = {}, busy: Boolean = false,
    notice: String? = null) {
    Dialog(onDismissRequest = { if (!busy) onCancel() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ProfileSafetyContent(mode, username, onCancel, onConfirm, reason, onReasonChange, busy, notice)
    }
}

/** Papel e ações da referência original, em janela própria. Sem rede neste componente. */
@Composable
internal fun ProfileSafetyContent(mode: ProfileSafetyMode, username: String, onCancel: () -> Unit,
    onConfirm: () -> Unit, reason: String = "", onReasonChange: (String) -> Unit = {}, busy: Boolean = false,
    notice: String? = null) {
    val p = palette()
    val title = when (mode) {
        ProfileSafetyMode.Block -> "Bloquear usuário"
        ProfileSafetyMode.Unblock -> "Desbloquear usuário"
        ProfileSafetyMode.Report -> "Denunciar usuário"
    }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 24.dp).widthIn(max = 512.dp).fillMaxWidth()
        .paperPanel(if (p.dark) p.soft else Color(0xFFFBF2E2), p.line, Color.Transparent, Color.Transparent, p.line,
            RoundedCornerShape(6.dp, 18.dp, 6.dp, 12.dp), 18.dp, 0.dp, 5.dp)
        .verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text("$title\n@$username", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold,
                fontSize = 20.8.sp, color = p.text, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).profileAction(enabled = !busy, onClick = onCancel)
                .semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
            }
        }
        if (mode == ProfileSafetyMode.Report) {
            Text("O que aconteceu?", fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text)
            BasicTextField(reason, { onReasonChange(it.take(1200)) }, enabled = !busy,
                textStyle = TextStyle(fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text),
                cursorBrush = SolidColor(p.text), modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp)
                    .paperPanel(p.inputFill, p.line, Color.Transparent, Color.Transparent, p.inputLine,
                        RoundedCornerShape(4.dp, 12.dp, 4.dp, 8.dp), 12.dp, 0.dp, 3.dp)
                    .padding(12.dp).semantics { contentDescription = "O que aconteceu?" })
            Text("Não inclua senhas ou informações sensíveis. A denúncia será avaliada pelo time, sem punição automática.",
                fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 22.sp, color = p.text)
        } else {
            Text(if (mode == ProfileSafetyMode.Block)
                "O bloqueio remove as conexões e impede novas interações. Desbloquear não volta a seguir automaticamente."
                else "Desbloquear permite novas interações. As conexões não serão restauradas automaticamente.",
                fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 22.sp, color = p.text)
        }
        notice?.let { SocialAlert(it) }
        SocialButton(onClick = onCancel, enabled = !busy, primary = true, modifier = Modifier.fillMaxWidth(), gap = 0.dp) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ButtonLabel("Cancelar", color = Color.White) }
        }
        SocialButton(onClick = onConfirm, enabled = !busy && (mode != ProfileSafetyMode.Report || reason.trim().length >= 10),
            primary = true, modifier = Modifier.fillMaxWidth(), gap = 0.dp) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ButtonLabel("Confirmar", color = Color.White) }
        }
    }
}
