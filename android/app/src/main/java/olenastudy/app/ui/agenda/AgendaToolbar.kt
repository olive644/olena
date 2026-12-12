package olenastudy.app.ui.agenda

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.data.agenda.AgendaSyncStatus
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperCard
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.AgendaView

/**
 * Botão de visão: ícone em cima, nome embaixo, nas cores do tema. A escolhida fica roxa; a borda amarela só aparece
 * com "Realçar seleções" ligado em Configurações.
 */
@Composable
private fun ViewTile(@DrawableRes icon: Int, label: String, modifier: Modifier, picked: Boolean, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val highlight = picked && LocalHighlightSelections.current
    val fill = if (picked) colors.lavender else colors.soft
    Column(
        modifier.heightIn(min = 64.dp)
            .paperPanel(
                fill = fill,
                base = if (highlight) colors.yellow else if (picked) colors.violet else colors.lineStrong,
                facetLight = fill,
                facetDark = colors.line,
                border = if (picked) colors.violet else colors.lineStrong,
                shape = FieldShape,
                facet = 14.dp,
                shift = 3.dp,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = picked; contentDescription = label }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(painterResource(icon), null, Modifier.size(30.dp))
        Text(label, fontSize = 12.sp, fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium, color = colors.text, maxLines = 1)
    }
}

/** O topo da Agenda: o aviso da conta, quando há, e a escolha da visão. */
@Composable
fun AgendaToolbar(status: AgendaSyncStatus, view: AgendaView, onView: (AgendaView) -> Unit) {
    val colors = OlenaTheme.colors
    PaperCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val caption = when (status) {
                AgendaSyncStatus.SignedOut -> "Entre na sua conta para sincronizar Agenda e Foco"
                AgendaSyncStatus.Pending -> "Envio à conta pendente. Confira a conexão e o acesso no Perfil"
                else -> ""
            }
            if (caption.isNotEmpty()) {
                Text(caption, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(AgendaView.Day, R.drawable.ic_agenda_view_day, "Dia"),
                    Triple(AgendaView.Week, R.drawable.ic_agenda_view_week, "Semana"),
                    Triple(AgendaView.Month, R.drawable.ic_agenda_view_month, "Mês"),
                    Triple(AgendaView.List, R.drawable.ic_agenda_view_list, "Lista"),
                ).forEach { (value, icon, label) -> ViewTile(icon, label, Modifier.weight(1f), view == value) { onView(value) } }
            }
        }
    }
}
