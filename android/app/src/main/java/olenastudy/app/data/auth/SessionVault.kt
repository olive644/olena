package olenastudy.app.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.first

/** O que sobrevive ao fechar o app: quem é a conta e o refresh token (nunca o ID token nem a senha). */
class StoredSession(val uid: String, val email: String?, val refreshToken: String) {
    override fun toString(): String = "StoredSession(uid=$uid)"
}

/** Onde a sessão fica guardada. Interface para os testes não precisarem do Keystore do aparelho. */
interface SessionVault {
    suspend fun load(): StoredSession?

    suspend fun save(session: StoredSession)

    suspend fun clear()
}

/** Cifra do refresh token. O `aad` amarra o texto cifrado à conta: copiado para outra conta, não abre. */
interface SessionCipher {
    fun encrypt(plain: String, aad: String): String

    /** Nulo quando não abre (chave perdida, dado adulterado ou conta diferente). Nunca lança. */
    fun decrypt(blob: String, aad: String): String?
}

/** AES-256-GCM com chave do Android Keystore: a chave não sai do aparelho e não fica no DataStore. */
class KeystoreSessionCipher(private val alias: String = "olenastudy_account_session_v1") : SessionCipher {
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    override fun encrypt(plain: String, aad: String): String {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + sealed, Base64.NO_WRAP)
    }

    override fun decrypt(blob: String, aad: String): String? =
        try {
            val raw = Base64.decode(blob, Base64.NO_WRAP)
            if (raw.size <= IV_BYTES) return null
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES))
            cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}

private val Context.accountStore by preferencesDataStore(name = "account_session")
private val UidKey = stringPreferencesKey("uid")
private val EmailKey = stringPreferencesKey("email")
private val TokenKey = stringPreferencesKey("refresh_sealed")

/**
 * Cofre da sessão em DataStore. Só o refresh token é cifrado; uid e e-mail ficam em claro porque não dão
 * acesso a nada. Se o token não abrir, o cofre se limpa e o app volta a "sem conta": nunca assume a conta de outro.
 * `allowBackup` é falso no manifesto, então o dado não vai para a nuvem nem para outro aparelho.
 */
class DataStoreSessionVault(private val context: Context, private val cipher: SessionCipher = KeystoreSessionCipher()) : SessionVault {
    override suspend fun load(): StoredSession? {
        val prefs = context.accountStore.data.first()
        val uid = prefs[UidKey]
        val sealed = prefs[TokenKey]
        if (uid.isNullOrBlank() || sealed.isNullOrBlank()) return null
        val token = cipher.decrypt(sealed, uid)
        if (token.isNullOrBlank()) {
            clear()
            return null
        }
        return StoredSession(uid, prefs[EmailKey], token)
    }

    override suspend fun save(session: StoredSession) {
        val sealed = cipher.encrypt(session.refreshToken, session.uid)
        context.accountStore.edit {
            it[UidKey] = session.uid
            if (session.email != null) it[EmailKey] = session.email else it.remove(EmailKey)
            it[TokenKey] = sealed
        }
    }

    override suspend fun clear() {
        context.accountStore.edit { it.clear() }
    }
}
