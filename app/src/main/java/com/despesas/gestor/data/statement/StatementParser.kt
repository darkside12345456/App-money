package com.despesas.gestor.data.statement

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Um movimento do extrato. [amount] é negativo para saídas (gastos). */
data class BankMovement(
    val dateMillis: Long,
    val description: String,
    val amount: Double
) {
    val isExpense: Boolean get() = amount < 0
    val absAmount: Double get() = kotlin.math.abs(amount)
}

class StatementException(message: String) : Exception(message)

/**
 * Lê extratos bancários exportados do homebanking (CSV ou Excel já convertido
 * em linhas). Não depende de nenhum banco em particular: procura a linha de
 * cabeçalho e reconhece as colunas pelo nome (Data, Descrição, Montante,
 * Débito, Crédito, …), em português ou inglês. Se não houver cabeçalho,
 * deduz as colunas pelo conteúdo.
 */
object StatementParser {

    fun parseCsv(text: String, zone: ZoneId): List<BankMovement> =
        parseRows(CsvReader.read(text), zone)

    fun parseRows(rows: List<List<String>>, zone: ZoneId): List<BankMovement> {
        val clean = rows.map { r -> r.map { it.trim() } }.filter { r -> r.any { it.isNotEmpty() } }
        if (clean.isEmpty()) throw StatementException("O ficheiro está vazio.")

        val layout = findHeaderLayout(clean) ?: inferLayout(clean)
            ?: throw StatementException(
                "Não reconheci as colunas do extrato. Exporta em CSV ou Excel com " +
                    "as colunas Data, Descrição e Montante (ou Débito/Crédito)."
            )

        val out = ArrayList<BankMovement>()
        for (i in layout.firstDataRow until clean.size) {
            val row = clean[i]
            val date = row.getOrNull(layout.date)?.let { parseDate(it) } ?: continue
            val amount = layout.amountOf(row) ?: continue
            if (amount == 0.0) continue
            val description = layout.description
                ?.let { row.getOrNull(it) }
                ?.takeIf { it.isNotBlank() }
                ?: "Movimento"
            out += BankMovement(
                dateMillis = date.atStartOfDay(zone).toInstant().toEpochMilli(),
                description = description.replace(Regex("\\s+"), " "),
                amount = amount
            )
        }
        if (out.isEmpty()) throw StatementException("Não encontrei movimentos no ficheiro.")

        // Extratos de cartão de crédito trazem muitas vezes os gastos como
        // valores positivos e sem indicação de sinal: nesse caso, são gastos.
        return if (!layout.hasSignInfo && out.none { it.amount < 0 }) {
            out.map { it.copy(amount = -it.amount) }
        } else out
    }

    // --- Colunas -----------------------------------------------------------

    private class Layout(
        val firstDataRow: Int,
        val date: Int,
        val description: Int?,
        val amount: Int?,
        val debit: Int?,
        val credit: Int?,
        val sign: Int?
    ) {
        val hasSignInfo: Boolean get() = debit != null || credit != null || sign != null

        fun amountOf(row: List<String>): Double? {
            if (debit != null || credit != null) {
                val d = debit?.let { row.getOrNull(it) }?.let { parseMoney(it) }
                val c = credit?.let { row.getOrNull(it) }?.let { parseMoney(it) }
                if (d == null && c == null) {
                    return amount?.let { row.getOrNull(it) }?.let { parseMoney(it) }
                }
                return (c?.let { kotlin.math.abs(it) } ?: 0.0) - (d?.let { kotlin.math.abs(it) } ?: 0.0)
            }
            val value = amount?.let { row.getOrNull(it) }?.let { parseMoney(it) } ?: return null
            val s = sign?.let { row.getOrNull(it) }?.let { norm(it) }
            return when {
                s == null || s.isEmpty() -> value
                s in DEBIT_SIGNS -> -kotlin.math.abs(value)
                s in CREDIT_SIGNS -> kotlin.math.abs(value)
                else -> value
            }
        }
    }

    private val DEBIT_SIGNS = setOf("d", "db", "deb", "debito", "debit", "-", "saida")
    private val CREDIT_SIGNS = setOf("c", "cr", "cred", "credito", "credit", "+", "entrada")

