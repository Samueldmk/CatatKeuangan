package com.catatkeuangan.app.voice

import com.catatkeuangan.app.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceParserTest {
    private fun amount(s: String) = VoiceParser.parse(s).amount

    @Test fun angkaDigit() {
        assertEquals(25000L, amount("makan siang 25.000"))
        assertEquals(25000L, amount("makan siang Rp25.000"))
        assertEquals(25000L, amount("makan siang 25000"))
        assertEquals(25000L, amount("kopi 25rb"))
        assertEquals(25000L, amount("kopi 25 ribu"))
        assertEquals(15000L, amount("parkir 15k"))
        assertEquals(1_500_000L, amount("gaji 1,5 juta"))
        assertEquals(1_500_000L, amount("gaji 1.5 jt"))
        assertEquals(2_500_000L, amount("sewa 2.500.000"))
        assertEquals(1_250_000L, amount("bonus 1 juta 250 ribu"))
    }

    @Test fun angkaKata() {
        assertEquals(25000L, amount("pengeluaran makan siang dua puluh lima ribu"))
        assertEquals(150000L, amount("belanja seratus lima puluh ribu"))
        assertEquals(250000L, amount("belanja dua ratus lima puluh ribu"))
        assertEquals(1_200_000L, amount("satu juta dua ratus ribu"))
        assertEquals(1_500_000L, amount("satu setengah juta"))
        assertEquals(500_000L, amount("setengah juta"))
        assertEquals(15000L, amount("lima belas ribu"))
        assertEquals(1000L, amount("seribu"))
        assertEquals(11500L, amount("sebelas ribu lima ratus"))
        assertEquals(5000L, amount("parkir goceng"))
    }

    @Test fun pilihNominalTerbesar() {
        val p = VoiceParser.parse("beli 2 kopi 30 ribu")
        assertEquals(30000L, p.amount)
        assertEquals("Beli 2 kopi", p.note)
        assertEquals("Makanan", p.category)
    }

    @Test fun jenisKategoriCatatan() {
        val a = VoiceParser.parse("pengeluaran makan siang dua puluh lima ribu")
        assertEquals(TxType.EXPENSE, a.type)
        assertEquals("Makanan", a.category)
        assertEquals("Makan siang", a.note)

        val b = VoiceParser.parse("pemasukan gaji bulan ini 4,5 juta")
        assertEquals(TxType.INCOME, b.type)
        assertEquals("Gaji", b.category)
        assertEquals(4_500_000L, b.amount)
        assertEquals("Gaji bulan ini", b.note)
        assertEquals("Makan bakso", VoiceParser.parse("makan bakso hari ini 20 ribu").note)

        val c = VoiceParser.parse("isi bensin 50 ribu kemarin")
        assertEquals(TxType.EXPENSE, c.type)
        assertEquals("Transportasi", c.category)
        assertEquals(-1, c.dayOffset)

        val d = VoiceParser.parse("jual kue tiga ratus ribu")
        assertEquals(TxType.INCOME, d.type)
        assertEquals("Usaha", d.category)
        assertEquals(300000L, d.amount)

        val e = VoiceParser.parse("bayar listrik 350.000")
        assertEquals(TxType.EXPENSE, e.type)
        assertEquals("Tagihan", e.category)
    }

    @Test fun alternatifTerbaik() {
        val p = VoiceParser.parseBest(listOf("makan siang", "makan siang 20 ribu"))
        assertEquals(20000L, p?.amount)
    }
}
