package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.ProfileNameLettering

private val CoverYellow = Color(0xFFFACC15)
private val CoverInk = GlyphColors(Color(0xFF292432), Color(0xFF17131D), Color(0xFF51465D), Color(0xFF211B29))
private val CoverGold = GlyphColors(Color(0xFFFFCC18), Color(0xFFA97500), Color(0xFFFFE56D), Color(0xFFE4A800))

/** O recorte do gato da capa: o mesmo polígono (em porcentagem) do `clip-path` de `.olena-cover__art` no site. */
private val CatShape =
    GenericShape { size, _ ->
        val points =
            listOf(
                4.3f to 53.4f, 10f to 36.5f, 12f to 27.2f, 24.7f to 4.2f, 42.2f to 18.9f, 48f to 26.4f, 61.5f to 28.6f, 65.7f to 24.7f,
                87.4f to 15.1f, 93.7f to 32.8f, 96.1f to 34f, 94.7f to 38f, 89.4f to 53.1f, 93.1f to 64.7f, 77.4f to 82.6f, 69.7f to 85.5f,
                74.5f to 88.7f, 71.1f to 93.3f, 80.4f to 100f, 14.8f to 100f, 26.7f to 89.2f, 24.9f to 85.4f, 22.4f to 82f, 13.2f to 72.2f,
            )
        points.forEachIndexed { index, (x, y) ->
            if (index == 0) moveTo(size.width * x / 100f, size.height * y / 100f) else lineTo(size.width * x / 100f, size.height * y / 100f)
        }
        close()
    }

/** Capa do site (`OnboardingView` com `showCover`): fundo amarelo, título de papel, gato espiando e o rodapé roxo. */
@Composable
internal fun CoverScreen(onStart: () -> Unit) {
    val uri = LocalUriHandler.current
    val screen = LocalConfiguration.current.screenHeightDp.dp
    // O gato sobe em 700 ms (`olena-cover-rise`); com movimento reduzido já está no lugar.
    val reduced = olenastudy.app.ui.LocalReduceMotion.current
    val rise = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(reduced) { if (!reduced) rise.animateTo(1f, androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, .7f, .2f, 1f))) else rise.snapTo(1f) }
    Column(Modifier.fillMaxSize().background(Color(0xFF17131D)).verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().background(CoverYellow)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.art_olena_favicon), null, Modifier.size(40.dp))
                Spacer(Modifier.size(8.dp))
                ProfileNameLettering("OlenaStudy", Modifier, 30.dp, heading = false, colors = CoverInk)
            }
            Box(Modifier.fillMaxWidth().height(screen * 0.78f).clipToBounds()) {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 28.dp)) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val density = androidx.compose.ui.platform.LocalDensity.current
                        val unit = olenastudy.app.ui.components.paperTextWidth("ESTUDE DO SEU", 1f, .3f)
                        val letters = with(density) { (maxWidth.toPx() / unit).toDp() }.coerceAtMost(110.dp)
                        Column(Modifier.semantics { contentDescription = "Estude do seu jeito" }) {
                            ProfileNameLettering("Estude do seu", Modifier.fillMaxWidth(), letters, heading = false, colors = CoverInk)
                            ProfileNameLettering("jeito", Modifier.fillMaxWidth(), letters, heading = false, colors = CoverInk)
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    OnbButton("Começar agora", Modifier.fillMaxWidth(), arrow = true, onClick = onStart)
                }
                BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    val width = if (maxWidth < 400.dp) maxWidth else 400.dp
                    Image(
                        painterResource(R.drawable.art_onb_cover), null, Modifier.align(Alignment.BottomCenter).size(width).offset(y = width * 0.36f).graphicsLayer { translationY = size.height * .66f * (1f - rise.value) }.clip(CatShape),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
        Footer(screen, uri::openUri)
    }
}

@Composable
private fun Footer(screen: androidx.compose.ui.unit.Dp, open: (String) -> Unit) {
    val stage = maxOf(280.dp, screen * 0.62f)
    Box(Modifier.fillMaxWidth().height(stage).clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)).background(Color(0xFF7433E0))) {
        Column(Modifier.padding(start = 20.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.size(200.dp, 46.dp)
                    .onbPanel(Color(0xFFFFFAF0), Color(0xFFD8C8AC), Color(0xFFEFE4CC), Color.Transparent, Color(0xFFD8C8AC), RoundedCornerShape(6.dp, 16.dp, 6.dp, 6.dp), 8.dp, 14.dp, 4.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(painterResource(R.drawable.art_onb_flag_br), null, Modifier.size(28.dp))
                Text("Português", fontFamily = ManropeFamily, fontSize = 16.sp, color = Color(0xFF292432))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Triple("Instagram", "https://www.instagram.com/olenastudy.com.br/", R.drawable.art_onb_icon_profile_instagram),
                    Triple("LinkedIn", "https://www.linkedin.com/company/olenastudy/", R.drawable.art_onb_icon_profile_linkedin),
                    Triple("TikTok", "https://www.tiktok.com/@olenastudy.app", R.drawable.art_onb_icon_footer_tiktok),
                    Triple("Discord", "https://discord.gg/VVba3Tbvq", R.drawable.art_onb_icon_discord_access),
                ).forEach { (name, url, icon) ->
                    Box(Modifier.size(44.dp).semantics { contentDescription = name }.clickable(role = Role.Button) { open(url) }, contentAlignment = Alignment.Center) {
                        Image(painterResource(icon), null, Modifier.size(if (name == "Discord") 32.dp else 36.dp))
                    }
                }
            }
        }
        ProfileNameLettering("OlenaStudy", Modifier.align(Alignment.Center).padding(horizontal = 8.dp).offset(y = 40.dp), 120.dp, heading = false, colors = CoverGold)
        BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            val width = maxWidth * 0.78f
            Image(painterResource(R.drawable.art_onb_footer), null, Modifier.align(Alignment.BottomCenter).size(width).offset(y = width * 0.34f))
        }
    }
    Column(Modifier.fillMaxWidth().background(Color(0xFF17131D)).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.art_onb_galeria), null, Modifier.size(24.dp))
            Text(
                "© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} Todos os direitos Galeria.Oli - OlenaStudy",
                fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFFFF9EF), textAlign = TextAlign.Center,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x24FFF9EF)))
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("Termos de Uso", Modifier.clickable(role = Role.Button) { open("https://www.olenastudy.com.br/termos-de-uso.html") }.padding(vertical = 10.dp), fontFamily = ManropeFamily, fontSize = 16.sp, color = Color(0xFFFFF9EF))
            Text("Política de Privacidade", Modifier.clickable(role = Role.Button) { open("https://www.olenastudy.com.br/politica-de-privacidade.html") }.padding(vertical = 10.dp), fontFamily = ManropeFamily, fontSize = 16.sp, color = Color(0xFFFFF9EF))
        }
    }
}