    private val DATE_WORDS = listOf("data", "date", "fecha", "dia")
    private val DESC_WORDS = listOf(
        "descri", "designa", "movimento", "detalhe", "description", "concepto",
        "historico", "operacao", "narrativa", "beneficiario", "comerciante"
    )
    private val AMOUNT_WORDS = listOf("montante", "valor", "importancia", "amount", "quantia", "total")
    private val DEBIT_WORDS = listOf("debito", "debit", "saida")
    private val CREDIT_WORDS = listOf("credito", "credit", "entrada", "recebimento")
    private val SIGN_WORDS = listOf("d/c", "c/d", "sinal", "tipo de movimento", "natureza")

    private fun findHeaderLayout(rows: List<List<String>>): Layout? {
        for (r in 0 until minOf(rows.size, 40)) {
            val headers = rows[r].map { norm(it) }
            val dateCols = headers.indices.filter { i -> DATE_WORDS.any { headers[i].contains(it) } }
            if (dateCols.isEmpty()) continue
            // Preferir "Data movimento"/"Data lançamento" à "Data valor".
            val date = dateCols.firstOrNull { !headers[it].contains("valor") } ?: dateCols.first()

            fun find(words: List<String>, exclude: Set<Int>) = headers.indices.firstOrNull { i ->
                i !in exclude && i !in dateCols && !headers[i].contains("saldo") &&
                    words.any { headers[i].contains(it) }
            }
            val debit = find(DEBIT_WORDS, emptySet())
            val credit = find(CREDIT_WORDS, setOfNotNull(debit))
            val amount = find(AMOUNT_WORDS, setOfNotNull(debit, credit))
            if (amount == null && debit == null && credit == null) continue
            val sign = headers.indices.firstOrNull { i ->
                i != date && i != amount &&
                    (headers[i] == "tipo" || headers[i] == "type" || SIGN_WORDS.any { headers[i].contains(it) })
            }
            val description = headers.indices.firstOrNull { i ->
                i != date && i != amount && i != debit && i != credit &&
                    DESC_WORDS.any { headers[i].contains(it) }
            } ?: guessDescription(rows.drop(r + 1), setOfNotNull(date, amount, debit, credit, sign))
            return Layout(r + 1, date, description, amount, debit, credit, sign)
        }
        return null
    }

    /** Sem cabeçalho: deduz as colunas pelo conteúdo das linhas. */
    private fun inferLayout(rows: List<List<String>>): Layout? {
        val width = rows.maxOf { it.size }
        val sample = rows.take(60)
        fun ratio(col: Int, test: (String) -> Boolean): Double {
            val values = sample.mapNotNull { it.getOrNull(col)?.takeIf { v -> v.isNotBlank() } }
            if (values.isEmpty()) return 0.0
            return values.count(test).toDouble() / values.size
        }
        val date = (0 until width).firstOrNull { ratio(it) { v -> parseDate(v) != null } > 0.6 } ?: return null
        val numeric = (0 until width).filter { it != date && ratio(it) { v -> parseMoney(v) != null } > 0.6 }
        if (numeric.isEmpty()) return null
        // A coluna com valores negativos é o montante; senão, a primeira (a
        // última costuma ser o saldo).
        val amount = numeric.firstOrNull { col -> sample.any { (it.getOrNull(col)?.let(::parseMoney) ?: 0.0) < 0 } }
            ?: numeric.first()
        val description = guessDescription(rows, setOf(date) + numeric)
        val firstData = rows.indexOfFirst { it.getOrNull(date)?.let(::parseDate) != null }
        return Layout(firstData.coerceAtLeast(0), date, description, amount, null, null, null)
    }

    private fun guessDescription(rows: List<List<String>>, exclude: Set<Int>): Int? {
        val width = rows.take(60).maxOfOrNull { it.size } ?: return null
        return (0 until width)
            .filter { it !in exclude }
            .maxByOrNull { col ->
                rows.take(60).sumOf { r ->
                    val v = r.getOrNull(col).orEmpty()
                    if (parseMoney(v) != null || parseDate(v) != null) 0 else v.count { it.isLetter() }
                }
            }
    }

