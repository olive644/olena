package olenastudy.app.domain.profile

/** Uma operação do filtro de cor da pele, na mesma ordem e com os mesmos valores de `skinPalette` da prévia. */
sealed interface SkinOp {
    data class Sepia(val amount: Float) : SkinOp

    data class Saturate(val amount: Float) : SkinOp

    data class Brightness(val amount: Float) : SkinOp

    data class HueRotate(val degrees: Float) : SkinOp

    data class Grayscale(val amount: Float) : SkinOp
}

/** Um tom de pele: nome mostrado, cor da amostra no editor e as operações aplicadas às peças de pele. */
data class SkinTone(val name: String, val swatchHex: Long, val ops: List<SkinOp>)

/** Catálogo de peças do avatar. Os números e nomes seguem `previews/avatar-editor/editor.js`. */
object AvatarCatalog {
    const val CLOTHES = 6
    const val SKINS = 18
    const val HAIRS = 26
    const val EYES = 16
    const val BROWS = 6
    const val NOSES = 5
    const val MOUTHS = 10

    /** Bocas desenhadas para as Expressões (`previews/avatar-editor/scripts/gerar-bocas.ps1`) ficam em PNG; as anteriores, em WebP. */
    const val FIRST_PNG_MOUTH = 2
    const val ACCESSORIES = 2

    /** Índice "sem cabelo": não tem imagem. */
    const val NO_HAIR = 5

    /** Rabo alto: a única peça de cabelo desenhada em duas camadas separadas pelas orelhas. */
    const val HIGH_PONYTAIL = 16

    const val DEFAULT_CLOTHES = 0
    const val DEFAULT_SKIN = 0
    const val DEFAULT_HAIR = 0
    const val DEFAULT_EYES = 0
    const val DEFAULT_BROWS = 0
    const val DEFAULT_NOSE = 0
    const val DEFAULT_MOUTH = 0
    const val DEFAULT_ACCESSORY = 1

    val clothesNames = listOf("Camiseta", "Moletom", "Jaqueta", "Polo", "Gola alta", "Camisa")

    val hairNames =
        listOf(
            "Bagunçado", "Bob verde", "Dois coques", "Ondulado azul", "Curto loiro", "Sem cabelo", "Afro",
            "Crespo curto", "Longo ruivo", "Tranças", "Pixie", "Moicano", "Degradê cacheado", "Topete branco",
            "Coque alto", "Coque baixo", "Rabo alto", "Rabo baixo", "Afro arredondado", "Cachos longos", "Dreads",
            "Box braids", "Longo com franja", "Liso repartido", "Trança lateral", "Coques trançados",
        )

    val eyesNames =
        listOf(
            "De lado", "Outro lado", "Fechados", "Piscando", "Redondos", "Alongados", "Sorrindo", "Curiosos",
            "Serenos", "Determinados", "Surpresos", "Suaves", "Olhar alto", "Olhar baixo", "Olhar central",
            "Piscada esquerda",
        )

    val browsNames = listOf("Anguladas", "Invertidas", "Retas", "Suaves", "Levantadas", "Assimétricas")
    val noseNames = listOf("Riscado", "Pequeno", "Arredondado", "Alongado", "Discreto")
    val mouthNames = listOf("Concentrada", "Sorriso", "Sorriso aberto", "Risada", "Surpresa", "Neutra", "De lado", "Ondulada", "Língua", "Dentes")

    /**
     * Expressões do editor: cada uma junta sobrancelhas, nariz e boca. Os olhos não se escolhem mais; todo avatar usa
     * o olhar "De lado" ([DEFAULT_EYES]). A primeira é a combinação padrão do avatar.
     */
    val expressions: List<AvatarExpression> =
        listOf(
            AvatarExpression("Concentrada", brows = 0, nose = 0, mouth = 0),
            AvatarExpression("Sorridente", brows = 3, nose = 1, mouth = 1),
            AvatarExpression("Feliz", brows = 3, nose = 2, mouth = 2),
            AvatarExpression("Rindo", brows = 4, nose = 0, mouth = 3),
            AvatarExpression("Surpresa", brows = 4, nose = 1, mouth = 4),
            AvatarExpression("Tranquila", brows = 2, nose = 4, mouth = 5),
            AvatarExpression("Marota", brows = 5, nose = 3, mouth = 6),
            AvatarExpression("Sem graça", brows = 1, nose = 2, mouth = 7),
            AvatarExpression("Brincalhona", brows = 3, nose = 1, mouth = 8),
            AvatarExpression("Confiante", brows = 0, nose = 3, mouth = 9),
        )

    /** Índice da expressão que o avatar usa, ou -1 quando a combinação é de antes das Expressões. */
    /** Avatar novo sorteado: tom de pele, cabelo, expressão, roupa e acessório. */
    fun random(random: kotlin.random.Random = kotlin.random.Random): AvatarComposition =
        expressions[random.nextInt(expressions.size)].applyTo(
            AvatarComposition(
                clothes = random.nextInt(CLOTHES),
                skin = random.nextInt(SKINS),
                hair = random.nextInt(HAIRS),
                accessory = random.nextInt(ACCESSORIES),
            ),
        )

