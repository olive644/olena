package olenastudy.app.data.account

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.ProfileStreaks
import olenastudy.app.domain.profile.StreakKind

/** Três leituras bem-sucedidas do MESMO uid. Nulo significa item ausente, nunca falha de rede. */
data class AccountStreakItems(
    val uid: String,
    val workspace: String?,
    val pomodoroDays: String?,
    /** Valor bruto de localStorage, sem aspas JSON adicionais. */
    val agendaZone: String?,
    /** Registro do perfil, onde a sequência única fica guardada. */
    val profile: String? = null,
)

/** Sem validador curricular, Inglês fica pendente em vez de inventar uma sequência ou um zero. */
data class AccountStreakValues(val streaks: List<ProfileStreak>, val pending: Set<StreakKind>)

/** Projeção imutável da conta, sem cache do aparelho e sem efeitos de rede, relógio ou gravação. */
class AccountStreakData internal constructor(
    val uid: String,
    val zone: ZoneId,
    private val focus: Map<StreakKind, List<Long>>,
    private val pomodoroDays: Set<LocalDate>,
    private val practice: Map<StreakKind, List<Long>>,
    private val pending: Set<StreakKind>,
    /** Práticas da conta resumidas para o Espaço do aluno. */
    val practiceSummary: olenastudy.app.domain.home.PracticeSummary = olenastudy.app.domain.home.PracticeSummary(),
    /** Todos os dias com avanço, do histórico e do que já estava guardado. */
    private val history: DailyStreak = DailyStreak(),
) {
    /** Sequência única como a conta a tem: gelo só entra quando o usuário descongela. Nula quando a resposta é de outra conta. */
    fun dailyFor(currentUid: String?, nowMs: Long): DailyStreak? {
        if (currentUid != uid) return null
        val today = today(nowMs)
        return DailyStreak(history.days.filterTo(HashSet()) { it <= today }, history.frozen)
    }

    fun today(nowMs: Long): LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

    /** Recalcular no relógio da tela; resposta atrasada de outra conta nunca pode aparecer. */
    fun valuesFor(currentUid: String?, nowMs: Long): AccountStreakValues? {
        if (currentUid != uid) return null
        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val today = day(nowMs)
        fun days(times: List<Long>) = times.filter { it <= nowMs }.map(::day)
        fun recent(times: List<Long>): List<Long> {
            val valid = times.filter { it <= nowMs }
            val last = valid.maxOrNull() ?: return emptyList()
            return if (nowMs - last >= 86_400_000L) emptyList() else valid
        }
        val values = listOf(
            ProfileStreak(StreakKind.Pomodoro, ProfileStreaks.daily(days(focus[StreakKind.Pomodoro].orEmpty()) + pomodoroDays, today)),
            // A flor da web vive por 24h, inclusive após a meia-noite, sem depender de minutos hoje.
            ProfileStreak(StreakKind.Timer, ProfileStreaks.daily(days(recent(focus[StreakKind.Timer].orEmpty())), today)),
            ProfileStreak(StreakKind.Mathematics, ProfileStreaks.daily(days(recent(practice[StreakKind.Mathematics].orEmpty())), today)),
            ProfileStreak(StreakKind.English, ProfileStreaks.daily(days(recent(practice[StreakKind.English].orEmpty())), today)),
        ).filter { it.days > 0 }
        return AccountStreakValues(values, pending)
    }
}

/** Entrada: textos já desembrulhados por AccountStateApi.readItem, não envelopes REST. */
object AccountProfileStreaks {
    const val WORKSPACE_KEY = "helenastudy.workspace.v1"
    const val POMODORO_DAYS_KEY = "noteoli.pomodoro-streak.v1"
    const val AGENDA_ZONE_KEY = "helena.agendaTimeZone.v1"
    val keys = listOf(WORKSPACE_KEY, POMODORO_DAYS_KEY, AGENDA_ZONE_KEY)

    private val json = Json
    private val mathIsland = Regex("^(math|mathematics)(:|$)")
    private val brazilianZones = setOf(
        "America/Sao_Paulo", "America/Bahia", "America/Fortaleza", "America/Recife",
        "America/Araguaina", "America/Maceio", "America/Belem", "America/Santarem",
        "America/Manaus", "America/Boa_Vista", "America/Porto_Velho", "America/Campo_Grande",
        "America/Cuiaba", "America/Rio_Branco", "America/Eirunepe", "America/Noronha",
    )

