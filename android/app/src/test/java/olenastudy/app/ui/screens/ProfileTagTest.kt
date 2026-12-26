package olenastudy.app.ui.screens

import kotlinx.serialization.json.Json
import olenastudy.app.data.account.SocialFeedParser
import olenastudy.app.domain.profile.ProfileTag
import olenastudy.app.domain.profile.ProfileTagColor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ProfileTagTest {
    private fun tags(json: String) = SocialFeedParser.profile(Json.parseToJsonElement(
        """{"username":"ana","name":"Ana","photoUrl":"/profile-avatars/alice.svg","followers":0,"following":0,"followsYou":false,"followed":false,"shared":true,"tags":$json}"""))!!.tags

    @Test fun `le as etiquetas da conta e ignora so as que nao entende`() {
        assertEquals(listOf(ProfileTag("MODERAÇÃO", ProfileTagColor.Green)),
            tags("""[{"text":"MODERAÇÃO","color":"verde"},{"text":"X","color":"neon"},{"color":"roxo"},3]"""))
        assertEquals(emptyList<ProfileTag>(), tags("\"x\""))
    }

    @Test fun `junta com as fixas sem repetir o texto`() {
        val labels = ProfileShareLabel.of("miauyw", listOf(ProfileTag("CREKS", ProfileTagColor.Pink), ProfileTag("PARCEIRO", ProfileTagColor.Orange)))
        assertEquals(listOf("CREKS", "PARCEIRO"), labels.map { it.text })
        assertEquals(ProfileShareLabel.Creks, labels.first())
    }

    @Test fun `as cores sao as mesmas do servidor`() {
        val line = Regex("(\\w+): \\{ label: \"[^\"]+\", face: \"#(\\w+)\", ink: \"#(\\w+)\", shade: \"#(\\w+)\" }")
        val server = line.findAll(File("../../src/domain/profile-tags.ts").readText()).map { it.groupValues.drop(1) }.toList()
        fun hex(color: Long) = "%06x".format(color and 0xFFFFFF)
        assertEquals(server, ProfileTagColor.entries.map { listOf(it.id, hex(it.face), hex(it.ink), hex(it.shade)) })
    }
}
