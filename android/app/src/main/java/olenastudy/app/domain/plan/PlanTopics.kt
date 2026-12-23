package olenastudy.app.domain.plan

/**
 * Tópicos de cada matéria em cada prova, do iniciante ao avançado.
 * ENEM segue os objetos de conhecimento da Matriz de Referência do INEP. As demais listas foram
 * montadas à mão a partir do que essas provas costumam pedir: um edital sempre vale mais que elas.
 */
object PlanTopics {
    val levels = listOf("Iniciante", "Intermediário", "Avançado")

    /** A ordem de cada entrada: ENEM, vestibular, prova da escola e concurso. */
    private val exams = listOf("ENEM", "Vestibular", "Prova da escola", "Concurso")

    private val catalog = mapOf(
        "mathematics" to listOf(
            "Operações e frações;Razão e proporção;Porcentagem;Regra de três;Unidades e escalas|Estatística: média, moda e mediana;Gráficos e tabelas;Equações e sistemas;Funções de 1º e 2º grau;Áreas e volumes;Juros simples e compostos|Probabilidade;Princípios de contagem;Função exponencial e logarítmica;Trigonometria;Geometria analítica",
            "Conjuntos numéricos;Potenciação e radiciação;Produtos notáveis e fatoração;Funções de 1º grau;Geometria plana|Função quadrática;Logaritmos;Progressões;Trigonometria;Geometria espacial;Análise combinatória|Números complexos;Polinômios;Matrizes e determinantes;Geometria analítica;Probabilidade condicional",
            "Números inteiros;Frações e decimais;Potenciação;Porcentagem;Perímetro e área|Equações de 1º grau;Equações de 2º grau;Sistemas lineares;Teorema de Pitágoras;Funções|Logaritmos;Progressões;Trigonometria no ciclo;Matrizes;Geometria espacial",
            "Operações e frações;Razão e proporção;Regra de três;Porcentagem;Sistema métrico|Juros simples;Juros compostos;Equações e problemas;Conjuntos;Análise de gráficos|Raciocínio lógico;Análise combinatória;Probabilidade;Estatística;Matemática financeira",
        ),
        "english" to listOf(
            "Vocabulário em contexto;Cognatos e falsos cognatos;Palavras e tema do texto;Gêneros do dia a dia|Interpretação de texto;Inferência;Função social do texto;Conectivos;Tempos verbais no texto|Charges e ironia;Poemas e canções;Textos jornalísticos;Variedades do inglês",
            "Verbo to be;Present Simple;Vocabulário básico;Pronomes|Simple Past;Present Perfect;Verbos modais;Comparativos;Interpretação de texto|Voz passiva;Condicionais;Discurso indireto;Phrasal verbs;Textos acadêmicos",
            "Alfabeto e saudações;Verbo to be;Artigos;Pronomes;Números e datas|Present Simple e Continuous;Simple Past;Futuro com will e going to;Preposições;Comparativos|Present Perfect;Verbos modais;Condicionais;Voz passiva;Discurso indireto",
            "Vocabulário frequente;Cognatos;Tempos verbais básicos;Preposições|Interpretação de texto técnico;Conectivos;Verbos modais;Pronomes relativos|Voz passiva;Condicionais;Phrasal verbs;Vocabulário da área do cargo",
        ),
        "portuguese" to listOf(
            "Interpretação de texto;Gêneros textuais;Variação linguística;Norma culta e registro|Funções da linguagem;Figuras de linguagem;Coesão e coerência;Gêneros digitais;Tempos e modos verbais|Argumentação e ponto de vista;Literatura e processo social;Modernismo;Intertextualidade;Arte e linguagem",
            "Interpretação de texto;Classes de palavras;Acentuação;Figuras de linguagem|Sintaxe do período simples;Concordância;Regência e crase;Trovadorismo ao Arcadismo;Romantismo|Orações subordinadas;Realismo;Modernismo;Literatura contemporânea;Obras obrigatórias",
            "Ortografia;Acentuação;Substantivo e adjetivo;Verbos;Pontuação|Classes de palavras;Sujeito e predicado;Complementos verbais;Figuras de linguagem;Gêneros textuais|Orações coordenadas e subordinadas;Concordância;Regência e crase;Escolas literárias;Coesão",
            "Ortografia oficial;Acentuação;Classes de palavras;Interpretação de texto|Concordância verbal e nominal;Regência;Crase;Pontuação;Colocação pronominal|Sintaxe do período composto;Reescrita de frases;Coesão e coerência;Redação oficial",
        ),
        "writing" to listOf(
            "Leitura do tema;Texto dissertativo-argumentativo;Estrutura em parágrafos;Norma culta|Tese;Argumentação;Repertório sociocultural;Conectivos|Proposta de intervenção;Cinco competências;Direitos humanos no texto;Autoria",
            "Leitura da proposta;Estrutura da dissertação;Parágrafo;Clareza|Tese e argumentos;Coesão;Uso da coletânea;Narração|Carta argumentativa;Artigo de opinião;Crônica;Resumo e resenha;Contra-argumentação",
            "Frase e parágrafo;Narração;Descrição;Pontuação no texto|Dissertação;Carta;Notícia;Resumo|Artigo de opinião;Resenha;Argumentação;Revisão do texto",
            "Estrutura da dissertação;Norma culta;Clareza e concisão|Texto expositivo;Argumentação;Coesão;Redação oficial|Estudo de caso;Peça ou parecer;Questão discursiva;Gestão do tempo",
        ),
        "biology" to listOf(
            "Níveis de organização;Célula;Ecologia: cadeias e teias;Saúde e doenças|Metabolismo energético;Síntese de proteínas;Primeira lei de Mendel;Fisiologia humana;Ciclos biogeoquímicos|Biotecnologia e DNA;Evolução;Grupos sanguíneos e imunidade;Impactos ambientais;Mutações e neoplasias",
            "Citologia;Seres vivos e classificação;Vírus e bactérias;Ecologia|Histologia;Divisão celular;Botânica;Zoologia;Fisiologia animal|Genética avançada;Biologia molecular;Fisiologia vegetal;Embriologia;Especiação",
            "Seres vivos;Célula;Corpo humano;Meio ambiente|Tecidos;Sistemas do corpo;Reinos;Fotossíntese e respiração;Ecologia|Divisão celular;Genética;Evolução;Botânica;Biotecnologia",
            "Célula;Anatomia básica;Higiene e saúde|Fisiologia humana;Microbiologia;Parasitoses;Imunologia|Genética;Bioquímica;Biologia molecular;Biossegurança",
        ),
        "chemistry" to listOf(
            "Estados físicos e misturas;Transformações químicas;Modelos atômicos;Tabela periódica|Ligações e polaridade;Estequiometria;Funções inorgânicas;Soluções;Gases|Termoquímica;Eletroquímica;Equilíbrio e pH;Química orgânica;Química ambiental e energia",
            "Matéria e misturas;Atomística;Tabela periódica;Ligações químicas|Funções inorgânicas;Estequiometria;Soluções;Termoquímica;Funções orgânicas|Cinética;Equilíbrio químico;Eletroquímica;Isomeria;Reações orgânicas;Propriedades coligativas",
            "Matéria;Separação de misturas;Átomo;Tabela periódica|Ligações químicas;Funções inorgânicas;Reações e balanceamento;Mol;Soluções|Termoquímica;Cinética;Equilíbrio;Química orgânica;Radioatividade",
            "Matéria e misturas;Átomo;Tabela periódica|Ligações;Funções inorgânicas;Reações químicas;Estequiometria;Soluções|Equilíbrio e pH;Eletroquímica;Química orgânica;Química analítica;Segurança em laboratório",
        ),
        "physics" to listOf(
            "Unidades e notação científica;Velocidade e aceleração;Leis de Newton;Calor e temperatura|Trabalho, energia e potência;Circuitos elétricos;Consumo de energia;Ondas;Hidrostática|Máquinas térmicas;Magnetismo;Óptica geométrica;Gravitação;Fenômenos ondulatórios",
            "Cinemática;Vetores;Dinâmica;Termometria|Trabalho e energia;Impulso e quantidade de movimento;Calorimetria;Óptica;Eletrostática|Estática de corpos rígidos;Termodinâmica;Eletromagnetismo;Indução;Física moderna",
            "Movimento uniforme;Movimento variado;Forças;Medidas|Leis de Newton;Energia;Hidrostática;Calor;Espelhos e lentes|Ondulatória;Eletricidade;Magnetismo;Termodinâmica;Gravitação",
            "Grandezas e unidades;Cinemática;Leis de Newton|Trabalho e energia;Hidrostática;Calor;Circuitos elétricos|Eletromagnetismo;Termodinâmica;Ondas;Instalações e segurança",
        ),
        "history" to listOf(
            "Fontes e tempo histórico;Brasil Colônia;Escravidão e resistência;Patrimônio cultural|Iluminismo e revoluções;Independência e Império;Primeira República;Era Vargas;Movimentos sociais|Ditadura militar;Redemocratização e cidadania;Guerras mundiais;Guerra Fria;Mundo do trabalho",
            "Antiguidade;Idade Média;Expansão marítima;Brasil Colônia|Renascimento e Reforma;Revoluções burguesas;América independente;Brasil Império;Imperialismo|Revoluções do século XX;Totalitarismos;Populismo na América Latina;Descolonização;Nova ordem mundial",
            "Pré-história;Egito e Mesopotâmia;Grécia e Roma;Povos indígenas|Idade Média;Grandes Navegações;Brasil Colônia;Revolução Francesa;Independência do Brasil|República;Guerras mundiais;Era Vargas;Ditadura militar;Guerra Fria",
            "Brasil Colônia;Independência;Império|Primeira República;Era Vargas;República de 1946;Ditadura militar|Nova República;História do estado e do município;Constituições do Brasil;Atualidades",
        ),
        "geography" to listOf(
            "Cartografia e escala;Paisagem e território;Clima e vegetação;População|Urbanização;Agropecuária;Indústria e tecnologia;Fontes de energia;Recursos hídricos|Globalização;Geopolítica;Questões ambientais;Migrações;Relação sociedade e natureza",
            "Coordenadas e fusos;Relevo;Clima;Hidrografia|Domínios morfoclimáticos;Demografia;Urbanização;Economia do Brasil;Matriz energética|Geologia;Geopolítica;Blocos econômicos;Conflitos mundiais;Mudanças climáticas",
            "Mapas;Continentes e oceanos;Regiões do Brasil;Relevo|Clima;Vegetação;Hidrografia;População;Cidade e campo|Indústria;Globalização;Blocos econômicos;Meio ambiente;Geopolítica",
            "Regiões do Brasil;Cartografia;Clima e relevo|População;Urbanização;Economia e transportes;Meio ambiente|Geografia do estado e do município;Geopolítica;Blocos econômicos;Atualidades",
        ),
        "programming" to listOf(
            "Tecnologia da informação e sociedade;Lógica e sequências;Leitura de fluxogramas|Internet e redes sociais;Algoritmos no cotidiano;Dados e privacidade|Inteligência artificial e trabalho;Automação;Inclusão digital",
            "Lógica;Variáveis;Condicionais;Laços|Funções;Vetores e matrizes;Sistema binário|Recursão;Ordenação e busca;Complexidade",
            "Lógica;Algoritmos;Variáveis;Entrada e saída|Condicionais;Laços;Funções;Listas;HTML e CSS|Objetos e classes;Recursão;Banco de dados;JavaScript;Python",
            "Hardware e software;Sistemas operacionais;Lógica de programação|Banco de dados e SQL;Redes;Estruturas de dados;Orientação a objetos|Engenharia de software;Segurança da informação;Git e testes;Arquitetura;Governança de TI",
        ),
        "health" to listOf(
            "Saúde e qualidade de vida;Exercício físico;Alimentação;Higiene|Doenças e prevenção;Vacinas;Saneamento básico;Corpo e sociedade|Saúde pública;SUS;Epidemias;Saúde mental",
            "Corpo humano;Nutrição;Higiene|Imunização;Parasitoses;Sistemas do corpo;Saneamento|Epidemiologia;Biotecnologia na saúde;Genética e doenças",
            "Higiene;Alimentação;Corpo humano|Anatomia;Primeiros socorros;Vacinas;Sexualidade e prevenção|Saúde pública;Epidemiologia;Saúde mental;Drogas e saúde",
            "Princípios do SUS;Leis 8.080 e 8.142;Anatomia;Biossegurança|Epidemiologia;Vigilância em saúde;Saúde da família;Imunização;Primeiros socorros|Indicadores de saúde;Políticas de saúde;Farmacologia;Fisiologia;Ética profissional",
        ),
        "law" to listOf(
            "Cidadania;Direitos e deveres;Direitos humanos|Constituição de 1988;Movimentos sociais;Três poderes|Democracia;Estatuto da Criança e do Adolescente;Diversidade e inclusão",
            "Cidadania;Três poderes;Direitos humanos|Constituição de 1988;Direitos fundamentais;Sistema eleitoral|Organização do Estado;Direitos sociais;Direito e sociedade",
            "Regras e cidadania;Direitos e deveres;Três poderes|Constituição;Direitos humanos;Estatuto da Criança e do Adolescente|Direito do consumidor;Direito do trabalho;Eleições",
            "Princípios constitucionais;Direitos fundamentais;Atos administrativos|Administração pública;Licitações;Servidores públicos;Penal: teoria do crime;Civil: parte geral|Controle de constitucionalidade;Improbidade;Processo civil;Processo penal;Direito tributário",
        ),
        // CNH e xadrez não têm prova: uma só lista de níveis serve a todos.
        "cnh" to listOf(
            "Legislação de trânsito;Placas de regulamentação;Placas de advertência;Sinalização horizontal;Semáforos e gestos|Normas de circulação;Velocidade e distância;Infrações e penalidades;Habilitação e pontos;Direção defensiva|Primeiros socorros;Mecânica básica;Meio ambiente e cidadania;Documentos e veículos",
        ),
        "chess" to listOf(
            "O tabuleiro e as peças;Movimento das peças;Xeque e xeque-mate;Regras especiais;Valor das peças|Notação algébrica;Princípios da abertura;Mates básicos;Garfo e cravada;Empates|Finais básicos;Estrutura de peões;Estratégia e plano;Ataque duplo e descoberto",
        ),
    )

