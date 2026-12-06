package olenastudy.app.data.math

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import olenastudy.app.domain.english.EnglishDeviceRecord

/**
 * Mescla de `olena.english.device.v1`: os contadores de cada aparelho só crescem e o histórico é do aparelho que jogou
 * por último ([EnglishDeviceRecord.merge]). Nunca é conflito. Um registro que não é objeto JSON não é regravado.
 */
internal object EnglishDeviceMerge {
    private fun isObject(raw: String) = raw.isBlank() || runCatching { Json.parseToJsonElement(raw) is JsonObject }.getOrDefault(false)

    fun merge(@Suppress("UNUSED_PARAMETER") baseRaw: String?, localRaw: String, remoteRaw: String): MathRewardsMergeResult {
        if (!isObject(localRaw) || !isObject(remoteRaw)) return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        val local = EnglishDeviceRecord.parse(localRaw) ?: EnglishDeviceRecord()
        val remote = EnglishDeviceRecord.parse(remoteRaw) ?: EnglishDeviceRecord()
        return MathRewardsMergeResult(EnglishDeviceRecord.serialize(EnglishDeviceRecord.merge(local, remote)), conflict = false)
    }

    /** Mesmo conteúdo, ignorando a ordem dos campos; sem registro na conta equivale a vazio. */
    fun same(a: String, b: String?): Boolean {
        fun canonical(raw: String?) = EnglishDeviceRecord.serialize(EnglishDeviceRecord.parse(raw) ?: EnglishDeviceRecord())
        return canonical(a) == canonical(b)
    }
}
