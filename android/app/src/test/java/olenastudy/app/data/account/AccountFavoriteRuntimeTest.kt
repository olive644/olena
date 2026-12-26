package olenastudy.app.data.account

import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Scripted HTTP and example memory/file fixtures only. Never reaches an account or real server. */
class AccountFavoriteRuntimeTest {
    @get:Rule val temporary = TemporaryFolder()
    private val cards = FavoriteField.Cards
    private val achievements = FavoriteField.Achievements

    private inner class Fixture(val dispatcher: CoroutineDispatcher) {
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val requests = mutableListOf<HttpRequest>()
        val queue = FileFavoriteEditQueue(File(temporary.root, "queue"))
        var root = Json.parseToJsonElement("""{"version":2,"updatedAt":100,"items":{"${AccountStateKeys.wire(AccountStateKeys.PROFILE)}":"{\"name\":\"Example\",\"cardFavorites\":[],\"achievementFavorites\":[],\"xpLedger\":{\"total\":500,\"receipts\":[]},\"achievementHistory\":{\"retained\":\"\"}}"}}""").jsonObject
        var offlineWrites = false
        var failPrivateRead = false
        var published = true
        var putStatus = 204
        var beforePut: (suspend () -> Unit)? = null
        var beforePrivateRead: (suspend () -> Unit)? = null
        val transport: HttpTransport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                requests += request
                return when {
                    request.url.contains("securetoken") -> ok(refreshBody(if (session.state.value is AccountState.SignedIn && (session.state.value as AccountState.SignedIn).uid == "B") "B" else "A"))
                    request.url.contains("signInWithPassword") -> ok(signInBody("B"))
                    request.url.contains("profile-social") -> {
                        val extra = if (published) ",\"achievements\":[\"rounds-1\"],\"achievementFavorites\":[]" else ""
                        // Public projection deliberately stays old even after private PUT.
                        ok("""{"self":{"username":"example","name":"Example","photoUrl":"/profile-avatars/helena.webp","followers":2,"following":1,"followsYou":false,"followed":false,"shared":true,"cardFavorites":[]$extra},"notifications":[]}""")
                    }
                    request.method == "PUT" -> {
                        beforePut?.invoke()
                        if (offlineWrites) throw NetworkException(NetworkFailure.Offline)
                        if (putStatus in 200..299) root = Json.parseToJsonElement(request.body!!).jsonObject
                        HttpResponse(putStatus, "")
                    }
                    request.url.contains("/stateV2.json") -> {
                        if (offlineWrites) throw NetworkException(NetworkFailure.Offline)
                        HttpResponse(200, root.toString(), mapOf("ETag" to "\"revision\""))
                    }
                    request.url.contains(AccountStateKeys.wire(AccountStateKeys.PROFILE)) -> {
                        beforePrivateRead?.invoke()
                        if (failPrivateRead) throw NetworkException(NetworkFailure.Offline)
                        ok(root["items"]!!.jsonObject.getValue(AccountStateKeys.wire(AccountStateKeys.PROFILE)).toString())
                    }
                    request.url.contains(AccountStateKeys.wire(AccountStateKeys.MATH_REWARDS)) -> ok(JsonPrimitive("""{"c":{"points":0,"receipts":[],"chests":[{"id":"x","unlockAt":null,"opened":true,"cards":["major-00"],"revealed":1}]}}""").toString())
                    else -> ok("null")
                }
            }
        }
        val session: AccountSessionManager = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("A", null, "refresh")))
        val social = ProfileSocialApi(testConfig, transport, session)
        val state = AccountStateApi(testConfig, transport, session)
        val data = AccountDataRepository(session, social, state)
        val editor = AccountProfileEdits(testConfig, transport, session, queue, { _, _, _ -> AccountResult.Ok(setOf("major-00", "rounds-1")) })
        val runtime = AccountRuntime(session, social, data, scope, editor, { uid -> readAccountFavoriteBaseline(uid, session, state) })
        suspend fun ready() {
            runtime.start()
            waitFor { runtime.snapshot.value is Loadable.Ready && runtime.favoriteSource.value is Loadable.Ready }
        }
        fun snapshot() = (runtime.snapshot.value as Loadable.Ready).value
        fun result(field: FavoriteField) = (runtime.favoriteSaves.value[field] as? Loadable.Ready)?.value
        fun puts() = requests.filter { it.method == "PUT" }
        fun privateProfile() = Json.parseToJsonElement(root["items"]!!.jsonObject.getValue(AccountStateKeys.wire(AccountStateKeys.PROFILE)).jsonPrimitive.content).jsonObject
    }

    private suspend fun waitFor(check: () -> Boolean) = withTimeout(5000) { while (!check()) delay(1) }
    private fun runFixture(block: suspend Fixture.() -> Unit) = runBlocking {
        val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        try { withContext(dispatcher) {
            val fixture = Fixture(dispatcher)
            try { fixture.block() } finally { fixture.scope.cancel() }
        } } finally { dispatcher.close() }
    }

    @Test fun `callbacks save both owned sections with actual baseline and preserve XP`() = runFixture {
        ready()
        val xp = snapshot().xp
        val originalXp = privateProfile()["xpLedger"]
        val callbacks = runtime.favoriteCallbacks("A")!!
        callbacks.cards!!(listOf("major-00"))
        callbacks.achievements!!(listOf("rounds-1"))
        waitFor { result(cards) == FavoriteEditStatus.Sent && result(achievements) == FavoriteEditStatus.Sent }
        assertEquals(listOf("major-00"), (snapshot().cards as AccountResult.Ok).value.storedFavorites)
        assertEquals(listOf("rounds-1"), (snapshot().achievements as AccountResult.Ok).value.collection.storedFavorites)
        assertEquals(xp, snapshot().xp); assertEquals(originalXp, privateProfile()["xpLedger"])
        assertEquals(2, puts().size)
    }

    @Test fun `private favorites survive refresh even when social projection remains stale`() = runFixture {
        ready()
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-00"))
        waitFor { result(cards) == FavoriteEditStatus.Sent }
        runtime.refresh()
        waitFor { runtime.snapshot.value is Loadable.Ready && runtime.favoriteSource.value is Loadable.Ready }
        assertEquals(listOf("major-00"), (snapshot().cards as AccountResult.Ok).value.storedFavorites)
        assertEquals(listOf("major-00"), (snapshot().profile as AccountResult.Ok).value.cardFavorites)
        assertEquals(1, puts().size)
    }

    @Test fun `rapid choices are serialized without cancelling an earlier PUT`() = runFixture {
        ready()
        val callbacks = runtime.favoriteCallbacks("A")!!
        callbacks.cards!!(listOf("major-00"))
        callbacks.cards!!(emptyList())
        waitFor { puts().size == 2 && result(cards) == FavoriteEditStatus.Sent && queue.read("A", cards) == null }
        assertEquals(JsonArray(emptyList()), privateProfile()["cardFavorites"])
        assertEquals(emptyList<String>(), (snapshot().cards as AccountResult.Ok).value.storedFavorites)
    }

    @Test fun `remote change conflicts until explicit reload and rebase choice`() = runFixture {
        ready()
        val items = root.getValue("items").jsonObject
        val changed = JsonObject(privateProfile() + ("cardFavorites" to JsonArray(listOf(JsonPrimitive("major-01")))))
        root = JsonObject(root + ("items" to JsonObject(items + (AccountStateKeys.wire(AccountStateKeys.PROFILE) to JsonPrimitive(changed.toString())))))
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-00"))
        waitFor { result(cards) == FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict) }
        assertTrue(puts().isEmpty())
        runtime.refresh()
        waitFor { runtime.snapshot.value is Loadable.Ready && runtime.favoriteSource.value is Loadable.Ready }
        runtime.favoriteCallbacks("A", rebasePending = true)!!.cards!!(listOf("major-00"))
        waitFor { result(cards) == FavoriteEditStatus.Sent }
        assertEquals(1, puts().size)
        assertEquals(JsonArray(listOf(JsonPrimitive("major-00"))), privateProfile()["cardFavorites"])
    }

    @Test fun `snapshot rejects unowned favorites before queue or HTTP write`() = runFixture {
        ready()
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-01"))
        waitFor { result(cards) != null }
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.InvalidIds), result(cards))
        assertTrue(puts().isEmpty()); assertNull(queue.read("A", cards))
    }

    @Test fun `offline stays pending without changing confirmed collection and retries only explicitly`() = runFixture {
        ready()
        offlineWrites = true
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-00"))
        waitFor { result(cards) is FavoriteEditStatus.Pending }
        assertEquals(emptyList<String>(), (snapshot().cards as AccountResult.Ok).value.storedFavorites)
        assertNotNull(queue.read("A", cards))
        val before = requests.size
        delay(25)
        assertEquals(before, requests.size)
        offlineWrites = false
        runtime.retryFavoriteEdits("A")
        waitFor { result(cards) == FavoriteEditStatus.Sent }
        assertNull(queue.read("A", cards))
    }

    @Test fun `restored session flushes persisted owner queue once`() = runFixture {
        queue.write("A", cards, PendingFavoriteEdit(listOf("major-00"), emptyList()))
        ready()
        waitFor { result(cards) == FavoriteEditStatus.Sent }
        assertEquals(1, puts().size); assertNull(queue.read("A", cards))
        runtime.start()
        delay(25)
        assertEquals(1, puts().size)
    }

    @Test fun `conflict is explicit and leaves confirmed values unchanged`() = runFixture {
        ready()
        putStatus = 412
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-00"))
        waitFor { result(cards) != null }
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict), result(cards))
        assertEquals(emptyList<String>(), (snapshot().cards as AccountResult.Ok).value.storedFavorites)
        assertNotNull(queue.read("A", cards)); assertEquals(1, puts().size)
    }

    @Test fun `explicit empty persists and does not turn back into suggested favorites`() = runFixture {
        ready()
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-00"))
        waitFor { result(cards) == FavoriteEditStatus.Sent }
        runtime.favoriteCallbacks("A")!!.cards!!(emptyList())
        waitFor { puts().size == 2 && (snapshot().cards as AccountResult.Ok).value.storedFavorites == emptyList<String>() }
        assertEquals(JsonArray(emptyList()), privateProfile()["cardFavorites"])
    }

    @Test fun `old A callbacks and retry cannot write B or drain A queue`() = runFixture {
        ready()
        val old = runtime.favoriteCallbacks("A")!!
        offlineWrites = true
        old.cards!!(listOf("major-00"))
        waitFor { result(cards) is FavoriteEditStatus.Pending }
        offlineWrites = false
        session.signIn("example@example.com", "example-password")
        waitFor { runtime.snapshot.value is Loadable.Ready && snapshot().uid == "B" }
        val count = requests.size
        old.cards!!(listOf("major-00")); runtime.retryFavoriteEdits("A")
        delay(25)
        assertEquals(count, requests.size); assertTrue(puts().isEmpty())
        assertNotNull(queue.read("A", cards)); assertNull(queue.read("B", cards))
        assertTrue(runtime.favoriteSaves.value.isEmpty())
    }

    @Test fun `account reset cancels suspended save and never publishes old completion`() = runFixture {
        ready()
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        beforePut = { started.complete(Unit); gate.await() }
        runtime.favoriteCallbacks("A")!!.cards!!(listOf("major-00"))
        started.await()
        session.signOut()
        waitFor { runtime.snapshot.value == Loadable.Idle }
        gate.complete(Unit)
        delay(25)
        assertTrue(runtime.favoriteSaves.value.isEmpty())
        assertNull(runtime.favoriteCallbacks("A")); assertNotNull(queue.read("A", cards))
    }

    @Test fun `private baseline read failure disables editing instead of assuming empty`() = runFixture {
        failPrivateRead = true
        runtime.start()
        waitFor { runtime.snapshot.value is Loadable.Ready && runtime.favoriteSource.value is Loadable.Failed }
        assertEquals(Loadable.Failed(AccountFailure.Offline), runtime.favoriteSource.value)
        assertNull(runtime.favoriteCallbacks("A")); assertTrue(puts().isEmpty())
    }

    @Test fun `unpublished achievements have no edit callback and no simulated ownership`() = runFixture {
        published = false
        ready()
        assertNotNull(runtime.favoriteCallbacks("A")!!.cards)
        assertNull(runtime.favoriteCallbacks("A")!!.achievements)
    }

    @Test fun `baseline parser distinguishes absence explicit empty and all malformed responses`() {
        assertEquals(AccountResult.Ok(AccountFavoriteBaseline(null, null)), parseAccountFavoriteBaseline("""{"name":"Example"}"""))
        assertEquals(AccountResult.Ok(AccountFavoriteBaseline(emptyList(), emptyList())), parseAccountFavoriteBaseline("""{"cardFavorites":[],"achievementFavorites":[]}"""))
        assertEquals(AccountResult.Ok(AccountFavoriteBaseline(null, null)), parseAccountFavoriteBaseline(null))
        for (bad in listOf("{}", "[]", "broken", """{"cardFavorites":null}""", """{"cardFavorites":["a","a"]}""", """{"achievementFavorites":[5]}"""))
            assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), parseAccountFavoriteBaseline(bad))
    }
}
