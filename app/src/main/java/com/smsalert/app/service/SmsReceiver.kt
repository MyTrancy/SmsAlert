package com.smsalert.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.smsalert.app.data.RuleMatcher
import com.smsalert.app.data.RuleStore
import com.smsalert.app.data.SmsDedupFilter
import com.smsalert.app.model.IncomingEvent
import com.smsalert.app.model.TriggerSource

/**
 * 监听系统短信到达广播（SMS_RECEIVED），合并长短信分段并匹配启用规则。
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.firstOrNull()?.displayOriginatingAddress.orEmpty()
        val body = buildString {
            messages.forEach { sms ->
                append(sms.displayMessageBody.orEmpty())
            }
        }

        val event = IncomingEvent(
            source = TriggerSource.SMS,
            sender = sender,
            body = body
        )

        val store = RuleStore(context)
        val matchedRule = RuleMatcher.findFirstMatch(store.loadRules(), event) ?: return

        if (!SmsDedupFilter.shared.shouldTrigger(sender, body)) return

        AlertForegroundService.startAlert(
            context = context,
            rule = matchedRule,
            sender = sender,
            body = body
        )
    }
}
