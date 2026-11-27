package olenastudy.app.data.account

import org.junit.Assert.*
import org.junit.Test

class AccountIdentityTest {
    @Test fun absence_is_distinct_from_invalid_json() {
        assertNotNull(AccountIdentity.parse(null))
        for (raw in listOf("[]", "null", "false", "broken")) assertNull(raw, AccountIdentity.parse(raw))
    }
    @Test fun identity_uses_original_web_fields_and_avatar_aliases() {
        val value = AccountIdentity.parse("""{"name":" Example ","username":"example","photoUrl":"/profile-avatars/soso-estrelinha.svg","bio":"Bio","pronouns":"Elu/delu","socialLinks":["https://github.com/example"],"frame":"pride","cover":"helena","background":"paper","xpLedger":{"total":100}}""")!!
        assertEquals("Example", value.info.name)
        assertEquals("example", value.info.username)
        assertEquals("Bio", value.info.bio)
        assertEquals("Elu/delu", value.info.pronouns)
        assertEquals(listOf("https://github.com/example"), value.info.socialLinks)
        assertEquals("soso", value.look.avatarId)
        assertEquals("pride", value.look.frameId)
        assertFalse(value.baseline.containsKey("xpLedger"))
    }
    @Test fun malformed_optional_fields_follow_web_fallbacks() {
        val value = AccountIdentity.parse("""{"name":42,"photoUrl":"https://example.com/helena.webp","frame":"unknown","socialLinks":[42,"https://github.com/example"]}""")!!
        assertEquals("", value.info.name)
        assertEquals("helena", value.look.avatarId)
        assertEquals("none", value.look.frameId)
        assertEquals(1, value.info.socialLinks.size)
    }
    @Test fun explicit_empty_fields_remain_empty() {
        val value = AccountIdentity.parse("""{"bio":"","socialLinks":[],"frame":"none"}""")!!
        assertEquals("", value.info.bio)
        assertTrue(value.info.socialLinks.isEmpty())
        assertTrue(value.baseline.containsKey("bio"))
        assertFalse(value.baseline.containsKey("name"))
    }
    @Test fun every_original_avatar_maps_to_android_catalog() {
        for ((file, id) in listOf("anonha-panda.svg" to "anonha", "moguel-porquinho.svg" to "moguel", "teco.webp" to "teco", "alice.svg" to "alice")) {
            assertEquals(id, AccountIdentity.parse("""{"photoUrl":"/profile-avatars/$file"}""")!!.look.avatarId)
        }
    }
}