    /**
     * Projeta somente coleções de streak, sem migrar nem regravar o workspace. JSON/coleção malformada
     * devolve nulo para o chamador mostrar erro, não um perfil vazio. Linhas sem atividade válida
     * não ganham progresso. A sessão em andamento (olena.focus-session.v1) nunca é histórico.
     *
     * englishAccepted deve implementar englishProgress(activities).accepted, com tentativas, ordem,
     * desbloqueios, revisão e currículo. Recebe TODAS as atividades e só pode devolver linhas delas.
     * Enquanto esse módulo não existir, manter nulo e tratar pending explicitamente na integração.
     */
    fun parse(
        items: AccountStreakItems,
        deviceZone: String,
        englishAccepted: ((List<JsonObject>) -> List<JsonObject>)? = null,
    ): AccountStreakData? {
        if (items.uid.isBlank()) return null
        val workspace: JsonObject?
        val legacy: JsonArray
        try {
            workspace = if (items.workspace == null) null else json.parseToJsonElement(items.workspace) as? JsonObject ?: return null
            legacy = if (items.pomodoroDays == null) JsonArray(emptyList()) else json.parseToJsonElement(items.pomodoroDays) as? JsonArray ?: return null
        } catch (_: SerializationException) { return null }
        val focus = if (workspace == null) JsonArray(emptyList()) else workspace["focusSessions"] as? JsonArray ?: return null
        val activities = if (workspace?.containsKey("practiceActivities") == true) workspace["practiceActivities"] as? JsonArray ?: return null else JsonArray(emptyList())
        val raw = activities.mapNotNull { it as? JsonObject }
        val english = englishAccepted?.invoke(raw)
        if (english?.any { it !in raw } == true) return null
        val pending = if (english == null && raw.any { it.string("islandId") in setOf("english", "languages") }) setOf(StreakKind.English) else emptySet()
        fun practiceTimes(records: List<JsonObject>) = records.mapNotNull { row ->
            val answers = row.number("answers") ?: return@mapNotNull null
            val correct = row.number("correct") ?: return@mapNotNull null
            if (row.string("id").isNullOrBlank() || answers <= 0 || answers > 9_007_199_254_740_991.0 || answers % 1.0 != 0.0 || correct !in 0.0..answers || correct % 1.0 != 0.0) return@mapNotNull null
            timestamp(row.string("completedAt"))
        }
        val focusTimes = focus.mapNotNull { element ->
            val row = element as? JsonObject ?: return@mapNotNull null
            if ((row.number("durationMinutes") ?: 0.0) <= 0.0) return@mapNotNull null
            val mode = row.string("mode")
            if (row.containsKey("mode") && mode !in setOf("timer", "pomodoro")) return@mapNotNull null
            val time = timestamp(row.string("completedAt")) ?: return@mapNotNull null
            (if (mode == "pomodoro") StreakKind.Pomodoro else StreakKind.Timer) to time
        }.groupBy({ it.first }, { it.second })
        val dates = legacy.mapNotNull { value ->
            val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
            try { LocalDate.parse(text).takeIf { it.toString() == text } } catch (_: DateTimeException) { null }
        }.toSet()
        val zone = ZoneId.of(items.agendaZone?.takeIf { it in brazilianZones } ?: deviceZone.takeIf { it in brazilianZones } ?: "America/Sao_Paulo")
        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        fun rows(key: String) = (workspace?.get(key) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val notes = rows("notes").filter { !it.string("content").isNullOrBlank() || (it["assets"] as? JsonArray).orEmpty().isNotEmpty() }
        val instants = practiceTimes(raw) + focusTimes.values.flatten() +
            notes.mapNotNull { timestamp(it.string("updatedAt")) } +
            rows("materials").mapNotNull { timestamp(it.string("createdAt")) } +
            rows("quizAttempts").mapNotNull { timestamp(it.string("completedAt")) }
        val reviewed = rows("flashcards").mapNotNull { row -> row.string("lastReviewedOn")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
        val history = DailyStreakJson.profile(items.profile) + DailyStreak(instants.map(::day).toSet() + reviewed + dates)
        return AccountStreakData(items.uid, zone, focusTimes, dates, mapOf(
            StreakKind.Mathematics to practiceTimes(raw.filter { mathIsland.containsMatchIn(it.string("islandId").orEmpty()) }),
            StreakKind.English to practiceTimes(english.orEmpty().filter { it.string("islandId") in setOf("english", "languages") }),
        ), pending, olenastudy.app.domain.home.PracticeSummary.of(
            raw.filter { mathIsland.containsMatchIn(it.string("islandId").orEmpty()) } + english.orEmpty(),
        ), history)
    }

    private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.number(key: String) = (get(key) as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
    private fun timestamp(text: String?): Long? {
        if (text == null) return null
        return try {
            val millis = if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) LocalDate.parse(text).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
            else Instant.parse(text).toEpochMilli()
            millis.takeIf { it in -8_640_000_000_000_000L..8_640_000_000_000_000L }
        } catch (_: DateTimeException) { null } catch (_: ArithmeticException) { null }
    }
}
