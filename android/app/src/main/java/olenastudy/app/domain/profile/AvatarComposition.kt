package olenastudy.app.domain.profile

/**
 * Avatar montado por peças, como na prévia aprovada em `previews/avatar-editor/editor.js`.
 *
 * Cada campo é o índice da peça no catálogo. `skin` segue a ordem da paleta em [AvatarCatalog.skins]
 * (não a ordem em que o editor as mostra). Valores fora do catálogo nunca chegam à tela: [normalized]
 * troca cada um pelo padrão, como `normalize` da prévia.
 */
data class AvatarComposition(
    val clothes: Int = AvatarCatalog.DEFAULT_CLOTHES,
    val skin: Int = AvatarCatalog.DEFAULT_SKIN,
    val hair: Int = AvatarCatalog.DEFAULT_HAIR,
    val eyes: Int = AvatarCatalog.DEFAULT_EYES,
    val brows: Int = AvatarCatalog.DEFAULT_BROWS,
    val nose: Int = AvatarCatalog.DEFAULT_NOSE,
    val mouth: Int = AvatarCatalog.DEFAULT_MOUTH,
    val accessory: Int = AvatarCatalog.DEFAULT_ACCESSORY,
) {
    /** Todos os índices dentro do catálogo. */
    val isValid: Boolean
        get() =
            clothes in 0 until AvatarCatalog.CLOTHES &&
                skin in 0 until AvatarCatalog.SKINS &&
                hair in 0 until AvatarCatalog.HAIRS &&
                eyes in 0 until AvatarCatalog.EYES &&
                brows in 0 until AvatarCatalog.BROWS &&
                nose in 0 until AvatarCatalog.NOSES &&
                mouth in 0 until AvatarCatalog.MOUTHS &&
                accessory in 0 until AvatarCatalog.ACCESSORIES

    /** Cabelo que desenha camadas. O índice [AvatarCatalog.NO_HAIR] é "sem cabelo" e não tem imagem. */
    val hasHair: Boolean get() = hair != AvatarCatalog.NO_HAIR && hair in 0 until AvatarCatalog.HAIRS && hair !in AvatarCatalog.retiredHair

    /** Cada índice fora do catálogo, ou de uma peça retirada, volta ao valor padrão daquele campo. */
    fun normalized(): AvatarComposition =
        AvatarComposition(
            clothes = clothes.orDefault(AvatarCatalog.CLOTHES, AvatarCatalog.DEFAULT_CLOTHES, AvatarCatalog.retiredClothes),
            skin = skin.orDefault(AvatarCatalog.SKINS, AvatarCatalog.DEFAULT_SKIN),
            hair = hair.orDefault(AvatarCatalog.HAIRS, AvatarCatalog.DEFAULT_HAIR, AvatarCatalog.retiredHair),
            eyes = eyes.orDefault(AvatarCatalog.EYES, AvatarCatalog.DEFAULT_EYES),
            brows = brows.orDefault(AvatarCatalog.BROWS, AvatarCatalog.DEFAULT_BROWS),
            nose = nose.orDefault(AvatarCatalog.NOSES, AvatarCatalog.DEFAULT_NOSE),
            mouth = mouth.orDefault(AvatarCatalog.MOUTHS, AvatarCatalog.DEFAULT_MOUTH),
            accessory = accessory.orDefault(AvatarCatalog.ACCESSORIES, AvatarCatalog.DEFAULT_ACCESSORY, AvatarCatalog.retiredAccessories),
        )

    /**
     * Texto curto e estável para guardar o avatar, por exemplo `av1.r0.p0.c0.o0.s0.n0.b0.a1`.
     * Só tem letras, dígitos e pontos, e é lido por [decode].
     */
    fun encode(): String {
        val v = normalized()
        return "$PREFIX.r${v.clothes}.p${v.skin}.c${v.hair}.o${v.eyes}.s${v.brows}.n${v.nose}.b${v.mouth}.a${v.accessory}"
    }

    companion object {
        private const val PREFIX = "av1"
        private val FORMAT = Regex("""^av1\.r(\d{1,3})\.p(\d{1,3})\.c(\d{1,3})\.o(\d{1,3})\.s(\d{1,3})\.n(\d{1,3})\.b(\d{1,3})\.a(\d{1,3})$""")

        /** Avatar padrão de quem ainda não montou o seu. */
        val Default = AvatarComposition()

        /**
         * Lê o texto de [encode]. Texto ausente, em outro formato ou com qualquer índice fora do catálogo
         * devolve `null`, para quem chama decidir (normalmente cair em [Default]) sem aceitar valor inválido.
         */
        fun decode(raw: String?): AvatarComposition? {
            val match = raw?.let { FORMAT.matchEntire(it) } ?: return null
            val v = match.groupValues.drop(1).map { it.toInt() }
            return AvatarComposition(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7]).takeIf { it.isValid }
        }

        /** Como [decode], mas nunca falha: o que não valer vira o avatar padrão. */
        fun decodeOrDefault(raw: String?): AvatarComposition = decode(raw) ?: Default
    }
}

private fun Int.orDefault(count: Int, default: Int, retired: Set<Int> = emptySet()): Int =
    if (this in 0 until count && this !in retired) this else default
