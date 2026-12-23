package olenastudy.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.account.PracticeXpEntry
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.components.PaperButton

/** Ícone do tópico da matéria, o mesmo da aba dela em Conquistas. */
@DrawableRes
internal fun PracticeSubject.topicIcon(): Int = when (this) {
    PracticeSubject.Mathematics -> R.drawable.art_conq_tab_mathematics
    PracticeSubject.English -> R.drawable.art_conq_tab_english
    PracticeSubject.Chess -> R.drawable.chess_n_gold
}

/** O que a tela Práticas pode mostrar. Sem conta não há XP por matéria: nada é inventado neste aparelho. */
internal sealed interface PracticeXpState {
    data object SignedOut : PracticeXpState
    data object Loading : PracticeXpState
    data object Failed : PracticeXpState
    data class Ready(val entries: List<PracticeXpEntry>) : PracticeXpState
}

@Composable
internal fun rememberPracticeXp(): PracticeXpState {
    val runtime = LocalAccountRuntime.current ?: return PracticeXpState.SignedOut
    val session by runtime.session.state.collectAsStateWithLifecycle()
    if (session !is olenastudy.app.data.auth.AccountState.SignedIn) return PracticeXpState.SignedOut
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val ready = (snapshot as? Loadable.Ready)?.value
        ?: return if (snapshot is Loadable.Failed) PracticeXpState.Failed else PracticeXpState.Loading
    if (ready.streaksPending) return PracticeXpState.Loading
    return when (val xp = ready.practiceXp) {
        is AccountResult.Ok -> PracticeXpState.Ready(xp.value)
        is AccountResult.Err -> PracticeXpState.Failed
    }
}

/** Tela "Práticas": as matérias da maior para a menor em XP, com rodadas, e o botão de compartilhar o cartão. */
@Composable
internal fun PracticesScreen(onDismiss: () -> Unit, name: String, username: String, look: ProfileLook, state: PracticeXpState = rememberPracticeXp()) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PracticesContent(state, onDismiss, name, username, look)
    }
}

@Composable
internal fun PracticesContent(state: PracticeXpState, onDismiss: () -> Unit, name: String, username: String, look: ProfileLook) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val ownAvatar = olenastudy.app.ui.components.LocalOwnAvatar.current ?: olenastudy.app.domain.profile.AvatarComposition.Default
    var sharing by remember { mutableStateOf<List<PracticeXpEntry>?>(null) }
    Column(Modifier.fillMaxSize().background(colors.page).padding(horizontal = 16.dp, vertical = 12.dp).testTag("practices-screen")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.practices_title), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                color = colors.text, modifier = Modifier.weight(1f).semantics { heading() })
            Box(Modifier.size(44.dp).profileAction(onClick = onDismiss).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (state) {
                PracticeXpState.SignedOut -> Notice(stringResource(R.string.practices_signed_out))
                PracticeXpState.Loading -> Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) { HelenaLoading() }
                PracticeXpState.Failed -> Notice(stringResource(R.string.practices_failed))
                is PracticeXpState.Ready -> {
                    state.entries.forEachIndexed { index, entry -> PracticeRow(index + 1, entry) }
                    Text(stringResource(R.string.practices_legacy_note), fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted)
                }
            }
        }
        PaperButton(
            stringResource(R.string.practices_share), modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("practices-share"),
            enabled = state is PracticeXpState.Ready,
            onClick = { if (state is PracticeXpState.Ready) sharing = state.entries },
        )
    }
    // Compartilhar abre a mesma tela do cartão do perfil: a prévia do PNG e a folha com as redes, Salvar e Mais.
    sharing?.let { entries ->
        CardShareDialog(
            heading = stringResource(R.string.practices_share),
            previewLabel = androidx.compose.ui.res.stringResource(R.string.practices_card_preview, name),
            shareTitle = stringResource(R.string.practices_share),
            shareText = stringResource(R.string.practices_share_text),
            fileName = "olena-praticas.png",
            username = username,
            renderKey = listOf(name, username, look, entries, ownAvatar),
            render = { PracticeCardPng.render(context, name, username, look, entries, ownAvatar) },
            fallback = { Notice(stringResource(R.string.practices_share_failed)) },
            onDismiss = { sharing = null },
        )
    }
}

