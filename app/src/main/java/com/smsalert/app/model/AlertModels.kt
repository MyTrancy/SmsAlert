package com.smsalert.app.model

/**
 * 触发来源：当前支持短信，预留后续扩展其他 App 通知。
 */
enum class TriggerSource {
    SMS,
    APP_NOTIFICATION
}

/**
 * 触发条件模式：至少选一项，最多两项。
 */
enum class TriggerMode(val label: String) {
    NUMBER_ONLY("仅号码"),
    CONTENT_ONLY("仅内容"),
    NUMBER_AND_CONTENT("号码 + 内容")
}

/**
 * 多关键词匹配逻辑。
 */
enum class KeywordMode(val label: String) {
    OR("任一 OR"),
    AND("全部 AND")
}

/**
 * 统一的入站事件模型（短信或未来的 App 通知）。
 */
data class IncomingEvent(
    val source: TriggerSource,
    val sender: String,
    val body: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 单条强提醒规则。
 * 业务约束：
 * - triggerMode 决定 numbers / keywords 哪些必填。
 * - ringtoneEnabled 与 vibrateEnabled 至少开启一项。
 * - durationSec == 0 表示一直提醒直到手动关闭。
 */
data class AlertRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val source: TriggerSource = TriggerSource.SMS,
    val triggerMode: TriggerMode = TriggerMode.NUMBER_ONLY,
    val numbers: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val keywordMode: KeywordMode = KeywordMode.OR,
    val ringtoneEnabled: Boolean = true,
    val ringtoneName: String = "系统默认闹钟",
    val ringtoneUri: String? = null,
    val isCustomRingtone: Boolean = false,
    val vibrateEnabled: Boolean = true,
    val durationSec: Int = 60
)

/**
 * 历史触发记录。
 */
data class AlertHistoryItem(
    val id: String,
    val timestampMs: Long,
    val ruleName: String,
    val sender: String,
    val snippet: String,
    val stopReason: String
)
