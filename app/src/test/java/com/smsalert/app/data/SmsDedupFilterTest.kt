package com.smsalert.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsDedupFilterTest {

    @Test
    fun duplicateBodyWithinWindow_isBlocked() {
        val filter = SmsDedupFilter(windowMs = 8_000L)

        assertTrue(filter.shouldTrigger(sender = "+8613800138000", body = "您的验证码是 1234", nowMs = 1_000L))
        // 同一条短信通过通知栏到达（标题可能为联系人名），在 8 秒窗口内应去重
        assertFalse(filter.shouldTrigger(sender = "138 0013 8000", body = "您的验证码是 1234", nowMs = 3_500L))
    }

    @Test
    fun sameBodyAfterWindowExpires_isAllowedAgain() {
        val filter = SmsDedupFilter(windowMs = 8_000L)

        assertTrue(filter.shouldTrigger(sender = "10690001", body = "强提醒测试", nowMs = 1_000L))
        assertTrue(filter.shouldTrigger(sender = "10690001", body = "强提醒测试", nowMs = 9_000L))
    }

    @Test
    fun differentBodiesWithinWindow_areBothAllowed() {
        val filter = SmsDedupFilter(windowMs = 8_000L)

        assertTrue(filter.shouldTrigger(sender = "10690001", body = "验证码 1111", nowMs = 1_000L))
        assertTrue(filter.shouldTrigger(sender = "10690001", body = "验证码 2222", nowMs = 2_000L))
    }

    @Test
    fun emptyBody_fallsBackToSenderDeduplication() {
        val filter = SmsDedupFilter(windowMs = 8_000L)

        assertTrue(filter.shouldTrigger(sender = "10086", body = "", nowMs = 1_000L))
        assertFalse(filter.shouldTrigger(sender = "10086", body = "   ", nowMs = 2_000L))
        assertTrue(filter.shouldTrigger(sender = "10010", body = "", nowMs = 2_000L))
    }
}
