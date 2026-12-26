package olenastudy.app.data.account

import olenastudy.app.domain.profile.AvatarComposition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublicLookTest {
    private val red = AvatarComposition(clothes = 1)
    private val blue = AvatarComposition(clothes = 2)

    @Test fun publicaOQueMudouNesteAparelho() {
        assertEquals(AvatarChoice.Publish(red), chooseAvatar("ana", red, null, null, null))
        assertEquals(AvatarChoice.Publish(blue), chooseAvatar("ana", blue, red, "ana", red.encode()))
        assertEquals(AvatarChoice.Keep, chooseAvatar("ana", red, red, "ana", red.encode()))
        assertEquals(AvatarChoice.Keep, chooseAvatar("ana", null, null, null, null))
    }

    @Test fun recebeOTrocadoEmOutroCelularENaoLevaODeUmaContaParaOutra() {
        assertEquals(AvatarChoice.Adopt(blue), chooseAvatar("ana", red, blue, "ana", red.encode()))
        assertEquals(AvatarChoice.Adopt(blue), chooseAvatar("bia", red, blue, "ana", red.encode()))
        assertEquals(AvatarChoice.Adopt(blue), chooseAvatar("ana", null, blue, null, null))
    }

    @Test fun oPerfilLeOPersonagemEOResumoEIgnoraOQueNaoEntende() {
        fun feed(extra: String) = SocialFeedParser.parseFeed("""{"self":{"username":"ana","name":"Ana","photoUrl":"/profile-avatars/helena.webp","followers":0,"following":0,"followsYou":false,"followed":false,"shared":true$extra}}""")!!.self
        val full = feed(""","avatar":"${red.encode()}","showcase":{"streak":6,"elo":820,"xp":70}""")
        assertEquals(red, full.avatar)
        assertEquals(red, full.toPerson().avatar)
        assertEquals(ProfileShowcase(6, 820, 70), full.showcase)
        val odd = feed(""","avatar":"av9","showcase":{"streak":"x"}""")
        assertNull(odd.avatar)
        assertNull(odd.showcase)
    }

    @Test fun oPerfilPublicoLevaONomeEACapaGravadosNaConta() {
        val published = SocialFeedParser.parseFeed("""{"self":{"username":"ana","name":"ana","photoUrl":"/profile-avatars/helena.webp","followers":0,"following":0,"followsYou":false,"followed":false,"shared":true}}""")!!.self
        val own = AccountIdentity.parse("""{"name":" Ana Lima ","photoUrl":"/profile-avatars/alice.svg"}""")
        val next = publicSelf(published, own)
        assertEquals("Ana Lima", next.name)
        assertEquals("alice", next.avatarId)
        assertEquals(published.coverId, next.coverId)
        assertEquals(published, publicSelf(published, AccountIdentity.parse(null)))
        assertEquals(published, publicSelf(published, null))
    }

    @Test fun oNomeSoEPerguntadoAQuemNaoTemNenhum() {
        assertNull(knownName(null, "Ana", "ana"))
        assertEquals("Ana", knownName("", "Ana", "ana"))
        assertEquals("", knownName("", "ana", "ana"))
        assertEquals("Bia", knownName("Bia", "Ana", "ana"))
    }

    @Test fun oXpDaEstradaGuardadoNoAparelhoEntraNoTotal() {
        val account = """{"total":100,"receipts":["math:a"],"legacy":0,"legacyReceipts":[],"rewards":{"math:a":100}}"""
        val device = """{"total":140,"receipts":["math:a","plan:cnh:1"],"legacy":0,"legacyReceipts":[],"rewards":{"math:a":100,"plan:cnh:1":40}}"""
        assertEquals(100L, AccountXp.total(account, null))
        assertEquals(140L, AccountXp.total(account, null, device))
    }
}
