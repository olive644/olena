package olenastudy.app.ui.math

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.domain.math.PlaceMotion
import olenastudy.app.ui.LocalReduceMotion

/**
 * MathPlaceScene (math-place-scene.tsx): a arte parada do lugar e, com `animate`, o canvas das partes
 * móveis por cima. A imagem só fica transparente depois que o canvas tem as camadas prontas; com
 * "Reduzir movimento" nada é animado e vale a arte parada.
 */
@Composable
internal fun MathPlaceScene(
    course: String,
    active: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
) {
    val reduce = LocalReduceMotion.current
    val context = LocalContext.current
    var sprites by remember(course) { mutableStateOf(PlaceSpriteCache.peek(course)) }
    if (animate && !reduce) {
        LaunchedEffect(course) {
            // afterIdle da web: a carga não disputa tempo com a primeira transição.
            if (sprites == null) {
                delay(250)
                sprites = PlaceSpriteCache.load(context, course)
            }
        }
    }
    val ready = animate && !reduce && sprites != null
    Box(modifier) {
        Image(
            painterResource(placeArt(course)),
            null,
            imageModifier.fillMaxSize().alpha(if (ready) 0f else 1f),
            contentScale = ContentScale.Fit,
        )
        if (ready) AnimatedPlaceCanvas(sprites!!, active)
    }
}

/**
 * `AnimatedIsland` do carrossel de Praticar: anima a ilha inteira sobre a própria arte (camadas exportadas em
 * `math/places/<chave>`). [onReady] avisa quando o primeiro quadro existe (a imagem parada fica transparente) e
 * [onShift] devolve, em pixels da arte (800), quanto o ponto [anchor] (0 a 1) anda neste quadro. Com
 * "Reduzir movimento" nada é carregado nem desenhado.
 */
@Composable
internal fun AnimatedPracticeIsland(
    key: String,
    active: Boolean,
    anchor: Pair<Double, Double>,
    modifier: Modifier = Modifier,
    onReady: (Boolean) -> Unit = {},
    onShift: (dx: Double, dy: Double) -> Unit = { _, _ -> },
) {
    val reduce = LocalReduceMotion.current
    val context = LocalContext.current
    var sprites by remember(key) { mutableStateOf(PlaceSpriteCache.peek(key)) }
    if (!reduce) {
        LaunchedEffect(key) {
            if (sprites == null) {
                delay(250)
                sprites = PlaceSpriteCache.load(context, key)
            }
        }
    }
    val loaded = sprites
    val shown = !reduce && loaded != null
    val ready by rememberUpdatedState(onReady)
    DisposableEffect(shown) {
        ready(shown)
        onDispose { ready(false) }
    }
    if (shown) Box(modifier) { AnimatedPlaceCanvas(loaded!!, active, anchor, onShift) }
}

/** AnimatedIsland: canvas de 110% da arte (margem de 5% para o brilho), um quadro por frame enquanto ativo. */
@Composable
private fun AnimatedPlaceCanvas(
    sprites: PlaceSprites,
    active: Boolean,
    anchor: Pair<Double, Double>? = null,
    onShift: ((dx: Double, dy: Double) -> Unit)? = null,
) {
    val activeNow by rememberUpdatedState(active)
    val shiftNow by rememberUpdatedState(onShift)
    DisposableEffect(sprites) { onDispose { shiftNow?.invoke(0.0, 0.0) } }
    var seconds by remember { mutableDoubleStateOf(System.nanoTime() / 1e9) }
    var envelope by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(sprites) {
        var last = System.nanoTime()
        while (true) {
            if (!activeNow && envelope == 0.0) {
                // Parada: a arte fica no quadro de envelope zero até a ilha voltar a ficar ativa.
                snapshotFlow { activeNow }.first { it }
                last = System.nanoTime()
            }
            withFrameNanos { now ->
                val delta = min(0.1, (now - last) / 1e9)
                last = now
                envelope = PlaceMotion.stepEnvelope(envelope, activeNow, delta)
                seconds = now / 1e9
                // Só a ilha inteira balança: o avatar que pousa nela acompanha (groupDelta da web).
                if (sprites.group && anchor != null) {
                    val eased = envelope * envelope * (3 - 2 * envelope)
                    val (dx, dy) = PlaceMotion.groupDelta(seconds, eased, sprites.size.toDouble(), anchor.first * sprites.size, anchor.second * sprites.size)
                    shiftNow?.invoke(dx, dy)
                }
            }
        }
    }
    Box(
        Modifier
            .layout { measurable, constraints ->
                val side = (constraints.maxWidth * 1.1f).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(side, side))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(-(side - constraints.maxWidth) / 2, -(side - constraints.maxHeight) / 2)
                }
            }
            // "lighter" e "screen" do canvas misturam só dentro dele, nunca com o fundo da tela.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                val e = envelope
                val eased = e * e * (3 - 2 * e)
                drawIntoCanvas { PlaceRenderer.draw(it.nativeCanvas, sprites, seconds, eased, size.width / sprites.logicalSize) }
            },
    )
}

