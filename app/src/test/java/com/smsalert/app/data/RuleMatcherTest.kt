package com.smsalert.app.data

import com.smsalert.app.model.AlertRule
import com.smsalert.app.model.IncomingEvent
import com.smsalert.app.model.KeywordMode
import com.smsalert.app.model.TriggerMode
import com.smsalert.app.model.TriggerSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleMatcherTest {

    @Test
    fun numberOnly_matchesExactNumber() {
        val rule = AlertRule(
            id = "r1",
            name = "家人紧急联系",
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = listOf("13800138000")
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "13800138000", body = "急事回电")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberOnly_matchesWithCountryCodePrefix() {
        val rule = AlertRule(
            id = "r1",
            name = "家人紧急联系",
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = listOf("13800138000")
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "+8613800138000", body = "马上接电话")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberOnly_matchesAnyOfMultipleNumbers() {
        val rule = AlertRule(
            id = "r1",
            name = "银行短号",
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = listOf("95555", "95588")
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "95588", body = "账单提醒")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberOnly_doesNotMatchDifferentNumber() {
        val rule = AlertRule(
            id = "r1",
            name = "家人紧急联系",
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = listOf("13800138000")
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "13900001111", body = "你好")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberOnly_emptyNumberListReturnsFalse() {
        val rule = AlertRule(
            id = "r1",
            name = "空号码规则",
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = emptyList()
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "测试")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun contentOnly_orMode_matchesWhenAnyKeywordPresent() {
        val rule = AlertRule(
            id = "r2",
            name = "告警关键词",
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("宕机", "告警", "异常"),
            keywordMode = KeywordMode.OR
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "节点 cpu-01 出现异常")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun contentOnly_orMode_isCaseInsensitive() {
        val rule = AlertRule(
            id = "r2",
            name = "英文关键词",
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("urgent", "alert"),
            keywordMode = KeywordMode.OR
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "URGENT: server down")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun contentOnly_orMode_doesNotMatchWhenNoKeywordPresent() {
        val rule = AlertRule(
            id = "r2",
            name = "告警关键词",
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("宕机", "告警", "异常"),
            keywordMode = KeywordMode.OR
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "今晚回家吃饭吗？")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun contentOnly_andMode_matchesOnlyWhenAllKeywordsPresent() {
        val rule = AlertRule(
            id = "r3",
            name = "银行大额提醒",
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("大额", "支出"),
            keywordMode = KeywordMode.AND
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "95555", body = "您的账户发生大额支出 12500 元")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun contentOnly_andMode_failsWhenOneKeywordMissing() {
        val rule = AlertRule(
            id = "r3",
            name = "银行大额提醒",
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("大额", "支出"),
            keywordMode = KeywordMode.AND
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "95555", body = "您的账户发生大额转入 50000 元")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberAndContent_matchesOnlyWhenBothSatisfied() {
        val rule = AlertRule(
            id = "r4",
            name = "服务器告警短信",
            triggerMode = TriggerMode.NUMBER_AND_CONTENT,
            numbers = listOf("10690001"),
            keywords = listOf("宕机", "告警"),
            keywordMode = KeywordMode.OR
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "【云监控】节点宕机")
        assertTrue(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberAndContent_failsWhenNumberMatchesButContentDoesNot() {
        val rule = AlertRule(
            id = "r4",
            name = "服务器告警短信",
            triggerMode = TriggerMode.NUMBER_AND_CONTENT,
            numbers = listOf("10690001"),
            keywords = listOf("宕机", "告警"),
            keywordMode = KeywordMode.OR
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "【云监控】月度账单已出")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun numberAndContent_failsWhenContentMatchesButNumberDoesNot() {
        val rule = AlertRule(
            id = "r4",
            name = "服务器告警短信",
            triggerMode = TriggerMode.NUMBER_AND_CONTENT,
            numbers = listOf("10690001"),
            keywords = listOf("宕机", "告警"),
            keywordMode = KeywordMode.OR
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "13900001111", body = "节点宕机了")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun disabledRule_neverMatches() {
        val rule = AlertRule(
            id = "r5",
            name = "已关闭规则",
            enabled = false,
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = listOf("13800138000")
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "13800138000", body = "测试")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun differentTriggerSource_neverMatches() {
        val rule = AlertRule(
            id = "r6",
            name = "仅短信规则",
            source = TriggerSource.SMS,
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("紧急")
        )
        val event = IncomingEvent(TriggerSource.APP_NOTIFICATION, sender = "com.tencent.mm", body = "紧急通知")
        assertFalse(RuleMatcher.matches(rule, event))
    }

    @Test
    fun findFirstMatch_returnsFirstEnabledMatchingRule() {
        val rules = listOf(
            AlertRule(
                id = "r_disabled",
                name = "禁用规则",
                enabled = false,
                triggerMode = TriggerMode.NUMBER_ONLY,
                numbers = listOf("10690001")
            ),
            AlertRule(
                id = "r_hit",
                name = "命中规则",
                enabled = true,
                triggerMode = TriggerMode.CONTENT_ONLY,
                keywords = listOf("告警")
            ),
            AlertRule(
                id = "r_second",
                name = "后续规则",
                enabled = true,
                triggerMode = TriggerMode.NUMBER_ONLY,
                numbers = listOf("10690001")
            )
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "10690001", body = "系统告警")
        assertEquals("r_hit", RuleMatcher.findFirstMatch(rules, event)?.id)
    }

    @Test
    fun findFirstMatch_returnsNullWhenNothingMatches() {
        val rules = listOf(
            AlertRule(
                id = "r1",
                name = "服务器告警",
                triggerMode = TriggerMode.NUMBER_AND_CONTENT,
                numbers = listOf("10690001"),
                keywords = listOf("告警")
            )
        )
        val event = IncomingEvent(TriggerSource.SMS, sender = "13900001111", body = "普通聊天")
        assertNull(RuleMatcher.findFirstMatch(rules, event))
    }
}
