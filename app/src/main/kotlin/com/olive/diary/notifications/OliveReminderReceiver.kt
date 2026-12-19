package com.olive.diary.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.olive.diary.MainActivity
import com.olive.diary.R

/** Displays local reminder notifications triggered by AlarmManager. */
class OliveReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val scheduler = OliveReminderScheduler(context)
        scheduler.ensureNotificationChannel()

        val reminderId = intent.getLongExtra(OliveReminderScheduler.EXTRA_REMINDER_ID, 0L)
        val title = intent.getStringExtra(OliveReminderScheduler.EXTRA_REMINDER_TITLE).orEmpty()
            .ifBlank { "Olive Reminder" }
        val note = intent.getStringExtra(OliveReminderScheduler.EXTRA_REMINDER_NOTE).orEmpty()
        val dateIso = intent.getStringExtra(OliveReminderScheduler.EXTRA_REMINDER_DATE_ISO).orEmpty()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(OliveReminderScheduler.EXTRA_REMINDER_DATE_ISO, dateIso)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            reminderId.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val bodyText = if (note.isNotBlank()) note else "Scheduled for $dateIso"
        val notification = NotificationCompat.Builder(context, OliveReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(reminderId.toInt(), notification)
    }
}
