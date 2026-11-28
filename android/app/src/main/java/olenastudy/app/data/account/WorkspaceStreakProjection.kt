package olenastudy.app.data.account

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.Reader
import java.nio.charset.CodingErrorAction
import olenastudy.app.data.network.NetworkException
import olenastudy.app.data.network.NetworkFailure

/** Limites exclusivos desta leitura. Nunca configuram o transporte geral da conta. */
internal data class WorkspaceProjectionLimits(
    val wireBytes: Long = 120_000_128L,
    val workspaceChars: Int = 20_000_000,
    val projectedChars: Int = 1_000_000,
    val rows: Int = 20_000,
    val rowChars: Int = 8_192,
    val nodes: Int = 100_000,
    val depth: Int = 64,
) {
    init {
        require(wireBytes in 1..120_000_128L && workspaceChars in 1..20_000_000)
        require(projectedChars in 1..1_000_000 && rows in 1..20_000)
        require(rowChars in 1..8_192 && nodes in 1..100_000 && depth in 1..64)
    }
}

/** Sem conteúdo do usuário na mensagem. O chamador deve converter em resposta inválida. */
internal class WorkspaceProjectionFormatException : IOException("Invalid workspace response")

/**
 * Decodifica a string JSON do REST e projeta o JSON interno em uma passagem.
 * Não acumula corpo, notas, anexos ou sequer strings de propriedades descartadas.
 */
object WorkspaceStreakProjection {
    const val MAX_WIRE_BYTES = 120_000_128L

    fun readRest(input: InputStream): String? = readRest(input, WorkspaceProjectionLimits())

