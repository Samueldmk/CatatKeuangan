package com.catatkeuangan.app.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.catatkeuangan.app.MainActivity
import com.catatkeuangan.app.R
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Pengingat harian untuk mencatat keuangan. Disimpan di SharedPreferences. */
object Reminder {
    private const val PREFS = "pengaturan"
    private const val CHANNEL = "pengingat"
    const val EXTRA_START_VOICE = "start_voice"

    data class Config(val enabled: Boolean, val time: LocalTime)

    fun config(ctx: Context): Config {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Config(
            enabled = p.getBoolean("reminder_on", false),
            time = LocalTime.of(p.getInt("reminder_h", 20), p.getInt("reminder_m", 0)),
        )
    }

    fun save(ctx: Context, c: Config) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("reminder_on", c.enabled)
            .putInt("reminder_h", c.time.hour)
            .putInt("reminder_m", c.time.minute)
            .apply()
        schedule(ctx)
    }

    private fun alarmIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Menjadwalkan (atau membatalkan) alarm harian sesuai pengaturan. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(ctx)
        am.cancel(pi)
        val c = config(ctx)
        if (!c.enabled) return
        var next = LocalDateTime.now().with(c.time).withSecond(0)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Tidak presisi (bisa bergeser beberapa menit) agar hemat baterai & tanpa izin alarm khusus.
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, millis, AlarmManager.INTERVAL_DAY, pi)
    }

    fun notify(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Pengingat harian", NotificationManager.IMPORTANCE_DEFAULT)
        )
        fun open(voice: Boolean, code: Int) = PendingIntent.getActivity(
            ctx, code,
            Intent(ctx, MainActivity::class.java)
                .putExtra(EXTRA_START_VOICE, voice)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("Sudah catat keuangan hari ini?")
            .setContentText("Ketuk 🎤 lalu sebutkan pemasukan atau pengeluaranmu.")
            .setContentIntent(open(false, 10))
            .addAction(R.drawable.ic_mic, "Catat dengan suara", open(true, 11))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(1, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminder.notify(context)
}

/** Menjadwalkan ulang setelah HP dinyalakan ulang atau aplikasi diperbarui. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminder.schedule(context)
}
