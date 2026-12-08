package com.catatkeuangan.app.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.catatkeuangan.app.data.Transaction
import com.catatkeuangan.app.data.TxType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Merender layar ke PNG (build/screens) untuk dicek tampilannya. Jalankan dengan -Pscreens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        val dir = File(System.getProperty("screens.dir") ?: "build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun screens() {
        val vm = ViewModelProvider(rule.activity)[TxViewModel::class.java]
        val today = LocalDate.now()
        val samples = listOf(
            Triple(TxType.INCOME, 5_000_000L, "Gaji") to "Gaji bulan ini",
            Triple(TxType.EXPENSE, 25_000L, "Makanan") to "Makan siang",
            Triple(TxType.EXPENSE, 50_000L, "Transportasi") to "Isi bensin",
            Triple(TxType.EXPENSE, 350_000L, "Tagihan") to "Bayar listrik",
        )
        samples.forEach { (t, note) -> vm.save(Transaction(type = t.first, amount = t.second, category = t.third, note = note, date = today)) }
        for (d in 1 until today.dayOfMonth) {
            vm.save(Transaction(type = TxType.EXPENSE, amount = 20_000L + (d * 37_000L % 180_000L), category = if (d % 3 == 0) "Belanja" else "Makanan", note = "", date = today.withDayOfMonth(d)))
        }
        vm.setBudget("Makanan", 600_000)
        vm.setBudget("Tagihan", 400_000)
        vm.setBudget("Transportasi", 300_000)
        rule.setContent { CatatTheme { MainScreen(vm, { }, AppActions({}, {}, {})) } }
        Thread.sleep(500)
        shot("1-harian")
        rule.onNodeWithText("Laporan").performClick(); shot("2-laporan")
        rule.onNodeWithText("Anggaran").performClick(); shot("3-anggaran")
    }
}
