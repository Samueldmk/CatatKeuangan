package com.catatkeuangan.app.ui

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val ID: Locale = Locale.forLanguageTag("id-ID")

private val numberFormat = DecimalFormat("#,##0", DecimalFormatSymbols(ID).apply {
    groupingSeparator = '.'
    decimalSeparator = ','
})

fun rupiah(v: Long): String = (if (v < 0) "-Rp " else "Rp ") + numberFormat.format(kotlin.math.abs(v))

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID)
private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", ID)

fun formatDate(d: LocalDate): String {
    val today = LocalDate.now()
    val prefix = when (d) {
        today -> "Hari ini · "
        today.minusDays(1) -> "Kemarin · "
        else -> ""
    }
    return prefix + d.format(longDate)
}

fun formatMonth(d: LocalDate): String = d.format(monthName).replaceFirstChar { it.uppercase() }

val categoryEmoji = mapOf(
    "Makanan" to "🍜", "Transportasi" to "🛵", "Belanja" to "🛒", "Tagihan" to "🧾",
    "Kesehatan" to "💊", "Hiburan" to "🎬", "Pendidikan" to "📚", "Gaji" to "💼",
    "Usaha" to "🏪", "Bonus" to "🎁", "Investasi" to "📈",
)

fun emojiOf(category: String) = categoryEmoji[category] ?: "💰"

/** Versi ringkas untuk label sumbu: 1,2 jt / 450 rb. */
fun rupiahShort(v: Long): String = when {
    v >= 1_000_000 -> String.format(ID, "%.1f jt", v / 1e6).replace(",0 ", " ")
    v >= 1_000 -> "${v / 1000} rb"
    else -> v.toString()
}

fun formatMonth(m: java.time.YearMonth): String = formatMonth(m.atDay(1))
