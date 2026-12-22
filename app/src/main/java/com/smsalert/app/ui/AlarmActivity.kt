package com.smsalert.app.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smsalert.app.service.AlertForegroundService
import com.smsalert.app.ui.theme.SmsAlertTheme
import kotlinx.coroutines.delay

/**
 * 锁屏/全屏强提醒页，展示命中的规则与短信内容，并提供大号“手动关闭提醒”按钮。
 */
class AlarmActivity : ComponentActivity() {

    private val dismissedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AlertForegroundService.ACTION_ALARM_DISMISSED) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableShowOverLockScreen()

        val ruleName = intent.getStringExtra(AlertForegroundService.EXTRA_RULE_NAME) ?: "短信强提醒"
        val sender = intent.getStringExtra(AlertForegroundService.EXTRA_SENDER) ?: "未知号码"
        val body = intent.getStringExtra(AlertForegroundService.EXTRA_BODY).orEmpty()
        val ringtoneEnabled = intent.getBooleanExtra(AlertForegroundService.EXTRA_RINGTONE_ENABLED, true)
        val ringtoneName = intent.getStringExtra(AlertForegroundService.EXTRA_RINGTONE_NAME) ?: "系统默认闹钟"
        val vibrateEnabled = intent.getBooleanExtra(AlertForegroundService.EXTRA_VIBRATE_ENABLED, true)
        val durationSec = intent.getIntExtra(AlertForegroundService.EXTRA_DURATION_SEC, 60)
        val startedAtMs = intent.getLongExtra(AlertForegroundService.EXTRA_STARTED_AT_MS, System.currentTimeMillis())

        val filter = IntentFilter(AlertForegroundService.ACTION_ALARM_DISMISSED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dismissedReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(dismissedReceiver, filter)
        }

        setContent {
            SmsAlertTheme {
                AlarmScreen(
                    ruleName = ruleName,
                    sender = sender,
                    body = body,
                    ringtoneEnabled = ringtoneEnabled,
                    ringtoneName = ringtoneName,
                    vibrateEnabled = vibrateEnabled,
                    durationSec = durationSec,
                    startedAtMs = startedAtMs,
                    onDismiss = {
                        AlertForegroundService.stopAlert(this)
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(dismissedReceiver) }
        super.onDestroy()
    }

    private fun enableShowOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun AlarmScreen(
    ruleName: String,
    sender: String,
    body: String,
    ringtoneEnabled: Boolean,
    ringtoneName: String,
    vibrateEnabled: Boolean,
    durationSec: Int,
    startedAtMs: Long,
    onDismiss: () -> Unit
) {
    var elapsedSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(startedAtMs) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val pulse = rememberInfiniteTransition(label = "alarm_pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "pulse_scale"
    )

    val countdownText = if (durationSec <= 0) {
        "持续提醒中（${formatClock(elapsedSec)}）· 需手动关闭"
    } else {
        val remain = (durationSec - elapsedSec).coerceAtLeast(0L)
        "剩余 ${formatClock(remain)} 自动停止"
    }

    val actionDesc = buildList {
        if (ringtoneEnabled) add("铃声：$ringtoneName（闹钟通道）")
        if (vibrateEnabled) add("持续震动")
    }.joinToString(" + ")

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0F172A)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = Color(0x33F59E0B),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "强提醒生效中 · 已绕过系统静音/震动",
                    color = Color(0xFFFCD34D),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .scale(scale)
                        .background(Color(0xFFDC2626), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(52.dp)
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = ruleName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "来自：$sender",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1)
                )

                Spacer(Modifier.height(20.dp))

                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = body.ifBlank { "(无短信正文)" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = actionDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = "手动关闭提醒",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

private fun formatClock(totalSec: Long): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return "%02d:%02d".format(m, s)
}
