package olenastudy.app.domain.practice

/**
 * Ilhas de estudo da aba Praticar, na mesma ordem e com os mesmos textos de
 * src/data/practice-islands.ts. `traveler` é onde o retrato do aluno pousa na arte (frações de
 * esquerda e topo), como `traveler.left/top` do site.
 */
data class PracticeIsland(
    val number: Int,
    val id: String,
    val subject: String,
    val title: String,
    val description: String,
    val available: Boolean,
    val travelerLeft: Float = 0.5f,
    val travelerTop: Float = 0.45f,
)

object PracticeIslands {
    /** Catálogo completo do site. As bloqueadas ficam guardadas para aparecer quando ficarem prontas. */
    val catalog: List<PracticeIsland> = listOf(
        PracticeIsland(1, "english", "Inglês", "Cais dos Encontros", "Aprenda inglês com a Olena, uma conversa de cada vez.", true, 0.41f, 0.36f),
        PracticeIsland(2, "portuguese", "Português", "Vale das Histórias", "Bibliotecas, histórias e caminhos para se expressar.", false, 0.35f, 0.51f),
        PracticeIsland(3, "chemistry", "Química", "Ilhas dos Elementos", "Um laboratório de elementos, moléculas e transformações.", false, 0.48f, 0.45f),
        PracticeIsland(4, "biology", "Biologia", "Jardim da Vida", "Um jardim vivo para explorar a natureza.", false, 0.56f, 0.44f),
        PracticeIsland(5, "mathematics", "Matemática", "Picos dos Padrões", "Das primeiras contas à matemática básica do dia a dia.", true, 0.54f, 0.45f),
        PracticeIsland(6, "programming", "Programação", "Oficina do Código", "Uma oficina de código para construir suas ideias.", false, 0.43f, 0.41f),
        PracticeIsland(7, "spanish", "Espanhol", "Praça dos Ventos", "Em preparação", false, 0.5f, 0.4f),
        PracticeIsland(8, "japanese", "Japonês", "Jardim das Palavras", "Em preparação", false, 0.5f, 0.4f),
        PracticeIsland(9, "chinese", "Chinês", "Pátio dos Traços", "Em preparação", false, 0.5f, 0.4f),
        PracticeIsland(10, "chess", "Xadrez", "Torre dos Lances", "Jogue com a Olena, aprenda mates no tabuleiro e desafie um amigo.", true, 0.5f, 0.4f),
    )

    /** O app mostra só as ilhas já feitas (Inglês, Matemática e Xadrez); as outras entram conforme ficarem prontas. */
    val all: List<PracticeIsland> = catalog.filter { it.available }

    /** A ilha em que o carrossel abre, como no site: Matemática. */
    val startIndex: Int = all.indexOfFirst { it.id == "mathematics" }
}
