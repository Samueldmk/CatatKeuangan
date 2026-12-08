package com.catatkeuangan.app.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.catatkeuangan.app.R
import com.catatkeuangan.app.data.Categories
import com.catatkeuangan.app.data.Transaction
import com.catatkeuangan.app.data.TxType
import com.catatkeuangan.app.voice.ParsedVoice
import java.time.LocalDate

/** Data awal formulir; bisa berasal dari transaksi lama atau hasil suara. */
data class Draft(
    val id: Long = 0,
    val type: TxType = TxType.EXPENSE,
    val amount: Long? = null,
    val category: String? = null,
    val note: String = "",
    val date: LocalDate = LocalDate.now(),
    val heard: String? = null,
) {
    companion object {
        fun of(t: Transaction) = Draft(t.id, t.type, t.amount, t.category, t.note, t.date)
        fun of(p: ParsedVoice, baseDate: LocalDate, fallback: Draft = Draft(date = baseDate)) = Draft(
            id = fallback.id,
            type = p.type ?: fallback.type,
            amount = p.amount ?: fallback.amount,
            category = p.category ?: fallback.category,
            note = p.note.ifBlank { fallback.note },
            date = if (p.dayOffset != 0) LocalDate.now().plusDays(p.dayOffset.toLong()) else fallback.date,
            heard = p.text,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TransactionDialog(
    initial: Draft,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit,
    onVoice: (onResult: (Draft) -> Unit, current: Draft) -> Unit,
) {
    val ctx = LocalContext.current
    var type by remember(initial) { mutableStateOf(initial.type) }
    var amountText by remember(initial) { mutableStateOf(initial.amount?.toString() ?: "") }
    var category by remember(initial) { mutableStateOf(initial.category) }
    var note by remember(initial) { mutableStateOf(initial.note) }
    var date by remember(initial) { mutableStateOf(initial.date) }
    var heard by remember(initial) { mutableStateOf(initial.heard) }
    var showError by remember { mutableStateOf(false) }

    fun applyDraft(d: Draft) {
        type = d.type; amountText = d.amount?.toString() ?: amountText
        category = d.category; note = d.note; date = d.date; heard = d.heard
    }
    fun current() = Draft(initial.id, type, amountText.toLongOrNull(), category, note, date)

    val amount = amountText.toLongOrNull()
    val cats = Categories.of(type)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Catat Transaksi" else "Ubah Transaksi") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                heard?.let {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            "🎤 \"$it\"",
                            Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                }

                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(TxType.EXPENSE to "Pengeluaran", TxType.INCOME to "Pemasukan")
                        .forEachIndexed { i, (t, label) ->
                            SegmentedButton(
                                selected = type == t,
                                onClick = {
                                    if (type != t) { type = t; if (category !in Categories.of(t)) category = null }
                                },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                            ) { Text(label) }
                        }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter(Char::isDigit).take(13); showError = false },
                    label = { Text("Nominal (Rp)") },
                    singleLine = true,
                    isError = showError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(if (showError) "Isi nominal terlebih dahulu" else amount?.let { rupiah(it) } ?: "")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c) },
                            colors = FilterChipDefaults.filterChipColors(),
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        DatePickerDialog(
                            ctx, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth,
                        ).show()
                    }) { Text("📅 " + formatDate(date).substringAfter("· ")) }
                }

                FilledTonalButton(
                    onClick = { onVoice({ applyDraft(it) }, current()) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.ic_mic), contentDescription = null)
                    Text("  Isi dengan suara")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (amount == null || amount <= 0) { showError = true; return@TextButton }
                onSave(
                    Transaction(
                        id = initial.id,
                        type = type,
                        amount = amount,
                        category = category ?: "Lainnya",
                        note = note.trim(),
                        date = date,
                    )
                )
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
