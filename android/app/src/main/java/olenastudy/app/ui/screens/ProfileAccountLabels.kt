package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme

// profile-labels.css and profile-view.css compact override. Inputs are verified account labels.
internal fun compactProfileHeaderMinHeight(fontScale: Float): Dp = 64.dp * maxOf(1f, fontScale)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileAccountLabels(labels: List<ProfileShareLabel>, compact: Boolean = false) {
    if (labels.isEmpty()) return
    val dark = OlenaTheme.colors.isDark
    val compactLineHeight = with(LocalDensity.current) { 7.sp.toDp() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        labels.forEach { label ->
            val creksDark = dark && label.face == ProfileShareLabel.Creks.face
            Text(label.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black,
                style = if (compact) LocalTextStyle.current.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ) else LocalTextStyle.current,
                fontSize = if (compact) 7.sp else 9.sp,
                lineHeight = if (compact) 7.sp else 10.8.sp,
                letterSpacing = if (compact) .21.sp else .9.sp,
                color = Color(if (creksDark) 0xFF19171E else label.ink),
                modifier = Modifier.semantics { contentDescription = "Etiqueta ${label.text}" }
                    .drawBehind {
                        val w = size.width; val h = size.height
                        val cut = Path().apply {
                            moveTo(w * .07f, 0f); lineTo(w, 0f); lineTo(w, h * .75f)
                            lineTo(w * .93f, h); lineTo(0f, h); lineTo(0f, h * .25f); close()
                        }
                        clipPath(cut) {
                            drawRect(Color(if (creksDark) 0xFFFFFDF7 else label.face))
                            drawRect(Color(if (creksDark) 0xFFCFC9BD else label.shade),
                                Offset(0f, h - 3.dp.toPx()), Size(w, 3.dp.toPx()))
                        }
                    }.padding(start = if (compact) 3.dp else 7.dp, end = if (compact) 3.dp else 7.dp,
                        top = if (compact) 2.dp else 3.dp, bottom = 3.dp)
                    // CSS line-height:1 is a box, independent of Android font-metric leading.
                    // Center the full glyph layout in that box without shrinking the user's font.
                    .then(if (compact) Modifier.height(compactLineHeight)
                        .wrapContentHeight(Alignment.CenterVertically, unbounded = true) else Modifier))
        }
    }
}