// ---------------------------------------------------------------------------------------------
// Camadas (exportadas por scripts/android/export-place-sprites.mjs a partir do buildIslandSprites)

internal class PlacePart(
    val bitmap: Bitmap,
    val x: Int,
    val y: Int,
    val pivotX: Double,
    val pivotY: Double,
    val glow: Boolean,
    val area: Int,
    val motion: PlaceMotion.Motion,
)

internal class PlacePieceSprite(val bitmap: Bitmap, val x: Int, val y: Int, val piece: PlaceMotion.Piece)

internal class PlaceSprites(
    val size: Int,
    val padding: Int,
    val logicalSize: Int,
    val glowPadding: Int,
    val group: Boolean,
    val main: Bitmap,
    val gold: Bitmap,
    val glow: Bitmap,
    val outline: Bitmap?,
    val water: Bitmap?,
    val waterBox: IntArray?,
    val parts: List<PlacePart>,
    val pieces: List<PlacePieceSprite>,
    val sparks: List<PlaceMotion.Spark>,
    val motes: List<PlaceMotion.Mote>,
) {
    val shimmer: Bitmap? = waterBox?.let { Bitmap.createBitmap(it[2], it[3], Bitmap.Config.ARGB_8888) }
}

/** Até três lugares em memória: o atual e os vizinhos do carrossel. */
internal object PlaceSpriteCache {
    private val cache = object : LinkedHashMap<String, PlaceSprites>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PlaceSprites>?) = size > 3
    }
    private val lock = Mutex()

    fun peek(course: String): PlaceSprites? = synchronized(cache) { cache[course] }

    suspend fun load(context: Context, course: String): PlaceSprites? = lock.withLock {
        peek(course) ?: withContext(Dispatchers.IO) { runCatching { read(context.applicationContext, course) }.getOrNull() }
            ?.also { synchronized(cache) { cache[course] = it } }
    }

    private fun read(context: Context, course: String): PlaceSprites {
        val dir = "math/places/$course"
        fun bitmap(name: String): Bitmap = context.assets.open("$dir/$name.png").use { BitmapFactory.decodeStream(it) }
        fun exists(name: String) = context.assets.list(dir)?.contains("$name.png") == true
        val model = Json.parseToJsonElement(context.assets.open("$dir/model.json").bufferedReader().use { it.readText() }).jsonObject
        fun box(e: JsonElement) = e.jsonArray.map { it.jsonPrimitive.int }.toIntArray()
        val parts = model["parts"]!!.jsonArray.mapIndexed { index, e ->
            val o = e.jsonObject
            val b = box(o["box"]!!)
            val pivot = o["pivot"]!!.jsonArray.map { it.jsonPrimitive.double }
            PlacePart(bitmap("part-$index"), b[0], b[1], pivot[0], pivot[1], o["glow"]!!.jsonPrimitive.boolean, o["area"]!!.jsonPrimitive.int, motion(o["motion"]!!.jsonObject))
        }
        val pieces = model["pieces"]!!.jsonArray.mapIndexed { index, e ->
            val o = e.jsonObject
            val b = box(o["box"]!!)
            fun d(k: String) = o[k]!!.jsonPrimitive.double
            PlacePieceSprite(bitmap("piece-$index"), b[0], b[1], PlaceMotion.Piece(d("period"), d("phase"), d("offsetX"), d("amplitudeX"), d("offsetY"), d("amplitudeY"), d("scale")))
        }
        val sparks = model["sparks"]!!.jsonArray.map {
            val o = it.jsonObject
            fun d(k: String) = o[k]!!.jsonPrimitive.double
            PlaceMotion.Spark(d("x"), d("y"), d("radius"), d("phase"), d("period"), o["part"]!!.jsonPrimitive.int)
        }
        val motes = model["motes"]!!.jsonArray.map {
            val o = it.jsonObject
            fun d(k: String) = o[k]!!.jsonPrimitive.double
            PlaceMotion.Mote(d("x"), d("y"), d("size"), d("phase"), d("sway"), d("rise"))
        }
        val water = model["water"]?.takeIf { it is JsonArray }?.let(::box)
        return PlaceSprites(
            size = model["size"]!!.jsonPrimitive.int,
            padding = model["padding"]!!.jsonPrimitive.int,
            logicalSize = model["logicalSize"]!!.jsonPrimitive.int,
            glowPadding = model["glowPadding"]!!.jsonPrimitive.int,
            group = model["group"]!!.jsonPrimitive.boolean,
            main = bitmap("main"),
            gold = bitmap("gold"),
            glow = bitmap("glow"),
            // Máscaras em ARGB: um ALPHA_8 em DST_IN só age onde há cobertura e deixaria o reflexo quadrado fora da silhueta.
            outline = if (exists("outline")) bitmap("outline") else null,
            water = if (water != null) bitmap("water") else null,
            waterBox = water,
            parts = parts,
            pieces = pieces,
            sparks = sparks,
            motes = motes,
        )
    }

    internal fun motion(o: JsonObject): PlaceMotion.Motion {
        fun wave(key: String) = (o[key] as? JsonObject)?.let { w ->
            PlaceMotion.Wave(
                amp = w["amp"]!!.jsonPrimitive.double,
                oneSided = (w["oneSided"] as? JsonPrimitive)?.booleanOrNull ?: false,
                shift = (w["shift"] as? JsonPrimitive)?.doubleOrNull ?: 0.0,
            )
        }
        return PlaceMotion.Motion(o["period"]!!.jsonPrimitive.double, o["phase"]!!.jsonPrimitive.double, wave("dx"), wave("dy"), wave("rot"), wave("scaleX"), wave("scaleY"))
    }
}

