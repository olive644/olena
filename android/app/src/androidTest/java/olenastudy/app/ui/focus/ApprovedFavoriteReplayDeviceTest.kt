package olenastudy.app.ui.focus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.OlenaApplication
import olenastudy.app.data.account.AccountConfigProvider
import olenastudy.app.data.account.AccountProfileEdits
import olenastudy.app.data.account.FavoriteField
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.UrlConnectionTransport
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Explicitly opt-in: this test may replay the owner's pending favorite edits, never other changes. */
@RunWith(AndroidJUnit4::class)
class ApprovedFavoriteReplayDeviceTest {
    @Test fun replay_only_the_reviewed_pending_favorite_selections() = runBlocking {
        assumeTrue("Explicit owner approval required", InstrumentationRegistry.getArguments().getString("approvedFavoriteReplay") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        fun report(message: String) = instrumentation.sendStatus(0, android.os.Bundle().apply { putString("stream", "$message\n") })
        val context = instrumentation.targetContext
        val session = (context.applicationContext as OlenaApplication).account.session
        session.restore()
        val owner = session.state.value as? AccountState.SignedIn ?: error("Sign in first")
        val config = AccountConfigProvider.fromBuildConfig()
        val network = UrlConnectionTransport()
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                check(request.method in setOf("GET", "PUT"))
                return network.execute(request).also { response ->
                    var error = ""
                    if (response.status !in 200..299) {
                        val obj = runCatching { Json.parseToJsonElement(response.body) as? JsonObject }.getOrNull()
                        error = (obj?.get("error") as? JsonPrimitive)?.content.orEmpty()
                            .replace(owner.uid, "<uid>").replace(config.databaseUrl, "<database>")
                            .replace(Regex("https?://\\S+"), "<url>")
                            .replace(Regex("eyJ[A-Za-z0-9_.-]+"), "<token>")
                            .filter { it.code in 32..126 }.take(256)
                    }
                    report("Replay transport: method=${request.method}, HTTP=${response.status}, bytes=${response.body.toByteArray().size}, error=$error")
                }
            }
        }
        val editor = AccountProfileEdits.create(context, config, transport, session)
        var success = true
        for (field in FavoriteField.entries) {
            val pending = editor.pending(owner.uid, field)
            assertTrue("Cannot read pending intent", pending is AccountResult.Ok)
            if ((pending as AccountResult.Ok).value == null) {
                report("Replay $field: no pending intent")
                continue
            }
            val result = editor.flush(owner.uid, field)
            report("Replay $field: $result")
            success = success && result == AccountResult.Ok(olenastudy.app.data.account.FavoriteEditStatus.Sent)
        }
        assertTrue("Reviewed favorite retry did not complete; see sanitized status", success)
    }
}
