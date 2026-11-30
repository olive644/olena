package olenastudy.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigits

/** profile-study-widgets.css: original clipped silhouette and paper-digits.svg paths.
 * Fixed artwork dimensions match the avatar ornament; the XP text separately scales with font size.
 * Numbers always come from the account's XpDisplay. No guessed level when unavailable.
 */
@Composable
internal fun ProfileLevelBadge(modifier: Modifier, xp: XpDisplay) {
    val level = xp.level?.toString()
    val density = LocalDensity.current
    Row(modifier.widthIn(min = 48.dp).height(42.dp)
        .semantics { contentDescription = xp.level?.let { "Nível $it" } ?: "Nível indisponível" }
        .drawBehind {
            val w = size.width; val h = size.height
            val silhouette = Path().apply {
                moveTo(w * .12f, 0f); lineTo(w * .90f, 0f); lineTo(w, h * .70f)
                lineTo(w * .50f, h); lineTo(0f, h * .70f); close()
            }
            translate(top = 3.dp.toPx()) { drawPath(silhouette, Color(0xFFB88C13)) }
            drawPath(silhouette, Color(0xFFFACC15))
        }.padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
    ) {
        Text("NV", fontFamily = ManropeFamily, fontWeight = FontWeight.Black,
            fontSize = with(density) { 8.8.dp.toSp() }, color = Color(0xFF292432))
        if (level == null) {
            Text("?", fontFamily = ManropeFamily, fontWeight = FontWeight.Black,
                fontSize = with(density) { 18.dp.toSp() }, color = Color(0xFF292432))
        } else {
            val width = (level.length * 15.84f + (level.length - 1) * .6f).dp
            Canvas(Modifier.requiredSize(width, 22.dp)) {
                val glyphHeight = 23.52.dp.toPx()
                drawPaperDigits(level, size.width / 2, (size.height - glyphHeight) / 2, glyphHeight,
                    GlyphColors(Color(0xFF292432), Color(0xFF17131D), Color(0xFF51465D), Color(0xFF211B29)))
            }
        }
    }
}
