package olenastudy.app.focus

import kotlin.math.roundToInt
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.domain.focus.Pomodoro

/** Regras puras do balão do Pomodoro: quando ele existe, quando aparece e onde pode ficar. */
object BalloonPolicy {
    /**
     * Há uma sessão para mostrar: Pomodoro correndo antes do prazo, ou pausado com tempo já gasto.
     * Vencido (ainda marcado como correndo) não conta: quem registra o fim é o controlador (regra T6)
     * quando o app abre, e o alarme existente avisa o usuário.
     */
    fun sessionActive(snapshot: FocusSnapshot?, nowMs: Long): Boolean {
        val s = snapshot ?: return false
        if (s.mode != FocusMode.Pomodoro) return false
        val p = s.pomodoro
        if (p.running) return !p.isExpiredAt(nowMs)
        return p.remainingMs < p.durationMinutes * 60_000L
    }

    /** Estágio do tomate (0 a 8) para a hora: o mesmo cálculo do PomodoroDial, para a notificação mostrar o mesmo tomate. */
    fun tomatoStage(snapshot: FocusSnapshot, nowMs: Long): Int {
        val p = snapshot.pomodoro
        if (p.phase != FocusPhase.Focus) return 0
        return Pomodoro.tomatoStage(p.remainingAt(nowMs).toDouble() / (p.durationMinutes * 60_000.0))
    }

    /** O serviço (e a notificação) existem enquanto ligado, com permissão e com sessão ativa. */
    fun runService(enabled: Boolean, canDrawOverlays: Boolean, sessionActive: Boolean): Boolean =
        enabled && canDrawOverlays && sessionActive

    /**
     * O balão só aparece sobre outros apps: com o Olena à frente a própria tela já mostra o tomate. [dismissed] é
     * a pessoa ter arrastado o balão até o X: some só a janela, o serviço, a notificação e a sessão continuam.
     */
    fun showOverlay(runService: Boolean, appVisible: Boolean, dismissed: Boolean = false): Boolean =
        runService && !appVisible && !dismissed

    /**
     * Quando o laço do serviço volta a olhar. Com o balão escondido (app à frente) ou o Pomodoro pausado nada
     * muda na tela: 1 s basta. Com o contador visível e correndo, acorda só na virada do próximo segundo
     * mostrado (o relógio arredonda para cima), com uma folga curta, em vez de a cada 250 ms.
     */
    fun nextTickDelayMs(overlayShown: Boolean, running: Boolean, remainingMs: Long): Long {
        if (!overlayShown || !running) return 1_000
        val untilNextSecond = remainingMs % 1_000
        return ((if (untilNextSecond == 0L) 1_000 else untilNextSecond) + 20).coerceAtMost(1_000)
    }

    /** Consulta de canDrawOverlays: mais espaçada quando o balão não está na tela. */
    fun permissionCheckEveryMs(overlayShown: Boolean): Long = if (overlayShown) 2_000 else 5_000

    /** Mantém o balão inteiro dentro da tela, mesmo depois de girar o aparelho. */
    fun clamp(x: Int, y: Int, viewWidth: Int, viewHeight: Int, screenWidth: Int, screenHeight: Int): Pair<Int, Int> =
        x.coerceIn(0, (screenWidth - viewWidth).coerceAtLeast(0)) to y.coerceIn(0, (screenHeight - viewHeight).coerceAtLeast(0))

    /** Posição guardada como fração do espaço livre, para valer em qualquer orientação. */
    fun toFraction(value: Int, viewSize: Int, screenSize: Int): Float {
        val free = (screenSize - viewSize).coerceAtLeast(0)
        return if (free == 0) 0f else (value.toFloat() / free).coerceIn(0f, 1f)
    }

    fun fromFraction(fraction: Float, viewSize: Int, screenSize: Int): Int =
        ((screenSize - viewSize).coerceAtLeast(0) * fraction.coerceIn(0f, 1f)).roundToInt()
}

/** Situação do balão para a tela: o que está ligado e por que, se algo falhou. */
enum class BalloonStatus { Off, On, AwaitingPermission, Denied, Revoked, Unsupported, Failed }

/** Preferência (persistida) + situação (só em memória, para a mensagem da tela). */
data class BalloonState(val enabled: Boolean = false, val status: BalloonStatus = BalloonStatus.Off) {
    /** Toque para ligar: com permissão liga; sem ela, espera o retorno da tela do sistema. Ligado: não muda. */
    fun requestEnable(canDraw: Boolean): BalloonState = when {
        enabled -> this
        canDraw -> BalloonState(true, BalloonStatus.On)
        else -> BalloonState(false, BalloonStatus.AwaitingPermission)
    }

    /** Volta da tela de permissão. Só vale se estávamos esperando; negar não repete o pedido. */
    fun permissionResult(canDraw: Boolean): BalloonState = when {
        status != BalloonStatus.AwaitingPermission -> this
        canDraw -> BalloonState(true, BalloonStatus.On)
        else -> BalloonState(false, BalloonStatus.Denied)
    }

    /** Conferência periódica: permissão revogada desliga o balão e avisa. */
    fun refresh(canDraw: Boolean): BalloonState =
        if (enabled && !canDraw) BalloonState(false, BalloonStatus.Revoked) else this

    fun disable(): BalloonState = BalloonState(false, BalloonStatus.Off)

    /** O sistema recusou/derrubou a janela mesmo com a permissão concedida: desliga e avisa, sem culpar a permissão. */
    fun overlayFailed(): BalloonState = BalloonState(false, BalloonStatus.Failed)

    /** O aparelho não tem a tela de permissão (ex.: aparelho Go): sem permissão, sem balão. */
    fun unsupported(): BalloonState = BalloonState(false, BalloonStatus.Unsupported)
}

/** Alvo "X" para dispensar o balão: acerto por coordenadas de TELA, com uma folga em volta (área >= 48 dp). */
object BalloonDismiss {
    /** O dedo está sobre o alvo (retângulo em pixels de tela) ou na folga ao redor dele. */
    fun hit(x: Float, y: Float, left: Int, top: Int, right: Int, bottom: Int, slack: Int): Boolean =
        x >= left - slack && x <= right + slack && y >= top - slack && y <= bottom + slack

    /** Retângulo do alvo em pixels de tela: embaixo, centrado, [sizePx] de lado, a [bottomMarginPx] da borda de baixo. */
    data class PxRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /**
     * O X fica com gravity BOTTOM e CENTER_HORIZONTAL, então a conta não depende de a janela já ter sido medida ou
     * anexada (logo após addView a posição lida da view ainda é 0,0 e jogaria o alvo para o canto superior esquerdo).
     */
    fun targetRect(screenWidth: Int, screenHeight: Int, sizePx: Int, bottomMarginPx: Int): PxRect {
        val left = (screenWidth - sizePx) / 2
        val top = screenHeight - bottomMarginPx - sizePx
        return PxRect(left, top, left + sizePx, top + sizePx)
    }
}
