package olenastudy.app.data.math

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Resultado da mesclagem: [value] fica no aparelho e [remote] vai para a conta (nulo: nada a gravar lá). Nos registros iguais dos dois lados, [remote] é o próprio [value]. [conflict] pede cópia guardada antes. */
internal data class MathRewardsMergeResult(val value: String, val conflict: Boolean, val unreadable: Boolean = false, val remote: String? = value)

/**
 * Porte de `mergeMathRewards` (src/data/math-rewards-sync.ts): junta o registro deste aparelho com o da conta,
 * a partir do último combinado ([baseRaw]). Rodadas são identificadas pelo recibo, então a mesma rodada não soma
 * duas vezes; a espera da Poeira só encurta e as revelações só avançam. Cartas diferentes para a mesma Poeira são
 * conflito e nunca são sorteadas de novo. Um registro ilegível também é conflito e devolve o deste aparelho.
 */
internal object MathRewardsMerge {
    private const val MAX_SAFE = 9_007_199_254_740_991L

    fun merge(baseRaw: String?, localRaw: String, remoteRaw: String): MathRewardsMergeResult {
        var conflict = false
        for (raw in listOf(baseRaw, localRaw, remoteRaw)) {
            if (raw.isNullOrEmpty()) continue
            if (!readable(raw)) conflict = true
        }
        if (conflict) return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        val base = MathRewardsCodec.parse(baseRaw ?: "{}")
        val local = MathRewardsCodec.parse(localRaw)
        val remote = MathRewardsCodec.parse(remoteRaw)
        val result = sortedMapOf<String, MathPlaceRewards>()
        for (course in (local.keys + remote.keys).toSortedSet()) {
            val left = local[course]
            val right = remote[course]
            if (left == null || right == null) {
                result[course] = left ?: right!!
                continue
            }
            val rounds = right.rounds + left.rounds
            for ((id, points) in left.rounds) if (right.rounds[id] != null && right.rounds[id] != points) conflict = true
            fun legacy(value: MathPlaceRewards?) = (value?.points ?: 0L) - (value?.rounds?.values?.sumOf { it.toLong() } ?: 0L)
            fun untracked(value: MathPlaceRewards?) = maxOf(
                0L,
                legacy(value) - rounds.entries.sumOf { (id, amount) ->
                    if (value != null && id in value.receipts && value.rounds[id] == null) amount.toLong() else 0L
                },
            )
            val oldLeft = untracked(left)
            val oldRight = untracked(right)
            val oldBase = untracked(base[course])
            if (oldLeft != oldBase && oldRight != oldBase && oldLeft != oldRight) conflict = true
            val oldPoints = if (oldLeft == oldBase) oldRight else if (oldRight == oldBase) oldLeft else maxOf(oldLeft, oldRight)
            val points = oldPoints + rounds.values.sumOf { it.toLong() }
            if (points !in 0..MAX_SAFE) return MathRewardsMergeResult(localRaw, true)
            val chests = linkedMapOf<String, MathChest>()
            for (chest in right.chests + left.chests) {
                val previous = chests[chest.id]
                if (previous == null) {
                    chests[chest.id] = chest
                    continue
                }
                if ((previous.kind ?: "common") != (chest.kind ?: "common")) conflict = true
                val differentLoot = previous.cards != null && chest.cards != null && previous.cards != chest.cards
                if (differentLoot) conflict = true
                val selected = when {
                    chest.arcana != null -> chest
                    previous.arcana != null -> previous
                    chest.cards != null -> chest
                    previous.cards != null -> previous
                    else -> chest
                }
                val deadlines = listOfNotNull(previous.unlockAt, chest.unlockAt)
                val revealedAt = if (!differentLoot && (previous.revealedAt != null || chest.revealedAt != null)) {
                    List(maxOf(previous.revealed ?: 0, chest.revealed ?: 0)) { index ->
                        listOf(previous, chest).mapNotNull { value ->
                            if (index < (value.revealed ?: 0)) value.revealedAt?.getOrNull(index) else null
                        }.minOrNull()
                    }
                } else selected.revealedAt
                val hasLoot = selected.arcana != null || !selected.cards.isNullOrEmpty()
                chests[chest.id] = selected.copy(
                    revealedAt = revealedAt,
                    stardust = listOfNotNull(previous.stardust, chest.stardust).maxOrNull(),
                    opened = previous.opened || chest.opened,
                    unlockAt = deadlines.minOrNull(),
                    revealed = if (!hasLoot) selected.revealed
                    else if (differentLoot) selected.revealed
                    else maxOf(previous.revealed ?: 0, chest.revealed ?: 0),
                )
            }
            result[course] = MathPlaceRewards(
                points = points,
                receipts = (left.receipts + right.receipts).toSortedSet().toList(),
                chests = chests.values.sortedBy { it.id },
                rounds = rounds.toSortedMap(),
            )
        }
        return MathRewardsMergeResult(MathRewardsCodec.encode(result), conflict)
    }

    /** Um registro só vale se é um objeto JSON e nenhuma matéria dele é descartada pela leitura. */
    private fun readable(raw: String): Boolean {
        val root = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return false
        return MathRewardsCodec.parse(raw).keys == root.keys
    }
}
