package olenastudy.app.data.auth

import android.app.Activity
import android.content.MutableContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.SecureRandom
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.BuildConfig

/** O token Google só vive nesta chamada, nunca em estado salvo, arquivo ou log. */
sealed interface GoogleSignInResult {
    class Token(val value: String) : GoogleSignInResult {
        override fun toString() = "GoogleSignInResult.Token([redacted])"
    }
    data object Cancelled : GoogleSignInResult
    data object Failed : GoogleSignInResult
    data object NotConfigured : GoogleSignInResult
}

/** Conferência adicional da resposta ao pedido; a assinatura e a conta são validadas pelo Firebase. */
internal fun matchesGoogleRequest(token: String, clientId: String, nonce: String): Boolean = try {
    if (token.length > 65_536 || clientId.isBlank() || nonce.isBlank()) false
    else {
        val parts = token.split('.')
        val claims = if (parts.size == 3) Json.parseToJsonElement(String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)) as? JsonObject else null
        fun claim(name: String) = (claims?.get(name) as? JsonPrimitive)?.takeIf { it.isString }?.content
        claim("aud") == clientId && claim("nonce") == nonce && claim("iss") in setOf("accounts.google.com", "https://accounts.google.com")
    }
} catch (_: IllegalArgumentException) { false }

suspend fun requestGoogleSignIn(activity: Activity): GoogleSignInResult {
    val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
    if (clientId.isBlank()) return GoogleSignInResult.NotConfigured
    val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })
    return try {
        val option = GetSignInWithGoogleOption.Builder(clientId).setNonce(nonce).build()
        val response = CredentialManager.create(activity).getCredential(
            context = MutableContextWrapper(activity),
            request = GetCredentialRequest.Builder().addCredentialOption(option).build(),
        ).credential
        if (response !is CustomCredential || response.type !in setOf(
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
            )) return GoogleSignInResult.Failed
        val token = GoogleIdTokenCredential.createFrom(response.data).idToken
        if (matchesGoogleRequest(token, clientId, nonce)) GoogleSignInResult.Token(token) else GoogleSignInResult.Failed
    } catch (_: GetCredentialCancellationException) {
        GoogleSignInResult.Cancelled
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: GetCredentialException) {
        GoogleSignInResult.Failed
    } catch (_: GoogleIdTokenParsingException) {
        GoogleSignInResult.Failed
    } catch (_: IllegalArgumentException) {
        GoogleSignInResult.Failed
    }
}
