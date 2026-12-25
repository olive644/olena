package olenastudy.app.data.english

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import olenastudy.app.data.account.SocialFeedData
import olenastudy.app.data.account.SocialProfileData
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** O publicador só acrescenta, respeita o dono dos contadores, o limite de frequência e a falta de login ou de rede. */
class EnglishAchievementPublisherTest {
    private fun profile(achievements: List<String>?, shared: Boolean = true) = SocialProfileData(
        username = "ana", name = "Ana", avatarId = "helena", followers = 0, following = 0, followsYou = false, followed = false,
        shared = shared, achievements = achievements, achievementDates = achievements.orEmpty().associateWith { 111L },
    )

    private class Local(var earned: Map<String, Long>) : EnglishAchievementLocal {
        var owner: String? = null
        override fun earned() = earned
        override fun bindOwner(uid: String) {
            if (owner != null && owner != uid) earned = emptyMap()
            owner = uid
        }
    }

    private class Remote(var self: SocialProfileData) : EnglishAchievementRemote {
        var feedFailure: AccountFailure? = null
        var publishFailure: AccountFailure? = null
        val published = mutableListOf<Triple<SocialProfileData, Set<String>, Map<String, Long>>>()
        override suspend fun feed(): AccountResult<SocialFeedData> = feedFailure?.let { AccountResult.Err(it) } ?: AccountResult.Ok(SocialFeedData(self))
        override suspend fun publish(self: SocialProfileData, ids: Set<String>, dates: Map<String, Long>): AccountResult<SocialFeedData> {
            publishFailure?.let { return AccountResult.Err(it) }
            published += Triple(self, ids, dates)
            this@Remote.self = self.copy(achievements = ids.toList(), achievementDates = dates)
            return AccountResult.Ok(SocialFeedData(this@Remote.self))
        }
    }

    private val state = MutableStateFlow<AccountState>(AccountState.SignedIn("ana", null))
    private var now = 1_000_000L
    private fun publisher(local: Local, remote: Remote) = EnglishAchievementPublisher(local, remote, state, clock = { now }, minGapMs = 60_000)

    @Test fun adds_new_goals_to_the_published_list_and_never_removes() = runBlocking {
        val remote = Remote(profile(listOf("correct-1", "islands-1")))
        val local = Local(mapOf("english-correct-1" to 500L, "english-rounds-1" to 600L))
        assertEquals(EnglishPublishStatus.Published, publisher(local, remote).syncNow())
        val (_, ids, dates) = remote.published.single()
        assertEquals(setOf("correct-1", "islands-1", "english-correct-1", "english-rounds-1"), ids)
        // As datas antigas continuam e só as novas entram.
        assertEquals(111L, dates["correct-1"])
        assertEquals(500L, dates["english-correct-1"])
    }

    @Test fun nothing_new_does_not_ask_the_server_again() = runBlocking {
        val remote = Remote(profile(null))
        val local = Local(mapOf("english-correct-1" to 5L))
        val sync = publisher(local, remote)
        assertEquals(EnglishPublishStatus.Published, sync.syncNow())
        now += 120_000
        remote.feedFailure = AccountFailure.NotSignedIn
        assertEquals(EnglishPublishStatus.UpToDate, sync.syncNow())
        remote.feedFailure = null
        local.earned = local.earned + ("english-rounds-1" to 6L)
        assertEquals(EnglishPublishStatus.Published, sync.syncNow())
        assertEquals(setOf("english-correct-1", "english-rounds-1"), remote.published.last().second)
    }

    @Test fun never_published_list_starts_from_the_app_goals() = runBlocking {
        val remote = Remote(profile(null))
        assertEquals(EnglishPublishStatus.Published, publisher(Local(mapOf("english-correct-1" to 5L)), remote).syncNow())
        assertEquals(setOf("english-correct-1"), remote.published.single().second)
    }

    @Test fun nothing_is_sent_when_the_account_already_has_them() = runBlocking {
        val remote = Remote(profile(listOf("english-correct-1", "correct-1")))
        assertEquals(EnglishPublishStatus.UpToDate, publisher(Local(mapOf("english-correct-1" to 5L)), remote).syncNow())
        assertTrue(remote.published.isEmpty())
    }

    @Test fun sharing_state_is_passed_through_unchanged() = runBlocking {
        val remote = Remote(profile(emptyList(), shared = false))
        publisher(Local(mapOf("english-correct-1" to 5L)), remote).syncNow()
        assertEquals(false, remote.published.single().first.shared)
    }

    @Test fun without_login_nothing_is_read_or_sent() = runBlocking {
        state.value = AccountState.SignedOut
        val remote = Remote(profile(null))
        assertEquals(EnglishPublishStatus.SignedOut, publisher(Local(mapOf("english-correct-1" to 5L)), remote).syncNow())
        assertTrue(remote.published.isEmpty())
    }

    @Test fun counters_of_another_account_are_never_published_to_this_one() = runBlocking {
        val local = Local(mapOf("english-correct-1" to 5L)).also { it.owner = "bia" }
        val remote = Remote(profile(null))
        assertEquals(EnglishPublishStatus.Nothing, publisher(local, remote).syncNow())
        assertTrue(remote.published.isEmpty())
    }

    @Test fun offline_or_refused_is_reported_not_faked() = runBlocking {
        val remote = Remote(profile(null)).apply { feedFailure = AccountFailure.Offline }
        val sync = publisher(Local(mapOf("english-correct-1" to 5L)), remote)
        assertEquals(EnglishPublishStatus.Pending, sync.syncNow())
        now += 61_000
        remote.feedFailure = null
        remote.publishFailure = AccountFailure.Forbidden
        assertEquals(EnglishPublishStatus.Failed, sync.syncNow())
        assertTrue(remote.published.isEmpty())
    }

    @Test fun attempts_are_rate_limited() = runBlocking {
        val remote = Remote(profile(null))
        val local = Local(mapOf("english-correct-1" to 5L))
        val sync = publisher(local, remote)
        assertEquals(EnglishPublishStatus.Published, sync.syncNow())
        local.earned = local.earned + ("english-rounds-1" to 6L)
        assertEquals(EnglishPublishStatus.Pending, sync.syncNow())
        assertEquals(1, remote.published.size)
        now += 61_000
        assertEquals(EnglishPublishStatus.Published, sync.syncNow())
    }

    @Test fun a_list_overwritten_elsewhere_is_restored_on_the_next_check() = runBlocking {
        val remote = Remote(profile(null))
        val sync = publisher(Local(mapOf("english-correct-1" to 5L)), remote)
        assertEquals(EnglishPublishStatus.Published, sync.syncNow())
        remote.self = profile(null)
        now += 31 * 60_000
        assertEquals(EnglishPublishStatus.Published, sync.syncNow())
        assertEquals(setOf("english-correct-1"), remote.published.last().second)
    }
}
