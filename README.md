# Catat Keuangan

Aplikasi Android untuk mencatat pemasukan dan pengeluaran harian, dengan input suara berbahasa Indonesia.

## Fitur
- Catat pemasukan dan pengeluaran per hari, lengkap dengan kategori dan catatan.
- **Input suara**: tekan tombol 🎤 lalu ucapkan, misalnya:
  - "Pengeluaran makan siang dua puluh lima ribu"
  - "Beli bensin 50 ribu kemarin"
  - "Pemasukan gaji 4,5 juta"
  - "Jual kue tiga ratus ribu"
  - "Bayar listrik satu juta dua ratus ribu"
  
  Aplikasi mengenali jenis (pemasukan/pengeluaran), nominal (angka atau kata, termasuk "rb", "jt", "setengah juta", "goceng", "ceban"),
  kategori, catatan, dan tanggal ("kemarin"). Hasilnya ditampilkan dulu untuk dicek sebelum disimpan.
- **Harian**: saldo hari ini, total bulan ini, saldo keseluruhan; pindah tanggal, ubah (ketuk) dan hapus transaksi.
- **Laporan bulanan**: sisa/defisit, rata-rata pengeluaran per hari, rasio menabung, grafik pengeluaran harian
  (ketuk batang untuk melihat nilainya), dan rincian pemasukan/pengeluaran per kategori.
- **Anggaran**: atur batas pengeluaran bulanan per kategori. Status Aman / Hampir habis (≥80%) / Melebihi,
  plus peringatan otomatis saat mencatat pengeluaran.
- **Ekspor & impor CSV** (menu ⋮): file langsung terbuka di Excel/Google Sheets; bisa dipakai sebagai backup
  dan untuk memindahkan data ke HP baru (data yang sama tidak terimpor dua kali).
- **Pengingat harian** (menu ⋮): notifikasi pada jam pilihan, dengan tombol "Catat dengan suara".
- Data disimpan di HP (SQLite), tanpa internet. Pengenal suara memakai layanan Google di HP.

## Unduh APK
- **Versi terbaru dari kode**: buka tab **Actions** → pilih run "Build APK" teratas yang berhasil → unduh file
  `CatatKeuangan-xxxxxxx.apk` di bagian *Artifacts* (perlu login GitHub; file berupa .zip berisi APK).
- **Versi rilis**: buat tag versi, maka APK otomatis dilampirkan di halaman **Releases**:

      git tag v1.0 && git push origin v1.0

## Build
Butuh JDK 17+ dan Android SDK (platform 35).

    ./gradlew assembleRelease      # APK: app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # uji pengurai suara, CSV, dan render layar ke folder screens/

Atau buka folder ini di Android Studio.

Catatan: build rilis ditandatangani dengan kunci debug agar bisa langsung dipasang.
Ganti `signingConfig` di `app/build.gradle.kts` dengan kunci Anda sendiri sebelum diunggah ke Play Store.

## Struktur
- `voice/VoiceParser.kt` — mengurai kalimat ucapan menjadi transaksi
- `data/` — model, database SQLite (transaksi & anggaran), ekspor/impor CSV
- `reminder/` — pengingat harian (AlarmManager + notifikasi)
- `ui/` — tampilan (Jetpack Compose): Harian, Laporan, Anggaran, formulir; dan ViewModel
- `MainActivity.kt` — membuka pengenal suara Android (bahasa `id-ID`)

## Tampilan

| Harian | Laporan | Anggaran |
|---|---|---|
| ![Harian](screens/1-harian.png) | ![Laporan](screens/2-laporan.png) | ![Anggaran](screens/3-anggaran.png) |
