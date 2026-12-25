package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileGap
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileRules
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel

private val Ink: Color @Composable get() = Dlg.ink
private val Muted: Color @Composable get() = Dlg.muted
private val FieldShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val DialogShape = RoundedCornerShape(topStart = 22.dp, topEnd = 38.dp, bottomEnd = 24.dp, bottomStart = 30.dp)

private const val CUSTOM = "custom"

/** "Editar perfil": nome, @, bio e pronomes. [focus] é o campo que o balão do Perfil pediu: a tela já abre nele. */
@Composable
fun ProfileEditDialog(
    current: ProfileInfo,
    onDismiss: () -> Unit,
    onSave: (ProfileInfo) -> Unit,
    authenticated: Boolean = false,
    saving: Boolean = false,
    saveError: String? = null,
    focus: ProfileGap? = null,
) {
    var name by rememberSaveable { mutableStateOf(if (olenastudy.app.domain.profile.ProfileRules.needsName(current.name)) "" else current.name) }
    var username by rememberSaveable { mutableStateOf(current.username) }
    var bio by rememberSaveable { mutableStateOf(current.bio) }
    var pronouns by rememberSaveable { mutableStateOf(current.pronouns) }
    var pronounMode by rememberSaveable {
        mutableStateOf(if (current.pronouns.isEmpty() || current.pronouns in ProfileRules.PRONOUN_PRESETS) current.pronouns else CUSTOM)
    }
    var pickerOpen by rememberSaveable { mutableStateOf(focus == ProfileGap.Pronouns) }
    var error by rememberSaveable { mutableStateOf("") }
    val highlights = LocalHighlightSelections.current
    val close = { if (!saving) onDismiss() }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 19.dp, vertical = 40.dp)
                .fillMaxWidth()
                .clip(DialogShape)
                .background(Dlg.bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 17.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.profile_edit_title), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink, modifier = Modifier.weight(1f))
                Box(Modifier.size(44.dp).clickable(enabled = !saving, role = Role.Button, onClick = close).semantics { contentDescription = "Fechar edição de perfil" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Dlg.line))

            Field(stringResource(R.string.profile_field_name), name, { name = it.take(ProfileRules.NAME_MAX) })
            Field(stringResource(R.string.profile_field_username), username, { username = it.lowercase(java.util.Locale.ROOT).take(ProfileRules.USERNAME_MAX) }, enabled = authenticated && !saving, hint = stringResource(if (authenticated) R.string.profile_username_account_hint else R.string.profile_username_guest), focused = focus == ProfileGap.Username)
            Field(stringResource(R.string.profile_field_bio), bio, { bio = it.take(ProfileRules.BIO_MAX) }, hint = "${bio.length}/${ProfileRules.BIO_MAX}", placeholder = stringResource(R.string.profile_bio_example), minHeight = 88.dp, singleLine = false, focused = focus == ProfileGap.Bio)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(stringResource(R.string.profile_field_pronouns))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .paperPanel(Dlg.input, Dlg.line, Color.Transparent, Color.Transparent, Dlg.inputBorder, FieldShape, 13.dp, 0.dp, 3.dp)
                        .clickable(role = Role.DropdownList) { pickerOpen = !pickerOpen }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        when (pronounMode) {
                            "" -> stringResource(R.string.profile_pronouns_none)
                            CUSTOM -> stringResource(R.string.profile_pronouns_custom)
                            else -> pronounMode
                        },
                        fontFamily = ManropeFamily, fontSize = 14.sp, color = Ink,
                    )
                    Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.align(Alignment.CenterEnd).size(24.dp))
                }
                if (pickerOpen) {
                    listOf("" to stringResource(R.string.profile_pronouns_none)).plus(ProfileRules.PRONOUN_PRESETS.map { it to it }).plus(CUSTOM to stringResource(R.string.profile_pronouns_custom)).forEach { (value, label) ->
                        Text(
                            label,
                            fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (value == pronounMode && highlights) Color(0xFF292432) else Ink,
                            modifier = Modifier.fillMaxWidth().clip(FieldShape).background(if (value == pronounMode && highlights) Color(0xFFFACC15) else Dlg.input).clickable(role = Role.RadioButton) {
                                pronounMode = value
                                pronouns = if (value == CUSTOM) pronouns else value
                                pickerOpen = false
                            }.padding(12.dp),
                        )
                    }
                }
                if (pronounMode == CUSTOM) {
                    Field(stringResource(R.string.profile_pronouns_custom_label), pronouns, { pronouns = it.take(ProfileRules.PRONOUNS_MAX) }, placeholder = stringResource(R.string.profile_pronouns_example))
                }
            }

            if (!authenticated) Text(stringResource(R.string.profile_guest_hint), fontFamily = ManropeFamily, fontSize = 12.sp, color = Muted)
            if (error.isNotEmpty()) Text(error, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFB3261E))
            saveError?.let { Text(it, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Ink) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PaperButton(stringResource(R.string.agenda_cancel), close, Modifier.weight(1f), PaperButtonStyle.Quiet, enabled = !saving)
                PaperButton(
                    stringResource(if (saving) R.string.profile_saving else R.string.profile_save),
                    {
                        val draft = ProfileInfo(name.trim(), username.trim(), bio.trim(), pronouns.trim())
                        val problem = ProfileRules.validate(draft)
                        error = problem.orEmpty()
                        // Redes sociais saíram do perfil; o que já estava salvo na conta não é apagado.
                        if (problem == null) onSave(draft.copy(socialLinks = current.socialLinks))
                    },
                    Modifier.weight(1.4f),
                    enabled = !saving,
                )
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Ink)
}

/** Campo de texto do site: rótulo em cima, caixa branca com base e dica opcional embaixo. */
@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean = true,
    hint: String? = null,
    placeholder: String = "",
    minHeight: androidx.compose.ui.unit.Dp = 46.dp,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    focused: Boolean = false,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focused && enabled) runCatching { requester.requestFocus() } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .paperPanel(if (enabled) Dlg.input else Dlg.inputOff, Dlg.line, Color.Transparent, Color.Transparent, Dlg.inputBorder, FieldShape, 13.dp, 0.dp, 3.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                enabled = enabled,
                singleLine = singleLine,
                textStyle = TextStyle(fontFamily = ManropeFamily, fontSize = 14.sp, color = Dlg.inputText),
                cursorBrush = SolidColor(Dlg.inputText),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth().focusRequester(requester),
                decorationBox = { inner ->
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, fontFamily = ManropeFamily, fontSize = 14.sp, color = Color(0xFF9A93A1))
                    inner()
                },
            )
        }
        if (hint != null) Text(hint, fontFamily = ManropeFamily, fontSize = 12.sp, color = Muted)
    }
}
