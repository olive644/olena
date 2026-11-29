package olenastudy.app.ui.focus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import olenastudy.app.OlenaApplication
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Leitura da conta já conectada pela pessoa. Não concede itens, edita perfil ou envia ações sociais. */
@RunWith(AndroidJUnit4::class)
class AccountReadDeviceTest {
    private fun report(message: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply { putString("stream", "$message\n") })
    }

    @Test fun queued_favorite_baselines_are_compared_without_writes_or_queue_changes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val session = (context.applicationContext as OlenaApplication).account.session
        session.restore()
        val signedIn = session.state.value as? AccountState.SignedIn
            ?: error("Entre com Google antes desta leitura")
        val queue = olenastudy.app.data.account.FileFavoriteEditQueue(
            java.io.File(context.noBackupFilesDir, "account-favorite-edits"),
        )
        val before = olenastudy.app.data.account.FavoriteField.entries.associateWith { queue.read(signedIn.uid, it) }
        val config = olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig()
        val bounded = olenastudy.app.data.account.ProfileStateReadTransport(config, olenastudy.app.data.network.UrlConnectionTransport())
        var reads = 0
        val transport = object : olenastudy.app.data.network.HttpTransport {
            override suspend fun execute(request: olenastudy.app.data.network.HttpRequest): olenastudy.app.data.network.HttpResponse {
                check(request.method == "GET") { "Diagnostico recusa gravacoes" }
                return bounded.execute(request).also {
                    reads++
                    report("Queue baseline read: HTTP=${it.status}, bytes=${it.body.toByteArray(Charsets.UTF_8).size}")
                    val tag = it.headers.entries.firstOrNull { entry -> entry.key.equals("ETag", true) }?.value
                    report("Queue ETag shape: present=${tag != null}, length=${tag?.length}, " +
                        "quoted=${tag?.let { value -> value.startsWith('\"') && value.endsWith('\"') }}, " +
                        "printableAscii=${tag?.all { char -> char.code in 33..126 }}, weak=${tag?.startsWith("W/")}")
                }
            }
        }
        val result = olenastudy.app.data.account.ProfileEditCas(config, transport, session, System::currentTimeMillis)
            .update(signedIn.uid) { profile, _, etag ->
                assertTrue("ETag retornado pelo Firebase foi descartado", etag != null)
                for ((field, edit) in before) {
                    if (edit == null) {
                        report("Queue decision $field: pending=false")
                        continue
                    }
                    fun ids(value: List<String>) = kotlinx.serialization.json.JsonArray(value.map { kotlinx.serialization.json.JsonPrimitive(it) })
                    val current = profile[field.wire]
                    val alreadyApplied = current == ids(edit.ids)
                    val baselineMatches = current == edit.baseline?.let(::ids)
                    val outcome = when {
                        alreadyApplied -> "already-applied"
                        !baselineMatches -> "baseline-conflict-before-PUT"
                        etag == null -> "missing-etag-before-PUT"
                        else -> "baseline-matches-eligibility-not-evaluated"
                    }
                    report("Queue decision $field: pending=true, desiredCount=${edit.ids.size}, baselineCount=${edit.baseline?.size}, " +
                        "alreadyApplied=$alreadyApplied, baselineMatches=$baselineMatches, etagPresent=${etag != null}, outcome=$outcome")
                }
                // Always stop before PUT. This is a sentinel, not an observed HTTP 412.
                olenastudy.app.data.account.ProfilePatchDecision.Reject(olenastudy.app.data.account.FavoriteEditIssue.Conflict)
            }
        assertTrue("Preflight: $result", result == AccountResult.Ok(olenastudy.app.data.account.FavoriteEditStatus.Rejected(olenastudy.app.data.account.FavoriteEditIssue.Conflict)))
        assertTrue("Nenhuma leitura feita", reads > 0)
        assertTrue("Conta mudou", session.state.value == signedIn)
        assertTrue("Fila mudou durante o diagnostico", before == before.keys.associateWith { queue.read(signedIn.uid, it) })
    }

    @Test fun favorite_retry_preflight_reads_state_without_replaying_writes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val session = (context.applicationContext as OlenaApplication).account.session
        session.restore()
        val signedIn = session.state.value
        assertTrue("Entre com Google antes desta leitura", signedIn is AccountState.SignedIn)
        var shape = "sem resposta"
        val config = olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig()
        val bounded = olenastudy.app.data.account.ProfileStateReadTransport(config, olenastudy.app.data.network.UrlConnectionTransport())
        val transport = object : olenastudy.app.data.network.HttpTransport {
            override suspend fun execute(request: olenastudy.app.data.network.HttpRequest): olenastudy.app.data.network.HttpResponse {
                check(request.method == "GET") { "Diagnostico recusa gravacoes" }
                return try {
                    bounded.execute(request).also {
                        shape = "HTTP=${it.status}, bytes=${it.body.toByteArray(Charsets.UTF_8).size}"
                    }
                } catch (failure: olenastudy.app.data.network.NetworkException) {
                    shape = "transport=${failure.failure}"
                    throw failure
                }
            }
        }
        val result = olenastudy.app.data.account.ProfileEditCas(
            config, transport, session, System::currentTimeMillis,
        ).update((signedIn as AccountState.SignedIn).uid) { _, _, _ ->
            // Reject before PUT even when the real queue contains a pending intent. Never read/write/clear that queue.
            olenastudy.app.data.account.ProfilePatchDecision.Reject(olenastudy.app.data.account.FavoriteEditIssue.Conflict)
        }
        report("Favorite retry preflight: failure=${(result as? AccountResult.Err)?.failure}, outcome=${(result as? AccountResult.Ok)?.value}; $shape")
        val expected = AccountResult.Ok(olenastudy.app.data.account.FavoriteEditStatus.Rejected(olenastudy.app.data.account.FavoriteEditIssue.Conflict))
        assertTrue("Preflight de favoritos: ${(result as? AccountResult.Err)?.failure}; $shape", result == expected)
        assertTrue("Conta mudou durante o preflight", session.state.value == signedIn)
    }
    @Test fun followers_and_following_read_for_the_signed_in_owner() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as OlenaApplication
        val account = app.account
        account.session.restore()
        val signedIn = withTimeout(30_000) { account.session.state.first { it !is AccountState.Restoring } }
        assertTrue("Entre com Google antes desta leitura", signedIn is AccountState.SignedIn)
        var responseShape = "sem resposta"
        val transport = object : olenastudy.app.data.network.HttpTransport {
            override suspend fun execute(request: olenastudy.app.data.network.HttpRequest): olenastudy.app.data.network.HttpResponse {
                val response = try { olenastudy.app.data.network.UrlConnectionTransport().execute(request) }
                    catch (failure: olenastudy.app.data.network.NetworkException) {
                        throw AssertionError("Amigos, transporte: ${failure.failure}")
                    }
                // Only shape and size, never names, ids, tokens, URLs or response contents.
                val root = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(response.body) }.getOrNull()
                val obj = root as? kotlinx.serialization.json.JsonObject
                val connections = obj?.get("connections") as? kotlinx.serialization.json.JsonObject
                val people = connections?.get("people") as? kotlinx.serialization.json.JsonArray
                responseShape = "HTTP=${response.status}, bytes=${response.body.toByteArray(Charsets.UTF_8).size}, " +
                    "object=${obj != null}, selfObject=${obj?.get("self") is kotlinx.serialization.json.JsonObject}, " +
                    "connectionsObject=${connections != null}, peopleCount=${people?.size}, " +
                    "invalidPeople=${people?.count { olenastudy.app.data.account.SocialFeedParser.profile(it) == null }}"
                return response
            }
        }
        val social = olenastudy.app.data.account.ProfileSocialApi(
            olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig(), transport, account.session,
        )
        val feed = social.feed()
        assertTrue("Feed: ${(feed as? AccountResult.Err)?.failure}; $responseShape", feed is AccountResult.Ok)
        val owner = (feed as AccountResult.Ok).value.self.username
        for (kind in listOf("followers", "following")) {
            val result = social.connections(kind, owner)
            assertTrue("Lista $kind: ${(result as? AccountResult.Err)?.failure}; $responseShape", result is AccountResult.Ok)
        }
        assertTrue("Conta mudou durante a leitura", account.session.state.value == signedIn)
    }

    @Test fun private_favorite_source_is_not_misdiagnosed_as_a_friends_list_failure() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as OlenaApplication
        val account = app.account
        account.session.restore()
        val signedIn = withTimeout(30_000) { account.session.state.first { it !is AccountState.Restoring } }
        assertTrue("Entre com Google antes desta leitura", signedIn is AccountState.SignedIn)
        var responseShape = "sem resposta"
        val transport = object : olenastudy.app.data.network.HttpTransport {
            override suspend fun execute(request: olenastudy.app.data.network.HttpRequest): olenastudy.app.data.network.HttpResponse {
                val response = try { olenastudy.app.data.network.UrlConnectionTransport().execute(request) }
                    catch (failure: olenastudy.app.data.network.NetworkException) {
                        throw AssertionError("Favoritos privados, transporte: ${failure.failure}")
                    }
                val wire = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(response.body) }.getOrNull()
                val raw = (wire as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
                val obj = raw?.let { runCatching { kotlinx.serialization.json.Json.parseToJsonElement(it) }.getOrNull() } as? kotlinx.serialization.json.JsonObject
                fun shape(key: String): String = when (val field = obj?.get(key)) {
                    null -> "absent"
                    kotlinx.serialization.json.JsonNull -> "null"
                    is kotlinx.serialization.json.JsonArray -> {
                        val ids = field.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { value -> value.isString }?.content }
                        val invalidIds = ids.count { it.length !in 1..128 || !Regex("^[A-Za-z0-9_-]+$").matches(it) }
                        "array(size=${field.size},strings=${ids.size},unique=${ids.distinct().size},invalidIds=$invalidIds)"
                    }
                    else -> "not-array"
                }
                responseShape = "HTTP=${response.status}, bytes=${response.body.toByteArray(Charsets.UTF_8).size}, " +
                    "RESTstring=${raw != null}, object=${obj != null}, empty=${obj?.isEmpty()}, " +
                    "cards=${shape("cardFavorites")}, achievements=${shape("achievementFavorites") }"
                return response
            }
        }
        val api = olenastudy.app.data.account.AccountStateApi(
            olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig(),
            transport, account.session,
        )
        val result = olenastudy.app.data.account.readAccountFavoriteBaseline((signedIn as AccountState.SignedIn).uid, account.session, api)
        assertTrue("Fonte privada de favoritos (nao lista de amigos): ${(result as? AccountResult.Err)?.failure}; $responseShape", result is AccountResult.Ok)
    }

    @Test fun queued_profile_intents_can_be_read_without_retrying_writes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val session = (context.applicationContext as OlenaApplication).account.session
        session.restore()
        val signedIn = session.state.value
        assertTrue("Entre com Google antes desta leitura", signedIn is AccountState.SignedIn)
        val editor = olenastudy.app.data.account.AccountProfileEdits.create(
            context, olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig(),
            olenastudy.app.data.network.UrlConnectionTransport(), session,
        )
        for (field in olenastudy.app.data.account.FavoriteField.entries) {
            val result = editor.pending((signedIn as AccountState.SignedIn).uid, field)
            report("Favorite queue $field: failure=${(result as? AccountResult.Err)?.failure}, pending=${(result as? AccountResult.Ok)?.value != null}")
            assertTrue("Fila local de favoritos, $field: ${(result as? AccountResult.Err)?.failure}", result is AccountResult.Ok)
        }
        // AccountIdentityActions uses filesDir, not the factory's noBackupFilesDir queue.
        val identity = runCatching {
            olenastudy.app.data.account.FileIdentityEditQueue(java.io.File(context.filesDir, "account-identity-edits"))
                .read((signedIn as AccountState.SignedIn).uid)
        }
        report("Identity queue: readable=${identity.isSuccess}, pending=${identity.getOrNull() != null}")
        assertTrue("Fila local de identidade nao pode ser lida", identity.isSuccess)
    }

    @Test fun encrypted_session_restores_and_profile_sections_load_for_its_owner() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as OlenaApplication
        val account = app.account
        // Restore only the session. Starting AccountRuntime would also retry queued writes.
        account.session.restore()
        val session = withTimeout(30_000) { account.session.state.first { it !is AccountState.Restoring } }
        assertTrue("Entre com Google no aplicativo antes desta verificação", session is AccountState.SignedIn)
        val config = olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig()
        val transport = olenastudy.app.data.network.UrlConnectionTransport()
        val workspace = olenastudy.app.data.account.AccountWorkspaceStreakApi(config, account.session)
        val repository = olenastudy.app.data.account.AccountDataRepository(
            account.session, olenastudy.app.data.account.ProfileSocialApi(config, transport, account.session),
            olenastudy.app.data.account.AccountStateApi(config, transport, account.session), workspace::read,
        )
        val result = withTimeout(60_000) { repository.load() }
        assertTrue("Não foi possível carregar as seções da conta", result is AccountResult.Ok)
        val snapshot = (result as AccountResult.Ok).value
        assertTrue("Resposta de outra conta foi recusada", snapshot.uid == (session as AccountState.SignedIn).uid)
        assertTrue("Falha ao ler perfil social: ${(snapshot.profile as? AccountResult.Err)?.failure}", snapshot.profile is AccountResult.Ok)
        assertTrue("Fonte de identidade privada (nao lista de amigos): ${(snapshot.identity as? AccountResult.Err)?.failure}", snapshot.identity is AccountResult.Ok)
        assertTrue("Falha ao ler XP: ${(snapshot.xp as? AccountResult.Err)?.failure}", snapshot.xp is AccountResult.Ok)
        assertTrue("Falha ao ler inventário: ${(snapshot.cards as? AccountResult.Err)?.failure}", snapshot.cards is AccountResult.Ok)
        assertTrue("Falha ao ler conquistas publicadas: ${(snapshot.achievements as? AccountResult.Err)?.failure}", snapshot.achievements is AccountResult.Ok)
        if (snapshot.streaks is AccountResult.Err) {
            val transport = object : olenastudy.app.data.network.HttpTransport {
                override suspend fun execute(request: olenastudy.app.data.network.HttpRequest): olenastudy.app.data.network.HttpResponse =
                    try { olenastudy.app.data.network.UrlConnectionTransport().execute(request) }
                    catch (failure: olenastudy.app.data.network.NetworkException) {
                        throw AssertionError("Fonte de streak, transporte: ${failure.failure}")
                    }
            }
            val api = olenastudy.app.data.account.AccountStateApi(
                olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig(), transport, account.session,
            )
            for (key in olenastudy.app.data.account.AccountProfileStreaks.keys) {
                val result = api.readItem(key)
                assertTrue("Leitura de fonte de streak: ${key.substringBefore('.')}: ${(result as? AccountResult.Err)?.failure}", result is AccountResult.Ok)
                val raw = (result as AccountResult.Ok).value ?: continue
                val value = kotlinx.serialization.json.Json.parseToJsonElement(raw)
                if (key == olenastudy.app.data.account.AccountProfileStreaks.WORKSPACE_KEY) {
                    assertTrue("Workspace não é objeto", value is kotlinx.serialization.json.JsonObject)
                    val obj = value as kotlinx.serialization.json.JsonObject
                    assertTrue("Workspace sem focusSessions em lista", obj["focusSessions"] is kotlinx.serialization.json.JsonArray)
                    assertTrue("Workspace com practiceActivities fora de lista", "practiceActivities" !in obj || obj["practiceActivities"] is kotlinx.serialization.json.JsonArray)
                }
                if (key == olenastudy.app.data.account.AccountProfileStreaks.POMODORO_DAYS_KEY) assertTrue("Dias legados não são lista", value is kotlinx.serialization.json.JsonArray)
            }
        }
        assertTrue("Falha ao ler streaks: ${(snapshot.streaks as? AccountResult.Err)?.failure}", snapshot.streaks is AccountResult.Ok)
        assertTrue("Streaks de outra conta", (snapshot.streaks as AccountResult.Ok).value.valuesFor(snapshot.uid, System.currentTimeMillis()) != null)
    }
}