    /**
     * Avatar novo de outra pessoa, sorteado pelo @: o mesmo @ dá sempre o mesmo avatar, em qualquer aparelho. Substitui
     * os personagens antigos (bichos e retratos), que saíram do app; o avatar montado de cada um fica só no aparelho dela.
     */
    fun forPerson(username: String): AvatarComposition {
        val random = kotlin.random.Random(username.hashCode())
        return random(random).copy(skin = HUMAN_SKINS[random.nextInt(HUMAN_SKINS.size)])
    }

    /** Tons de pele humanos do catálogo (de Pêssego a Ébano, sem Lilás): os de fantasia ficam para quem escolhe. */
    val HUMAN_SKINS: List<Int> = listOf(0, 1, 2, 3, 5, 6, 7, 8, 9, 10)

    fun expressionIndex(composition: AvatarComposition): Int =
        expressions.indexOfFirst { it.brows == composition.brows && it.nose == composition.nose && it.mouth == composition.mouth }
    val accessoryNames = listOf("Sem acessório", "Estrela")

    /** Ordem em que o editor mostra os tons de pele (índices da paleta [skins]). */
    val skinDisplayOrder = listOf(5, 1, 0, 6, 7, 2, 8, 3, 9, 10, 11, 12, 4, 13, 14, 15, 16, 17)

    private fun tone(name: String, hex: Long, vararg ops: SkinOp) = SkinTone(name, hex, ops.toList())

    val skins: List<SkinTone> =
        listOf(
            tone("Pêssego", 0xFFEFAA89),
            tone("Claro", 0xFFF4C9AD, SkinOp.Sepia(.2f), SkinOp.Brightness(1.1f)),
            tone("Caramelo", 0xFFB97958, SkinOp.Sepia(.3f), SkinOp.Saturate(1.15f), SkinOp.Brightness(.8f)),
            tone("Castanho", 0xFF80523B, SkinOp.Sepia(.4f), SkinOp.Saturate(1.1f), SkinOp.Brightness(.6f)),
            tone("Lilás", 0xFFB69AC8, SkinOp.HueRotate(280f), SkinOp.Saturate(.55f)),
            tone("Porcelana", 0xFFF7D8C6, SkinOp.Sepia(.12f), SkinOp.Saturate(.7f), SkinOp.Brightness(1.2f)),
            tone("Dourado", 0xFFD9A16D, SkinOp.Sepia(.4f), SkinOp.Saturate(1.2f), SkinOp.Brightness(.95f)),
            tone("Mel", 0xFFC28A5B, SkinOp.Sepia(.45f), SkinOp.Saturate(1.2f), SkinOp.Brightness(.83f)),
            tone("Canela", 0xFF9D6244, SkinOp.Sepia(.45f), SkinOp.Saturate(1.15f), SkinOp.Brightness(.69f)),
            tone("Cacau", 0xFF60412F, SkinOp.Sepia(.48f), SkinOp.Saturate(1.05f), SkinOp.Brightness(.47f)),
            tone("Ébano", 0xFF403027, SkinOp.Sepia(.5f), SkinOp.Saturate(.9f), SkinOp.Brightness(.34f)),
            tone("Rosado", 0xFFEEA5AE, SkinOp.HueRotate(337f), SkinOp.Saturate(.8f), SkinOp.Brightness(1.05f)),
            tone("Rosa", 0xFFE793CA, SkinOp.HueRotate(305f), SkinOp.Saturate(1.05f), SkinOp.Brightness(1.02f)),
            tone("Lavanda", 0xFFA8A0D4, SkinOp.HueRotate(250f), SkinOp.Saturate(.62f), SkinOp.Brightness(1.05f)),
            tone("Azul", 0xFF85B9CE, SkinOp.HueRotate(180f), SkinOp.Saturate(.65f), SkinOp.Brightness(1.03f)),
            tone("Menta", 0xFF9BBCA1, SkinOp.HueRotate(105f), SkinOp.Saturate(.45f)),
            tone("Oliva", 0xFFA7AD78, SkinOp.HueRotate(65f), SkinOp.Saturate(.4f), SkinOp.Brightness(.85f)),
            tone("Cinza", 0xFFAAA39D, SkinOp.Grayscale(1f), SkinOp.Brightness(.83f)),
        )
}

/** Uma expressão pronta do editor: sobrancelhas, nariz e boca escolhidos juntos. */
data class AvatarExpression(val name: String, val brows: Int, val nose: Int, val mouth: Int) {
    fun applyTo(composition: AvatarComposition): AvatarComposition =
        composition.copy(eyes = AvatarCatalog.DEFAULT_EYES, brows = brows, nose = nose, mouth = mouth)
}
