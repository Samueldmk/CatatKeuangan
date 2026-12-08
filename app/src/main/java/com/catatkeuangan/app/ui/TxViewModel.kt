package com.catatkeuangan.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.catatkeuangan.app.data.Categories
import com.catatkeuangan.app.data.Csv
import com.catatkeuangan.app.data.Transaction
import com.catatkeuangan.app.data.TransactionDb
import com.catatkeuangan.app.data.TxType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

data class UiState(
    val date: LocalDate = LocalDate.now(),
    val items: List<Transaction> = emptyList(),
    val dayIncome: Long = 0,
    val dayExpense: Long = 0,
    val monthIncome: Long = 0,
    val monthExpense: Long = 0,
    val totalBalance: Long = 0,
)

data class ReportState(
    val month: YearMonth = YearMonth.now(),
    val income: Long = 0,
    val expense: Long = 0,
    val expenseByCategory: List<Pair<String, Long>> = emptyList(),
    val incomeByCategory: List<Pair<String, Long>> = emptyList(),
    /** Pengeluaran per hari, indeks 0 = tanggal 1. */
    val dailyExpense: List<Long> = emptyList(),
)

data class BudgetLine(val category: String, val budget: Long, val spent: Long) {
    val ratio: Float get() = if (budget > 0) spent.toFloat() / budget else 0f
}

data class BudgetState(
    val month: YearMonth = YearMonth.now(),
    val lines: List<BudgetLine> = emptyList(),
) {
    val totalBudget get() = lines.sumOf { it.budget }
    val totalSpentBudgeted get() = lines.filter { it.budget > 0 }.sumOf { it.spent }
}

class TxViewModel(app: Application) : AndroidViewModel(app) {
    private val db = TransactionDb(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _report = MutableStateFlow(ReportState())
    val report: StateFlow<ReportState> = _report.asStateFlow()

    private val _budget = MutableStateFlow(BudgetState())
    val budget: StateFlow<BudgetState> = _budget.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    /** Pesan singkat untuk Snackbar (peringatan anggaran, hasil impor, dll). */
    val messages = _messages.receiveAsFlow()

    init { reloadAll() }

    fun setDate(date: LocalDate) = viewModelScope.launch { loadDay(date) }
    fun setReportMonth(m: YearMonth) = viewModelScope.launch { loadReport(m) }

    fun save(t: Transaction) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.upsert(t) }
        reloadAllNow()
        if (t.type == TxType.EXPENSE) budgetWarning(t)
    }

    fun delete(t: Transaction) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.delete(t.id) }
        reloadAllNow()
    }

    fun setBudget(category: String, amount: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.setBudget(category, amount) }
        loadBudget()
    }

    fun exportCsv(uri: Uri) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val items = db.all()
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use {
                    it.write(Csv.export(items).toByteArray(Charsets.UTF_8))
                }
                items.size
            }
        }
        _messages.send(result.fold({ "$it transaksi berhasil diekspor" }, { "Gagal mengekspor: ${it.message}" }))
    }

    fun importCsv(uri: Uri) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)!!
                    .use { it.readBytes().toString(Charsets.UTF_8) }
                val parsed = Csv.import(text)
                parsed.size to db.importAll(parsed)
            }
        }
        result.onSuccess { (found, added) ->
            _messages.send(
                if (found == 0) "Tidak ada transaksi yang bisa dibaca dari file ini"
                else "$added transaksi diimpor" + if (found > added) " (${found - added} sudah ada, dilewati)" else ""
            )
            reloadAllNow()
        }.onFailure { _messages.send("Gagal mengimpor: ${it.message}") }
    }

    private suspend fun budgetWarning(t: Transaction) {
        if (YearMonth.from(t.date) != YearMonth.now()) return
        val line = _budget.value.lines.firstOrNull { it.category == t.category && it.budget > 0 } ?: return
        val msg = when {
            line.spent > line.budget ->
                "⚠ Anggaran ${line.category} terlampaui ${rupiah(line.spent - line.budget)}"
            line.ratio >= 0.8f ->
                "Anggaran ${line.category} sudah terpakai ${(line.ratio * 100).toInt()}%, sisa ${rupiah(line.budget - line.spent)}"
            else -> return
        }
        _messages.send(msg)
    }

    private fun reloadAll() = viewModelScope.launch { reloadAllNow() }

    private suspend fun reloadAllNow() {
        loadDay(_state.value.date)
        loadReport(_report.value.month)
        loadBudget()
    }

    private suspend fun loadDay(date: LocalDate) {
        _state.value = withContext(Dispatchers.IO) {
            val items = db.byDate(date)
            val month = db.totals(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()))
            val all = db.allTimeTotals()
            UiState(
                date = date,
                items = items,
                dayIncome = items.filter { it.type == TxType.INCOME }.sumOf { it.amount },
                dayExpense = items.filter { it.type == TxType.EXPENSE }.sumOf { it.amount },
                monthIncome = month.first,
                monthExpense = month.second,
                totalBalance = all.first - all.second,
            )
        }
    }

    private suspend fun loadReport(m: YearMonth) {
        _report.value = withContext(Dispatchers.IO) {
            val from = m.atDay(1)
            val to = m.atEndOfMonth()
            val totals = db.totals(from, to)
            val daily = db.dailyExpense(from, to)
            ReportState(
                month = m,
                income = totals.first,
                expense = totals.second,
                expenseByCategory = db.categoryTotals(from, to, TxType.EXPENSE),
                incomeByCategory = db.categoryTotals(from, to, TxType.INCOME),
                dailyExpense = (1..m.lengthOfMonth()).map { daily[m.atDay(it)] ?: 0L },
            )
        }
    }

    private suspend fun loadBudget() {
        _budget.value = withContext(Dispatchers.IO) {
            val m = YearMonth.now()
            val spent = db.categoryTotals(m.atDay(1), m.atEndOfMonth(), TxType.EXPENSE).toMap()
            val budgets = db.budgets()
            val cats = (Categories.expense + spent.keys + budgets.keys).distinct()
            BudgetState(
                month = m,
                lines = cats.map { BudgetLine(it, budgets[it] ?: 0, spent[it] ?: 0) }
                    .sortedWith(compareByDescending<BudgetLine> { it.budget > 0 }.thenByDescending { it.ratio }),
            )
        }
    }
}