    // --- Valores -----------------------------------------------------------

    /**
     * Converte "1.234,56", "-12,50", "12.50", "1,234.56", "(12,50)", "12,50 €",
     * "-1 234,56 EUR" em número. Devolve null se o texto não for um valor.
     */
    fun parseMoney(raw: String): Double? {
        var t = raw.trim()
        if (t.isEmpty()) return null
        var negative = false
        if (t.startsWith("(") && t.endsWith(")")) { negative = true; t = t.substring(1, t.length - 1) }
        t = t.replace("EUR", "", ignoreCase = true).replace("€", "")
            .replace("\u00A0", "").replace(" ", "").replace("'", "")
        if (t.endsWith("-")) { negative = !negative; t = t.dropLast(1) }
        if (t.startsWith("+")) t = t.drop(1)
        if (t.startsWith("-")) { negative = !negative; t = t.drop(1) }
        if (t.isEmpty() || !t.all { it.isDigit() || it == '.' || it == ',' }) return null
        if (!t.any { it.isDigit() }) return null

        val lastComma = t.lastIndexOf(',')
        val lastDot = t.lastIndexOf('.')
        t = when {
            lastComma >= 0 && lastDot >= 0 ->
                if (lastComma > lastDot) t.replace(".", "").replace(',', '.') else t.replace(",", "")
            // Em português a vírgula é o separador decimal ("12,50").
            lastComma >= 0 ->
                if (t.count { it == ',' } > 1) t.replace(",", "") else t.replace(',', '.')
            lastDot >= 0 -> {
                val decimals = t.length - lastDot - 1
                // "1.234" (milhares) vs "12.50" (decimal).
                if (t.count { it == '.' } > 1 || decimals == 3) t.replace(".", "") else t
            }
            else -> t
        }
        val value = t.toDoubleOrNull() ?: return null
        return if (negative) -value else value
    }

    private val DATE_FORMATS = listOf(
        "dd-MM-yyyy", "dd/MM/yyyy", "dd.MM.yyyy", "yyyy-MM-dd", "yyyy/MM/dd",
        "dd-MM-yy", "dd/MM/yy", "d/M/yyyy", "d-M-yyyy", "yyyyMMdd"
    ).map { DateTimeFormatter.ofPattern(it) }

    /** Lê datas em vários formatos (e números de série de datas do Excel). */
    fun parseDate(raw: String): LocalDate? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        // Número de série do Excel (ex.: 45291 = 31/12/2023).
        if (Regex("""\d{5}(\.\d+)?""").matches(t)) {
            val serial = t.toDouble().toLong()
            return if (serial in 20000..80000) LocalDate.of(1899, 12, 30).plusDays(serial) else null
        }
        val datePart = t.split(' ', 'T').first()
        for (f in DATE_FORMATS) {
            runCatching { return LocalDate.parse(datePart, f) }
        }
        runCatching { return LocalDateTime.parse(t).toLocalDate() }
        return null
    }

    fun norm(text: String): String =
        Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")

    /** Descodifica os bytes do ficheiro (UTF-8, ou Windows-1252 dos bancos). */
    fun decode(bytes: ByteArray): String {
        val text = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
        return text.removePrefix("\uFEFF")
    }
}

/** Leitor de CSV simples: deteta o separador (; , tab |) e respeita aspas. */
object CsvReader {
    fun read(text: String): List<List<String>> {
        val lines = text.lines()
        val sample = lines.filter { it.isNotBlank() }.take(30)
        val delimiter = listOf(';', ',', '\t', '|').maxByOrNull { d ->
            // O separador certo aparece um número consistente de vezes.
            val counts = sample.map { line -> line.count { it == d } }.filter { it > 0 }
            if (counts.isEmpty()) 0 else counts.groupingBy { it }.eachCount().maxOf { it.value } * 10 + counts.max()
        } ?: ';'
        return parse(text, delimiter)
    }

    private fun parse(text: String, delimiter: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == delimiter -> { row.add(cell.toString()); cell.clear() }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.clear()
                    rows.add(row); row = ArrayList()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows
    }
}
