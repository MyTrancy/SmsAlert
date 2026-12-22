package com.smsalert.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.smsalert.app.service.AlertForegroundService

class SmsAlertApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            AlertForegroundService.CHANNEL_ID,
            getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_alarm_desc)
            enableVibration(false) // 由前台服务统一控制震动，避免重复
            setSound(null, null)   // 由前台服务走 USAGE_ALARM 统一控制铃声
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        manager.createNotificationChannel(channel)
    }
}
