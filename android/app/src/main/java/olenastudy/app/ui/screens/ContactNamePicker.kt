package olenastudy.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** O seletor do sistema concede acesso só ao contato escolhido, sem ler a agenda inteira. */
@Composable
internal fun rememberContactNamePicker(onName: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val intent = Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) result.data?.data?.let { uri ->
            try {
                context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() }?.let { onName(it.take(80)) }
                }
            } catch (_: SecurityException) { /* A concessão temporária pode ter sido revogada. */ }
        }
    }
    return if (intent.resolveActivity(context.packageManager) != null) ({ picker.launch(intent) }) else null
}
