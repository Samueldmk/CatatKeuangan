package com.catatkeuangan.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catatkeuangan.app.R
import com.catatkeuangan.app.data.Transaction
import com.catatkeuangan.app.data.TxType
import com.catatkeuangan.app.reminder.Reminder
import com.catatkeuangan.app.voice.VoiceParser
import java.time.LocalDate
import java.time.LocalTime

/** Memulai pengenal suara; callback menerima daftar kemungkinan teks. */
typealias VoiceLauncher = (onResult: (List<String>) -> Unit) -> Unit

/** Aksi yang butuh Activity (pemilih file, izin notifikasi). */
class AppActions(
    val exportCsv: () -> Unit,
    val importCsv: () -> Unit,
    val requestNotificationPermission: () -> Unit,
)

private enum class Tab(val label: String, val icon: Int) {
    HARIAN("Harian", R.drawable.ic_today),
    LAPORAN("Laporan", R.drawable.ic_chart),
    ANGGARAN("Anggaran", R.drawable.ic_wallet),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    vm: TxViewModel,
    startVoice: VoiceLauncher,
    actions: AppActions,
    voiceRequests: Int = 0,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val report by vm.report.collectAsStateWithLifecycle()
    val budget by vm.budget.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.HARIAN) }
    var editing by remember { mutableStateOf<Draft?>(null) }
    var toDelete by remember { mutableStateOf<Transaction?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var reminderOpen by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    fun voiceInto(base: Draft, onDraft: (Draft) -> Unit) = startVoice { results ->
        VoiceParser.parseBest(results)?.let { onDraft(Draft.of(it, state.date, base)) }
    }

    // Dibuka dari tombol "Catat dengan suara" di notifikasi pengingat
    LaunchedEffect(voiceRequests) {
        if (voiceRequests > 0) {
            tab = Tab.HARIAN
            voiceInto(Draft(date = LocalDate.now())) { editing = it }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Catat Keuangan", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Ekspor ke CSV / Excel") },
                            onClick = { menuOpen = false; actions.exportCsv() },
                        )
                        DropdownMenuItem(
                            text = { Text("Impor dari CSV") },
                            onClick = { menuOpen = false; actions.importCsv() },
                        )
                        DropdownMenuItem(
                            text = { Text("Pengingat harian") },
                            onClick = { menuOpen = false; reminderOpen = true },
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(painterResource(t.icon), null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (tab == Tab.HARIAN) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExtendedFloatingActionButton(
                        onClick = { editing = Draft(date = state.date) },
                        icon = { Icon(Icons.Filled.Add, null) },
                        text = { Text("Manual") },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    )
                    LargeFloatingActionButton(
                        onClick = { voiceInto(Draft(date = state.date)) { editing = it } },
                        shape = CircleShape,
                    ) {
                        Icon(painterResource(R.drawable.ic_mic), "Catat dengan suara", Modifier.size(36.dp))
                    }
                }
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad)
        when (tab) {
            Tab.HARIAN -> HomeTab(state, vm, m, onEdit = { editing = it }, onDelete = { toDelete = it })
            Tab.LAPORAN -> ReportScreen(report, vm::setReportMonth, m)
            Tab.ANGGARAN -> BudgetScreen(budget, { c, a -> vm.setBudget(c, a) }, m)
        }
    }

    editing?.let { draft ->
        TransactionDialog(
            initial = draft,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null; if (it.date != state.date) vm.setDate(it.date) },
            onVoice = { apply, current -> voiceInto(current, apply) },
        )
    }

    toDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Hapus transaksi?") },
            text = { Text("${tx.category} · ${rupiah(tx.amount)}\n${tx.note}") },
            confirmButton = { TextButton(onClick = { vm.delete(tx); toDelete = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Batal") } },
        )
    }

    if (reminderOpen) ReminderDialog(onDismiss = { reminderOpen = false }, actions)
}

