package olenastudy.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigit

private val NumberColors = GlyphColors(face = Color(0xFF292432), depth = Color(0xFF17131D), fold = Color(0xFF51465D), edge = Color(0xFF211B29))

/** Decodifica a arte da conquista (pode rodar fora da tela principal): miniatura de 256 px ou completa de 512 px. */
internal fun loadAchievementArt(context: android.content.Context, entry: AchievementEntry, full: Boolean): ImageBitmap? =
    try {
        context.assets.open((if (full) "ach-art/" else "ach-art-thumb/") + entry.tab + "/" + entry.art + ".webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    } catch (_: Exception) {
        null
    }

/** Arte da conquista: miniatura de 256 px na galeria ou a completa de 512 px na inspeção. */
@Composable
internal fun rememberAchievementArt(entry: AchievementEntry, full: Boolean): ImageBitmap? {
    val context = LocalContext.current
    return remember(entry.id, full) { loadAchievementArt(context, entry, full) }
}

/**
 * `AchievementArt` do site: a placa de 160 x 160 com o número da meta desenhado em dígitos de papel por cima.
 * Os dígitos têm 14 x 21, na altura do catálogo: a placa é a mesma nas quatro abas, desenhada por
 * scripts/conquistas. [locked] é a conquista ainda não obtida: cinza e opacidade 0,36, como no site. Obtida e
 * rara (ou geral com material) ganha o brilho `achievement-foil`, que só se move com o movimento permitido.
 */
@Composable
internal fun AchievementArtView(entry: AchievementEntry, art: ImageBitmap?, modifier: Modifier = Modifier, locked: Boolean = false, previewArt: ImageBitmap? = null) {
    val rare = !locked && entry.rarity == "rare"
    // Xadrez: o brilho cresce a cada etapa (1 a 4) e só existe na arte obtida; bloqueada não brilha.
    val chessStage = if (!locked && entry.tab == "chess") entry.tier?.toIntOrNull() ?: 0 else 0
    val reduce = LocalReduceMotion.current
    val pulse = if (chessStage >= 2 && !reduce) {
        rememberInfiniteTransition(label = "chess-glow")
            .animateFloat(.82f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "chess-glow-pulse").value
    } else 1f
    val glowScale = if (chessStage > 0) chessStage / 2f * pulse else 1f
    Box(modifier.aspectRatio(1f)) {
        Canvas(Modifier.fillMaxSize()) {
            if (locked) {
                val layer = Paint().apply {
                    alpha = .36f
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                }
                drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), layer)
                drawAchievementPlate(entry, art, previewArt)
                drawContext.canvas.restore()
            } else {
                // Brilho suave do selo raro (`drop-shadow(0 0 5px #facc1555)`): a própria placa em amarelo, um pouco maior.
                if ((rare || chessStage > 0) && art != null) drawGlow(art, glowScale)
                drawAchievementPlate(entry, art, previewArt)
            }
        }
        if (!locked && art != null) {
            val material = if (entry.tab == "general") Foil.material(entry.tier) else null
            if (material != null || entry.rarity == "rare") FoilOverlay(art, material, Modifier.fillMaxSize())
        }
    }
}

