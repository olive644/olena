package olenastudy.app.domain.profile

import kotlin.math.cos
import kotlin.math.sin

/**
 * Matriz de cor 4 por 5 (20 valores, linha a linha, como `android.graphics.ColorMatrix`) equivalente à cadeia de
 * funções `filter` de CSS usada na prévia. As fórmulas são as da especificação Filter Effects: cada função é uma
 * matriz 3 por 3 sobre R, G e B (o alfa não muda) e a cadeia aplica a primeira função primeiro.
 */
object SkinFilter {
    val Identity: FloatArray = matrix(listOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f))

    /** Cadeia inteira de um tom de pele. Sem operações devolve a identidade. */
    fun matrixFor(ops: List<SkinOp>): FloatArray {
        var rgb = IDENTITY_3
        for (op in ops) rgb = multiply(rgb, rgbOf(op))
        return matrix(rgb)
    }

    fun matrixFor(tone: SkinTone): FloatArray = matrixFor(tone.ops)

    private val IDENTITY_3 = listOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    private fun rgbOf(op: SkinOp): List<Float> =
        when (op) {
            is SkinOp.Sepia -> {
                val k = 1f - op.amount.coerceIn(0f, 1f)
                listOf(
                    0.393f + 0.607f * k, 0.769f - 0.769f * k, 0.189f - 0.189f * k,
                    0.349f - 0.349f * k, 0.686f + 0.314f * k, 0.168f - 0.168f * k,
                    0.272f - 0.272f * k, 0.534f - 0.534f * k, 0.131f + 0.869f * k,
                )
            }
            is SkinOp.Saturate -> {
                val s = op.amount.coerceAtLeast(0f)
                listOf(
                    0.213f + 0.787f * s, 0.715f - 0.715f * s, 0.072f - 0.072f * s,
                    0.213f - 0.213f * s, 0.715f + 0.285f * s, 0.072f - 0.072f * s,
                    0.213f - 0.213f * s, 0.715f - 0.715f * s, 0.072f + 0.928f * s,
                )
            }
            is SkinOp.Brightness -> {
                val b = op.amount.coerceAtLeast(0f)
                listOf(b, 0f, 0f, 0f, b, 0f, 0f, 0f, b)
            }
            is SkinOp.HueRotate -> {
                val rad = Math.toRadians(op.degrees.toDouble())
                val c = cos(rad).toFloat()
                val s = sin(rad).toFloat()
                listOf(
                    0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f,
                    0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f,
                    0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f,
                )
            }
            is SkinOp.Grayscale -> {
                val k = 1f - op.amount.coerceIn(0f, 1f)
                listOf(
                    0.2126f + 0.7874f * k, 0.7152f - 0.7152f * k, 0.0722f - 0.0722f * k,
                    0.2126f - 0.2126f * k, 0.7152f + 0.2848f * k, 0.0722f - 0.0722f * k,
                    0.2126f - 0.2126f * k, 0.7152f - 0.7152f * k, 0.0722f + 0.9278f * k,
                )
            }
        }

    /** `next` vezes `current`: `next` roda depois, então fica à esquerda. */
    private fun multiply(current: List<Float>, next: List<Float>): List<Float> =
        List(9) { index ->
            val row = index / 3
            val col = index % 3
            (0 until 3).sumOf { k -> (next[row * 3 + k] * current[k * 3 + col]).toDouble() }.toFloat()
        }

    private fun matrix(rgb: List<Float>): FloatArray =
        floatArrayOf(
            rgb[0], rgb[1], rgb[2], 0f, 0f,
            rgb[3], rgb[4], rgb[5], 0f, 0f,
            rgb[6], rgb[7], rgb[8], 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
}

/**
 * Posição de uma camada em frações da caixa do avatar. A caixa inteira é `(0, 0, 1, 1)`; os cabelos de tela larga
 * saem 32 de 296 para cada lado e o fundo deles chega a 382 de 296 de altura, como em `img` da prévia.
 */
data class LayerFrame(val left: Float, val top: Float, val width: Float, val height: Float) {
    companion object {
        val Whole = LayerFrame(0f, 0f, 1f, 1f)
        private const val WIDE_OFFSET = 32f / 296f
        private const val WIDE_WIDTH = 360f / 296f

        /** Cabelo da frente (360 por 296) e do fundo (360 por 382) dos cabelos de tela larga. */
        val WideHairFront = LayerFrame(-WIDE_OFFSET, 0f, WIDE_WIDTH, 1f)
        val WideHairBack = LayerFrame(-WIDE_OFFSET, 0f, WIDE_WIDTH, 382f / 296f)
    }
}