    /** Os três níveis da matéria para a prova. Sem prova escolhida, vale o currículo da escola. */
    fun of(subject: String, exam: String?): List<List<String>> {
        val index = exams.indexOf(exam).takeIf { it >= 0 } ?: 2
        val lists = catalog.getValue(PlanSubjects.of(subject).id)
        return lists.getOrElse(index) { lists.first() }.split("|").map { it.split(";") }
    }

    /** O que aparece direto na tela: os três primeiros de cada nível. O resto fica no modal. */
    fun suggested(subject: String, exam: String?): List<List<String>> = of(subject, exam).map { it.take(3) }

    fun more(subject: String, exam: String?): List<List<String>> = of(subject, exam).map { it.drop(3) }

    /** As sessões vão do iniciante ao avançado, seja qual for a ordem do toque. */
    fun ordered(subject: String, exam: String?, topics: List<String>): List<String> {
        val levels = of(subject, exam)
        return topics.sortedBy { topic -> levels.indexOfFirst { topic in it }.let { if (it < 0) levels.size else it } }
    }

    /** ENEM e vestibular não têm prova própria destas três: a tela avisa. */
    fun note(subject: String, exam: String?): String? =
        if ((exam == "ENEM" || exam == "Vestibular") && subject in setOf("programming", "health", "law"))
            "${if (exam == "ENEM") "O ENEM" else "O vestibular"} não costuma ter prova só de ${PlanSubjects.of(subject).name}. Estes são os assuntos ligados a ela."
        else null
}
