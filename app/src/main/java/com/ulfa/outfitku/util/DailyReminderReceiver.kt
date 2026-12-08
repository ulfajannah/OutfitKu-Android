package com.ulfa.outfitku.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/*
    FILE: DailyReminderReceiver.kt
    FUNGSI: BroadcastReceiver yang dipicu AlarmManager setiap pagi untuk menampilkan
    notifikasi pengingat outfit harian jika fitur pengingat aktif.
*/
class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("outfitku_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("pengingat_enabled", false)) {
            NotificationHelper.showDailyOutfitNotification(context)
        }
    }
}
