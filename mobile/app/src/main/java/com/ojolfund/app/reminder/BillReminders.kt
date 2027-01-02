package com.ojolfund.app.reminder

import android.Manifest
import android.annotation.SuppressLint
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
import com.ojolfund.app.MainActivity
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.reminderTriggerMillis
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.wibDateParam

private const val CHANNEL_ID = "bill_reminder"
private const val PREFS = "bill_reminders"
private const val KEY_SCHEDULED = "scheduled"
private const val KEY_SHOWN = "shown"
private const val EXTRA_ID = "bill_id"
private const val EXTRA_TEXT = "text"

/**
 * Pengingat tagihan H-N dari data server (`remind_days_before`, `remind_now`). Server tidak mengirim
 * notifikasi, jadi aplikasi memasang alarm lokal. Alarm hilang saat HP restart dan dipasang ulang saat
 * aplikasi dibuka; waktunya tidak presisi karena memakai alarm hemat daya.
 */
object BillReminders {

    /** Pasang ulang semua pengingat dari daftar tagihan terbaru; yang lunas atau dihapus dibatalkan. */
    fun sync(context: Context, bills: List<BillDto>) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val alarms = app.getSystemService(AlarmManager::class.java)
        prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty().forEach { alarms.cancel(pending(app, it, "")) }

        val now = System.currentTimeMillis()
        val today = wibDateParam(now)
        val shown = prefs.getStringSet(KEY_SHOWN, emptySet()).orEmpty()
            .filter { it.endsWith("|$today") }
            .toMutableSet()
        val scheduled = mutableSetOf<String>()
        bills.filter { !it.paid && it.dueDate != null && it.remindDaysBefore > 0 }.forEach { bill ->
            val text = "${bill.name} ${formatRupiah(bill.amount)} jatuh tempo ${dueLabel(bill)}."
            val trigger = reminderTriggerMillis(bill.dueDate.orEmpty(), bill.remindDaysBefore) ?: return@forEach
            if (trigger > now) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending(app, bill.id, text))
                scheduled += bill.id
            } else if (bill.remindNow && shown.add("${bill.id}|$today")) {
                notify(app, bill.id, text)
            }
        }
        prefs.edit().putStringSet(KEY_SCHEDULED, scheduled).putStringSet(KEY_SHOWN, shown).apply()
    }

    @SuppressLint("MissingPermission") // izin diperiksa di baris berikutnya (API 33 ke atas)
    fun notify(context: Context, billId: String, text: String) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pengingat tagihan", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Tagihan segera jatuh tempo")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(billId.hashCode(), notification)
    }

    private fun dueLabel(bill: BillDto): String = when (val days = bill.daysUntilDue) {
        null -> "segera"
        0 -> "hari ini"
        1 -> "besok"
        else -> if (days < 0) "${-days} hari lalu" else "$days hari lagi"
    }

    private fun pending(context: Context, billId: String, text: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        billId.hashCode(),
        Intent(context, BillReminderReceiver::class.java).putExtra(EXTRA_ID, billId).putExtra(EXTRA_TEXT, text),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

class BillReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        if (text.isNotEmpty()) BillReminders.notify(context, id, text)
    }
}
