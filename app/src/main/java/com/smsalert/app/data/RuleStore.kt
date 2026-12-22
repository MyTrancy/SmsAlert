package com.smsalert.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.smsalert.app.model.AlertHistoryItem
import com.smsalert.app.model.AlertRule
import com.smsalert.app.model.KeywordMode
import com.smsalert.app.model.TriggerMode
import com.smsalert.app.model.TriggerSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * 本地持久化存储（SharedPreferences + JSON）及自定义音频导入辅助类。
 */
class RuleStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRules(): List<AlertRule> {
        val raw = prefs.getString(KEY_RULES, null)
        if (raw.isNullOrBlank()) {
            val defaults = defaultRules()
            saveRules(defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AlertRule(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            enabled = obj.optBoolean("enabled", true),
                            source = runCatching {
                                TriggerSource.valueOf(obj.optString("source", TriggerSource.SMS.name))
                            }.getOrDefault(TriggerSource.SMS),
                            triggerMode = runCatching {
                                TriggerMode.valueOf(obj.optString("triggerMode", TriggerMode.NUMBER_ONLY.name))
                            }.getOrDefault(TriggerMode.NUMBER_ONLY),
                            numbers = obj.optJSONArray("numbers").toStringList(),
                            keywords = obj.optJSONArray("keywords").toStringList(),
                            keywordMode = runCatching {
                                KeywordMode.valueOf(obj.optString("keywordMode", KeywordMode.OR.name))
                            }.getOrDefault(KeywordMode.OR),
                            ringtoneEnabled = obj.optBoolean("ringtoneEnabled", true),
                            ringtoneName = obj.optString("ringtoneName", "系统默认闹钟"),
                            ringtoneUri = obj.optString("ringtoneUri", "").ifBlank { null },
                            isCustomRingtone = obj.optBoolean("isCustomRingtone", false),
                            vibrateEnabled = obj.optBoolean("vibrateEnabled", true),
                            durationSec = obj.optInt("durationSec", 60)
                        )
                    )
                }
            }
        }.getOrDefault(defaultRules())
    }

    fun saveRules(rules: List<AlertRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("name", rule.name)
                    put("enabled", rule.enabled)
                    put("source", rule.source.name)
                    put("triggerMode", rule.triggerMode.name)
                    put("numbers", JSONArray(rule.numbers))
                    put("keywords", JSONArray(rule.keywords))
                    put("keywordMode", rule.keywordMode.name)
                    put("ringtoneEnabled", rule.ringtoneEnabled)
                    put("ringtoneName", rule.ringtoneName)
                    put("ringtoneUri", rule.ringtoneUri ?: "")
                    put("isCustomRingtone", rule.isCustomRingtone)
                    put("vibrateEnabled", rule.vibrateEnabled)
                    put("durationSec", rule.durationSec)
                }
            )
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    fun loadHistory(): List<AlertHistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AlertHistoryItem(
                            id = obj.getString("id"),
                            timestampMs = obj.getLong("timestampMs"),
                            ruleName = obj.getString("ruleName"),
                            sender = obj.getString("sender"),
                            snippet = obj.getString("snippet"),
                            stopReason = obj.getString("stopReason")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun appendHistory(item: AlertHistoryItem) {
        val updated = (listOf(item) + loadHistory()).take(MAX_HISTORY)
        val arr = JSONArray()
        updated.forEach { log ->
            arr.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("timestampMs", log.timestampMs)
                    put("ruleName", log.ruleName)
                    put("sender", log.sender)
                    put("snippet", log.snippet)
                    put("stopReason", log.stopReason)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    /**
     * 将用户通过 SAF 选择的手机音频文件复制到应用私有目录，防止原文件被删除或权限失效。
     * 返回 Pair(显示名称, 本地 file:// URI 字符串)。
     */
    fun importCustomAudio(sourceUri: Uri): Pair<String, String>? {
        return runCatching {
            val displayName = queryDisplayName(sourceUri) ?: "自定义铃声_${System.currentTimeMillis()}"
            val cleanBase = displayName.substringBeforeLast('.').ifBlank { displayName }
            val ext = displayName.substringAfterLast('.', "audio").take(8)
            val dir = File(appContext.filesDir, "ringtones").apply { mkdirs() }
            val target = File(dir, "tone_${System.currentTimeMillis()}.$ext")

            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            cleanBase to Uri.fromFile(target).toString()
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val value = optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    private fun defaultRules(): List<AlertRule> = listOf(
        AlertRule(
            id = "r_default_1",
            name = "服务器告警短信",
            enabled = true,
            triggerMode = TriggerMode.NUMBER_AND_CONTENT,
            numbers = listOf("10690001"),
            keywords = listOf("宕机", "告警", "异常"),
            keywordMode = KeywordMode.OR,
            ringtoneEnabled = true,
            ringtoneName = "系统默认闹钟",
            vibrateEnabled = true,
            durationSec = 60
        ),
        AlertRule(
            id = "r_default_2",
            name = "银行大额变动提醒",
            enabled = true,
            triggerMode = TriggerMode.CONTENT_ONLY,
            keywords = listOf("大额", "支出"),
            keywordMode = KeywordMode.AND,
            ringtoneEnabled = true,
            ringtoneName = "系统默认闹钟",
            vibrateEnabled = true,
            durationSec = 0
        ),
        AlertRule(
            id = "r_default_3",
            name = "家人紧急联系",
            enabled = true,
            triggerMode = TriggerMode.NUMBER_ONLY,
            numbers = listOf("13800138000"),
            ringtoneEnabled = true,
            ringtoneName = "系统默认闹钟",
            vibrateEnabled = true,
            durationSec = 120
        )
    )

    companion object {
        private const val PREFS_NAME = "sms_alert_store"
        private const val KEY_RULES = "rules_json"
        private const val KEY_HISTORY = "history_json"
        private const val MAX_HISTORY = 100
    }
}
