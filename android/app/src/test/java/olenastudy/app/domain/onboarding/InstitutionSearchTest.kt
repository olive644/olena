package olenastudy.app.domain.onboarding

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstitutionSearchTest {
    private val lines =
        sequenceOf(
            "ESCOLA UM\tAlta Floresta D'Oeste\tRO\t",
            "COLÉGIO DOIS\tSão Paulo\tSP\tCD",
            "ESCOLA TRÊS\tSão José\tSP\t",
            "ESCOLA QUATRO\tRecife\tPE\t",
        )

    @Test fun recommended_list_has_one_institution_per_state() {
        val found = InstitutionSearch.search(lines, "", "")
        assertEquals(listOf("RO", "SP", "PE"), found.map { it.state })
        assertEquals("ESCOLA TRÊS", InstitutionSearch.search(lines, "tres", "").first().name)
    }

    @Test fun search_ignores_accents_and_case_and_matches_acronym_and_state() {
        assertEquals(listOf("COLÉGIO DOIS"), InstitutionSearch.search(lines, "colegio", "sao paulo").map { it.name })
        assertEquals(listOf("COLÉGIO DOIS"), InstitutionSearch.search(lines, "cd", "").map { it.name })
        assertEquals(listOf("COLÉGIO DOIS", "ESCOLA TRÊS"), InstitutionSearch.search(lines, "", "sp").map { it.name })
        assertEquals("COLÉGIO DOIS · CD", InstitutionSearch.search(lines, "cd", "").first().title)
    }

    @Test fun search_stops_at_eight_results() {
        val many = (1..30).asSequence().map { "ESCOLA $it\tCidade\tSP\t" }
        assertEquals(8, InstitutionSearch.search(many, "escola", "").size)
    }

    @Test fun bundled_catalogs_are_readable() {
        val schools = File("src/main/assets/onboarding/schools.tsv")
        val universities = File("src/main/assets/onboarding/universities.tsv")
        assertTrue(schools.length() > 1_000_000)
        val recommended = schools.useLines { InstitutionSearch.search(it, "", "") }
        assertEquals(8, recommended.size)
        assertEquals(8, recommended.map { it.state }.toSet().size)
        assertTrue(universities.useLines { InstitutionSearch.search(it, "", "") }.isNotEmpty())
    }
}
