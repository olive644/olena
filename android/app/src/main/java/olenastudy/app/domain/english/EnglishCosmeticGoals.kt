package olenastudy.app.domain.english

import android.content.Context
import olenastudy.app.data.math.MathLocalStore

/**
 * `englishCosmeticGoals` (src/domain/english-cosmetics.ts) a partir do livro de Inglês, como o site faz no editor de
 * perfil: a moldura abre com as oito partes confirmadas e a capa com 100 questões resolvidas. O livro é o mesmo que
 * o site lê (`helena.englishProgress.v1`), então o app não precisa das atividades do workspace.
 */
object EnglishCosmeticGoals {
    fun goals(ledger: List<EnglishPartRecord>?): Set<String> {
        val parts = ledger ?: return emptySet()
        val earned = linkedSetOf<String>()
        if (parts.size == EnglishLedgerPartCount && parts.all { it.confirmed }) earned += "english-parts-8"
        val solved = parts.sumOf { it.solved.size }
        for (target in listOf(1, 5, 10)) if (solved >= target) earned += "english-correct-$target"
        if (solved >= 100) earned += "english-correct-100"
        return earned
    }

    /** As metas do livro guardado neste aparelho (vazio sem livro). */
    fun fromDevice(context: Context): Set<String> =
        goals(EnglishLedger.parse(MathLocalStore(context).raw(EnglishLedger.KEY), EnglishLedgerPartCount))

    private const val EnglishLedgerPartCount = 8
}