    internal fun readRest(
        input: InputStream,
        limits: WorkspaceProjectionLimits,
        checkRead: () -> Unit = {},
    ): String? {
        val bounded = object : FilterInputStream(input) {
            var count = 0L
            override fun read(): Int {
                checkRead()
                val value = super.read()
                if (value >= 0 && ++count > limits.wireBytes) tooLarge()
                checkRead()
                return value
            }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                checkRead()
                val size = minOf(length.toLong(), limits.wireBytes - count + 1).toInt()
                val read = `in`.read(bytes, offset, size)
                if (read > 0) { count += read; if (count > limits.wireBytes) tooLarge() }
                checkRead()
                return read
            }
        }
        val utf8 = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        val rest = Cursor(InputStreamReader(bounded, utf8).buffered(8_192))
        rest.space()
        if (rest.peek() == 'n'.code) {
            rest.literal("null", null)
            rest.space()
            if (rest.peek() != -1) invalid()
            return null
        }
        rest.expect('"')
        val decoded = RestStringReader(rest, limits.workspaceChars)
        val projected = Projector(Cursor(decoded), limits).read()
        if (!decoded.finished) invalid()
        rest.space()
        if (rest.peek() != -1) invalid()
        return projected
    }

    private class RestStringReader(private val rest: Cursor, private val limit: Int) : Reader() {
        var finished = false
            private set
        private var count = 0
        override fun read(): Int {
            if (finished) return -1
            val char = rest.take()
            if (char == '"'.code) { finished = true; return -1 }
            if (char < 0x20) invalid()
            val value = if (char == '\\'.code) rest.escape() else char
            if (++count > limit) tooLarge()
            return value
        }
        override fun read(buffer: CharArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            var size = 0
            while (size < length) {
                val char = read()
                if (char < 0) return if (size == 0) -1 else size
                buffer[offset + size++] = char.toChar()
            }
            return size
        }
        override fun close() = Unit
    }

    private class Cursor(private val reader: Reader) {
        private var next = -2
        fun peek(): Int { if (next == -2) next = reader.read(); return next }
        fun take(): Int = peek().also { next = -2 }
        fun space() { while (true) { when (peek()) { 0x20, 0x09, 0x0a, 0x0d -> take(); else -> return } } }
        fun expect(char: Char) { if (take() != char.code) invalid() }
        fun literal(text: String, emit: ((Char) -> Unit)?) {
            for (char in text) { expect(char); emit?.invoke(char) }
        }
        fun escape(emit: ((Char) -> Unit)? = null): Int {
            val char = take()
            if (char < 0) invalid()
            emit?.invoke(char.toChar())
            return when (char.toChar()) {
                '"', '\\', '/' -> char
                'b' -> 8; 'f' -> 12; 'n' -> 10; 'r' -> 13; 't' -> 9
                'u' -> {
                    var value = 0
                    repeat(4) {
                        val digit = take()
                        val hex = if (digit < 0) null else digit.toChar().digitToIntOrNull(16)
                        if (hex == null) invalid()
                        emit?.invoke(digit.toChar())
                        value = value * 16 + hex
                    }
                    value
                }
                else -> invalid()
            }
        }
        /** Chaves desconhecidas têm no máximo 128 unidades guardadas, mesmo se a entrada tiver milhões. */
        fun string(emit: ((Char) -> Unit)?, key: Boolean = false): String? {
            expect('"'); emit?.invoke('"')
            val decoded = if (key) StringBuilder() else null
            var longKey = false
            while (true) {
                val char = take()
                if (char == '"'.code) { emit?.invoke('"'); return if (longKey) null else decoded?.toString() }
                if (char < 0x20) invalid()
                emit?.invoke(char.toChar())
                val value = if (char == '\\'.code) escape(emit) else char
                if (decoded != null && !longKey) {
                    if (decoded.length == 128) longKey = true else decoded.append(value.toChar())
                }
            }
        }
        fun number(emit: ((Char) -> Unit)?) {
            fun copy() { emit?.invoke(peek().toChar()); take() }
            if (peek() == '-'.code) copy()
            if (peek() == '0'.code) copy() else {
                if (peek() !in '1'.code..'9'.code) invalid()
                while (peek() in '0'.code..'9'.code) copy()
            }
            if (peek() == '.'.code) {
                copy(); if (peek() !in '0'.code..'9'.code) invalid()
                while (peek() in '0'.code..'9'.code) copy()
            }
            if (peek() == 'e'.code || peek() == 'E'.code) {
                copy(); if (peek() == '+'.code || peek() == '-'.code) copy()
                if (peek() !in '0'.code..'9'.code) invalid()
                while (peek() in '0'.code..'9'.code) copy()
            }
        }
    }

    private enum class Shape { Root, FocusRows, PracticeRows, FocusRow, PracticeRow, Attempt, Questions, Scalar, Skip }

    private class Projector(private val input: Cursor, private val limits: WorkspaceProjectionLimits) {
        private val output = StringBuilder()
        private var rows = 0
        private var nodes = 0
        private var rowStart: Int? = null
        private fun emit(char: Char) {
            if (output.length >= limits.projectedChars || rowStart?.let { output.length - it >= limits.rowChars } == true) tooLarge()
            output.append(char)
        }
        private fun text(text: String) { text.forEach(::emit) }
        fun read(): String {
            input.space()
            if (input.peek() != '{'.code) invalid()
            value(Shape.Root, 1)
            input.space()
            if (input.peek() != -1) invalid()
            return output.toString()
        }
        private fun value(shape: Shape, depth: Int) {
            if (depth > limits.depth) tooLarge()
            input.space()
            val keep = shape != Shape.Skip
            if (keep && ++nodes > limits.nodes) tooLarge()
            val emit: ((Char) -> Unit)? = if (keep) ::emit else null
            when (input.peek()) {
                '{'.code -> {
                    if (shape in setOf(Shape.Scalar, Shape.Questions, Shape.FocusRows, Shape.PracticeRows)) {
                        text("{}"); objectValue(Shape.Skip, depth)
                    } else objectValue(shape, depth)
                }
                '['.code -> {
                    if (shape in setOf(Shape.Scalar, Shape.Attempt, Shape.FocusRow, Shape.PracticeRow)) {
                        text("[]"); arrayValue(Shape.Skip, depth)
                    } else arrayValue(shape, depth)
                }
                '"'.code -> input.string(emit)
                't'.code -> input.literal("true", emit)
                'f'.code -> input.literal("false", emit)
                'n'.code -> input.literal("null", emit)
                '-'.code, in '0'.code..'9'.code -> input.number(emit)
                else -> invalid()
            }
        }
        private fun objectValue(shape: Shape, depth: Int) {
            input.expect('{')
            if (shape != Shape.Skip) emit('{')
            var written = false
            input.space()
            if (input.peek() != '}'.code) while (true) {
                val key = input.string(null, key = shape != Shape.Skip)
                input.space(); input.expect(':')
                val child = child(shape, key)
                if (child != Shape.Skip) {
                    if (written) emit(',')
                    text("\"$key\":")
                    written = true
                }
                value(child, depth + 1)
                input.space()
                if (input.peek() != ','.code) break
                input.take(); input.space()
            }
            input.expect('}')
            if (shape != Shape.Skip) emit('}')
        }
        private fun arrayValue(shape: Shape, depth: Int) {
            input.expect('[')
            if (shape != Shape.Skip) emit('[')
            input.space()
            var written = false
            if (input.peek() != ']'.code) while (true) {
                if (shape != Shape.Skip && written) emit(',')
                val child = when (shape) {
                    Shape.FocusRows -> Shape.FocusRow
                    Shape.PracticeRows -> Shape.PracticeRow
                    Shape.Questions -> Shape.Scalar
                    else -> Shape.Skip
                }
                val row = shape == Shape.FocusRows || shape == Shape.PracticeRows
                if (row) { if (++rows > limits.rows) tooLarge(); rowStart = output.length }
                value(child, depth + 1)
                if (row) rowStart = null
                written = true
                input.space()
                if (input.peek() != ','.code) break
                input.take()
            }
            input.expect(']')
            if (shape != Shape.Skip) emit(']')
        }
        private fun child(shape: Shape, key: String?): Shape = when {
            shape == Shape.Root && key == "focusSessions" -> Shape.FocusRows
            shape == Shape.Root && key == "practiceActivities" -> Shape.PracticeRows
            shape == Shape.FocusRow && key in FOCUS_FIELDS -> Shape.Scalar
            shape == Shape.PracticeRow && key in ATTEMPTS -> Shape.Attempt
            shape == Shape.PracticeRow && key in PRACTICE_FIELDS -> Shape.Scalar
            shape == Shape.Attempt && key in setOf("questions", "correctQuestions") -> Shape.Questions
            shape == Shape.Attempt && key in ATTEMPT_FIELDS -> Shape.Scalar
            else -> Shape.Skip
        }
    }

    private val FOCUS_FIELDS = setOf("id", "completedAt", "durationMinutes", "mode")
    private val PRACTICE_FIELDS = setOf("id", "islandId", "completedAt", "answers", "correct", "englishFinalFailure", "englishA1FinalFailure")
    private val ATTEMPTS = setOf("englishA1Attempt", "englishAttempt", "languageAttempt")
    private val ATTEMPT_FIELDS = setOf("curriculum", "area", "level", "part", "mode")
    private fun invalid(): Nothing = throw WorkspaceProjectionFormatException()
    private fun tooLarge(): Nothing = throw NetworkException(NetworkFailure.TooLarge)
}
