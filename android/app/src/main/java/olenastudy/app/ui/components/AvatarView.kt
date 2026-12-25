package olenastudy.app.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.domain.profile.AvatarLayer
import olenastudy.app.domain.profile.AvatarLayers
import olenastudy.app.domain.profile.LayerFrame
import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.ExpressionMotion
import olenastudy.app.domain.profile.FacePose
import olenastudy.app.domain.profile.SkinFilter

/**
 * Avatar montado por peças, desenhado em camadas como na prévia aprovada (`previews/avatar-editor`).
 *
 * O tom de pele é um filtro de cor aplicado, depois de sobrepostas, às camadas de pele seguidas (rosto e nariz),
 * ao pescoço e às orelhas, como o `filter` de CSS da prévia. Cabelo, roupa e olhos mantêm as próprias cores.
 * Sem [contentDescription] o desenho é decorativo.
 */
@Composable
fun AvatarView(
    composition: AvatarComposition,
    modifier: Modifier = Modifier,
    framing: AvatarFraming = AvatarFraming.Bust,
    contentDescription: String? = null,
    /** Pisca de vez em quando. As miniaturas do editor ficam paradas, para a grade não virar um pisca-pisca. */
    blinks: Boolean = true,
    /** Encena a expressão em repetição, com sobrancelhas, olhos, boca e cabeça. [actWait] atrasa o começo, em ms. */
    acts: Boolean = LocalAvatarActs.current,
    actWait: Int = 0,
) {
    val context = LocalContext.current
    val plan = remember(composition, framing) { AvatarDrawPlan.load(context, composition, framing) }
    val lid = rememberBlink(blinks)
    val acting = rememberActing(acts, composition.mouth, actWait)
    val ratio = if (framing == AvatarFraming.Bust) AvatarLayers.BUST_WIDTH / AvatarLayers.BUST_HEIGHT else 1f
    val semanticsModifier = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.aspectRatio(ratio).then(semanticsModifier)) {
        drawAvatar(plan, if (blinks) lid.value else 0f, if (acts) ExpressionMotion.pose(composition.mouth, acting.floatValue) else FacePose.Rest)
    }
}

/** Camadas, imagens e filtro de pele de um avatar, prontos para desenhar na tela ou num PNG. */
class AvatarDrawPlan private constructor(
    internal val framing: AvatarFraming,
    internal val base: List<AvatarLayer>,
    internal val head: List<AvatarLayer>,
    internal val images: Map<String, ImageBitmap?>,
    internal val skinMatrix: FloatArray,
) {
    companion object {
        fun load(context: android.content.Context, composition: AvatarComposition, framing: AvatarFraming): AvatarDrawPlan {
            val avatar = composition.normalized()
            val head = AvatarLayers.head(avatar)
            val base = if (framing == AvatarFraming.Bust) AvatarLayers.bustBase(avatar) else emptyList()
            val images = (base + head).associate { it.path to AvatarArt.load(context, it.path) }
            return AvatarDrawPlan(framing, base, head, images, SkinFilter.matrixFor(AvatarCatalog.skins[avatar.skin]))
        }
    }
}

/** O desenho cabe inteiro e centralizado na área, sem distorcer. [lid] vai de 0 (olhos abertos) a 1 (fechados); [pose] é a encenação. */
fun DrawScope.drawAvatar(plan: AvatarDrawPlan, lid: Float = 0f, pose: FacePose = FacePose.Rest) {
    val designWidth = AvatarLayers.BUST_WIDTH
    val designHeight = if (plan.framing == AvatarFraming.Bust) AvatarLayers.BUST_HEIGHT else AvatarLayers.HEAD_SIZE
    val scale = minOf(size.width / designWidth, size.height / designHeight)
    val width = designWidth * scale
    val height = designHeight * scale
    val left = (size.width - width) / 2f
    val top = (size.height - height) / 2f
    // Os cabelos de tela larga passam da caixa: o que sai dela é cortado, como na prévia.
    clipRect(left, top, left + width, top + height) {
        if (plan.framing == AvatarFraming.Bust) {
            drawLayers(plan.base, plan.images, plan.skinMatrix, left, top, width, height)
            val headSize = height * AvatarLayers.BUST_HEAD_FRACTION
            drawHead(plan, left + (width - headSize) / 2f, top, headSize, headSize, lid, pose)
        } else {
            drawHead(plan, left, top, width, height, lid, pose)
        }
    }
}

/** A cabeça inteira balança pelo pescoço; as peças do rosto se mexem dentro dela. */
private fun DrawScope.drawHead(plan: AvatarDrawPlan, left: Float, top: Float, width: Float, height: Float, lid: Float, pose: FacePose) {
    val unit = height / AvatarLayers.HEAD_SIZE
    withTransform({
        translate(pose.dx * unit, pose.dy * unit)
        rotate(pose.tilt, Offset(left + 152f * unit, top + 250f * unit))
    }) { drawLayers(plan.head, plan.images, plan.skinMatrix, left, top, width, height, lid, pose) }
}

