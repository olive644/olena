package olenastudy.app.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Estado da conta neste aparelho. Nunca guarda senha nem token. */
sealed interface AccountState {
    /** Ainda lendo o cofre: a tela não deve afirmar "sem conta" nem "com conta". */
    data object Restoring : AccountState

    data object SignedOut : AccountState

    /** [email] pode faltar (login sem e-mail). A conta existe mesmo sem rede: os dados é que podem falhar. */
    /** [newAccount] só é verdadeiro logo depois de a conta ser criada neste aparelho, nunca ao restaurar a sessão. */
    data class SignedIn(val uid: String, val email: String?, val newAccount: Boolean = false, val google: Boolean = false) : AccountState
}

/**
 * Dono da sessão: entra, restaura, renova o ID token e sai. É o único lugar que fala com o cofre.
 *
 * Isolamento de conta: todo token carrega o uid; quem usa [withToken] recebe `AccountChanged` se a conta
 * ativa mudou no meio da operação, como a web faz (`auth.currentUser?.uid !== user.uid`). Dados de uma
 * conta nunca devem ser reaproveitados para outra: quem guarda cache usa o uid como chave e apaga ao sair.
 */
class AccountSessionManager(
    private val config: AccountConfig,
    private val api: FirebaseAuthApi,
    private val vault: SessionVault,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow<AccountState>(AccountState.Restoring)
    val state: StateFlow<AccountState> = _state.asStateFlow()

    private val lock = Mutex()
    private var current: AuthTokens? = null
    private var storedRefresh: StoredSession? = null

    val configured: Boolean get() = config.isComplete

    /** Lê o cofre. Chamar uma vez ao abrir o app. Sem rede, a conta continua entrada e só os dados falham. */
    suspend fun restore() {
        lock.withLock {
            if (_state.value !is AccountState.Restoring) return@withLock
            if (!config.isComplete) {
                _state.value = AccountState.SignedOut
                return@withLock
            }
            val saved = vault.load()
            if (saved == null) {
                _state.value = AccountState.SignedOut
                return@withLock
            }
            storedRefresh = saved
            _state.value = AccountState.SignedIn(saved.uid, saved.email)
            // Tenta renovar já; se falhar por rede, o token é pedido de novo na primeira chamada.
            refreshLocked(saved)
            Unit
        }
    }

    suspend fun signIn(email: String, password: String): AccountResult<AccountState.SignedIn> =
        lock.withLock {
            if (!config.isComplete) return@withLock AccountResult.Err(AccountFailure.NotConfigured)
            val trimmed = email.trim()
            if (trimmed.isEmpty() || password.isEmpty()) return@withLock AccountResult.Err(AccountFailure.InvalidCredentials)
            when (val result = api.signInWithPassword(trimmed, password)) {
                is AccountResult.Err -> result
                is AccountResult.Ok -> AccountResult.Ok(enterLocked(result.value, trimmed, google = false))
            }
        }

    /**
     * Cria a conta de e-mail e senha. Se o e-mail já tem conta, nada é criado nem alterado: com a senha certa a
     * pessoa só entra nela ([AccountState.SignedIn.newAccount] falso); com a errada volta [AccountFailure.EmailInUse].
     * Nome e e-mail de confirmação só valem para a conta que acabou de nascer.
     */
    suspend fun createAccount(email: String, password: String, name: String): AccountResult<AccountState.SignedIn> {
        val trimmed = email.trim()
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        if (trimmed.isEmpty()) return AccountResult.Err(AccountFailure.InvalidCredentials)
        if (password.length < MIN_PASSWORD) return AccountResult.Err(AccountFailure.WeakPassword)
        val created = lock.withLock {
            when (val result = api.signUpWithPassword(trimmed, password)) {
                is AccountResult.Err -> result
                is AccountResult.Ok -> {
                    val tokens = result.value
                    // Falhas aqui não transformam uma conta já criada em cadastro inexistente.
                    if (name.isNotBlank()) api.updateDisplayName(tokens.idToken, name.trim())
                    api.sendEmailVerification(tokens.idToken)
                    AccountResult.Ok(enterLocked(tokens, trimmed, google = false))
                }
            }
        }
        if (created !is AccountResult.Err || created.failure != AccountFailure.EmailInUse) return created
        return when (val existing = signIn(trimmed, password)) {
            is AccountResult.Ok -> existing
            is AccountResult.Err -> if (existing.failure == AccountFailure.InvalidCredentials) created else existing
        }
    }

    suspend fun sendPasswordReset(email: String): AccountResult<Unit> {
        val trimmed = email.trim()
        return if (trimmed.isEmpty()) AccountResult.Err(AccountFailure.InvalidCredentials) else api.sendPasswordReset(trimmed)
    }

    /** Precisa do [lock]. Grava a sessão e publica a conta. */
    private suspend fun enterLocked(tokens: AuthTokens, typedEmail: String?, google: Boolean): AccountState.SignedIn {
        val session = StoredSession(tokens.uid, tokens.email ?: typedEmail, tokens.refreshToken)
        vault.save(session)
        storedRefresh = session
        current = tokens
        // Troca de conta sem sair antes: quem guarda cache por uid vê o uid novo e descarta o antigo.
        val next = AccountState.SignedIn(tokens.uid, session.email, tokens.newAccount, google)
        _state.value = next
        return next
    }

    suspend fun signInWithGoogle(idToken: String): AccountResult<AccountState.SignedIn> =
        lock.withLock {
            when (val result = api.signInWithGoogle(idToken)) {
                is AccountResult.Err -> result
                is AccountResult.Ok -> AccountResult.Ok(enterLocked(result.value, null, google = true))
            }
        }

    /** Login do Discord. Com [expectedUid], outra conta é recusada sem trocar a sessão atual. */
    suspend fun signInWithCustomToken(token: String, expectedUid: String? = null): AccountResult<AccountState.SignedIn> =
        lock.withLock { adopt(api.signInWithCustomToken(token), expectedUid, google = false) }

    /** Confirma que é a mesma pessoa antes de uma ação sensível, renovando a data do login. */
    suspend fun confirmWithPassword(password: String): AccountResult<AccountState.SignedIn> =
        lock.withLock {
            val signedIn = _state.value as? AccountState.SignedIn
            val email = signedIn?.email
            if (signedIn == null || email.isNullOrBlank()) return@withLock AccountResult.Err(AccountFailure.NotSignedIn)
            adopt(api.signInWithPassword(email, password), signedIn.uid, google = false)
        }

    suspend fun confirmWithGoogle(idToken: String): AccountResult<AccountState.SignedIn> =
        lock.withLock {
            val signedIn = _state.value as? AccountState.SignedIn ?: return@withLock AccountResult.Err(AccountFailure.NotSignedIn)
            adopt(api.signInWithGoogle(idToken, autoCreate = false), signedIn.uid, google = true)
        }

    /** Precisa do [lock]. */
    private suspend fun adopt(result: AccountResult<AuthTokens>, expectedUid: String?, google: Boolean): AccountResult<AccountState.SignedIn> =
        when (result) {
            is AccountResult.Err -> result
            is AccountResult.Ok ->
                if (expectedUid != null && result.value.uid != expectedUid) AccountResult.Err(AccountFailure.AccountChanged)
                else AccountResult.Ok(enterLocked(result.value, null, google))
        }

    /** Sai só deste aparelho: apaga a sessão local. Não revoga o refresh token no servidor (isso é "Sair de todos os aparelhos" da web). */
    suspend fun signOut() =
        lock.withLock {
            current = null
            storedRefresh = null
            vault.clear()
            _state.value = AccountState.SignedOut
        }

    /**
     * Roda [block] com um ID token válido. Se o servidor responder que o login acabou, renova uma vez e tenta de novo;
     * se a renovação também for recusada, a conta sai (o refresh token foi revogado ou a conta desativada).
     */
    suspend fun <T> withToken(block: suspend (AccountToken) -> AccountResult<T>): AccountResult<T> {
        val first = validToken(forceRefresh = false)
        if (first is AccountResult.Err) return first
        var token = (first as AccountResult.Ok).value
        var result = block(token)
        if (result is AccountResult.Err && result.failure == AccountFailure.SessionExpired) {
            val second = validToken(forceRefresh = true)
            if (second is AccountResult.Err) return second
            token = (second as AccountResult.Ok).value
            result = block(token)
        }
        if (result is AccountResult.Err && result.failure == AccountFailure.SessionExpired) {
            endSession()
            return result
        }
        // A conta pode ter mudado durante a chamada: o resultado de outra conta nunca é entregue.
        val active = (_state.value as? AccountState.SignedIn)?.uid
        if (active != token.uid) return AccountResult.Err(AccountFailure.AccountChanged)
        return result
    }

    private suspend fun validToken(forceRefresh: Boolean): AccountResult<AccountToken> =
        lock.withLock {
            val signedIn = _state.value as? AccountState.SignedIn ?: return@withLock AccountResult.Err(AccountFailure.NotSignedIn)
            if (!config.isComplete) return@withLock AccountResult.Err(AccountFailure.NotConfigured)
            val tokens = current
            if (!forceRefresh && tokens != null && tokens.uid == signedIn.uid && tokens.expiresAtMs - clock() > EXPIRY_MARGIN_MS) {
                return@withLock AccountResult.Ok(AccountToken(tokens.uid, tokens.idToken))
            }
            val saved = storedRefresh ?: return@withLock AccountResult.Err(AccountFailure.NotSignedIn)
            val refreshed = refreshLocked(saved)
            if (refreshed is AccountResult.Err) return@withLock refreshed
            val fresh = current ?: return@withLock AccountResult.Err(AccountFailure.NotSignedIn)
            AccountResult.Ok(AccountToken(fresh.uid, fresh.idToken))
        }

    /** Precisa do [lock]. Renova e, se der certo, grava o refresh token novo; se o servidor recusar, encerra a sessão. */
    private suspend fun refreshLocked(saved: StoredSession): AccountResult<Unit> =
        when (val result = api.refresh(saved.refreshToken)) {
            is AccountResult.Err -> {
                if (result.failure == AccountFailure.SessionExpired || result.failure == AccountFailure.AccountDisabled) endSessionLocked()
                result
            }
            is AccountResult.Ok -> {
                val tokens = result.value
                if (tokens.uid != saved.uid) {
                    // O servidor devolveu outra conta para este refresh token: não se aceita nem se mistura.
                    endSessionLocked()
                    AccountResult.Err(AccountFailure.AccountChanged)
                } else {
                    current = tokens
                    if (tokens.refreshToken != saved.refreshToken) {
                        val next = StoredSession(saved.uid, saved.email, tokens.refreshToken)
                        vault.save(next)
                        storedRefresh = next
                    }
                    AccountResult.Ok(Unit)
                }
            }
        }

    private suspend fun endSession() = lock.withLock { endSessionLocked() }

    private suspend fun endSessionLocked() {
        current = null
        storedRefresh = null
        vault.clear()
        _state.value = AccountState.SignedOut
    }

    companion object {
        /** O mesmo mínimo do cadastro do site. */
        const val MIN_PASSWORD = 8

        /** Renova um minuto antes de vencer, para a requisição não chegar com token já velho. */
        private const val EXPIRY_MARGIN_MS = 60_000L
    }
}
