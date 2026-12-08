package com.catatkeuangan.app.data

import java.time.LocalDate

/**
 * Format CSV dengan pemisah titik koma (;) agar langsung terbuka rapi di Excel
 * berbahasa Indonesia. Impor menerima pemisah ; maupun ,.
 */
object Csv {
    private const val HEADER = "Tanggal;Jenis;Kategori;Nominal;Catatan"

    fun export(items: List<Transaction>): String = buildString {
        append('﻿') // BOM agar Excel membaca UTF-8 (emoji, huruf khusus)
        append(HEADER).append("\r\n")
        for (t in items) {
            append(t.date).append(';')
            append(if (t.type == TxType.INCOME) "Pemasukan" else "Pengeluaran").append(';')
            append(quote(t.category)).append(';')
            append(t.amount).append(';')
            append(quote(t.note)).append("\r\n")
        }
    }

    private fun quote(s: String) =
        if (s.any { it == ';' || it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    /** Mengurai CSV. Baris yang tidak valid dilewati. */
    fun import(text: String): List<Transaction> {
        val lines = text.removePrefix("﻿").lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val sep = if (lines[0].count { it == ';' } >= lines[0].count { it == ',' }) ';' else ','
        return lines.drop(1).mapNotNull { line ->
            val f = split(line, sep)
            if (f.size < 4) return@mapNotNull null
            val date = runCatching { LocalDate.parse(f[0].trim()) }.getOrNull() ?: return@mapNotNull null
            val type = when (f[1].trim().lowercase()) {
                "pemasukan", "income", "masuk" -> TxType.INCOME
                "pengeluaran", "expense", "keluar" -> TxType.EXPENSE
                else -> return@mapNotNull null
            }
            val amount = f[3].filter(Char::isDigit).toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            Transaction(
                type = type,
                amount = amount,
                category = f[2].trim().ifBlank { "Lainnya" },
                note = f.getOrNull(4)?.trim() ?: "",
                date = date,
            )
        }
    }

    private fun split(line: String, sep: Char): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                quoted && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == sep && !quoted -> { out += sb.toString(); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString()
        return out
    }
}
