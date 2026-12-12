package olenastudy.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import olenastudy.app.domain.home.IslandChoice

/** Pedido do Espaço do aluno para a aba Praticar já abrir uma ilha, como os `olena:enter-*` do site. */
object PracticeEntry {
    var request by mutableStateOf<IslandChoice?>(null)
}
