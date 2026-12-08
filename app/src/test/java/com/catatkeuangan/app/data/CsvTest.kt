package com.catatkeuangan.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CsvTest {
    @Test fun eksporLaluImporSama() {
        val items = listOf(
            Transaction(type = TxType.EXPENSE, amount = 25000, category = "Makanan", note = "Makan; siang \"enak\"", date = LocalDate.of(2026, 12, 8)),
            Transaction(type = TxType.INCOME, amount = 5_000_000, category = "Gaji", note = "", date = LocalDate.of(2026, 12, 1)),
        )
        assertEquals(items, Csv.import(Csv.export(items)))
    }

    @Test fun imporPemisahKoma() {
        val csv = "Tanggal,Jenis,Kategori,Nominal,Catatan\n2026-12-08,Pengeluaran,Transportasi,\"50.000\",Bensin\nrusak\n"
        val r = Csv.import(csv)
        assertEquals(1, r.size)
        assertEquals(50000L, r[0].amount)
        assertEquals("Bensin", r[0].note)
    }
}
