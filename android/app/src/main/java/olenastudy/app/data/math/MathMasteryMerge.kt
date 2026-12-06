package olenastudy.app.data.math

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import olenastudy.app.domain.math.MATH_COURSE_IDS
import olenastudy.app.domain.math.MathProgressCodec
import olenastudy.app.domain.math.mergeMasteryProgress

/**
 * Mescla de `helena.mathGame.v5` (progresso das fases e a porcentagem de cada lugar), igual à da web em
 * sync-conflict.ts: curso a curso com [mergeMasteryProgress], que só avança (acertos e fases concluídas nunca
 * voltam). Não precisa de base. Um registro com curso que o app não lê é conflito e não pode ser regravado,
 * senão o curso seria apagado da conta.
 */
internal object MathMasteryMerge {
    fun merge(@Suppress("UNUSED_PARAMETER") baseRaw: String?, localRaw: String, remoteRaw: String): MathRewardsMergeResult {
        if (!readable(localRaw) || !readable(remoteRaw)) return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        val left = MathProgressCodec.parseMasteryProgress(localRaw)
        val right = MathProgressCodec.parseMasteryProgress(remoteRaw)
        val merged = left.toMutableMap()
        for ((id, progress) in right) {
            if (id !in MATH_COURSE_IDS) continue
            merged[id] = left[id]?.let { mergeMasteryProgress(it, progress) } ?: progress
        }
        return MathRewardsMergeResult(MathProgressCodec.encodeAll(merged.toSortedMap()), conflict = false)
    }

    /** Vazio vale; senão tem de ser um objeto JSON em que todo curso foi lido. */
    private fun readable(raw: String): Boolean {
        if (raw.isBlank() || raw == "{}") return true
        val root = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return false
        return MathProgressCodec.parseMasteryProgress(raw).keys == root.keys
    }

    /** Mesmo conteúdo, ignorando a ordem dos campos. */
    fun same(a: String, b: String?): Boolean {
        if (b == null) return MathProgressCodec.parseMasteryProgress(a).isEmpty()
        return runCatching { Json.parseToJsonElement(a) == Json.parseToJsonElement(b) }.getOrDefault(false)
    }
}
