package com.catatkeuangan.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableIntStateOf
import com.catatkeuangan.app.reminder.Reminder
import com.catatkeuangan.app.ui.AppActions
import com.catatkeuangan.app.ui.CatatTheme
import com.catatkeuangan.app.ui.MainScreen
import com.catatkeuangan.app.ui.TxViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val vm: TxViewModel by viewModels()
    private var pendingVoice: ((List<String>) -> Unit)? = null
    /** Bertambah setiap kali notifikasi meminta mulai input suara. */
    private val voiceRequests = mutableIntStateOf(0)

    private val speech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val results = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val callback = pendingVoice
        pendingVoice = null
        if (res.resultCode == RESULT_OK && !results.isNullOrEmpty()) callback?.invoke(results)
    }

    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(vm::exportCsv)
    }

    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importCsv)
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Toast.makeText(this, "Izin notifikasi ditolak, pengingat tidak akan muncul.", Toast.LENGTH_LONG).show()
    }

    /**
     * Membuka pengenal suara bawaan Android (Google) dalam bahasa Indonesia.
     * Tidak memerlukan izin mikrofon di aplikasi ini karena perekaman
     * dilakukan oleh layanan pengenal suara sistem.
     */
    private fun startVoice(onResult: (List<String>) -> Unit) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Contoh: \"pengeluaran makan siang 25 ribu\"")
        }
        pendingVoice = onResult
        try {
            speech.launch(intent)
        } catch (e: ActivityNotFoundException) {
            pendingVoice = null
            Toast.makeText(
                this,
                "Pengenal suara tidak tersedia. Pasang/aktifkan aplikasi Google di HP Anda.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private val actions = AppActions(
        exportCsv = { exportFile.launch("catatan-keuangan-${LocalDate.now()}.csv") },
        importCsv = { importFile.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*")) },
        requestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
    )

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(Reminder.EXTRA_START_VOICE, false) == true) {
            intent.removeExtra(Reminder.EXTRA_START_VOICE)
            voiceRequests.intValue++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        Reminder.schedule(this)
        setContent {
            CatatTheme { MainScreen(vm, ::startVoice, actions, voiceRequests.intValue) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }
}
