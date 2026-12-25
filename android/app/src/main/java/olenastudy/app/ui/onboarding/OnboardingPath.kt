package olenastudy.app.ui.onboarding

import kotlin.math.roundToInt

/** As telas do onboarding, na ordem. [scene] passa sozinha e não conta no progresso nem ao voltar. [answer] é a posição da resposta em `OnboardingConfigurations`. */
internal enum class OnbStep(val scene: Boolean = false, val answer: Int = -1) {
    Intro, Name, Greet(scene = true), Gender, Avatar, Phase, Level, Year, Wish, Learn(answer = 4), Commit, Torch(scene = true), Notify, School, FindSchool,
    Subject(answer = 1), Language(answer = 2), Start(answer = 3), Organize(answer = 5), Rhythm(answer = 6), Code(answer = 7), Time(answer = 8), Prepare(scene = true),
}

/** O caminho de quem escolheu [phase]: modalidade e ano só na escola, e quem estuda por conta própria não procura escola. */
internal object OnbPath {
    fun of(phase: String): List<OnbStep> {
        val self = phase == "Estudo por conta própria"
        val college = phase == "Ensino superior"
        return OnbStep.entries.filterNot { ((it == OnbStep.Level || it == OnbStep.Year) && (self || college)) || ((it == OnbStep.School || it == OnbStep.FindSchool) && self) }
    }

    fun next(from: OnbStep, phase: String): OnbStep? = of(phase).let { it.getOrNull(it.indexOf(from) + 1) }

    fun back(from: OnbStep, phase: String): OnbStep? = of(phase).let { path -> path.take(path.indexOf(from)).lastOrNull { !it.scene } }

    /** Quanto já foi: a conta, no fim, completa a barra. */
    fun progress(at: OnbStep, phase: String): Float {
        val path = of(phase)
        val counted = path.filterNot { it.scene }
        val done = path.take(path.indexOf(at) + 1).count { !it.scene }
        return done / (counted.size + 1f)
    }

    /** Qual nota da melodia toca nesta etapa: a primeira pergunta abre e a última chega ao fim. */
    fun note(at: OnbStep, phase: String): Int = (progress(at, phase) * olenastudy.app.sound.OnboardingSounds.Tune.lastIndex).roundToInt()

    /** A barra da tela de criar a conta. */
    const val ACCOUNT = .97f
}
