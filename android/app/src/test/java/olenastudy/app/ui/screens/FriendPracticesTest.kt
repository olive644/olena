package olenastudy.app.ui.screens

import olenastudy.app.data.account.SocialProfileStreaks
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.domain.profile.AvatarComposition
import org.junit.Assert.assertEquals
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

    @Test fun `cada pessoa aparece com o personagem que publicou`() {
        val mine = AvatarComposition(hair = 3)
        val ana = AvatarComposition(clothes = 2, hair = 5)
        assertEquals(mine, personAvatarFor("eu.exemplo", "eu.exemplo", mine, ana))
        assertEquals(ana, personAvatarFor("ana.exemplo", "eu.exemplo", mine, ana))
        // Quem nunca montou o seu vê o padrão no próprio perfil, e é o padrão que os outros veem.
        assertEquals(AvatarComposition.Default, personAvatarFor("ana.exemplo", "eu.exemplo", mine))
        assertEquals(ana, personAvatarFor("eu.exemplo", null, mine, ana))
    }
}