/** Desenha as camadas na caixa dada. Camadas de pele seguidas formam um grupo e recebem o filtro juntas. */
private fun DrawScope.drawLayers(
    layers: List<AvatarLayer>,
    images: Map<String, ImageBitmap?>,
    skinMatrix: FloatArray,
    left: Float,
    top: Float,
    boxWidth: Float,
    boxHeight: Float,
    lid: Float = 0f,
    pose: FacePose = FacePose.Rest,
) {
    val unit = boxHeight / AvatarLayers.HEAD_SIZE
    val lidL = maxOf(lid, pose.lidL)
    val lidR = maxOf(lid, pose.lidR)
    val dstOffset = IntOffset(left.toInt(), top.toInt())
    val dstSize = IntSize(boxWidth.toInt().coerceAtLeast(1), boxHeight.toInt().coerceAtLeast(1))
    fun place(frame: LayerFrame): Pair<IntOffset, IntSize> =
        if (frame == LayerFrame.Whole) {
            dstOffset to dstSize
        } else {
            IntOffset((left + frame.left * boxWidth).toInt(), (top + frame.top * boxHeight).toInt()) to
                IntSize((frame.width * boxWidth).toInt().coerceAtLeast(1), (frame.height * boxHeight).toInt().coerceAtLeast(1))
        }
    drawIntoCanvas { canvas ->
        var index = 0
        while (index < layers.size) {
            val layer = layers[index]
            if (!layer.skinTinted) {
                val (offset, size) = place(layer.frame)
                images[layer.path]?.let { image ->
                    when {
                        layer.asset.startsWith("sobrancelhas-") -> {
                            // Cada sobrancelha se mexe sozinha e desce um pouquinho junto com a pálpebra do olho dela.
                            val middle = left + 152f * unit
                            val downL = (pose.browL + AvatarLid.BROW_DIP * lidL) * unit
                            val downR = (pose.browR + AvatarLid.BROW_DIP * lidR) * unit
                            if (downL == downR) withTransform({ translate(0f, downL) }) { drawAvatarImage(image, offset, size) }
                            else {
                                withTransform({ clipRect(left, top, middle, top + boxHeight); translate(0f, downL) }) { drawAvatarImage(image, offset, size) }
                                withTransform({ clipRect(middle, top, left + boxWidth, top + boxHeight); translate(0f, downR) }) { drawAvatarImage(image, offset, size) }
                            }
                        }
                        layer.asset.startsWith("boca-") -> {
                            // A boca abre para baixo, a partir da beira de cima.
                            val pivot = Offset(left + 153f * unit, top + 228f * unit)
                            withTransform({
                                translate(pose.mouthDx * unit, 0f)
                                rotate(pose.mouthTilt, pivot)
                                scale(pose.mouthX, pose.mouthY, pivot)
                            }) { drawAvatarImage(image, offset, size) }
                        }
                        else -> drawAvatarImage(image, offset, size)
                    }
                }
                if ((lidL > 0f || lidR > 0f) && layer.asset.startsWith("olhos-")) images["avatar/rosto-0.webp"]?.let { face -> drawLids(face, skinMatrix, lidL, lidR, dstOffset, dstSize) }
                index += 1
                continue
            }
            val bounds = Rect(left, top, left + boxWidth, top + boxHeight)
            val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(skinMatrix)) }
            canvas.saveLayer(bounds, paint)
            while (index < layers.size && layers[index].skinTinted) {
                images[layers[index].path]?.let { drawAvatarImage(it, dstOffset, dstSize) }
                index += 1
            }
            canvas.restore()
        }
    }
}

private fun DrawScope.drawAvatarImage(image: ImageBitmap, offset: IntOffset, size: IntSize) {
    drawImage(image, dstOffset = offset, dstSize = size, filterQuality = FilterQuality.High)
}

/**
 * Peças do avatar guardadas em `assets/avatar/`. A leitura é feita uma vez por arquivo e fica em memória, então
 * listas com muitos avatares não decodificam a mesma imagem de novo.
 */
internal object AvatarArt {
    // As cerca de 200 peças somam mais de 50 MB decodificadas em RGBA. O cache guarda só o que está em uso, até 24 MB.
    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun load(context: android.content.Context, path: String): ImageBitmap? {
        cache.get(path)?.let { return it }
        val decoded =
            runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap() ?: return null
        cache.put(path, decoded)
        return decoded
    }
}

/**
 * Avatar montado do próprio usuário, escolhido neste aparelho. `null` é o que as telas e testes veem quando ninguém
 * forneceu um: aí elas continuam mostrando a arte de personagem de antes. O app real sempre fornece um valor.
 */
val LocalOwnAvatar = staticCompositionLocalOf<AvatarComposition?> { null }

/** Como salvar o avatar do próprio usuário. Fica só no aparelho: o perfil da conta ainda só guarda os 16 antigos. */
val LocalOwnAvatarSetter = staticCompositionLocalOf<(AvatarComposition) -> Unit> { {} }
