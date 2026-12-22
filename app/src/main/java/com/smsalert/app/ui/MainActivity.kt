package com.smsalert.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.smsalert.app.BuildConfig
import com.smsalert.app.data.RuleStore
import com.smsalert.app.model.AlertHistoryItem
import com.smsalert.app.model.AlertRule
import com.smsalert.app.model.KeywordMode
import com.smsalert.app.model.TriggerMode
import com.smsalert.app.model.TriggerSource
import com.smsalert.app.service.AlertForegroundService
import com.smsalert.app.ui.theme.SmsAlertTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = RuleStore(this)
        setContent {
            SmsAlertTheme {
                SmsAlertMainScreen(store = store)
            }
        }
    }
}

private enum class AppTab { RULES, HISTORY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmsAlertMainScreen(store: RuleStore) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(AppTab.RULES) }
    var rules by remember { mutableStateOf(store.loadRules()) }
    var history by remember { mutableStateOf(store.loadHistory()) }
    var editingRule by remember { mutableStateOf<AlertRule?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotificationAccess by remember {
        mutableStateOf(isNotificationListenerEnabled(context))
    }

    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    hasSmsPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECEIVE_SMS
                    ) == PackageManager.PERMISSION_GRANTED
                    hasNotificationAccess = isNotificationListenerEnabled(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasSmsPermission = result[Manifest.permission.RECEIVE_SMS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
    }

    val requestCorePermissions = {
        val perms = buildList {
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    val requestNotificationAccess = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            Toast.makeText(context, "请在系统设置中开启「通知使用权」", Toast.LENGTH_LONG).show()
        }
        Unit
    }

    if (showEditor) {
        RuleEditorScreen(
            store = store,
            initialRule = editingRule,
            onBack = { showEditor = false },
            onSave = { saved ->
                rules = if (editingRule == null) {
                    listOf(saved) + rules
                } else {
                    rules.map { if (it.id == saved.id) saved else it }
                }
                store.saveRules(rules)
                showEditor = false
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (currentTab == AppTab.RULES) "强提醒规则" else "提醒记录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} · 广播 + 通知栏双通道短信监听",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (currentTab == AppTab.HISTORY && history.isNotEmpty()) {
                        TextButton(onClick = {
                            store.clearHistory()
                            history = emptyList()
                        }) {
                            Text("清空")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentTab == AppTab.RULES) {
                FloatingActionButton(
                    onClick = {
                        editingRule = null
                        showEditor = true
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "新建规则")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == AppTab.RULES,
                    onClick = {
                        currentTab = AppTab.RULES
                        rules = store.loadRules()
                    },
                    icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    label = { Text("规则") }
                )
                NavigationBarItem(
                    selected = currentTab == AppTab.HISTORY,
                    onClick = {
                        currentTab = AppTab.HISTORY
                        history = store.loadHistory()
                    },
                    icon = { Icon(Icons.Default.MusicNote, contentDescription = null) },
                    label = { Text("记录") }
                )
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            AppTab.RULES -> {
                RulesListContent(
                    modifier = Modifier.padding(innerPadding),
                    rules = rules,
                    hasSmsPermission = hasSmsPermission,
                    hasNotificationAccess = hasNotificationAccess,
                    onRequestPermission = requestCorePermissions,
                    onRequestNotificationAccess = requestNotificationAccess,
                    onToggleRule = { id ->
                        rules = rules.map {
                            if (it.id == id) it.copy(enabled = !it.enabled) else it
                        }
                        store.saveRules(rules)
                    },
                    onEditRule = { rule ->
                        editingRule = rule
                        showEditor = true
                    },
                    onDeleteRule = { id ->
                        rules = rules.filterNot { it.id == id }
                        store.saveRules(rules)
                    },
                    onTestRule = { rule ->
                        AlertForegroundService.startAlert(
                            context = context,
                            rule = rule,
                            sender = rule.numbers.firstOrNull() ?: "测试号码",
                            body = if (rule.keywords.isNotEmpty()) {
                                "【模拟测试】命中关键词：${rule.keywords.joinToString("、")}"
                            } else {
                                "【模拟测试】这是一条来自指定号码的测试短信。"
                            }
                        )
                    }
                )
            }
            AppTab.HISTORY -> {
                HistoryListContent(
                    modifier = Modifier.padding(innerPadding),
                    items = history
                )
            }
        }
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)
}

@Composable
private fun RulesListContent(
    modifier: Modifier,
    rules: List<AlertRule>,
    hasSmsPermission: Boolean,
    hasNotificationAccess: Boolean,
    onRequestPermission: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onToggleRule: (String) -> Unit,
    onEditRule: (AlertRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onTestRule: (AlertRule) -> Unit
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasSmsPermission) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "需要短信与通知权限",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "用于监听短信并弹出全屏强提醒",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = onRequestPermission) {
                            Text("去授权")
                        }
                    }
                }
            }
        }

        if (!hasNotificationAccess) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "建议开启「通知使用权」",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "用于监听系统短信通知栏，防止验证码、106/12123 等通知类短信被系统广播拦截而漏接",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = onRequestNotificationAccess) {
                            Text("去开启")
                        }
                    }
                }
            }
        }

        items(rules, key = { it.id }) { rule ->
            RuleCard(
                rule = rule,
                onToggle = { onToggleRule(rule.id) },
                onEdit = { onEditRule(rule) },
                onDelete = { onDeleteRule(rule.id) },
                onTest = { onTestRule(rule) }
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "短信双通道监听已就绪（0.0.2）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "当前支持「SMS 广播 + 系统短信通知栏」双通道触发，自动去重防重复响铃；微信、钉钉等第三方 App 通知将在 0.0.3 版本开放。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
private fun RuleCard(
    rule: AlertRule,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit
) {
    val conditionText = buildList {
        if ((rule.triggerMode == TriggerMode.NUMBER_ONLY || rule.triggerMode == TriggerMode.NUMBER_AND_CONTENT) && rule.numbers.isNotEmpty()) {
            add("号码: ${rule.numbers.joinToString(", ")}")
        }
        if ((rule.triggerMode == TriggerMode.CONTENT_ONLY || rule.triggerMode == TriggerMode.NUMBER_AND_CONTENT) && rule.keywords.isNotEmpty()) {
            add("关键词(${rule.keywordMode.name}): ${rule.keywords.joinToString(", ")}")
        }
    }.joinToString(" 且 ")

    val actionText = buildList {
        if (rule.ringtoneEnabled) add("铃声: ${rule.ringtoneName}")
        if (rule.vibrateEnabled) add("震动")
    }.joinToString(" · ")

    val durationText = if (rule.durationSec <= 0) "一直提醒直到手动关闭" else "持续 ${rule.durationSec} 秒"

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = rule.triggerMode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = conditionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = { onToggle() })
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$actionText · $durationText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onTest) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "测试提醒")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "编辑")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorScreen(
    store: RuleStore,
    initialRule: AlertRule?,
    onBack: () -> Unit,
    onSave: (AlertRule) -> Unit
) {
    val context = LocalContext.current

    var name by remember { mutableStateOf(initialRule?.name.orEmpty()) }
    var triggerMode by remember { mutableStateOf(initialRule?.triggerMode ?: TriggerMode.NUMBER_ONLY) }
    var numbersText by remember { mutableStateOf(initialRule?.numbers?.joinToString(", ").orEmpty()) }
    var keywordsText by remember { mutableStateOf(initialRule?.keywords?.joinToString(", ").orEmpty()) }
    var keywordMode by remember { mutableStateOf(initialRule?.keywordMode ?: KeywordMode.OR) }

    var ringtoneEnabled by remember { mutableStateOf(initialRule?.ringtoneEnabled ?: true) }
    var ringtoneName by remember { mutableStateOf(initialRule?.ringtoneName ?: "系统默认闹钟") }
    var ringtoneUri by remember { mutableStateOf(initialRule?.ringtoneUri) }
    var isCustomRingtone by remember { mutableStateOf(initialRule?.isCustomRingtone ?: false) }
    var vibrateEnabled by remember { mutableStateOf(initialRule?.vibrateEnabled ?: true) }

    val presets = listOf(30 to "30 秒", 60 to "60 秒", 120 to "2 分钟", 300 to "5 分钟", 0 to "直到手动关闭")
    var durationSec by remember { mutableIntStateOf(initialRule?.durationSec ?: 60) }
    var customDurationText by remember {
        mutableStateOf(
            if (initialRule != null && presets.none { it.first == initialRule.durationSec }) {
                initialRule.durationSec.toString()
            } else {
                ""
            }
        )
    }

    var errorText by remember { mutableStateOf<String?>(null) }

    // 导入手机本地音频（MP3/WAV/M4A/OGG 等）
    val customAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val imported = store.importCustomAudio(uri)
            if (imported != null) {
                ringtoneName = imported.first
                ringtoneUri = imported.second
                isCustomRingtone = true
                Toast.makeText(context, "已导入自定义音频：${imported.first}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "导入失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 选择系统自带闹钟/铃声
    val systemRingtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pickedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        if (pickedUri != null) {
            val title = RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context) ?: "系统铃声"
            ringtoneName = title
            ringtoneUri = pickedUri.toString()
            isCustomRingtone = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Text(if (initialRule == null) "新建短信规则" else "编辑短信规则")
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("规则名称") },
                placeholder = { Text("例如：服务器告警短信") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 触发条件（三选一）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("触发条件（至少选一项，最多两项）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TriggerMode.entries.forEach { mode ->
                        FilterChip(
                            selected = triggerMode == mode,
                            onClick = {
                                triggerMode = mode
                                errorText = null
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (triggerMode == TriggerMode.NUMBER_ONLY || triggerMode == TriggerMode.NUMBER_AND_CONTENT) {
                    OutlinedTextField(
                        value = numbersText,
                        onValueChange = { numbersText = it },
                        label = { Text("指定手机号（多个用逗号分隔）*") },
                        placeholder = { Text("例如：10690001, 13800138000") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (triggerMode == TriggerMode.CONTENT_ONLY || triggerMode == TriggerMode.NUMBER_AND_CONTENT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("多关键词逻辑：", style = MaterialTheme.typography.bodySmall)
                        FilterChip(
                            selected = keywordMode == KeywordMode.OR,
                            onClick = { keywordMode = KeywordMode.OR },
                            label = { Text("任一 OR") }
                        )
                        FilterChip(
                            selected = keywordMode == KeywordMode.AND,
                            onClick = { keywordMode = KeywordMode.AND },
                            label = { Text("全部 AND") }
                        )
                    }
                    OutlinedTextField(
                        value = keywordsText,
                        onValueChange = { keywordsText = it },
                        label = { Text("监听关键词（多个用逗号分隔）*") },
                        placeholder = { Text("例如：宕机, 告警, 异常") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider()

            // 提醒动作（铃声/震动至少开启一项）
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("提醒方式（铃声与震动至少选一项）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("开启铃声提醒", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("强制走闹钟通道（静音下也发声）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = ringtoneEnabled,
                        onCheckedChange = {
                            ringtoneEnabled = it
                            errorText = null
                        }
                    )
                }

                if (ringtoneEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "当前铃声：$ringtoneName" + if (isCustomRingtone) "（自定义音频）" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择系统铃声")
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                        }
                                        systemRingtoneLauncher.launch(pickerIntent)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("系统铃声")
                                }
                                OutlinedButton(
                                    onClick = { customAudioLauncher.launch(arrayOf("audio/*")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AudioFile, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("导入手机音频")
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("开启震动提醒", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("持续时间内按脉冲节奏震动", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = vibrateEnabled,
                        onCheckedChange = {
                            vibrateEnabled = it
                            errorText = null
                        }
                    )
                }
            }

            HorizontalDivider()

            // 持续时长
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("持续提醒时长", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    presets.forEach { (sec, label) ->
                        FilterChip(
                            selected = customDurationText.isBlank() && durationSec == sec,
                            onClick = {
                                durationSec = sec
                                customDurationText = ""
                            },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customDurationText,
                    onValueChange = { raw ->
                        customDurationText = raw.filter { it.isDigit() }
                        val parsed = customDurationText.toIntOrNull()
                        if (parsed != null && parsed >= 5) {
                            durationSec = parsed.coerceAtMost(3600)
                        }
                    },
                    label = { Text("自定义秒数（5~3600，留空使用上方预设）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            errorText?.let { msg ->
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = {
                    val numbers = if (triggerMode == TriggerMode.CONTENT_ONLY) {
                        emptyList()
                    } else {
                        splitCommaItems(numbersText)
                    }
                    val keywords = if (triggerMode == TriggerMode.NUMBER_ONLY) {
                        emptyList()
                    } else {
                        splitCommaItems(keywordsText)
                    }

                    if ((triggerMode == TriggerMode.NUMBER_ONLY || triggerMode == TriggerMode.NUMBER_AND_CONTENT) && numbers.isEmpty()) {
                        errorText = "请填写至少一个指定手机号。"
                        return@Button
                    }
                    if ((triggerMode == TriggerMode.CONTENT_ONLY || triggerMode == TriggerMode.NUMBER_AND_CONTENT) && keywords.isEmpty()) {
                        errorText = "请填写至少一个监听关键词。"
                        return@Button
                    }
                    if (!ringtoneEnabled && !vibrateEnabled) {
                        errorText = "铃声和震动至少开启一项作为提醒方式。"
                        return@Button
                    }

                    onSave(
                        AlertRule(
                            id = initialRule?.id ?: "r_${System.currentTimeMillis()}",
                            name = name.trim().ifBlank { "未命名短信规则" },
                            enabled = initialRule?.enabled ?: true,
                            source = TriggerSource.SMS,
                            triggerMode = triggerMode,
                            numbers = numbers,
                            keywords = keywords,
                            keywordMode = keywordMode,
                            ringtoneEnabled = ringtoneEnabled,
                            ringtoneName = ringtoneName,
                            ringtoneUri = ringtoneUri,
                            isCustomRingtone = isCustomRingtone,
                            vibrateEnabled = vibrateEnabled,
                            durationSec = durationSec
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("保存规则")
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HistoryListContent(
    modifier: Modifier,
    items: List<AlertHistoryItem>
) {
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    if (items.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("暂无触发记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.id }) { item ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(item.ruleName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            formatter.format(Date(item.timestampMs)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "来自 ${item.sender} · ${item.snippet}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.stopReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

private fun splitCommaItems(raw: String): List<String> {
    return raw.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
}
