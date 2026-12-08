package com.catatkeuangan.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

/** Penyimpanan lokal (SQLite) — data tetap di HP, tanpa internet. */
class TransactionDb(context: Context) :
    SQLiteOpenHelper(context, "catat_keuangan.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE tx (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type INTEGER NOT NULL,
                amount INTEGER NOT NULL,
                category TEXT NOT NULL,
                note TEXT NOT NULL,
                date TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX idx_tx_date ON tx(date)")
        createBudget(db)
    }

    private fun createBudget(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS budget (category TEXT PRIMARY KEY, amount INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createBudget(db)
    }

    // ---------- anggaran ----------
    fun budgets(): Map<String, Long> = readableDatabase.rawQuery("SELECT category, amount FROM budget", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), c.getLong(1)) }
    }

    fun setBudget(category: String, amount: Long) {
        if (amount <= 0) writableDatabase.delete("budget", "category = ?", arrayOf(category))
        else writableDatabase.insertWithOnConflict(
            "budget", null,
            ContentValues().apply { put("category", category); put("amount", amount) },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    // ---------- laporan ----------
    /** Total per kategori untuk satu jenis, urut terbesar. */
    fun categoryTotals(from: LocalDate, to: LocalDate, type: TxType): List<Pair<String, Long>> =
        readableDatabase.rawQuery(
            "SELECT category, SUM(amount) s FROM tx WHERE type = ? AND date BETWEEN ? AND ? GROUP BY category ORDER BY s DESC",
            arrayOf(if (type == TxType.INCOME) "1" else "0", from.toString(), to.toString()),
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getLong(1)) } }

    /** Total pengeluaran per tanggal. */
    fun dailyExpense(from: LocalDate, to: LocalDate): Map<LocalDate, Long> =
        readableDatabase.rawQuery(
            "SELECT date, SUM(amount) FROM tx WHERE type = 0 AND date BETWEEN ? AND ? GROUP BY date",
            arrayOf(from.toString(), to.toString()),
        ).use { c -> buildMap { while (c.moveToNext()) put(LocalDate.parse(c.getString(0)), c.getLong(1)) } }

    // ---------- ekspor / impor ----------
    fun all(): List<Transaction> = query(
        "SELECT id, type, amount, category, note, date FROM tx ORDER BY date, created_at", emptyArray()
    )

    /** Menyimpan banyak transaksi sekaligus; yang persis sama dilewati. Mengembalikan jumlah yang ditambahkan. */
    fun importAll(items: List<Transaction>): Int {
        val db = writableDatabase
        val existing = all().map { it.copy(id = 0) }.toHashSet()
        var added = 0
        db.beginTransaction()
        try {
            for (t in items) {
                val key = t.copy(id = 0)
                if (key in existing) continue
                upsert(key); existing += key; added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return added
    }

    fun upsert(t: Transaction): Long {
        val v = ContentValues().apply {
            put("type", if (t.type == TxType.INCOME) 1 else 0)
            put("amount", t.amount)
            put("category", t.category)
            put("note", t.note)
            put("date", t.date.toString())
        }
        return if (t.id == 0L) {
            v.put("created_at", System.currentTimeMillis())
            writableDatabase.insert("tx", null, v)
        } else {
            writableDatabase.update("tx", v, "id = ?", arrayOf(t.id.toString()))
            t.id
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("tx", "id = ?", arrayOf(id.toString()))
    }

    fun byDate(date: LocalDate): List<Transaction> = query(
        "SELECT id, type, amount, category, note, date FROM tx WHERE date = ? ORDER BY created_at DESC",
        arrayOf(date.toString()),
    )

    /** Total (pemasukan, pengeluaran) dalam rentang tanggal, inklusif. */
    fun totals(from: LocalDate, to: LocalDate): Pair<Long, Long> = sums(
        "WHERE date BETWEEN ? AND ?", arrayOf(from.toString(), to.toString())
    )

    fun allTimeTotals(): Pair<Long, Long> = sums("", emptyArray())

    private fun sums(where: String, args: Array<String>): Pair<Long, Long> {
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(CASE WHEN type=1 THEN amount END),0), " +
                "COALESCE(SUM(CASE WHEN type=0 THEN amount END),0) FROM tx $where",
            args,
        ).use { c ->
            c.moveToFirst()
            return c.getLong(0) to c.getLong(1)
        }
    }

    private fun query(sql: String, args: Array<String>): List<Transaction> =
        readableDatabase.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Transaction(
                        id = c.getLong(0),
                        type = if (c.getInt(1) == 1) TxType.INCOME else TxType.EXPENSE,
                        amount = c.getLong(2),
                        category = c.getString(3),
                        note = c.getString(4),
                        date = LocalDate.parse(c.getString(5)),
                    )
                )
            }
        }
}
