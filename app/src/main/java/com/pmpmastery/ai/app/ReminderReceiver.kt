package com.pmpmastery.ai.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pmpmastery.ai.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The daily study reminder. It is set on this phone, and is set again after a restart. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val app = (c.applicationContext as PmpApp).container; val p = goAsync()
        app.scope.launch { try { val s = app.settings.flow.first(); if (s.reminder) { schedule(c, s.reminderAt); if (i.action != Intent.ACTION_BOOT_COMPLETED) { val pl = app.study.dao.current(); val left = pl?.let { x -> app.study.dao.items(x.id).filter { it.day == app.study.today() && it.doneAt == null && it.amount > 0 } }.orEmpty(); show(c, if (left.isEmpty()) "Ten questions now will keep what you have learned fresh." else "Today: " + left.take(2).joinToString(", ") { it.label }) } } } finally { p.finish() } }
    }
    companion object {
        private fun pending(c: Context) = PendingIntent.getBroadcast(c, 7, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun schedule(c: Context, minutes: Int) { val z = ZoneId.systemDefault(); var t = LocalDate.now().atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(z); if (t.toInstant().toEpochMilli() <= System.currentTimeMillis() + 60_000) t = t.plusDays(1)
            (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.toInstant().toEpochMilli(), pending(c)) }
        fun cancel(c: Context) = (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending(c))
        private fun show(c: Context, text: String) { val m = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager; m.createNotificationChannel(NotificationChannel("study", "Study reminders", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            try { NotificationManagerCompat.from(c).notify(1, NotificationCompat.Builder(c, "study").setSmallIcon(R.drawable.i_book_open).setContentTitle("Time to study").setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build()) } catch (e: SecurityException) { /* The learner has not allowed notifications. */ } }
    }
}
