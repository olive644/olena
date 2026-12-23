package olenastudy.app.domain.notifications

import olenastudy.app.data.account.SocialProfileData
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationRulesTest {
    @Test fun saudacao_respeita_as_viradas_do_dia() {
        assertEquals(listOf("Boa noite", "Bom dia", "Bom dia", "Boa tarde", "Boa tarde", "Boa noite", "Boa noite"),
            listOf(4, 5, 11, 12, 17, 18, 23).map(::greeting))
    }

    private fun person(name: String) = SocialProfileData(name, name, "helena", 0, 0, false, false, true)
    private fun follow(name: String, at: Long) = SocialNotice(person(name), at, false)

    @Test fun mais_de_tres_seguidores_viram_um_grupo() {
        val few = NotificationRules.groupNotices(listOf(follow("a", 1), follow("b", 2)))
        assertEquals(listOf("b", "a"), few.map { it.single().person.username })
        val many = (1..4).map { follow("p$it", it.toLong()) }
        assertEquals(1, NotificationRules.groupNotices(many).size)
        assertEquals(1, NotificationRules.unread(many))
    }

    @Test fun junta_atividades_do_mesmo_dia_com_o_maior_valor_e_ignora_as_pequenas() {
        fun item(id: String, value: Int, at: Long) =
            FeedActivity(SocialActivity(id, "focus", value, at), person("a"), false, emptyList())
        val grouped = NotificationRules.groupActivities(listOf(item("1", 30, 1_000), item("2", 20, 2_000), item("3", 5, 3_000)))
        assertEquals(listOf("2" to 30), grouped.map { it.activity.id to it.activity.value })
    }

    @Test fun novidades_somem_depois_de_48_horas() {
        val now = 200_000_000L
        val updates = listOf(SystemUpdate(2, "beta.2", "nova", now - 1000), SystemUpdate(1, "beta.1", "velha", now - 172_800_001))
        assertEquals(listOf(2), NotificationRules.recent(updates, now).map { it.id })
    }

    @Test fun grupo_de_seguidores_fala_os_nomes_num_balao_so() {
        val four = listOf("Ana", "Bia", "Caio", "Duda").mapIndexed { index, name -> follow(name, 10L - index) }
        assertEquals("Ana, Bia e mais 2 pessoas começaram a seguir você.", NotificationRules.groupText(four))
        assertEquals("Ana começou a seguir você.", NotificationRules.groupText(four.take(1)))
    }

    @Test fun configuracoes_escondem_o_tipo_desligado_e_nao_repetem_o_aviso() {
        val follow = follow("a", 1)
        val like = SocialNotice(person("b"), 2, false, "like", SocialActivity("1", "card", 1, 1))
        assertEquals(listOf(like), NotificationRules.allowed(listOf(follow, like), followers = false, activity = true))
        assertEquals(listOf(follow), NotificationRules.allowed(listOf(follow, like), followers = true, activity = false))
        assertEquals(listOf(follow), NotificationRules.fresh(listOf(follow, like), setOf(like.key)))
    }

    @Test fun marcos_mostram_o_degrau_e_o_recorde_ignora_dia_congelado() {
        assertEquals(Step(7, 14), Milestones.step(9, Milestones.streak))
        assertEquals(Step(null, 3), Milestones.step(0, Milestones.streak))
        val day = java.time.LocalDate.of(2026, 1, 1)
        assertEquals(3, Milestones.longestRun(setOf(day, day.plusDays(1), day.plusDays(3), day.plusDays(9)), setOf(day.plusDays(2))))
    }

    @Test fun saudacao_muda_com_a_hora_e_marco_so_avisa_quando_sobe() {
        assertEquals(listOf("Boa noite", "Bom dia", "Boa tarde", "Boa noite"), listOf(3, 8, 13, 19).map(::greeting))
        val (first, saved) = Milestones.newlyReached(emptyMap(), mapOf("x" to (9 to Milestones.streak), "y" to (null to Milestones.level)))
        assertEquals(emptyMap<String, Int>(), first)
        assertEquals(mapOf("x" to 7), saved)
        assertEquals(mapOf("x" to 14), Milestones.newlyReached(saved, mapOf("x" to (15 to Milestones.streak))).first)
    }
}
