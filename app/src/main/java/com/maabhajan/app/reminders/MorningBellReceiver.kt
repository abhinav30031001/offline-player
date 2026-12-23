package com.maabhajan.app.reminders

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.maabhajan.app.MaaBhajanApp
import com.maabhajan.app.MainActivity
import com.maabhajan.app.data.local.BhajanLibraryStore
import com.maabhajan.app.data.model.AppLanguage

class MorningBellReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val store = ((context.applicationContext as? MaaBhajanApp)?.libraryStore ?: BhajanLibraryStore(context))
        val prefs = store.prefs.value
        val isHindi = prefs.language == AppLanguage.HINDI

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(context, MaaBhajanApp.REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (isHindi) "सुबह के भजन का समय" else "Morning Bhajan Time")
            .setContentText(if (isHindi) "ऑफ़लाइन भजन सुनने के लिए टैप करें" else "Tap to listen to your saved bhajans")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching { nm?.notify(NOTIFICATION_ID, notification) }

        // Reschedule for tomorrow if still enabled
        if (prefs.morningBellEnabled) {
            MorningBellScheduler.schedule(context, prefs.morningBellHour, prefs.morningBellMinute)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 7002
    }
}
