package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.R
import org.junit.Rule
import org.junit.Test

/** Headers desenhados em vetor (Matérias e Natal 2026) inteiros e a estrela do acessório, para conferir a arte. */
class CoverArtScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 780, screenHeight = 1300, density = Density.MEDIUM))

    @Test fun headers_vetoriais() {
        paparazzi.snapshot {
            Column(Modifier.background(Color(0xFF17151C)).padding(0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("mathematics", "english", "natal_noite", "natal_presentes", "natal_luzes").forEach { id ->
                    Image(painterResource(coverArt(id)), id, Modifier.fillMaxWidth().aspectRatio(780f / 208f), contentScale = ContentScale.Crop)
                }
                Image(painterResource(R.drawable.ic_avatar_accessory_star), null, Modifier.size(96.dp))
            }
        }
    }
}