@Composable
private fun Notice(text: String) {
    Text(text, fontFamily = ManropeFamily, fontSize = 14.sp, color = OlenaTheme.colors.text, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun PracticeRow(rank: Int, entry: PracticeXpEntry) {
    val colors = OlenaTheme.colors
    val shape = RoundedCornerShape(5.dp, 16.dp, 6.dp, 12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.line, shape).padding(12.dp)
            .testTag("practice-${entry.subject.name}")
            .semantics(mergeDescendants = true) { contentDescription = "$rank. ${entry.subject.label}: ${entry.xp} XP em ${entry.rounds} rodadas" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(entry.subject.topicIcon()), null, Modifier.size(52.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.subject.label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = colors.text)
            Text(roundsLabel(entry.rounds), fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted)
        }
        Text("${entry.xp} XP", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = colors.text,
            modifier = Modifier.widthIn(min = 64.dp))
    }
}

private fun roundsLabel(rounds: Int) = if (rounds == 1) "1 rodada" else "$rounds rodadas"

@Composable
private fun stringResource(id: Int): String = androidx.compose.ui.res.stringResource(id)

/**
 * Cartão de Práticas no desenho do cartão do perfil: o header escolhido com o personagem subindo da borda de baixo,
 * nome e @ embaixo dele, as matérias com XP e, no fim, a marca (favicon e OLENASTUDY em letras de papel).
 */
object PracticeCardPng {
    private const val W = 720
    private val Cream = android.graphics.Color.parseColor("#FFF9EF")
    private val Ink = android.graphics.Color.parseColor("#292432")
    private val Muted = android.graphics.Color.parseColor("#51465D")
    private val Line = android.graphics.Color.parseColor("#E6DDC9")
    internal val Panel = RectF(32f, 32f, 688f, 352f)
    internal const val AVATAR_HEIGHT = 300f
    internal const val NAME_BASELINE = 422f
    internal const val USERNAME_BASELINE = 464f
    internal const val TITLE_BASELINE = 540f
    internal const val LIST_TOP = 572f
    internal const val ROW_HEIGHT = 150f
    internal const val BRAND_LETTER_HEIGHT = 48f

    internal fun height(rows: Int): Int = (LIST_TOP + rows * ROW_HEIGHT + 60f + BRAND_LETTER_HEIGHT + 56f).toInt()

    fun render(context: Context, name: String, username: String, look: ProfileLook, entries: List<PracticeXpEntry>,
        avatar: olenastudy.app.domain.profile.AvatarComposition = olenastudy.app.domain.profile.AvatarComposition.Default,
    ): Bitmap {
        val res = context.resources
        val height = height(entries.size)
        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val base = try { res.getFont(R.font.manrope_variable) } catch (_: Exception) { Typeface.DEFAULT }
        fun text(size: Float, weight: Int, color: Int, align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.typeface = base
            it.fontVariationSettings = "'wght' $weight"
            it.textSize = size
            it.color = color
            it.textAlign = align
        }
        fun drawRes(@DrawableRes id: Int, rect: RectF) {
            res.getDrawable(id, context.theme)?.let { d ->
                d.setBounds(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
                d.draw(canvas)
            }
        }
        canvas.drawColor(Cream)
        ShareCardPng.drawCoverPanel(canvas, context, look, avatar, Panel, AVATAR_HEIGHT)

        // Nome (de 48 px até caber numa linha) e o @, centralizados embaixo do personagem.
        var size = 48
        var namePaint: Paint
        do {
            namePaint = text((size--).toFloat(), 800, Ink, Paint.Align.CENTER)
        } while (namePaint.measureText(name) > W - 96f && size > 18)
        canvas.drawText(name, W / 2f, NAME_BASELINE, namePaint)
        if (username.isNotBlank()) canvas.drawText("@$username", W / 2f, USERNAME_BASELINE, text(26f, 600, Muted, Paint.Align.CENTER))
        canvas.drawText(context.getString(R.string.practices_title).uppercase(), W / 2f, TITLE_BASELINE, text(28f, 900, Ink, Paint.Align.CENTER))

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = Line; it.strokeWidth = 3f }
        entries.forEachIndexed { index, entry ->
            val top = LIST_TOP + index * ROW_HEIGHT
            drawRes(entry.subject.topicIcon(), RectF(56f, top + 15f, 176f, top + 135f))
            canvas.drawText(entry.subject.label, 204f, top + 68f, text(36f, 800, Ink))
            canvas.drawText(roundsLabel(entry.rounds), 204f, top + 106f, text(24f, 500, Muted))
            canvas.drawText("${entry.xp} XP", W - 56f, top + 86f, text(40f, 900, Ink, Paint.Align.RIGHT))
            if (index < entries.lastIndex) canvas.drawLine(56f, top + ROW_HEIGHT, W - 56f, top + ROW_HEIGHT, linePaint)
        }
        val brandTop = LIST_TOP + entries.size * ROW_HEIGHT + 60f
        ShareCardPng.drawBrand(canvas, context, (W - ShareCardPng.brandWidth(BRAND_LETTER_HEIGHT)) / 2f, brandTop, BRAND_LETTER_HEIGHT)
        return bitmap
    }
}