@Composable
private fun ReminderDialog(onDismiss: () -> Unit, actions: AppActions) {
    val ctx = LocalContext.current
    val initial = remember { Reminder.config(ctx) }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var time by remember { mutableStateOf(initial.time) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengingat harian") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Dapatkan notifikasi setiap hari agar tidak lupa mencatat. Dari notifikasi bisa langsung mencatat dengan suara.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktifkan", Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedButton(
                    enabled = enabled,
                    onClick = {
                        TimePickerDialog(ctx, { _, h, mi -> time = LocalTime.of(h, mi) }, time.hour, time.minute, true).show()
                    },
                ) { Text("⏰ Jam %02d:%02d".format(time.hour, time.minute)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Reminder.save(ctx, Reminder.Config(enabled, time))
                if (enabled) actions.requestNotificationPermission()
                onDismiss()
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun HomeTab(
    state: UiState,
    vm: TxViewModel,
    modifier: Modifier,
    onEdit: (Draft) -> Unit,
    onDelete: (Transaction) -> Unit,
) {
    val ctx = LocalContext.current
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 200.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            DateBar(
                date = state.date,
                onPrev = { vm.setDate(state.date.minusDays(1)) },
                onNext = { vm.setDate(state.date.plusDays(1)) },
                onPick = {
                    DatePickerDialog(
                        ctx, { _, y, m, d -> vm.setDate(LocalDate.of(y, m + 1, d)) },
                        state.date.year, state.date.monthValue - 1, state.date.dayOfMonth,
                    ).show()
                },
            )
        }
        item { SummaryCard(state) }
        item {
            Text("Transaksi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        }
        if (state.items.isEmpty()) {
            item {
                Text(
                    "Belum ada catatan.\nTekan tombol 🎤 lalu ucapkan, misalnya:\n" +
                        "\"Pengeluaran makan siang dua puluh lima ribu\"\n" +
                        "\"Pemasukan gaji lima juta\"\n\"Beli bensin 50 ribu kemarin\"",
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.items, key = { it.id }) { tx ->
            TxRow(tx, onClick = { onEdit(Draft.of(tx)) }, onDelete = { onDelete(tx) })
        }
    }
}

@Composable
private fun DateBar(date: LocalDate, onPrev: () -> Unit, onNext: () -> Unit, onPick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Hari sebelumnya") }
        Text(
            formatDate(date),
            Modifier.weight(1f).clickable(onClick = onPick).padding(vertical = 12.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall,
        )
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Hari berikutnya") }
    }
}

@Composable
private fun SummaryCard(s: UiState) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text("Saldo hari ini", style = MaterialTheme.typography.labelLarge)
            Text(
                rupiah(s.dayIncome - s.dayExpense),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            Row {
                Amount("Pemasukan", s.dayIncome, IncomeGreen, Modifier.weight(1f))
                Amount("Pengeluaran", s.dayExpense, ExpenseRed, Modifier.weight(1f))
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(formatMonth(s.date), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Row {
                Amount("Masuk", s.monthIncome, IncomeGreen, Modifier.weight(1f), small = true)
                Amount("Keluar", s.monthExpense, ExpenseRed, Modifier.weight(1f), small = true)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Saldo keseluruhan: ${rupiah(s.totalBalance)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun Amount(label: String, v: Long, color: Color, modifier: Modifier, small: Boolean = false) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            rupiah(v),
            color = color,
            fontWeight = FontWeight.SemiBold,
            style = if (small) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun TxRow(tx: Transaction, onClick: () -> Unit, onDelete: () -> Unit) {
    val income = tx.type == TxType.INCOME
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(emojiOf(tx.category)) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tx.category, fontWeight = FontWeight.Medium)
                if (tx.note.isNotBlank()) {
                    Text(
                        tx.note, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                (if (income) "+ " else "- ") + rupiah(tx.amount),
                color = if (income) IncomeGreen else ExpenseRed,
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, "Hapus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
