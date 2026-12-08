package com.catatkeuangan.app.voice

import com.catatkeuangan.app.data.TxType

/** Hasil penguraian kalimat ucapan. Field null berarti tidak terdeteksi. */
data class ParsedVoice(
    val text: String,
    val type: TxType?,
    val amount: Long?,
    val category: String?,
    val note: String,
    /** 0 = hari ini, -1 = kemarin, -2 = kemarin lusa. */
    val dayOffset: Int,
)

/**
 * Mengurai kalimat bahasa Indonesia seperti:
 *  - "pengeluaran makan siang dua puluh lima ribu"
 *  - "beli bensin 50rb kemarin"
 *  - "pemasukan gaji 4,5 juta"
 *  - "terima transferan satu juta dua ratus lima puluh ribu"
 */
object VoiceParser {

    private val incomeWords = setOf(
        "pemasukan", "masuk", "terima", "menerima", "diterima", "dapat", "dapet",
        "mendapat", "mendapatkan", "gaji", "gajian", "jual", "menjual", "terjual",
        "penjualan", "bonus", "untung", "laba", "pendapatan", "income", "transferan",
        "dikasih", "dikirimi", "honor", "upah", "thr", "hadiah", "angpao", "omzet",
    )
    private val expenseWords = setOf(
        "pengeluaran", "keluar", "beli", "membeli", "bayar", "membayar", "belanja",
        "jajan", "biaya", "ongkos", "isi", "sewa", "cicilan", "habis", "expense",
    )

    private val incomeCategories = linkedMapOf(
        "Gaji" to setOf("gaji", "gajian", "upah", "honor", "thr", "lembur"),
        "Usaha" to setOf("jual", "menjual", "terjual", "penjualan", "dagang", "dagangan", "usaha", "laba", "untung", "omzet", "jualan"),
        "Bonus" to setOf("bonus", "hadiah", "angpao", "kado", "dikasih", "komisi"),
        "Investasi" to setOf("bunga", "dividen", "investasi", "saham", "reksadana", "deposito"),
    )
    private val expenseCategories = linkedMapOf(
        "Makanan" to setOf(
            "makan", "minum", "kopi", "sarapan", "nasi", "jajan", "snack", "restoran",
            "warteg", "bakso", "mie", "mi", "ayam", "gofood", "grabfood", "teh", "roti",
            "makanan", "minuman", "lauk", "sayur", "buah", "kue", "es",
        ),
        "Transportasi" to setOf(
            "bensin", "ojek", "ojol", "gojek", "grab", "parkir", "tol", "angkot", "bus",
            "kereta", "krl", "mrt", "taksi", "transport", "transportasi", "bbm",
            "pertalite", "pertamax", "solar", "servis", "tiket", "travel",
        ),
        "Tagihan" to setOf(
            "listrik", "pln", "air", "pdam", "internet", "wifi", "pulsa", "kuota",
            "token", "cicilan", "sewa", "kos", "kost", "kontrakan", "bpjs", "tagihan",
            "asuransi", "pajak", "iuran", "arisan",
        ),
        "Kesehatan" to setOf("obat", "dokter", "apotek", "klinik", "vitamin", "periksa", "rumah sakit", "puskesmas"),
        "Hiburan" to setOf("nonton", "bioskop", "game", "netflix", "spotify", "youtube", "liburan", "wisata", "rekreasi", "hiburan", "karaoke"),
        "Pendidikan" to setOf("sekolah", "kuliah", "buku", "kursus", "spp", "les", "ukt", "seminar", "alat tulis"),
        "Belanja" to setOf(
            "belanja", "baju", "celana", "sepatu", "sabun", "sampo", "shopee", "tokopedia",
            "lazada", "sembako", "beras", "minyak", "gula", "telur", "minimarket",
            "indomaret", "alfamart", "pasar", "supermarket", "perabot", "skincare",
        ),
    )

    /** Kata pengisi yang dibuang dari catatan. */
    private val fillerWords = setOf(
        "pemasukan", "pengeluaran", "catat", "tambah", "tambahkan", "sebesar", "seharga",
        "senilai", "sejumlah", "harga", "harganya", "total", "totalnya", "rp", "rupiah",
        "tadi", "kemarin", "lusa", "uang", "duit",
    )

    // ---------- angka ----------
    private val units = mapOf(
        "nol" to 0.0, "satu" to 1.0, "dua" to 2.0, "tiga" to 3.0, "empat" to 4.0,
        "lima" to 5.0, "enam" to 6.0, "tujuh" to 7.0, "delapan" to 8.0, "sembilan" to 9.0,
        "sepuluh" to 10.0, "sebelas" to 11.0, "setengah" to 0.5, "seperempat" to 0.25,
    )
    private val bigMultipliers = mapOf(
        "ribu" to 1e3, "rb" to 1e3, "k" to 1e3, "rebu" to 1e3, "ribuan" to 1e3,
        "juta" to 1e6, "jt" to 1e6, "jeti" to 1e6,
        "miliar" to 1e9, "milyar" to 1e9, "m" to 1e9,
    )
    private val standalone = mapOf(
        "seribu" to 1e3, "sejuta" to 1e6, "semiliar" to 1e9, "semilyar" to 1e9,
        "gopek" to 500.0, "seceng" to 1e3, "noceng" to 2e3, "goceng" to 5e3,
        "ceban" to 1e4, "goban" to 5e4, "cepek" to 100.0, "gocap" to 50.0,
    )

    private data class Span(val start: Int, val end: Int, val value: Double)

