package com.despesas.gestor.data.statement

import android.content.Context
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.math.RoundingMode
import java.time.ZoneId
import java.util.zip.ZipInputStream

/**
 * Abre o ficheiro escolhido pelo utilizador e devolve os movimentos.
 * Suporta CSV/TXT e Excel moderno (.xlsx). Tudo é lido no telemóvel.
 */
object StatementReader {

    fun read(context: Context, uri: Uri, zone: ZoneId): List<BankMovement> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw StatementException("Não consegui abrir o ficheiro.")
        if (bytes.size > 20 * 1024 * 1024) throw StatementException("O ficheiro é demasiado grande.")

        return when {
            // .xlsx é um ZIP ("PK").
            bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() ->
                StatementParser.parseRows(XlsxReader.read(bytes), zone)
            // .xls antigo (formato binário do Office 97).
            bytes.size > 4 && bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() ->
                throw StatementException(
                    "Este é o formato Excel antigo (.xls). No homebanking escolhe " +
                        "exportar em CSV, ou abre-o no Excel e guarda como .xlsx."
                )
            bytes.size > 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() ->
                throw StatementException(
                    "O extrato em PDF não pode ser lido. No homebanking escolhe " +
                        "exportar os movimentos em CSV ou Excel."
                )
            else -> StatementParser.parseCsv(StatementParser.decode(bytes), zone)
        }
    }
}

/** Leitor mínimo de .xlsx: lê a primeira folha como uma tabela de texto. */
object XlsxReader {

    fun read(bytes: ByteArray): List<List<String>> {
        var shared: ByteArray? = null
        val sheets = sortedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                when {
                    name == "xl/sharedStrings.xml" -> shared = zip.readBytes()
                    name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") ->
                        sheets[name] = zip.readBytes()
                }
            }
        }
        val sheet = sheets.entries.minByOrNull { sheetNumber(it.key) }?.value
            ?: throw StatementException("O ficheiro Excel não tem folhas.")
        val strings = shared?.let { readSharedStrings(it) } ?: emptyList()
        return readSheet(sheet, strings)
    }

    private fun sheetNumber(name: String): Int =
        name.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: Int.MAX_VALUE

    private fun parser(bytes: ByteArray): XmlPullParser =
        Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

    private fun readSharedStrings(bytes: ByteArray): List<String> {
        val out = ArrayList<String>()
        val p = parser(bytes)
        val current = StringBuilder()
        var inSi = false
        var inT = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "si" -> { inSi = true; current.clear() }
                    "t" -> inT = inSi
                }
                XmlPullParser.TEXT -> if (inT) current.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "t" -> inT = false
                    "si" -> { out.add(current.toString()); inSi = false }
                }
            }
        }
        return out
    }

    private fun readSheet(bytes: ByteArray, strings: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val p = parser(bytes)
        var row: MutableMap<Int, String>? = null
        var col = 0
        var type: String? = null
        val value = StringBuilder()
        var inValue = false
        var nextCol = 0
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> { row = HashMap(); nextCol = 0 }
                    "c" -> {
                        col = p.getAttributeValue(null, "r")?.let { columnIndex(it) } ?: nextCol
                        type = p.getAttributeValue(null, "t")
                        value.clear()
                    }
                    "v", "t" -> inValue = true
                }
                XmlPullParser.TEXT -> if (inValue) value.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        val raw = value.toString()
                        val text = when (type) {
                            "s" -> raw.toIntOrNull()?.let { strings.getOrNull(it) }.orEmpty()
                            "str", "inlineStr", "b", "e" -> raw
                            else -> raw.toBigDecimalOrNull()
                                ?.setScale(2, RoundingMode.HALF_UP)?.toPlainString() ?: raw
                        }
                        row?.put(col, text)
                        nextCol = col + 1
                    }
                    "row" -> {
                        row?.let { r ->
                            val width = (r.keys.maxOrNull() ?: -1) + 1
                            rows.add(List(width) { r[it].orEmpty() })
                        }
                        row = null
                    }
                }
            }
        }
        return rows
    }

    /** "C12" -> 2 */
    private fun columnIndex(ref: String): Int {
        var n = 0
        for (ch in ref) {
            if (!ch.isLetter()) break
            n = n * 26 + (ch.uppercaseChar() - 'A' + 1)
        }
        return n - 1
    }
}
