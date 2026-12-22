package com.smsalert.app.service

import android.app.Notification
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.smsalert.app.data.RuleMatcher
import com.smsalert.app.data.RuleStore
import com.smsalert.app.data.SmsDedupFilter
import com.smsalert.app.model.IncomingEvent
import com.smsalert.app.model.TriggerSource

/**
 * 监听系统短信 App 通知栏消息，作为 SMS_RECEIVED 广播的兜底通道，
 * 用于捕获被部分国产 ROM 拦截广播的验证码、106/12123 等通知类短信。
 */
class SmsNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if (!isSmsAppPackage(pkg)) return

        // 忽略分组汇总通知与常驻通知，避免重复或误触发
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            .orEmpty()
            .trim()

        val body = extractNotificationBody(extras)
        if (sender.isBlank() && body.isBlank()) return

        val event = IncomingEvent(
            source = TriggerSource.SMS,
            sender = sender,
            body = body
        )

        val store = RuleStore(this)
        val matchedRule = RuleMatcher.findFirstMatch(store.loadRules(), event) ?: return

        if (!SmsDedupFilter.shared.shouldTrigger(sender, body)) return

        AlertForegroundService.startAlert(
            context = this,
            rule = matchedRule,
            sender = sender.ifBlank { "短信通知" },
            body = body
        )
    }

    private fun isSmsAppPackage(pkg: String): Boolean {
        val defaultSmsPkg = runCatching { Telephony.Sms.getDefaultSmsPackage(this) }.getOrNull()
        if (!defaultSmsPkg.isNullOrBlank() && pkg == defaultSmsPkg) {
            return true
        }
        return pkg in KNOWN_SMS_PACKAGES
    }

    private fun extractNotificationBody(extras: android.os.Bundle): String {
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        if (!bigText.isNullOrBlank()) return bigText

        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        if (!text.isNullOrBlank()) return text

        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            ?.joinToString("\n")
        return lines.orEmpty()
    }

    companion object {
        private val KNOWN_SMS_PACKAGES = setOf(
            "com.android.mms",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.huawei.message",
            "com.hihonor.mms",
            "com.oneplus.mms",
            "com.coloros.mms",
            "com.vivo.message"
        )
    }
}
