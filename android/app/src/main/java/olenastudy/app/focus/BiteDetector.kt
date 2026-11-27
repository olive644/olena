package olenastudy.app.focus

import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.domain.focus.Pomodoro

/**
 * Decide quando soa a mordida do tomate, com a regra do site (pomodoro-tomato.tsx): só a mordida SEGUINTE da
 * sequência, nunca um salto de estágio (abrir no meio do tempo ou reiniciar não morde), e com o Pomodoro correndo.
 * Pura: o chamador fornece o estágio a cada olhada e decide se pode tocar (som ligado, quem toca etc.).
 */
class BiteDetector {
    private var previous: Int? = null

    /** Verdadeiro quando o tomate avançou exatamente um estágio, com o Pomodoro correndo, desde a última olhada. */
    fun onStage(stage: Int, running: Boolean): Boolean {
        val before = previous
        previous = stage
        return running && before != null && stage == before + 1
    }
}

/**
 * Milissegundos até a próxima mordida (troca de estágio) de um foco correndo, ou nulo se não há (pausado, pausa
 * de descanso ou tomate já no último estágio). O laço do serviço acorda nessa hora para o som cair junto da troca.
 */
fun nextBiteInMs(snapshot: FocusSnapshot, nowMs: Long): Long? {
    val p = snapshot.pomodoro
    if (!p.running || p.phase != FocusPhase.Focus) return null
    val stage = BalloonPolicy.tomatoStage(snapshot, nowMs)
    if (stage >= Pomodoro.TOMATO_BITES) return null
    val total = p.durationMinutes * 60_000L
    // O estágio seguinte começa quando falta total * (8 - (stage + 1)) / 8.
    val remainingAtNextBite = total * (Pomodoro.TOMATO_BITES - (stage + 1)) / Pomodoro.TOMATO_BITES
    return (p.remainingAt(nowMs) - remainingAtNextBite).coerceAtLeast(0L)
}

/** Identifica um ciclo de foco: a fase, quantos focos já foram concluídos e a duração. Muda quando começa outro ciclo. */
data class BiteKey(val phase: FocusPhase, val completed: Int, val durationMinutes: Int)

fun biteKey(snapshot: FocusSnapshot): BiteKey = snapshot.pomodoro.let { BiteKey(it.phase, it.completed, it.durationMinutes) }

/**
 * Livro das mordidas JÁ TOCADAS, único no escopo do app e compartilhado pela tela do Foco e pelo serviço do balão.
 * Cada lado tem o seu BiteDetector (estado local: a composição da tela pausa em segundo plano e fica um estágio
 * atrás), então, depois de o balão tocar a mordida N, a tela ao voltar veria N como "estágio + 1" e tocaria de novo.
 * Este livro garante que cada mordida do ciclo soa uma vez só, por quem chegar primeiro, sem suprimir um ciclo novo:
 * mudar o ciclo (outro foco concluído, duração ou fase) ou observar o estágio 0 (reiniciar) zera o livro.
 */
class BiteLedger {
    private var current: BiteKey? = null
    private var played = 0

    /** Quem olha o tomate informa o estágio; o estágio 0 ou outro ciclo recomeça a contagem. */
    @Synchronized
    fun observe(key: BiteKey, stage: Int) {
        if (key != current || stage == 0) {
            current = key
            played = 0
        }
    }

    /** Verdadeiro (e registra) se a mordida do [stage] ainda não soou neste ciclo. */
    @Synchronized
    fun tryPlay(key: BiteKey, stage: Int): Boolean {
        if (key != current) {
            current = key
            played = 0
        }
        if (stage <= played) return false
        played = stage
        return true
    }
}
