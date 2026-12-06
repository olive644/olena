package olenastudy.app.ui.screens

import olenastudy.app.data.account.SocialProfileStreaks
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.domain.profile.AvatarCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendPracticesTest {
    private val catalog = listOf(
        AchievementEntry("rounds-1", "math", "mathematics-rounds", name = "M1", target = 1),
        AchievementEntry("rounds-50", "math", "mathematics-rounds", name = "M50", target = 50),
        AchievementEntry("english-rounds-1", "english", "english-rounds", name = "E1", target = 1),
        AchievementEntry("english-rounds-10", "english", "english-rounds", name = "E10", target = 10),
    )
    private fun published(vararg ids: String) = AchievementCollection(earned = ids.associateWith { null })

    @Test fun `praticando da pessoa visitada vem das conquistas de rodadas publicadas, da maior para a menor`() {
        val ranked = friendPractices(catalog, published("rounds-1", "english-rounds-1", "english-rounds-10"), null)
        assertEquals(listOf(FriendPractice(PracticeSubject.English, 10, 0), FriendPractice(PracticeSubject.Mathematics, 1, 0)), ranked)
    }

    @Test fun `quem nunca praticou uma ilha fica sem praticando`() {
        assertTrue(friendPractices(catalog, published(), null).isEmpty())
        assertTrue(friendPractices(catalog, published(), SocialProfileStreaks(pomodoro = 5, timer = 2, islands = 0)).isEmpty())
    }

    @Test fun `sequencia recente sem conquista ainda conta como pratica`() {
        assertEquals(listOf(FriendPractice(PracticeSubject.Mathematics, 0, 3)),
            friendPractices(catalog, published(), SocialProfileStreaks(pomodoro = 0, timer = 0, islands = 3)))
    }

    @Test fun `avatar de outra pessoa e sorteado pelo arroba e sempre o mesmo`() {
        assertEquals(AvatarCatalog.forPerson("ana.exemplo"), AvatarCatalog.forPerson("ana.exemplo"))
        assertNotEquals(AvatarCatalog.forPerson("ana.exemplo"), AvatarCatalog.forPerson("bia.exemplo"))
        val avatar = AvatarCatalog.forPerson("ana.exemplo")
        assertEquals(avatar, avatar.normalized())
        // Tom de pele humano, nunca um dos de fantasia (azul, menta, lilás).
        (1..40).forEach { assertTrue(AvatarCatalog.forPerson("pessoa$it").skin in AvatarCatalog.HUMAN_SKINS) }
    }

    @Test fun `nas listas dos outros o proprio usuario aparece com o avatar que montou`() {
        val mine = AvatarCatalog.forPerson("qualquer").copy(hair = 3)
        assertEquals(mine, personAvatarFor("eu.exemplo", "eu.exemplo", mine))
        assertEquals(AvatarCatalog.forPerson("ana.exemplo"), personAvatarFor("ana.exemplo", "eu.exemplo", mine))
        assertEquals(AvatarCatalog.forPerson("eu.exemplo"), personAvatarFor("eu.exemplo", null, mine))
    }
}
