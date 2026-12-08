package com.catatkeuangan.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

val WarnAmber = Color(0xFFB7791F)

@Composable
fun BudgetScreen(b: BudgetState, onSet: (String, Long) -> Unit, modifier: Modifier = Modifier) {
    var editing by remember { mutableStateOf<BudgetLine?>(null) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("Anggaran ${formatMonth(b.month)}", style = MaterialTheme.typography.labelLarge)
                    if (b.totalBudget == 0L) {
                        Text(
                            "Belum ada anggaran. Ketuk kategori di bawah untuk menentukan batas pengeluaran bulanan.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        val left = b.totalBudget - b.totalSpentBudgeted
                        Text(
                            if (left >= 0) "Sisa ${rupiah(left)}" else "Lebih ${rupiah(-left)}",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Terpakai ${rupiah(b.totalSpentBudgeted)} dari ${rupiah(b.totalBudget)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Bar(b.totalSpentBudgeted.toFloat() / b.totalBudget)
                    }
                }
            }
        }
        items(b.lines, key = { it.category }) { line ->
            Card(Modifier.fillMaxWidth().clickable { editing = line }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${emojiOf(line.category)}  ${line.category}", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Text(
                            if (line.budget > 0) "${rupiah(line.spent)} / ${rupiah(line.budget)}" else "Atur",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (line.budget > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (line.budget > 0) {
                        Spacer(Modifier.height(8.dp))
                        Bar(line.ratio)
                        Spacer(Modifier.height(4.dp))
                        val (label, color) = when {
                            line.spent > line.budget -> "⛔ Melebihi ${rupiah(line.spent - line.budget)}" to ExpenseRed
                            line.ratio >= 0.8f -> "⚠ Hampir habis · sisa ${rupiah(line.budget - line.spent)}" to WarnAmber
                            else -> "✓ Aman · sisa ${rupiah(line.budget - line.spent)}" to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, color = color)
                    } else if (line.spent > 0) {
                        Text(
                            "Terpakai bulan ini ${rupiah(line.spent)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    editing?.let { line ->
        var text by remember(line) { mutableStateOf(if (line.budget > 0) line.budget.toString() else "") }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Anggaran ${line.category}") },
            text = {
                Column {
                    Text("Batas pengeluaran per bulan. Kosongkan untuk menghapus.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter(Char::isDigit).take(13) },
                        label = { Text("Nominal (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = { text.toLongOrNull()?.let { Text(rupiah(it)) } },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onSet(line.category, text.toLongOrNull() ?: 0); editing = null }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } },
        )
    }
}

/** Bilah kemajuan: warna menandakan status, selalu disertai label teks. */
@Composable
private fun Bar(ratio: Float) {
    val color = when {
        ratio > 1f -> ExpenseRed
        ratio >= 0.8f -> WarnAmber
        else -> IncomeGreen
    }
    Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))) {
        Box(Modifier.fillMaxWidth(ratio.coerceIn(0.02f, 1f)).height(8.dp).background(color, RoundedCornerShape(4.dp)))
    }
}
