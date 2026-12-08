package com.catatkeuangan.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun ReportScreen(r: ReportState, onMonth: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonth(r.month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya")
                }
                Text(
                    formatMonth(r.month), Modifier.weight(1f),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = { onMonth(r.month.plusMonths(1)) }, enabled = r.month < YearMonth.now()) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya")
                }
            }
        }
        item { MonthTotals(r) }
        if (r.income == 0L && r.expense == 0L) {
            item {
                Text(
                    "Belum ada transaksi di bulan ini.",
                    Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LazyColumn
        }
        if (r.expense > 0) item { DailyChartCard(r) }
        if (r.expenseByCategory.isNotEmpty()) item {
            CategoryCard("Pengeluaran per kategori", r.expenseByCategory, r.expense, ExpenseRed)
        }
        if (r.incomeByCategory.isNotEmpty()) item {
            CategoryCard("Pemasukan per kategori", r.incomeByCategory, r.income, IncomeGreen)
        }
    }
}

@Composable
private fun MonthTotals(r: ReportState) {
    val net = r.income - r.expense
    val days = if (r.month == YearMonth.now()) LocalDate.now().dayOfMonth else r.month.lengthOfMonth()
    Card {
        Column(Modifier.padding(16.dp)) {
            Text(if (net >= 0) "Sisa (tabungan) bulan ini" else "Defisit bulan ini", style = MaterialTheme.typography.labelLarge)
            Text(rupiah(net), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row {
                Stat("Pemasukan", rupiah(r.income), IncomeGreen, Modifier.weight(1f))
                Stat("Pengeluaran", rupiah(r.expense), ExpenseRed, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Stat("Rata-rata keluar/hari", rupiah(r.expense / days.coerceAtLeast(1)), null, Modifier.weight(1f))
                val rate = if (r.income > 0) (net * 100 / r.income) else null
                Stat("Rasio menabung", rate?.let { "$it%" } ?: "–", null, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, accent: Color?, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (accent != null) {
                Box(Modifier.padding(end = 6.dp).width(8.dp).height(8.dp).background(accent, RoundedCornerShape(2.dp)))
            }
            Text(value, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        }
    }
}

private val dayFmt = DateTimeFormatter.ofPattern("EEEE, d MMM", ID)

/** Grafik batang pengeluaran harian. Ketuk batang untuk melihat nilainya. */
@Composable
private fun DailyChartCard(r: ReportState) {
    val data = r.dailyExpense
    val maxIdx = data.indices.maxByOrNull { data[it] } ?: 0
    var selected by remember(r.month, data) { mutableStateOf(maxIdx) }
    val max = (data.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val barColor = ExpenseRed
    val dimColor = ExpenseRed.copy(alpha = 0.45f)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val axis = MaterialTheme.colorScheme.outline

    Card {
        Column(Modifier.padding(16.dp)) {
            Text("Pengeluaran harian", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            // "Tooltip" tetap di atas grafik agar tidak tertutup jari
            Text(
                r.month.atDay(selected + 1).format(dayFmt).replaceFirstChar { it.uppercase() } +
                    " · " + rupiah(data.getOrElse(selected) { 0 }) +
                    if (selected == maxIdx) "  (tertinggi)" else "",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Column(Modifier.width(44.dp).height(148.dp).offset(y = (-8).dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(rupiahShort(max), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(6.dp))
                Canvas(
                    Modifier.weight(1f).height(140.dp)
                        .semantics { contentDescription = "Grafik pengeluaran harian ${formatMonth(r.month)}" }
                        .pointerInput(data) {
                            detectTapGestures { pos ->
                                val slot = size.width / data.size
                                selected = (pos.x / slot).toInt().coerceIn(0, data.size - 1)
                            }
                        },
                ) {
                    val n = data.size
                    val slot = size.width / n
                    val gap = 2.dp.toPx()
                    val w = (slot - gap).coerceAtLeast(1f)
                    val radius = minOf(4.dp.toPx(), w / 2)
                    // garis bantu tipis di 50% dan 100%
                    listOf(0f, 0.5f).forEach { f ->
                        drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1f)
                    }
                    data.forEachIndexed { i, v ->
                        if (v <= 0) return@forEachIndexed
                        val h = (v.toFloat() / max * size.height).coerceAtLeast(2f)
                        val left = i * slot + gap / 2
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = left, top = size.height - h, right = left + w, bottom = size.height,
                                    topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                                    bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero,
                                )
                            )
                        }
                        drawPath(path, if (i == selected) barColor else dimColor)
                    }
                    if (data.getOrElse(selected) { 0 } == 0L) {
                        // penanda hari terpilih tanpa pengeluaran
                        drawRect(axis, Offset(selected * slot + gap / 2, size.height - 3f), Size(w, 3f))
                    }
                    drawLine(axis, Offset(0f, size.height), Offset(size.width, size.height), 1.5f)
                }
            }
            // Label tanggal diletakkan tepat di bawah batangnya
            BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 50.dp, top = 4.dp).height(16.dp)) {
                val last = r.month.lengthOfMonth()
                val slot = maxWidth / last
                listOf(1, 10, 20, last).forEach { d ->
                    Text(
                        d.toString(),
                        Modifier.offset(x = slot * (d - 0.5f) - 12.dp).width(24.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(title: String, rows: List<Pair<String, Long>>, total: Long, color: Color) {
    val max = rows.maxOf { it.second }.coerceAtLeast(1)
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            rows.forEach { (cat, v) ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${emojiOf(cat)}  $cat", Modifier.weight(1f))
                        Text(rupiah(v), fontWeight = FontWeight.SemiBold)
                        Text(
                            "  ${(v * 100 / total.coerceAtLeast(1))}%",
                            Modifier.width(44.dp), textAlign = TextAlign.End,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))) {
                        Box(
                            Modifier.fillMaxWidth(v.toFloat() / max).height(8.dp)
                                .background(color, RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}
