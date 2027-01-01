package com.olive.diary.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.olive.diary.OliveApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Reschedules future enabled reminders after device reboot or app update. */
class OliveBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        val app = context.applicationContext as? OliveApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    val scheduler = OliveReminderScheduler(app)
                    val upcoming = app.database.reminderDao().getEnabledFuture(System.currentTimeMillis())
                    upcoming.forEach { scheduler.schedule(it) }
                    app.repository.syncAllLinkedProfilesToGoogleCalendar()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
