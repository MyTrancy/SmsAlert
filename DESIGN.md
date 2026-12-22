# 短信强提醒（SmsAlert）设计文档

> [!IMPORTANT]
> **AI 生成声明**：本项目的设计文档、Android 原生源码与单元测试均由 **AI 编程助手 Google Antigravity** 辅助生成。

- **当前版本**：`0.0.2`（`versionCode = 2`）
- **平台**：Android 原生应用（Kotlin + Jetpack Compose，Material 3）
- **最低系统版本**：Android 8.0（API 26）
- **目标/编译版本**：Android 15（API 35）
- **包名**：`com.smsalert.app`

---

## 1. 版本说明与后续规划

本项目按版本号依次记录每次迭代的**新增 / 改动 / 删除**内容，方便持续追踪功能演进。

### `0.0.2`（当前版本）
- **新增**
  - 接入 `SmsNotificationListenerService`（`NotificationListenerService`），专注监听**系统默认短信 App**（通过 `Telephony.Sms.getDefaultSmsPackage` 识别并兼容常见系统短信包名）发出的通知，提取标题（发件人）与正文并复用现有 `RuleMatcher` 触发强提醒，解决国产 ROM 拦截「通知类短信（验证码、106/12123 政务号等）」导致 `SMS_RECEIVED` 收不到的问题。
  - 新增 `SmsDedupFilter` 双通道防重机制：当同一条普通短信同时被 `SmsReceiver` 广播和通知栏捕获时，8 秒窗口内自动去重，避免重复响铃。
  - 首页顶部补充**「通知使用权（Notification Access）」**状态检查与一键跳转授权引导（`ON_RESUME` 自动刷新）。
- **改动**
  - 短信监听升级为「`SMS_RECEIVED` 广播 + 系统短信通知栏」双通道协同（本版本仍只做短信监听，暂不接入微信/钉钉等第三方 App 通知），现有短信规则无需修改即可直接生效。
- **删除**
  - 无。

### `0.0.1`
- **新增**
  - 完成 Android 原生（Kotlin + Jetpack Compose）基础工程搭建与本地 JSON 规则/记录持久化。
  - 实现短信（SMS）监听触发器（`SmsReceiver` + 合并长短信），并预留 `APP_NOTIFICATION` 扩展枚举与统一事件模型 `IncomingEvent`。
  - 实现显式三选一触发模式：`仅号码`、`仅内容`、`号码 + 内容`（至少选一项，最多两项）。
  - 实现关键词匹配逻辑：支持单个或多个关键词，可切换 `任一 OR` / `全部 AND`。
  - 实现提醒动作配置：**铃声**与**震动**至少开启一项（支持仅铃声 / 仅震动 / 铃声 + 震动）。
  - 支持自定义铃声：除系统默认闹钟/系统铃声外，可通过 SAF 导入手机本地音频（自动复制到应用私有目录）。
  - 实现强提醒前台服务（`AlertForegroundService`）：使用闹钟通道（`USAGE_ALARM`）绕过系统静音/仅震动模式，支持预设与自定义秒数（或持续到手动关闭）。
  - 实现锁屏/全屏强提醒页（`AlarmActivity`）与通知栏「手动关闭提醒」动作，以及触发历史记录与规则一键模拟测试。

### 后续版本安排（规划）

- **`0.0.3`（待开发）**
  - **新增**：基于已接入的 `NotificationListenerService`，扩展支持监听指定第三方 App（如微信、钉钉、邮件等）的通知。
  - **改动**：规则编辑器开放「触发来源」切换（`短信` / `App 通知`），按来源展示对应的筛选条件。
  - **删除**：无。

- **`0.0.4`（规划）**
  - **新增**：国产 ROM 后台保活与自启动引导、电池优化白名单跳转、开机后状态检查。
  - **改动**：优化强提醒音量控制（可选自动拉高闹钟音量并在关闭后恢复）。
  - **删除**：无。

> 后续每次发版直接按 **`新增` / `改动` / `删除`** 三项在本节追加记录，并同步更新 [app/build.gradle.kts](app/build.gradle.kts) 中的 `versionName` 与 `versionCode`。

---

## 2. 核心需求与业务规则

### 2.1 触发来源（`TriggerSource`）
- **当前支持**：`SMS`（短信）
- **预留扩展**：`APP_NOTIFICATION`（后续版本接入微信、钉钉、邮件等第三方 App 通知，规则引擎已抽象，无需推翻数据结构）

### 2.2 触发条件（`TriggerMode`）
每条规则必须从以下三种模式中选择一种（**至少一项，最多两项**）：

| 模式 | 枚举值 | 必填项 | 匹配规则 |
| :--- | :--- | :--- | :--- |
| 仅号码 | `NUMBER_ONLY` | 至少 1 个手机号 | 发件人号码包含任意一个配置的号码片段 |
| 仅内容 | `CONTENT_ONLY` | 至少 1 个关键词 | 按 `keywordMode` 判断短信正文 |
| 号码 + 内容 | `NUMBER_AND_CONTENT` | 号码与关键词均必填 | 两者**同时满足**才触发 |

