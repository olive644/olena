package olenastudy.app.domain.english

/** Uma das oito partes do Cais dos Encontros (src/data/english-part-catalog.ts), na ordem do índice da parte. */
data class EnglishPartInfo(val art: String, val title: String, val subject: String)

object EnglishPartCatalog {
    const val ISLAND_TITLE = "Cais dos Encontros"

    private val titles = listOf(
        "Cais das Boas-vindas", "Praça dos Hábitos", "Ponte das Memórias", "Mirante dos Planos",
        "Pátio das Ideias", "Casa dos Sentidos", "Mercado dos Encontros", "Arquivo das Entrelinhas",
    )
    private val art = listOf("welcome", "habits", "memories", "plans", "ideas", "meaning", "market", "archive")
    private val subjects = listOf(
        "Apresentações e verbo to be", "Rotina e presente simples", "Passado: o que aconteceu", "Planos e futuro",
        "Argumentação e concessões", "Ironia, atenuação e subentendidos", "Situações práticas e negociação",
        "Intenção, registro e inferência",
    )

    val parts: List<EnglishPartInfo> = titles.indices.map { EnglishPartInfo(art[it], titles[it], subjects[it]) }
}
