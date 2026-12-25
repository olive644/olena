package olenastudy.app.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset

/** As respostas de "Qual é o seu gênero?", cada uma com a sua cor de papel. Quem prefere não dizer não deixa nada gravado ([saved]). */
internal enum class Gender(val label: String, val saved: String?, val tone: PaperTone) {
    Female("Feminino", "feminino", PaperTone.Pink),
    Male("Masculino", "masculino", PaperTone.Blue),
    NonBinary("Não binário", "nao-binario", PaperTone.Yellow),
    Private("Prefiro não dizer", null, PaperTone.Green),
}

/** O que vai para os detalhes do onboarding: vazio enquanto não responde e também para quem prefere não dizer. */
internal fun genderDetail(picked: String): String = Gender.entries.firstOrNull { it.name == picked }?.saved.orEmpty()

internal val GenderCuts: Map<Gender, PaperArt> by lazy {
    mapOf(
        Gender.Female to PaperArt(strip(Offset(50f, 58f), Offset(50f, 92f), 14f) + strip(Offset(68f, 77f), Offset(32f, 77f), 13f, 1, 0) + ring(50f, 34f, 30f, 16.5f)),
        Gender.Male to PaperArt(strip(Offset(56f, 42f), Offset(82f, 16f), 14f, 1, 0) +
            listOf(Cut(0, points(56f, 5f, 93f, 5f, 80f, 18.5f, 58f, 18.5f)), Cut(2, points(93f, 5f, 93f, 42f, 79.5f, 40f, 80f, 18.5f))) + ring(38f, 60f, 30f, 16.5f)),
        Gender.NonBinary to PaperArt(strip(Offset(50f, 50f), Offset(50f, 19f), 13f, 2, 1) + strip(Offset(29f, 5f), Offset(71f, 33f), 12.5f, 1, 1) + strip(Offset(71f, 5f), Offset(29f, 33f), 12.5f, 0, 0) + ring(50f, 67f, 27f, 14f)),
        Gender.Private to PaperArt(ring(50f, 32f, 26f, 14f, 4, 8, turn = 0f) + listOf(
            Cut(0, points(24f, 32f, 36f, 32f, 36f, 50f, 24f, 50f)), Cut(2, points(64f, 32f, 76f, 32f, 76f, 50f, 64f, 50f)),
            Cut(1, points(17f, 46f, 83f, 44f, 86f, 86f, 78f, 93f, 21f, 92f, 14f, 85f)), Cut(0, points(17f, 46f, 60f, 44.7f, 15.2f, 72f)), Cut(2, points(86f, 86f, 78f, 93f, 40f, 92.4f, 84.6f, 64f)),
            Cut(3, points(50f, 56f, 57f, 59f, 58.5f, 66f, 54f, 71f, 56.5f, 82f, 43.5f, 82f, 46f, 71f, 41.5f, 66f, 43f, 59f)),
        )),
    )
}

@Composable
internal fun GenderScreen(picked: String, onPick: (String) -> Unit, onNext: () -> Unit) =
    PickScreen("Qual é o seu gênero?", 3, Gender.entries.map { PickOption(it.name, it.label, it.tone, GenderCuts.getValue(it)) }, picked, onPick, onNext, movesOf(OnbStep.Gender))
