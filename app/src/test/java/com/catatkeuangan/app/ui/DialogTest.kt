package com.catatkeuangan.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DialogTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun plainAlertDialog() {
        rule.setContent { CatatTheme { AlertDialog(onDismissRequest = {}, confirmButton = { Text("OK") }, text = { Text("hai") }) } }
        rule.waitForIdle()
    }

    @Test fun manualFromMainScreen() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[TxViewModel::class.java]
        rule.setContent { CatatTheme { MainScreen(vm, { }, AppActions({}, {}, {})) } }
        rule.onNodeWithText("Manual", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Catat Transaksi").assertExists()
    }

    @Test fun voiceDraftScreenshot() {
        val p = com.catatkeuangan.app.voice.VoiceParser.parse("beli bensin lima puluh ribu kemarin")
        rule.setContent { CatatTheme { TransactionDialog(Draft.of(p, java.time.LocalDate.now()), {}, {}, { _, _ -> }) } }
        rule.waitForIdle()
        val d = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val v = d.window!!.decorView
        val bmp = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        val dir = java.io.File(System.getProperty("screens.dir") ?: "build/screens").apply { mkdirs() }
        java.io.File(dir, "4-form-suara.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun transactionDialog() {
        rule.setContent { CatatTheme { TransactionDialog(Draft(), {}, {}, { _, _ -> }) } }
        rule.waitForIdle()
    }
}