// ---------------------------------------------------------------------------------------------
// drawIsland (island-sprites.ts), quadro a quadro.

internal object PlaceRenderer {
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val lighter = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val screen = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
    private val destinationIn = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val clear = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val gradient = Paint()
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD); color = 0xFFFFFBE6.toInt() }
    private val mote = Paint(Paint.ANTI_ALIAS_FLAG)
    private val waterLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private var sweep: Bitmap? = null

    private fun alpha(value: Double) = (value.coerceIn(0.0, 1.0) * 255).roundToInt()
    private fun degrees(radians: Double) = Math.toDegrees(radians).toFloat()

    fun draw(g: Canvas, s: PlaceSprites, t: Double, k: Double, deviceScale: Float) {
        val unit = (s.size / 800.0).toFloat()
        val pad = s.padding.toFloat()
        g.save()
        g.scale(deviceScale, deviceScale)
        val pose = if (s.group) PlaceMotion.groupPose(t, k) else PlaceMotion.GroupPose(0.0, 0.0, 1.0)
        val px = pad + s.size * 0.5f
        val py = pad + s.size * 0.875f
        g.save()
        g.translate(px, py + pose.bob.toFloat() * unit)
        if (pose.rotation != 0.0) g.rotate(degrees(pose.rotation))
        if (pose.scale != 1.0) g.scale(pose.scale.toFloat(), pose.scale.toFloat())
        g.translate(-px, -py)

        // Peças soltas, atrás da ilha.
        for (piece in s.pieces) {
            val (dx, dy) = PlaceMotion.pieceOffset(piece.piece, t, k)
            g.drawBitmap(piece.bitmap, pad + piece.x + dx.toFloat(), pad + piece.y + dy.toFloat(), bitmapPaint)
        }
        g.drawBitmap(s.main, pad, pad, bitmapPaint)
        if (s.water != null && s.shimmer != null && k > 0.001) drawWater(g, s, t, k)
        for (part in s.parts) {
            if (part.area == 0) continue
            val p = PlaceMotion.partPose(part.motion, t, k)
            g.save()
            g.translate(pad + part.pivotX.toFloat() + p.dx.toFloat() * unit, pad + part.pivotY.toFloat() + p.dy.toFloat() * unit)
            if (p.rot != 0.0) g.rotate(degrees(p.rot))
            if (p.sx != 1.0 || p.sy != 1.0) g.scale(p.sx.toFloat(), p.sy.toFloat())
            g.translate(-part.pivotX.toFloat(), -part.pivotY.toFloat())
            g.drawBitmap(part.bitmap, part.x.toFloat(), part.y.toFloat(), bitmapPaint)
            if (part.glow && k > 0.001) {
                lighter.alpha = alpha((0.04 + 0.2 * PlaceMotion.glowPulse(t - part.motion.phase * part.motion.period)) * k)
                g.drawBitmap(part.bitmap, part.x.toFloat(), part.y.toFloat(), lighter)
            }
            g.restore()
        }

        if (k > 0.001) {
            val pulse = PlaceMotion.glowPulse(t)
            lighter.alpha = alpha((0.1 + 0.24 * pulse) * k)
            g.drawBitmap(s.glow, pad - s.glowPadding, pad - s.glowPadding, lighter)
            lighter.alpha = alpha((0.04 + 0.12 * pulse) * k)
            g.drawBitmap(s.gold, pad, pad, lighter)

            PlaceMotion.sweepProgress(t)?.let { progress -> drawSweep(g, s, progress, k, unit) }
            for (spark in s.sparks) {
                val e = PlaceMotion.sparkIntensity(spark, t)
                // A faísca de uma parte móvel anda junto com ela.
                val carrier = s.parts.getOrNull(spark.part)?.takeIf { spark.part >= 0 && it.area > 0 }
                var sx = spark.x
                var sy = spark.y
                if (carrier != null) {
                    val p = PlaceMotion.partPose(carrier.motion, t, k)
                    val moved = PlaceMotion.movePoint(p.copy(dx = p.dx * unit, dy = p.dy * unit), carrier.pivotX, carrier.pivotY, spark.x, spark.y)
                    sx = moved.first
                    sy = moved.second
                }
                drawSparkle(g, pad + sx.toFloat(), pad + sy.toFloat(), (spark.radius * unit * (0.6 + 0.6 * e)).toFloat(), 0.35f * e.toFloat(), e * k)
            }
            for (m in s.motes) {
                val state = PlaceMotion.moteState(m, t)
                drawMote(g, pad + state.x.toFloat(), pad + state.y.toFloat(), m.size.toFloat(), state.alpha * k)
            }
        }
        g.restore()
        g.restore()
    }

    /** Reflexo de luz: faixa em gradiente recortada pela arte parada, misturada em "screen". */
    private fun drawSweep(g: Canvas, s: PlaceSprites, progress: Double, k: Double, unit: Float) {
        val layer = sweep?.takeIf { it.width == s.size && it.height == s.size }
            ?: Bitmap.createBitmap(s.size, s.size, Bitmap.Config.ARGB_8888).also { sweep = it }
        val c = Canvas(layer)
        c.drawPaint(clear)
        val along = ((-260 + progress * 1320) * unit).toFloat()
        val half = 120 * unit
        val slope = 55 * unit
        gradient.shader = LinearGradient(
            along - half, along - half + slope, along + half, along + half - slope,
            intArrayOf(0x00FFFFFF, android.graphics.Color.argb(alpha(0.62), 255, 250, 235), 0x00FFFFFF),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, s.size.toFloat(), s.size.toFloat(), gradient)
        c.drawBitmap(s.outline ?: s.main, 0f, 0f, destinationIn)
        screen.alpha = alpha(sin(PI * progress) * k)
        g.drawBitmap(layer, s.padding.toFloat(), s.padding.toFloat(), screen)
    }

    /** Dois jogos de riscos pontilhados em sentidos opostos, cortados pela máscara da água. */
    private fun drawWater(g: Canvas, s: PlaceSprites, t: Double, k: Double) {
        val water = s.water ?: return
        val shimmer = s.shimmer ?: return
        val box = s.waterBox ?: return
        val unit = (s.size / 800.0).toFloat()
        val progress = (((t % PlaceMotion.CYCLE_SECONDS) + PlaceMotion.CYCLE_SECONDS) % PlaceMotion.CYCLE_SECONDS / PlaceMotion.CYCLE_SECONDS).toFloat()
        val gap = 34 * unit
        val dash = floatArrayOf(16 * unit, 20 * unit)
        val c = Canvas(shimmer)
        c.drawPaint(clear)
        waterLine.strokeWidth = 3.2f * unit
        val w = box[2].toFloat()
        val h = box[3].toFloat()
        fun lines(direction: Int, drift: Int, opacity: Double) {
            waterLine.color = android.graphics.Color.argb(alpha(opacity), 196, 232, 255)
            waterLine.pathEffect = DashPathEffect(dash, direction * progress * (dash[0] + dash[1]))
            val reach = w * 0.5f + gap
            var line = -reach - gap
            while (line < h + gap) {
                val y0 = line + drift * progress * gap
                path.reset()
                path.moveTo(-20f, y0 - 10)
                path.lineTo(w + 20, y0 + (w + 40) * 0.5f - 10)
                c.drawPath(path, waterLine)
                line += gap
            }
        }
        lines(1, 1, 0.55)
        lines(-1, -1, 0.3)
        c.drawBitmap(water, 0f, 0f, destinationIn)
        screen.alpha = alpha(0.5 * k)
        g.drawBitmap(shimmer, s.padding + box[0].toFloat(), s.padding + box[1].toFloat(), screen)
    }

    private fun drawSparkle(g: Canvas, x: Float, y: Float, radius: Float, rotation: Float, opacity: Double) {
        if (opacity <= 0.01) return
        g.save()
        g.translate(x, y)
        g.rotate(degrees(rotation.toDouble()))
        val a = alpha(opacity)
        halo.shader = RadialGradient(
            0f, 0f, radius * 1.4f,
            intArrayOf(android.graphics.Color.argb(alpha(0.85), 255, 244, 190), android.graphics.Color.argb(0, 255, 200, 60)),
            null, Shader.TileMode.CLAMP,
        )
        halo.alpha = a
        g.drawCircle(0f, 0f, radius * 1.4f, halo)
        star.alpha = a
        for (angle in floatArrayOf(0f, 90f)) {
            g.save()
            g.rotate(angle)
            path.reset()
            path.moveTo(0f, -radius)
            path.lineTo(radius * 0.16f, 0f)
            path.lineTo(0f, radius)
            path.lineTo(-radius * 0.16f, 0f)
            path.close()
            g.drawPath(path, star)
            g.restore()
        }
        g.restore()
    }

    private fun drawMote(g: Canvas, x: Float, y: Float, size: Float, opacity: Double) {
        if (opacity <= 0.01) return
        g.save()
        g.translate(x, y)
        mote.color = 0xFFFACC15.toInt()
        mote.alpha = alpha(opacity)
        path.reset()
        path.moveTo(0f, -size); path.lineTo(size * 0.7f, 0f); path.lineTo(0f, size); path.lineTo(-size * 0.7f, 0f); path.close()
        g.drawPath(path, mote)
        mote.color = 0xFFFFE88D.toInt()
        mote.alpha = alpha(opacity)
        path.reset()
        path.moveTo(0f, -size); path.lineTo(size * 0.7f, 0f); path.lineTo(0f, 0f); path.close()
        g.drawPath(path, mote)
        g.restore()
    }
}
