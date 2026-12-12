package olenastudy.app.data.onboarding

import android.content.Context

/** O que o aparelho lembra da última conta para a tela "Boas-vindas de volta". Sem senha e sem token. */
data class RememberedAccount(val name: String, val email: String, val google: Boolean)

/**
 * Fica nas preferências privadas do app (`allowBackup` é falso): nome, e-mail e método da última conta, a conta
 * nova que ainda deve o onboarding e quais configurações já foram aplicadas neste aparelho.
 */
class LastAccountStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("olena_last_account", Context.MODE_PRIVATE)

    fun read(): RememberedAccount? {
        val email = prefs.getString("email", null)?.takeIf { it.isNotBlank() } ?: return null
        return RememberedAccount(prefs.getString("name", null).orEmpty(), email, prefs.getBoolean("google", false))
    }

    /** [google] só vem verdadeiro de uma entrada feita agora; ao restaurar a sessão o método anterior é mantido. */
    fun remember(name: String, email: String, google: Boolean) {
        val before = read()?.takeIf { it.email == email }
        prefs.edit()
            .putString("email", email)
            .putString("name", name.ifBlank { before?.name.orEmpty() })
            .putBoolean("google", google || before?.google == true)
            .apply()
    }

    var onboardingDue: String?
        get() = prefs.getString("onboarding_due", null)
        set(uid) = prefs.edit().putString("onboarding_due", uid).apply()

    fun wasApplied(key: String): Boolean = key in prefs.getStringSet("applied", emptySet()).orEmpty()

    fun markApplied(key: String) {
        prefs.edit().putStringSet("applied", prefs.getStringSet("applied", emptySet()).orEmpty() + key).apply()
    }
}
