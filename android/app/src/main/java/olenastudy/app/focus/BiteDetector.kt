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