    fun parse(raw: String): ParsedVoice {
        val text = raw.trim()
        val normalized = text.lowercase()
            .replace(Regex("(?<=\\d)(?=[a-z])|(?<=[a-z])(?=\\d)"), " ") // 25rb -> 25 rb, rp25 -> rp 25
            .replace(Regex("[^a-z0-9.,\\s]"), " ")
            .replace(Regex("(?<!\\d)[.,]|[.,](?!\\d)"), " ")             // tanda baca bukan bagian angka
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }

        val spans = findNumberSpans(tokens)
        val best = spans.maxByOrNull { it.value }
        val amount = best?.value?.let { Math.round(it) }?.takeIf { it > 0 }

        val words = tokens.toSet()
        val phrase = " " + tokens.joinToString(" ") + " "

        // Jenis transaksi
        var type: TxType? = when {
            "pemasukan" in words -> TxType.INCOME
            "pengeluaran" in words -> TxType.EXPENSE
            else -> {
                val inc = tokens.count { it in incomeWords }
                val exp = tokens.count { it in expenseWords }
                when {
                    inc > exp -> TxType.INCOME
                    exp > inc -> TxType.EXPENSE
                    else -> null
                }
            }
        }

        // Kategori
        fun match(map: Map<String, Set<String>>) = map.entries.firstOrNull { (_, keys) ->
            keys.any { k -> if (' ' in k) phrase.contains(" $k ") else k in words }
        }?.key
        val category = when (type) {
            TxType.INCOME -> match(incomeCategories)
            TxType.EXPENSE -> match(expenseCategories)
            null -> match(incomeCategories)?.also { type = TxType.INCOME }
                ?: match(expenseCategories)?.also { type = TxType.EXPENSE }
        }

        // Tanggal
        val dayOffset = when {
            phrase.contains(" kemarin lusa ") || phrase.contains(" kemarin dulu ") -> -2
            "kemarin" in words -> -1
            else -> 0
        }

        // Catatan = kata-kata tersisa setelah nominal & pengisi dibuang
        val skip = mutableSetOf<Int>()
        for (i in 0 until tokens.size - 1) {
            val pair = tokens[i] + " " + tokens[i + 1]
            if (pair == "hari ini" || pair == "kemarin dulu") { skip += i; skip += i + 1 }
        }
        val noteTokens = tokens.filterIndexed { i, t ->
            i !in skip && (best == null || i !in best.start..best.end) && t !in fillerWords
        }
        val note = noteTokens.joinToString(" ").replaceFirstChar { it.uppercase() }

        return ParsedVoice(text, type, amount, category, note, dayOffset)
    }

    /** Pilih hasil terbaik dari beberapa alternatif pengenal suara. */
    fun parseBest(alternatives: List<String>): ParsedVoice? {
        val parsed = alternatives.filter { it.isNotBlank() }.map { parse(it) }
        return parsed.firstOrNull { it.amount != null } ?: parsed.firstOrNull()
    }

    private fun parseDigits(s: String): Double? {
        val t = s.trim('.', ',')
        return when {
            Regex("^\\d{1,3}(\\.\\d{3})+$").matches(t) -> t.replace(".", "").toDouble()   // 25.000
            Regex("^\\d{1,3}(,\\d{3})+$").matches(t) -> t.replace(",", "").toDouble()     // 25,000
            Regex("^\\d+[.,]\\d+$").matches(t) -> t.replace(',', '.').toDouble()          // 1,5
            Regex("^\\d+$").matches(t) -> t.toDouble()
            else -> null
        }
    }

    private fun findNumberSpans(tokens: List<String>): List<Span> {
        val spans = mutableListOf<Span>()
        var start = -1
        var end = -1
        var total = 0.0    // bagian yang sudah dikalikan ribu/juta
        var current = 0.0  // bagian < 1000 yang sedang dibangun
        var lastUnit = 0.0
        var lastWasDigit = false

        fun flush() {
            if (start >= 0) spans += Span(start, end, total + current)
            start = -1; end = -1; total = 0.0; current = 0.0; lastUnit = 0.0; lastWasDigit = false
        }
        fun mark(i: Int) { if (start < 0) start = i; end = i }
        val inNumber = { start >= 0 }

        for ((i, tok) in tokens.withIndex()) {
            val digits = if (tok[0].isDigit()) parseDigits(tok) else null
            when {
                digits != null -> {
                    if (inNumber() && lastWasDigit) flush() // dua angka berurutan = dua angka berbeda
                    mark(i); current += digits; lastUnit = 0.0; lastWasDigit = true
                    continue
                }
                tok in units -> {
                    mark(i); val v = units.getValue(tok); current += v; lastUnit = v
                }
                tok in standalone -> { mark(i); total += standalone.getValue(tok); lastUnit = 0.0 }
                tok == "belas" && inNumber() -> { mark(i); current += 10; lastUnit = 0.0 }
                tok == "puluh" && inNumber() -> {
                    mark(i); current = current - lastUnit + lastUnit * 10; lastUnit = 0.0
                }
                tok == "seratus" -> { mark(i); current += 100; lastUnit = 0.0 }
                tok == "ratus" && inNumber() -> {
                    mark(i); current = current - lastUnit + lastUnit * 100; lastUnit = 0.0
                }
                tok in bigMultipliers && inNumber() -> {
                    mark(i)
                    val m = bigMultipliers.getValue(tok)
                    // "1 juta 500 ribu": ribu hanya mengalikan bagian setelah juta
                    total += (if (current == 0.0) 1.0 else current) * m
                    current = 0.0; lastUnit = 0.0
                }
                (tok == "rp" || tok == "rupiah") && inNumber() -> mark(i)
                else -> flush()
            }
            lastWasDigit = false
        }
        flush()
        return spans
    }
}
