package com.maabhajan.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.maabhajan.app.MaaBhajanApp
import com.maabhajan.app.data.local.BhajanLibraryStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = ((context.applicationContext as? MaaBhajanApp)?.libraryStore ?: BhajanLibraryStore(context)).prefs.value
        if (prefs.morningBellEnabled) {
            MorningBellScheduler.schedule(context, prefs.morningBellHour, prefs.morningBellMinute)
        }
    }
}
