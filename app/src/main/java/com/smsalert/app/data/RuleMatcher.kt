package com.smsalert.app.data

import com.smsalert.app.model.AlertRule
import com.smsalert.app.model.IncomingEvent
import com.smsalert.app.model.KeywordMode
import com.smsalert.app.model.TriggerMode

/**
 * 纯函数规则匹配引擎，便于单元测试及后续复用至 NotificationListenerService。
 */
object RuleMatcher {

    fun findFirstMatch(rules: List<AlertRule>, event: IncomingEvent): AlertRule? {
        return rules.firstOrNull { matches(it, event) }
    }

    fun matches(rule: AlertRule, event: IncomingEvent): Boolean {
        if (!rule.enabled) return false
        if (rule.source != event.source) return false

        val checkNumber = {
            rule.numbers.isNotEmpty() && rule.numbers.any { target ->
                target.isNotBlank() && event.sender.contains(target.trim(), ignoreCase = true)
            }
        }

        val checkContent = {
            if (rule.keywords.isEmpty()) {
                false
            } else {
                when (rule.keywordMode) {
                    KeywordMode.OR -> rule.keywords.any { kw ->
                        kw.isNotBlank() && event.body.contains(kw.trim(), ignoreCase = true)
                    }
                    KeywordMode.AND -> rule.keywords.all { kw ->
                        kw.isNotBlank() && event.body.contains(kw.trim(), ignoreCase = true)
                    }
                }
            }
        }

        return when (rule.triggerMode) {
            TriggerMode.NUMBER_ONLY -> checkNumber()
            TriggerMode.CONTENT_ONLY -> checkContent()
            TriggerMode.NUMBER_AND_CONTENT -> checkNumber() && checkContent()
        }
    }
}
