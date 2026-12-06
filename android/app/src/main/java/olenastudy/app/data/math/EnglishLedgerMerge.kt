package olenastudy.app.data.math

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import olenastudy.app.domain.english.EnglishLedger
import olenastudy.app.domain.english.EnglishPartRecord

/**
 * Mescla de `helena.englishProgress.v1` (livro de Inglês), igual à da web em sync-conflict.ts: união das questões
 * resolvidas e das partes confirmadas, que só crescem. Nunca é conflito. Um registro que não é objeto JSON não pode
 * ser regravado (apagaria o que o app não entende) e fica como ilegível.
 */
internal object EnglishLedgerMerge {
    /** Oito partes, como `ENGLISH_PART_COUNT` da web. */
    const val PARTS = 8

    private fun isObject(raw: String) = raw.isBlank() || runCatching { Json.parseToJsonElement(raw) is JsonObject }.getOrDefault(false)

    fun merge(@Suppress("UNUSED_PARAMETER") baseRaw: String?, localRaw: String, remoteRaw: String): MathRewardsMergeResult {
        if (!isObject(localRaw) || !isObject(remoteRaw)) return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        val merged = EnglishLedger.merge(EnglishLedger.parse(localRaw, PARTS), EnglishLedger.parse(remoteRaw, PARTS), PARTS)
            ?: return MathRewardsMergeResult(localRaw, conflict = false, remote = null)
        return MathRewardsMergeResult(EnglishLedger.serialize(merged), conflict = false)
    }

    /** Mesmo conteúdo, ignorando a ordem dos campos; sem registro na conta equivale a um livro vazio. */
    fun same(a: String, b: String?): Boolean {
        fun canonical(raw: String?): List<EnglishPartRecord> = EnglishLedger.parse(raw, PARTS) ?: List(PARTS) { EnglishPartRecord() }
        return canonical(a) == canonical(b)
    }
}
