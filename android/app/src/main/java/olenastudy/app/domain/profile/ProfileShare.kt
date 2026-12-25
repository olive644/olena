package olenastudy.app.domain.profile

/** Regras do compartilhar do perfil. O que sai do app leva para o app, nunca para o site, que está fechado. */
object ProfileShare {
    /** A página do OlenaStudy na Play Store: instala, ou abre o app de quem já tem. */
    const val APP_URL = "https://play.google.com/store/apps/details?id=olenastudy.app"

    private val HANDLE = Regex("^[a-z0-9._]{1,30}$")

    /** `@` válido: minúsculas, números, ponto e sublinhado, de 1 a 30 caracteres. */
    fun isValidHandle(username: String): Boolean = HANDLE.matches(username)

    /** O texto que vai junto do cartão: a frase, o @ para procurar dentro do app (quando existe) e o link do app. */
    fun shareText(tagline: String, username: String): String =
        listOfNotNull(tagline, "Me procura no app: @$username".takeIf { isValidHandle(username) }, APP_URL).joinToString(" ")
}
