package com.smsalert.app.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.smsalert.app.R
import com.smsalert.app.data.RuleStore
import com.smsalert.app.model.AlertHistoryItem
import com.smsalert.app.model.AlertRule
import com.smsalert.app.ui.AlarmActivity

/**
 * 强提醒前台服务：
 * - 铃声通过 USAGE_ALARM 音频通道输出（即使手机静音/仅震动也能发声）。
 * - 震动通过 ALARM 级属性持续脉冲震动。
 * - 支持自定义持续秒数，或持续到用户在锁屏全屏页/通知栏手动关闭。
 */
class AlertForegroundService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var activeRuleName: String = ""
    private var activeSender: String = ""
    private var activeBody: String = ""
    private var activeDurationSec: Int = 60
    private var startedAtMs: Long = 0L
    private var isAlertRunning: Boolean = false

    private val timeoutRunnable = Runnable {
        stopAlertAndFinish(reason = "timeout")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlertAndFinish(reason = "manual")
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val ruleName = intent.getStringExtra(EXTRA_RULE_NAME) ?: "短信强提醒"
                val sender = intent.getStringExtra(EXTRA_SENDER) ?: "未知号码"
                val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
                val ringtoneEnabled = intent.getBooleanExtra(EXTRA_RINGTONE_ENABLED, true)
                val ringtoneName = intent.getStringExtra(EXTRA_RINGTONE_NAME) ?: "系统默认闹钟"
                val ringtoneUri = intent.getStringExtra(EXTRA_RINGTONE_URI)
                val vibrateEnabled = intent.getBooleanExtra(EXTRA_VIBRATE_ENABLED, true)
                val durationSec = intent.getIntExtra(EXTRA_DURATION_SEC, 60)

                startAlertInternal(
                    ruleName = ruleName,
                    sender = sender,
                    body = body,
                    ringtoneEnabled = ringtoneEnabled,
                    ringtoneName = ringtoneName,
                    ringtoneUri = ringtoneUri,
                    vibrateEnabled = vibrateEnabled,
                    durationSec = durationSec
                )
            }
        }
        return START_NOT_STICKY
    }

    private fun startAlertInternal(
        ruleName: String,
        sender: String,
        body: String,
        ringtoneEnabled: Boolean,
        ringtoneName: String,
        ringtoneUri: String?,
        vibrateEnabled: Boolean,
        durationSec: Int
    ) {
        stopPlaybackResources()

        activeRuleName = ruleName
        activeSender = sender
        activeBody = body
        activeDurationSec = durationSec
        startedAtMs = System.currentTimeMillis()
        isAlertRunning = true

        acquireWakeLock(durationSec)

        val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_RULE_NAME, ruleName)
            putExtra(EXTRA_SENDER, sender)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_RINGTONE_ENABLED, ringtoneEnabled)
            putExtra(EXTRA_RINGTONE_NAME, ringtoneName)
            putExtra(EXTRA_VIBRATE_ENABLED, vibrateEnabled)
            putExtra(EXTRA_DURATION_SEC, durationSec)
            putExtra(EXTRA_STARTED_AT_MS, startedAtMs)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            0,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AlertForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle("强提醒：$ruleName")
            .setContentText("$sender · ${body.take(40)}")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(R.drawable.ic_bell, "手动关闭提醒", stopPendingIntent)
            .build()

        startForeground(NOTIFICATION_ID, notification)

        if (ringtoneEnabled) {
            startAlarmAudio(ringtoneUri)
        }
        if (vibrateEnabled) {
            startAlarmVibration()
        }

        // 亮屏或后台尝试直接打开全屏关闭页面
        runCatching { startActivity(fullScreenIntent) }

        if (durationSec > 0) {
            handler.postDelayed(timeoutRunnable, durationSec * 1000L)
        }
    }

    private fun startAlarmAudio(ringtoneUriString: String?) {
        val targetUri: Uri = ringtoneUriString
            ?.takeIf { it.isNotBlank() }
            ?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(alarmAttributes)
                setDataSource(this@AlertForegroundService, targetUri)
                isLooping = true
                prepare()
                start()
            }
        } catch (_: Exception) {
            // 若自定义音频损坏或失效，回退到系统默认闹钟铃声
            val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return
            runCatching {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(alarmAttributes)
                    setDataSource(this@AlertForegroundService, fallback)
                    isLooping = true
                    prepare()
                    start()
                }
            }
        }
    }

    private fun startAlarmVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(VibratorManager::class.java)
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }

        val pattern = longArrayOf(0, 600, 350, 600, 350)
        val effect = VibrationEffect.createWaveform(pattern, 0)

        val vib = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vib.vibrate(effect, attrs)
        } else {
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            @Suppress("DEPRECATION")
            vib.vibrate(effect, audioAttrs)
        }
    }

    private fun acquireWakeLock(durationSec: Int) {
        val pm = getSystemService(PowerManager::class.java) ?: return
        val timeoutMs = if (durationSec > 0) (durationSec + 10) * 1000L else 30 * 60 * 1000L
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SmsAlert::AlarmWakeLock").apply {
            setReferenceCounted(false)
            acquire(timeoutMs)
        }
    }

    private fun stopPlaybackResources() {
        handler.removeCallbacks(timeoutRunnable)

        mediaPlayer?.run {
            runCatching {
                if (isPlaying) stop()
                release()
            }
        }
        mediaPlayer = null

        vibrator?.let { runCatching { it.cancel() } }
        vibrator = null

        wakeLock?.let {
            runCatching {
                if (it.isHeld) it.release()
            }
        }
        wakeLock = null
    }

    private fun stopAlertAndFinish(reason: String) {
        if (isAlertRunning) {
            isAlertRunning = false
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(1L)
            val stopLabel = if (reason == "manual") {
                "手动关闭（持续 ${elapsedSec} 秒）"
            } else {
                "超时自动停止（${if (activeDurationSec == 0) "手动" else "${activeDurationSec} 秒"}）"
            }
            RuleStore(this).appendHistory(
                AlertHistoryItem(
                    id = "h_${System.currentTimeMillis()}",
                    timestampMs = System.currentTimeMillis(),
                    ruleName = activeRuleName,
                    sender = activeSender,
                    snippet = activeBody.take(48),
                    stopReason = stopLabel
                )
            )
        }

        stopPlaybackResources()
        sendBroadcast(Intent(ACTION_ALARM_DISMISSED).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopPlaybackResources()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "sms_alert_alarm_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.smsalert.app.action.START_ALERT"
        const val ACTION_STOP = "com.smsalert.app.action.STOP_ALERT"
        const val ACTION_ALARM_DISMISSED = "com.smsalert.app.action.ALARM_DISMISSED"

        const val EXTRA_RULE_NAME = "extra_rule_name"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_RINGTONE_ENABLED = "extra_ringtone_enabled"
        const val EXTRA_RINGTONE_NAME = "extra_ringtone_name"
        const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"
        const val EXTRA_VIBRATE_ENABLED = "extra_vibrate_enabled"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_STARTED_AT_MS = "extra_started_at_ms"

        fun startAlert(context: Context, rule: AlertRule, sender: String, body: String) {
            val intent = Intent(context, AlertForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RULE_NAME, rule.name)
                putExtra(EXTRA_SENDER, sender)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_RINGTONE_ENABLED, rule.ringtoneEnabled)
                putExtra(EXTRA_RINGTONE_NAME, rule.ringtoneName)
                putExtra(EXTRA_RINGTONE_URI, rule.ringtoneUri)
                putExtra(EXTRA_VIBRATE_ENABLED, rule.vibrateEnabled)
                putExtra(EXTRA_DURATION_SEC, rule.durationSec)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAlert(context: Context) {
            val intent = Intent(context, AlertForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
