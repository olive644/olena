package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import olenastudy.app.R

/** Latest owner references and final CSS: 58x44 face, original shadow and facets. */
@Composable
internal fun ProfileSettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.profile_settings)
    val shape = RoundedCornerShape(5.dp, 13.dp, 6.dp, 11.dp)
    Box(modifier.size(width = 58.dp, height = 44.dp)
        .semantics { contentDescription = description }
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            translate(top = 3.dp.toPx()) { drawOutline(outline, Color(0xFFC8BAA4)) }
            drawOutline(outline, Color(0xFFFFF9EF))
            val clip = Path().apply { addRoundRect((outline as Outline.Rounded).roundRect) }
            clipPath(clip) {
                // CSS diagonal gradients at 12% and 14%, measured along the gradient axis.
                val top = (size.width + size.height) * .12f
                val bottom = (size.width + size.height) * .14f
                drawPath(Path().apply {
                    moveTo(0f, 0f); lineTo(top, 0f); lineTo(0f, top); close()
                }, Color(0xFFE9DDC6))
                drawPath(Path().apply {
                    moveTo(size.width, size.height); lineTo(size.width - bottom, size.height)
                    lineTo(size.width, size.height - bottom); close()
                }, Color(0xFFEEE5D5))
            }
        }.border(1.dp, Color(0xFFD7CBB7), shape).profileAction(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.art_icon_settings), null, Modifier.size(22.dp))
    }
}
