package olenastudy.app.domain.plan

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * O Android compila regex com ICU, que recusa `}` solto; a JVM dos testes aceita. Isso derrubou o app ao criar uma estrada de
 * xadrez (`\{placa:...}` em Signs.kt). Este teste lê o código e acusa qualquer `}` literal sem escape em um Regex de uma linha.
 */
class RegexAndroidTest {
    @Test fun regexesNaoTemChaveFechandoSoltaParaAndroid() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val literal = Regex("""Regex\("((?:[^"\\]|\\.)*)"""")
        val bad = mutableListOf<String>()
        root.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            file.readLines().forEachIndexed { index, line ->
                literal.findAll(line).forEach { match ->
                    // O que o Android recebe: a barra dupla do código vira uma barra, e cada par "barra + caractere" sai da conta.
                    val body = match.groupValues[1].replace("\\\\", "\\").replace(Regex("""\\."""), "")
                    if (body.contains("\${")) return@forEach
                    var open = 0
                    for (ch in body) {
                        if (ch == '{') open++
                        if (ch == '}') { if (open == 0) { bad += "${file.name}:${index + 1}"; break } else open-- }
                    }
                }
            }
        }
        assertTrue("Regex com } sem escape quebra no Android: $bad", bad.isEmpty())
    }
}
