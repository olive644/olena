package olenastudy.app.data.plan

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import olenastudy.app.domain.plan.Material

internal const val DOCX_TEXT_BYTES = 8_000_000
private const val DOCX_SKIP_BYTES = 150_000_000L
private const val DOCX_ENTRIES = 2_000

/**
 * O texto de um .docx. Os limites valem para o conteúdo descompactado, inclusive o das partes puladas até chegar ao texto: um arquivo
 * pequeno que se expande em gigabytes é recusado em vez de travar o celular.
 */
internal fun docxText(input: InputStream, skipLimit: Long = DOCX_SKIP_BYTES, entryLimit: Int = DOCX_ENTRIES): String = ZipInputStream(input).use { zip ->
    val buffer = ByteArray(16_384)
    var skipped = 0L
    repeat(entryLimit) {
        val entry = zip.nextEntry ?: error("sem texto")
        if (entry.name == "word/document.xml") return@use Material.docxText(String(zip.capped(DOCX_TEXT_BYTES), Charsets.UTF_8))
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            skipped += count
            if (skipped > skipLimit) error("arquivo expandido demais")
        }
    }
    error("partes demais")
}

internal fun InputStream.capped(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16_384)
    while (out.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (count < 0) break
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}
