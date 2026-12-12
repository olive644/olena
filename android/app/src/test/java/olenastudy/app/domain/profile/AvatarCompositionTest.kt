package olenastudy.app.domain.profile

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarCompositionTest {
    @Test
    fun `o avatar padrao e valido e igual ao da previa`() {
        val d = AvatarComposition.Default
        assertTrue(d.isValid)
        assertEquals(AvatarComposition(clothes = 0, skin = 0, hair = 0, eyes = 0, brows = 0, nose = 0, mouth = 0, accessory = 1), d)
    }

    @Test
    fun `contagens do catalogo batem com os nomes`() {
        assertEquals(AvatarCatalog.CLOTHES, AvatarCatalog.clothesNames.size)
        assertEquals(AvatarCatalog.SKINS, AvatarCatalog.skins.size)
        assertEquals(AvatarCatalog.HAIRS, AvatarCatalog.hairNames.size)
        assertEquals(AvatarCatalog.EYES, AvatarCatalog.eyesNames.size)
        assertEquals(AvatarCatalog.BROWS, AvatarCatalog.browsNames.size)
        assertEquals(AvatarCatalog.NOSES, AvatarCatalog.noseNames.size)
        assertEquals(AvatarCatalog.MOUTHS, AvatarCatalog.mouthNames.size)
        assertEquals(AvatarCatalog.ACCESSORIES, AvatarCatalog.accessoryNames.size)
        assertEquals("Sem cabelo", AvatarCatalog.hairNames[AvatarCatalog.NO_HAIR])
        assertEquals("Rabo alto", AvatarCatalog.hairNames[AvatarCatalog.HIGH_PONYTAIL])
    }

    @Test
    fun `a ordem de exibicao dos tons usa cada tom uma vez`() {
        assertEquals((0 until AvatarCatalog.SKINS).toSet(), AvatarCatalog.skinDisplayOrder.toSet())
        assertEquals(AvatarCatalog.SKINS, AvatarCatalog.skinDisplayOrder.size)
    }

    @Test
    fun `normalized troca so o campo invalido pelo padrao`() {
        val raw = AvatarComposition(clothes = 99, skin = 3, hair = -1, eyes = 4, brows = 6, nose = 2, mouth = 1, accessory = 7)
        val n = raw.normalized()
        assertEquals(AvatarCatalog.DEFAULT_CLOTHES, n.clothes)
        assertEquals(3, n.skin)
        assertEquals(AvatarCatalog.DEFAULT_HAIR, n.hair)
        assertEquals(4, n.eyes)
        assertEquals(AvatarCatalog.DEFAULT_BROWS, n.brows)
        assertEquals(2, n.nose)
        assertEquals(1, n.mouth)
        assertEquals(AvatarCatalog.DEFAULT_ACCESSORY, n.accessory)
        assertTrue(n.isValid)
        assertFalse(raw.isValid)
    }

    @Test
    fun `encode e decode devolvem o mesmo avatar`() {
        val a = AvatarComposition(clothes = 5, skin = 17, hair = 25, eyes = 15, brows = 5, nose = 4, mouth = 1, accessory = 0)
        assertEquals("av1.r5.p17.c25.o15.s5.n4.b1.a0", a.encode())
        assertEquals(a, AvatarComposition.decode(a.encode()))
        assertEquals(AvatarComposition.Default, AvatarComposition.decode(AvatarComposition.Default.encode()))
    }

    @Test
    fun `decode recusa texto ausente, em outro formato ou fora do catalogo`() {
        assertNull(AvatarComposition.decode(null))
        assertNull(AvatarComposition.decode(""))
        assertNull(AvatarComposition.decode("helena"))
        assertNull(AvatarComposition.decode("av1.r0.p0.c0.o0.s0.n0.b0"))
        assertNull(AvatarComposition.decode("av1.r0.p0.c0.o0.s0.n0.b0.a1.x9"))
        assertNull(AvatarComposition.decode("av1.r26.p0.c0.o0.s0.n0.b0.a1"))
        assertNull(AvatarComposition.decode("av1.r0.p18.c0.o0.s0.n0.b0.a1"))
        assertNull(AvatarComposition.decode("av1.r0.p0.c38.o0.s0.n0.b0.a1"))
        assertNull(AvatarComposition.decode("av1.r0.p0.c0.o0.s0.n0.b12.a1"))
        assertNull(AvatarComposition.decode("av1.r0.p0.c0.o0.s0.n0.b0.a7"))
        assertNull(AvatarComposition.decode("av1.r-1.p0.c0.o0.s0.n0.b0.a1"))
        assertNull(AvatarComposition.decode("AV1.r0.p0.c0.o0.s0.n0.b0.a1"))
        assertNull(AvatarComposition.decode("av1.r0.p0.c0.o0.s0.n0.b0.a1\nextra"))
        assertEquals(AvatarComposition.Default, AvatarComposition.decodeOrDefault("lixo"))
    }

    @Test
    fun `sem cabelo nao desenha camada de cabelo`() {
        val head = AvatarLayers.head(AvatarComposition(hair = AvatarCatalog.NO_HAIR))
        assertTrue(head.none { it.asset.startsWith("cabelo") })
    }

    @Test
    // Os olhos foram padronizados no "De lado": um índice antigo salvo (7) não muda mais o desenho.
    fun `ordem das camadas da cabeca segue a previa`() {
        val normal = AvatarLayers.head(AvatarComposition(hair = 3, nose = 2, eyes = 7, brows = 1, mouth = 1, accessory = 1))
        assertEquals(
            listOf("cabelo-fundo-3", "rosto-0", "nariz-2", "olhos-0", "sobrancelhas-1", "boca-1", "cabelo-3", "acessorio-0"),
            normal.map { it.asset },
        )
        assertEquals(listOf("rosto-0", "nariz-2"), normal.filter { it.skinTinted }.map { it.asset })
    }

    @Test
    fun `rabo alto desenha o cabelo antes das orelhas e dos olhos`() {
        val head = AvatarLayers.head(AvatarComposition(hair = AvatarCatalog.HIGH_PONYTAIL, accessory = 0))
        assertEquals(
            listOf("cabelo-fundo-16", "rosto-0", "nariz-0", "cabelo-16", "orelhas-0", "olhos-0", "sobrancelhas-0", "boca-0"),
            head.map { it.asset },
        )
        assertEquals(listOf("rosto-0", "nariz-0", "orelhas-0"), head.filter { it.skinTinted }.map { it.asset })
    }

    @Test
    fun `acessorio zero nao desenha a estrela`() {
        assertTrue(AvatarLayers.head(AvatarComposition(accessory = 0)).none { it.asset == "acessorio-0" })
        assertTrue(AvatarLayers.head(AvatarComposition(accessory = 1)).any { it.asset == "acessorio-0" })
    }

    @Test
    fun `o busto desenha pescoco com pele e depois a roupa`() {
        val base = AvatarLayers.bustBase(AvatarComposition(clothes = 4))
        assertEquals(listOf("pescoco-4", "roupa-4"), base.map { it.asset })
        assertEquals(listOf(true, false), base.map { it.skinTinted })
    }

    @Test
    fun `todo arquivo de imagem usado por qualquer peca existe nos assets`() {
        val dir = File("src/main/assets/avatar")
        assertTrue("pasta de assets ausente: ${dir.absolutePath}", dir.isDirectory)
        val used = mutableSetOf<AvatarLayer>()
        val base = AvatarComposition.Default
        for (i in 0 until AvatarCatalog.CLOTHES) {
            used += AvatarLayers.bustBase(base.copy(clothes = i))
        }
        for (i in AvatarCatalog.availableClothes) used += AvatarLayers.clothesOption(i)
        for (i in 0 until AvatarCatalog.HAIRS) used += AvatarLayers.head(base.copy(hair = i))
        for (i in 0 until AvatarCatalog.EYES) used += AvatarLayers.head(base.copy(eyes = i))
        for (i in 0 until AvatarCatalog.BROWS) used += AvatarLayers.head(base.copy(brows = i))
        for (i in 0 until AvatarCatalog.NOSES) used += AvatarLayers.head(base.copy(nose = i))
        for (i in 0 until AvatarCatalog.MOUTHS) used += AvatarLayers.head(base.copy(mouth = i))
        for (i in 0 until AvatarCatalog.ACCESSORIES) used += AvatarLayers.head(base.copy(accessory = i))
        val missing = used.filter { !File("src/main/assets/${it.path}").isFile }.map { it.path }.sorted()
        assertTrue("faltam imagens: $missing", missing.isEmpty())
    }

    @Test
    fun `filtro sem operacoes e a identidade`() {
        assertArrayEquals(SkinFilter.Identity, SkinFilter.matrixFor(emptyList()), 1e-6f)
        assertArrayEquals(SkinFilter.Identity, SkinFilter.matrixFor(AvatarCatalog.skins[0]), 1e-6f)
    }

    @Test
    fun `operacoes neutras tambem sao a identidade`() {
        val ops = listOf(SkinOp.Sepia(0f), SkinOp.Saturate(1f), SkinOp.Brightness(1f), SkinOp.HueRotate(0f), SkinOp.Grayscale(0f))
        assertArrayEquals(SkinFilter.Identity, SkinFilter.matrixFor(ops), 1e-5f)
    }

    @Test
    fun `brilho multiplica R G e B e deixa o alfa`() {
        val m = SkinFilter.matrixFor(listOf(SkinOp.Brightness(.5f)))
        assertEquals(.5f, m[0], 1e-6f)
        assertEquals(.5f, m[6], 1e-6f)
        assertEquals(.5f, m[12], 1e-6f)
        assertEquals(1f, m[18], 1e-6f)
        assertEquals(0f, m[4], 1e-6f)
    }

    @Test
    fun `sepia total usa a matriz da especificacao`() {
        val m = SkinFilter.matrixFor(listOf(SkinOp.Sepia(1f)))
        assertArrayEquals(floatArrayOf(.393f, .769f, .189f, 0f, 0f), m.copyOfRange(0, 5), 1e-6f)
        assertArrayEquals(floatArrayOf(.349f, .686f, .168f, 0f, 0f), m.copyOfRange(5, 10), 1e-6f)
        assertArrayEquals(floatArrayOf(.272f, .534f, .131f, 0f, 0f), m.copyOfRange(10, 15), 1e-6f)
    }

    @Test
    fun `cinza total deixa as tres linhas iguais`() {
        val m = SkinFilter.matrixFor(listOf(SkinOp.Grayscale(1f)))
        assertArrayEquals(m.copyOfRange(0, 3), m.copyOfRange(5, 8), 1e-6f)
        assertArrayEquals(m.copyOfRange(0, 3), m.copyOfRange(10, 13), 1e-6f)
    }

    @Test
    fun `a primeira funcao da cadeia roda primeiro`() {
        val white = floatArrayOf(1f, 1f, 1f)
        // Sepia total em branco: (1,351; 1,203; 0,937). Depois sem saturacao: tudo vira a luminancia 1,2154.
        val sepiaThenGray = apply(SkinFilter.matrixFor(listOf(SkinOp.Sepia(1f), SkinOp.Saturate(0f))), white)
        assertEquals(1.2154f, sepiaThenGray[0], 1e-3f)
        assertEquals(1.2154f, sepiaThenGray[1], 1e-3f)
        assertEquals(1.2154f, sepiaThenGray[2], 1e-3f)
        // Sem saturacao primeiro: o branco continua branco (luminancia 1), e so entao vem o sepia.
        val grayThenSepia = apply(SkinFilter.matrixFor(listOf(SkinOp.Saturate(0f), SkinOp.Sepia(1f))), white)
        assertEquals(1.351f, grayThenSepia[0], 1e-3f)
        assertEquals(1.203f, grayThenSepia[1], 1e-3f)
        assertEquals(0.937f, grayThenSepia[2], 1e-3f)
    }

    @Test
    fun `todo tom de pele gera matriz finita de 20 valores com alfa intacto`() {
        for (tone in AvatarCatalog.skins) {
            val m = SkinFilter.matrixFor(tone)
            assertEquals(20, m.size)
            assertTrue(tone.name, m.all { it.isFinite() })
            assertArrayEquals(floatArrayOf(0f, 0f, 0f, 1f, 0f), m.copyOfRange(15, 20), 0f)
            assertEquals(0f, m[3], 0f)
            assertEquals(0f, m[8], 0f)
            assertEquals(0f, m[13], 0f)
        }
    }

    private fun apply(m: FloatArray, rgb: FloatArray): FloatArray =
        floatArrayOf(
            m[0] * rgb[0] + m[1] * rgb[1] + m[2] * rgb[2],
            m[5] * rgb[0] + m[6] * rgb[1] + m[7] * rgb[2],
            m[10] * rgb[0] + m[11] * rgb[1] + m[12] * rgb[2],
        )

    @Test
    fun `expressoes juntam sobrancelhas nariz e boca validos e distintos`() {
        val expressions = AvatarCatalog.expressions
        assertEquals("a primeira expressão é a do avatar padrão", 0, AvatarCatalog.expressionIndex(AvatarComposition.Default))
        assertEquals(expressions.size, expressions.map { Triple(it.brows, it.nose, it.mouth) }.distinct().size)
        assertEquals(expressions.size, expressions.map { it.name }.distinct().size)
        // Toda boca do catálogo aparece em alguma expressão, inclusive as oito novas.
        assertEquals((0 until AvatarCatalog.MOUTHS).toSet(), expressions.map { it.mouth }.toSet())
        expressions.forEachIndexed { index, expression ->
            val applied = expression.applyTo(AvatarComposition(eyes = 9, hair = 4))
            assertTrue(applied.isValid)
            assertEquals(AvatarCatalog.DEFAULT_EYES, applied.eyes)
            assertEquals(4, applied.hair)
            assertEquals(index, AvatarCatalog.expressionIndex(applied))
            assertEquals(applied, AvatarComposition.decode(applied.encode()))
        }
    }

    @Test
    fun `bocas novas sao desenhadas em png e as antigas em webp`() {
        assertEquals("avatar/boca-1.webp", AvatarLayers.head(AvatarComposition(mouth = 1)).first { it.asset == "boca-1" }.path)
        assertEquals("avatar/boca-9.png", AvatarLayers.head(AvatarComposition(mouth = 9)).first { it.asset == "boca-9" }.path)
        assertEquals("avatar/boca-11.png", AvatarLayers.head(AvatarComposition(mouth = 11)).first { it.asset == "boca-11" }.path)
    }

    @Test
    fun `pecas retiradas voltam ao padrao e nao aparecem na selecao nem no sorteio`() {
        for (i in AvatarCatalog.retiredClothes) assertEquals(AvatarCatalog.DEFAULT_CLOTHES, AvatarComposition(clothes = i).normalized().clothes)
        for (i in AvatarCatalog.retiredHair) assertEquals(AvatarCatalog.DEFAULT_HAIR, AvatarComposition(hair = i).normalized().hair)
        for (i in AvatarCatalog.retiredAccessories) assertEquals(AvatarCatalog.DEFAULT_ACCESSORY, AvatarComposition(accessory = i).normalized().accessory)
        assertEquals(setOf(22, 25), AvatarCatalog.retiredClothes)
        assertEquals(setOf(11, 13, 14, 28, 29, 30, 31, 32, 33), AvatarCatalog.retiredHair)
        assertEquals(setOf(6), AvatarCatalog.retiredAccessories)
        // Uma composição salva com peça retirada continua legível, com o padrão no lugar dela.
        assertEquals(AvatarComposition(hair = 0), AvatarComposition.decode(AvatarComposition(hair = 28).encode()))
        assertEquals(AvatarCatalog.availableClothes.toSet(), AvatarCatalog.clothesDisplayOrder.toSet())
        assertEquals(AvatarCatalog.availableHair.toSet(), AvatarCatalog.hairDisplayOrder.toSet())
        assertEquals(AvatarCatalog.clothesDisplayOrder.size, AvatarCatalog.clothesDisplayOrder.distinct().size)
        assertEquals(AvatarCatalog.hairDisplayOrder.size, AvatarCatalog.hairDisplayOrder.distinct().size)
        val random = kotlin.random.Random(7)
        repeat(500) {
            val a = AvatarCatalog.random(random)
            assertTrue(a.clothes !in AvatarCatalog.retiredClothes && a.hair !in AvatarCatalog.retiredHair && a.accessory !in AvatarCatalog.retiredAccessories)
            assertTrue(a.isValid)
        }
    }

    @Test
    fun `avatar de outra pessoa nao muda com as pecas novas e nunca usa peca retirada`() {
        for (name in listOf("helena", "ana", "joao", "maria_silva", "x")) {
            val a = AvatarCatalog.forPerson(name)
            assertEquals(a, AvatarCatalog.forPerson(name))
            assertTrue(a.clothes < 6 && a.hair < 26 && a.accessory < 2)
            assertTrue(a.hair !in AvatarCatalog.retiredHair)
        }
    }

    @Test
    fun `cabelo de tela larga usa posicao propria e passa a franja antes das orelhas e dos olhos`() {
        val head = AvatarLayers.head(AvatarComposition(hair = 36, accessory = 0))
        assertEquals(
            listOf("cabelo-fundo-36", "rosto-0", "nariz-0", "sobrancelhas-0", "cabelo-36", "orelhas-0", "olhos-0", "boca-0"),
            head.map { it.asset },
        )
        assertEquals(listOf("rosto-0", "nariz-0"), head.take(3).filter { it.skinTinted }.map { it.asset })
        assertTrue(head.first { it.asset == "orelhas-0" }.skinTinted)
        assertEquals(LayerFrame.WideHairBack, head.first { it.asset == "cabelo-fundo-36" }.frame)
        assertEquals(LayerFrame.WideHairFront, head.first { it.asset == "cabelo-36" }.frame)
        assertEquals(-32f / 296f, LayerFrame.WideHairFront.left, 1e-6f)
        assertEquals(360f / 296f, LayerFrame.WideHairFront.width, 1e-6f)
        assertEquals(382f / 296f, LayerFrame.WideHairBack.height, 1e-6f)
        // Cabelo original continua ocupando a caixa inteira.
        assertTrue(AvatarLayers.head(AvatarComposition(hair = 3)).all { it.frame == LayerFrame.Whole })
    }

    @Test
    fun `cada acessorio novo usa a propria imagem`() {
        for (i in 1..5) {
            val layer = AvatarLayers.head(AvatarComposition(accessory = i)).last()
            assertEquals("acessorio-${i - 1}", layer.asset)
        }
        // O retirado volta ao padrão (a estrela) e não procura imagem que não existe.
        assertEquals("acessorio-0", AvatarLayers.head(AvatarComposition(accessory = 6)).last().asset)
    }
}