/** Uma imagem do avatar: nome do arquivo em `assets/avatar/`, se leva o filtro do tom de pele, o formato e a posição. */
data class AvatarLayer(
    val asset: String,
    val skinTinted: Boolean = false,
    val format: String = "webp",
    val frame: LayerFrame = LayerFrame.Whole,
) {
    val path: String get() = "avatar/$asset.$format"
}

/** Quanto do avatar é desenhado. */
enum class AvatarFraming {
    /** Só a cabeça, em tela quadrada de 296 por 296. */
    Head,

    /** Cabeça, pescoço e roupa, em tela de 296 por 382. */
    Bust,
}

/**
 * Ordem das camadas, igual a `art` e `artHead` da prévia. Camadas seguidas com [AvatarLayer.skinTinted] formam
 * um grupo que recebe o filtro de pele junto, depois de sobrepostas (rosto e nariz), como `.skin-layer` na prévia.
 */
object AvatarLayers {
    const val HEAD_SIZE = 296f
    const val BUST_WIDTH = 296f
    const val BUST_HEIGHT = 382f

    /**
     * Altura da cabeça dentro do busto, em fração da altura do busto: 296 de 382, o `.bust-head` do layout de
     * celular (`.app`) da prévia. A cabeça fica em tamanho natural e ocupa a largura toda do busto.
     */
    const val BUST_HEAD_FRACTION = HEAD_SIZE / BUST_HEIGHT

    fun head(composition: AvatarComposition): List<AvatarLayer> {
        val a = composition.normalized()
        val layers = mutableListOf<AvatarLayer>()
        val wide = a.hasHair && a.hair >= AvatarCatalog.WIDE_HAIR_FROM
        val frontHair = AvatarLayer("cabelo-${a.hair}", frame = if (wide) LayerFrame.WideHairFront else LayerFrame.Whole)
        if (a.hasHair) layers += AvatarLayer("cabelo-fundo-${a.hair}", frame = if (wide) LayerFrame.WideHairBack else LayerFrame.Whole)
        layers += AvatarLayer("rosto-0", skinTinted = true)
        layers += AvatarLayer("nariz-${a.nose}", skinTinted = true)
        // Nos cabelos de tela larga as sobrancelhas ficam atrás da franja, que passa antes das orelhas e dos olhos.
        if (wide) layers += AvatarLayer("sobrancelhas-${a.brows}")
        if (a.hasHair && (a.hair == AvatarCatalog.HIGH_PONYTAIL || wide)) {
            layers += frontHair
            layers += AvatarLayer("orelhas-0", skinTinted = true)
        }
        // Os olhos ficaram padronizados no olhar "De lado"; o índice salvo de antes é ignorado no desenho.
        layers += AvatarLayer("olhos-${AvatarCatalog.DEFAULT_EYES}")
        if (!wide) layers += AvatarLayer("sobrancelhas-${a.brows}")
        layers += AvatarLayer("boca-${a.mouth}", format = if (a.mouth >= AvatarCatalog.FIRST_PNG_MOUTH) "png" else "webp")
        if (a.hasHair && a.hair != AvatarCatalog.HIGH_PONYTAIL && !wide) layers += frontHair
        // O acessório 1 é a estrela (acessorio-0); cada acessório novo tem a própria imagem, uma a menos que o índice.
        if (a.accessory != 0) layers += AvatarLayer("acessorio-${a.accessory - 1}")
        return layers
    }

    /** Pescoço (com pele) e roupa, desenhados antes da cabeça no busto. Cada roupa tem o pescoço que encaixa na sua gola. */
    fun bustBase(composition: AvatarComposition): List<AvatarLayer> {
        val clothes = composition.normalized().clothes
        return listOf(AvatarLayer("pescoco-$clothes", skinTinted = true), AvatarLayer("roupa-$clothes"))
    }

    /** Miniatura de uma roupa no editor (`roupa-opcao-N`). */
    fun clothesOption(index: Int): AvatarLayer = AvatarLayer("roupa-opcao-$index")
}