#### 关键词逻辑（`KeywordMode`）
- 支持单个或多个监听关键词（逗号分隔，兼容中英文逗号 `,` / `，`）。
- **`OR`（任一包含）**：短信正文包含列表中任意一个关键词即命中。
- **`AND`（全部包含）**：短信正文必须同时包含列表中的所有关键词才命中。

### 2.3 提醒动作
- **铃声开关**（`ringtoneEnabled`）与 **震动开关**（`vibrateEnabled`）**至少开启一项**，不能同时关闭。
- 组合支持：
  - 仅铃声
  - 仅震动
  - 铃声 + 震动
- **自定义铃声支持**：
  - 内置兜底：系统默认闹钟铃声（`RingtoneManager.TYPE_ALARM`）。
  - 系统选择器：支持调用 `RingtoneManager` 选择手机自带铃声。
  - **本地音频导入**：通过 Android SAF（`OpenDocument`，MIME `audio/*`）选择手机中的 `MP3` / `WAV` / `M4A` / `OGG` 等文件，并**复制到应用私有目录**（`filesDir/ringtones/`），避免原文件被删除或移动后无法播放，也无需申请敏感的全局存储权限。

### 2.4 静音 / 震动模式穿透
- 即使手机当前处于**静音**或**仅震动**模式，只要规则开启了铃声：
  - 前台服务使用 `MediaPlayer` 播放，并通过 `AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)` 走系统闹钟通道输出（对应 `STREAM_ALARM`）。
- 只要规则开启了震动：
  - 使用 `Vibrator` / `VibratorManager` 并指定 `VibrationAttributes.USAGE_ALARM`（Android 13+）按脉冲波形持续震动。
- *(注：在极少数手机的“完全静音/免打扰屏蔽闹钟”模式下，系统仍可能压低闹钟音量，因此工程中预留了免打扰权限检查入口与用户提示。)*

### 2.5 持续时长与手动关闭
- 支持预设时长：`30 秒`、`60 秒`、`2 分钟`、`5 分钟`、`一直响直到手动关闭`（`durationSec = 0`）。
- 支持**自定义秒数**（`5` ~ `3600` 秒）。
- 提醒触发后：
  - 启动前台服务 `AlertForegroundService` 持续播放/震动并计时。
  - 发送高优先级通知（`CATEGORY_ALARM`）并附带 **`fullScreenIntent`**，在锁屏或亮屏状态下弹出全屏提醒页 `AlarmActivity`。
  - 全屏页和通知栏均提供 **「手动关闭提醒」** 动作，点击后立即停止铃声、震动并结束服务，同时写入历史记录（`手动关闭` / `超时自动停止`）。

---

## 3. 架构与模块划分

```text
app/src/main/java/com/smsalert/app/
├── SmsAlertApp.kt                # Application：创建前台/强提醒通知渠道
├── model/
│   └── AlertModels.kt            # 规则、触发模式、关键词逻辑、历史记录等数据模型
├── data/
│   ├── RuleStore.kt              # 本地持久化（SharedPreferences + JSON）与自定义音频复制
│   └── RuleMatcher.kt            # 纯函数规则匹配引擎（易于单元测试与后续扩展）
├── service/
│   ├── SmsReceiver.kt            # 监听 SMS_RECEIVED 广播，合并长短信并交给 RuleMatcher
│   └── AlertForegroundService.kt # 前台服务：闹钟通道循环响铃、持续震动、倒计时、关闭入口
└── ui/
    ├── MainActivity.kt           # 主界面：规则列表、新建/编辑规则、提醒记录、权限状态条
    ├── AlarmActivity.kt          # 锁屏/全屏强提醒页：大号“手动关闭提醒”按钮
    └── theme/Theme.kt            # Material 3 主题配色
```

---

## 4. 关键权限清单

| 权限 | 用途 |
| :--- | :--- |
| `RECEIVE_SMS` / `READ_SMS` | 监听并读取收到的短信内容与发件人号码 |
| `POST_NOTIFICATIONS` | Android 13+ 显示前台服务通知与强提醒通知 |
| `VIBRATE` | 执行持续脉冲震动 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Android 14+ 后台持续播放强提醒音频 |
| `USE_FULL_SCREEN_INTENT` | 锁屏/亮屏下弹出全屏手动关闭界面 |
| `WAKE_LOCK` | 响铃期间防止 CPU 休眠中断播放与倒计时 |
| `ACCESS_NOTIFICATION_POLICY` | 可选：检查勿扰模式状态 |

---

## 5. 已知限制与后续演进

1. **厂商后台策略**：小米/华为/OPPO/vivo 等国产 ROM 可能会限制自启动或后台弹窗，后续在 `0.1.0` 中增加引导页（跳转自启动、后台锁屏弹窗、电池优化白名单）。
2. **自定义音量控制**：目前沿用系统闹钟通道当前音量，后续可增加“强制拉高闹钟音量并在关闭后恢复”的选项。
3. **App 通知监听**：新增 `AppNotificationListenerService : NotificationListenerService`，把 `sbn.packageName` 与通知文本封装为统一事件对象直接复用 `RuleMatcher` 即可。