private fun DrawScope.drawGlow(art: ImageBitmap, strength: Float = 1f) {
    for ((grow, alpha) in listOf(.10f to .10f * strength, .05f to .16f * strength)) {
        val side = size.width * (1f + grow)
        val offset = (size.width - side) / 2f
        drawImage(
            image = art,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(art.width, art.height),
            dstOffset = IntOffset(offset.toInt(), offset.toInt()),
            dstSize = IntSize(side.toInt(), side.toInt()),
            alpha = alpha.coerceIn(0f, 1f),
            colorFilter = ColorFilter.tint(Color(0xFFFACC15), BlendMode.SrcIn),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/**
 * `achievement-foil`: uma faixa de luz inclinada (115°) que corre pela placa e só aparece onde a placa tem tinta, com
 * mistura "screen". Raro: ciclo de 5 s indo e voltando; geral com material: o período e a força do material. Com
 * "Reduzir movimento" a faixa fica parada no meio, como o CSS sem animação.
 */
@Composable
private fun FoilOverlay(art: ImageBitmap, material: Foil.Material?, modifier: Modifier) {
    val reduce = LocalReduceMotion.current
    val period = material?.periodMs ?: Foil.RARE_PERIOD_MS
    val transition = rememberInfiniteTransition(label = "foil")
    val cycle by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(period, easing = LinearEasing)), label = "foil-cycle")
    val (position, opacity) =
        when {
            reduce -> .5f to (material?.strength ?: .75f)
            material != null -> Foil.materialPhase(cycle, material.strength)
            else -> Foil.rare(cycle)
        }
    val stops: Array<Pair<Float, Color>> =
        if (material != null) {
            arrayOf(.32f to Color.Transparent, .46f to material.sheen, .50f to Color(0x99FFFFFF), .54f to material.sheen, .67f to Color.Transparent)
        } else {
            arrayOf(.25f to Color.Transparent, .36f to Color(0x44FACC15), .45f to Color(0xBBFFFFFF), .50f to Color(0xAA8CDEE4), .55f to Color(0x88D7BAFF), .66f to Color.Transparent)
        }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val boxWidth = w * 3f
        val left = -(boxWidth - w) * position
        // Linha do gradiente a 115° numa caixa de 300 % de largura (`background-size: 300% 100%`).
        val angle = Math.toRadians(115.0)
        val dx = sin(angle).toFloat()
        val dy = -cos(angle).toFloat()
        val half = (abs(boxWidth * dx) + abs(h * dy)) / 2f
        val center = Offset(left + boxWidth / 2f, h / 2f)
        val brush = Brush.linearGradient(
            *stops,
            start = Offset(center.x - dx * half, center.y - dy * half),
            end = Offset(center.x + dx * half, center.y + dy * half),
        )
        val layer = Paint().apply {
            blendMode = BlendMode.Screen
            alpha = opacity
        }
        drawContext.canvas.saveLayer(Rect(0f, 0f, w, h), layer)
        drawRect(brush, topLeft = Offset(left, 0f), size = Size(boxWidth, h))
        // Só onde a placa tem tinta: a máscara é a própria arte.
        drawImage(
            image = art,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(art.width, art.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w.toInt(), h.toInt()),
            blendMode = BlendMode.DstIn,
            filterQuality = FilterQuality.Medium,
        )
        drawContext.canvas.restore()
    }
}

/** A placa de 160 x 160 e o número no tamanho do [DrawScope]; usada pelo [AchievementArtView] e pelo PNG de compartilhar. */
internal fun DrawScope.drawAchievementPlate(entry: AchievementEntry, art: ImageBitmap?, previewArt: ImageBitmap? = null) {
    val unit = size.width / 160f
    // AchievementArt web mantém a miniatura sob a imagem completa (data-achievement-preview).
    // Preserva transparência/contornos originais, sem inventar uma sombra branca.
    if (previewArt != null) {
        val side = minOf(size.width, size.height)
        drawImage(image = previewArt, srcOffset = IntOffset.Zero,
            srcSize = IntSize(previewArt.width, previewArt.height),
            dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
            dstSize = IntSize(side.toInt(), side.toInt()), filterQuality = FilterQuality.High)
    }
    if (art != null) {
        // Cabe inteira e centrada (preserveAspectRatio meet); as placas são quadradas.
        val side = minOf(size.width, size.height)
        drawImage(
            image = art,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(art.width, art.height),
            dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
            dstSize = IntSize(side.toInt(), side.toInt()),
            filterQuality = FilterQuality.High,
        )
    }
    val digits = entry.target.toString()
    // O dígito de 66 x 98 encaixa pela largura.
    val width = 14f
    val height = width * 98f / 66f
    digits.forEachIndexed { index, digit ->
        val x = 80f - digits.length * width / 2f + index * width
        drawPaperDigit(digit, x * unit, entry.numberY * unit, height * unit, NumberColors)
    }
}
