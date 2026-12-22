package com.smsalert.app.data

/**
 * 双通道短信去重过滤器：
 * 当同一条短信同时被 SMS_RECEIVED 广播和系统短信通知栏捕获时，
 * 在时间窗口内仅触发一次强提醒，避免重复响铃。
 */
class SmsDedupFilter(
    private val windowMs: Long = DEFAULT_WINDOW_MS
) {
    private val recentEvents = LinkedHashMap<String, Long>()

    @Synchronized
    fun shouldTrigger(
        sender: String,
        body: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        pruneExpired(nowMs)

        val key = buildKey(sender, body)
        val lastMs = recentEvents[key]
        if (lastMs != null && nowMs - lastMs < windowMs) {
            return false
        }

        recentEvents[key] = nowMs
        return true
    }

    @Synchronized
    fun clear() {
        recentEvents.clear()
    }

    private fun pruneExpired(nowMs: Long) {
        val iterator = recentEvents.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMs - entry.value >= windowMs) {
                iterator.remove()
            }
        }
    }

    private fun buildKey(sender: String, body: String): String {
        val normalizedBody = body.trim()
        if (normalizedBody.isNotEmpty()) {
            // 通知栏标题可能是联系人姓名，广播里是手机号，因此正文非空时优先按正文去重
            return "body:${normalizedBody.take(160)}"
        }
        return "sender:${sender.trim()}"
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 8_000L
        val shared = SmsDedupFilter()
    }
}
