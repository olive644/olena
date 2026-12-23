package olenastudy.app.data.plan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import olenastudy.app.domain.plan.Material
import olenastudy.app.domain.plan.MaterialText

private const val PDF_PAGES = 15
private const val SCANNED_PAGES = 10
private const val MAX_BYTES = 8_000_000
private const val MAX_FILE_BYTES = 60_000_000L

/** Lê o material no próprio aparelho: PDF, Word (.docx), texto e foto. Nada sai daqui nesta etapa. */
suspend fun readMaterial(context: Context, uri: Uri): MaterialText = withContext(Dispatchers.IO) {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()
    val type = context.contentResolver.getType(uri).orEmpty()
    val end = name.substringAfterLast('.', "").lowercase()
    try {
        // Tamanho real do arquivo, não o que o outro app diz. Desconhecido (-1) segue, com os limites de cada leitor.
        val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        when {
            size > MAX_FILE_BYTES -> MaterialText("", "O arquivo passa de 60 MB. Divida em partes menores.")
            type == "application/pdf" || end == "pdf" -> pdf(context, uri)
            end == "docx" || "wordprocessingml" in type -> MaterialText(docxText(open(context, uri)))
            end == "doc" || type == "application/msword" -> MaterialText("", "O Word antigo (.doc) não dá para ler. Salve como .docx ou PDF e anexe de novo.")
            type.startsWith("image/") || end in setOf("jpg", "jpeg", "png", "webp", "heic") -> photo(InputImage.fromFilePath(context, uri))
            type.startsWith("text/") || end in setOf("txt", "md", "csv") -> MaterialText(open(context, uri).use { String(it.capped(MAX_BYTES), Charsets.UTF_8) })
            else -> MaterialText("", "Este tipo de arquivo não dá para ler. Use PDF, .docx, texto ou foto.")
        }
    } catch (_: OutOfMemoryError) {
        MaterialText("", "O arquivo é grande demais para este aparelho. Divida em partes menores.")
    } catch (_: Exception) {
        MaterialText("", "Não consegui abrir o arquivo. Ele pode ter senha, estar corrompido ou ter sido apagado.")
    }
}

private fun open(context: Context, uri: Uri): InputStream = context.contentResolver.openInputStream(uri) ?: error("sem arquivo")

private suspend fun pdf(context: Context, uri: Uri): MaterialText {
    PDFBoxResourceLoader.init(context)
    var pages = 0
    val text = runCatching {
        open(context, uri).use { input ->
            PDDocument.load(input, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                pages = document.numberOfPages
                PDFTextStripper().apply { endPage = PDF_PAGES }.getText(document).trim()
            }
        }
    }.getOrDefault("")
    // PDF com texto de verdade: usa direto. Escaneado quase não tem texto e precisa ser lido como foto.
    if (text.length >= 40 * pages.coerceIn(1, PDF_PAGES)) {
        return MaterialText(text, if (pages > PDF_PAGES) "O PDF tem $pages páginas: li as primeiras $PDF_PAGES." else null)
    }
    val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return MaterialText(text)
    return descriptor.use { file ->
        val renderer = PdfRenderer(file)
        try {
            val read = mutableListOf<MaterialText>()
            for (number in 0 until minOf(renderer.pageCount, SCANNED_PAGES)) {
                val page = renderer.openPage(number)
                val width = 1600
                val bitmap = Bitmap.createBitmap(width, (width.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, 4000), Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                read += photo(InputImage.fromBitmap(bitmap, 0))
                bitmap.recycle()
            }
            val warning = when {
                read.count { it.warning != null } * 2 > read.size -> "Este PDF é escaneado e a leitura ficou ruim. Confira o texto ou envie um arquivo mais nítido."
                renderer.pageCount > SCANNED_PAGES -> "PDF escaneado: li só as primeiras $SCANNED_PAGES páginas."
                else -> null
            }
            MaterialText(read.joinToString("\n") { it.text }.trim(), warning)
        } finally {
            renderer.close()
        }
    }
}

private suspend fun photo(image: InputImage): MaterialText {
    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        val found = suspendCoroutine { next ->
            client.process(image).addOnSuccessListener { next.resume(it) }.addOnFailureListener { next.resumeWithException(it) }
        }
        val lines = found.textBlocks.flatMap { it.lines }
        val confidence = lines.map { it.confidence }.filter { it > 0f }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val text = found.text.trim()
        return MaterialText(text, Material.readWarning(text, confidence))
    } finally {
        client.close()
    }
}
