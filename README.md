# SmsAlert（短信强提醒）

> [!IMPORTANT]
> **AI 生成声明**：本仓库及项目源码、设计文档与单元测试均由 **AI 编程助手 Google Antigravity** 辅助生成。使用前请根据实际设备环境完成真机测试与安全检查。

收到指定号码或包含指定关键词的短信后，绕过系统静音/震动模式进行持续强提醒（铃声与震动至少选一项，支持导入手机本地音频），并在指定时间后自动停止或由用户手动关闭。

支持 **「SMS 广播 + 系统短信通知栏」双通道监听**（自动去重防重复响铃），可有效解决部分国产 ROM 拦截验证码、106/12123 等通知类短信广播的问题。

完整设计说明与版本演进请查看 [DESIGN.md](DESIGN.md)，单元测试记录请查看 [TEST_REPORT.md](TEST_REPORT.md)。

## 使用 Android Studio 打开与运行
1. 使用 Android Studio 打开 `SmsAlert` 目录，等待 Gradle Sync 完成（建议 JDK 17/21）。
2. 连接 Android 8.0+ 真机运行。
3. 首次打开后，在顶部权限提示栏授予防漏接所需的 **短信**、**通知** 与 **通知使用权**，点击规则卡片上的播放测试按钮即可验证响铃、震动和手动关闭流程。

## 必要备注与常见问题

### 1. 安装 APK 后无法授予敏感权限（受限设置）
由于 Android 13+ 系统（如小米 HyperOS / MIUI）对非应用商店安装的 APK 默认启用了**受限设置（Restricted Settings）**保护，可能会拦截「读取/接收短信」或「通知使用权」等敏感权限。请按以下步骤解除限制：

1. **打开应用信息页**：
   进入手机 **Settings（设置）** -> **Apps（应用设置）** -> **Manage apps（应用管理）** -> 找到 **短信强提醒**。
2. **解除受限设置**：
   点击应用信息页右上角的 **`⋮`（三个点）**（或菜单按钮）-> 选择 **Allow restricted settings（允许受限设置）** -> 输入锁屏密码或指纹确认。
   > 如果右上角没有该选项，可直接点击权限拦截弹窗中的蓝色链接 **How to unblock permissions**，按系统引导操作。
3. **重新授权权限**：
   解除限制后，返回 **Permissions（权限）** 或 **通知使用权** 页面，即可正常开启 **Read SMS and MMS**、**Receive SMS and MMS** 以及 **通知使用权**。

### 2. 国产 ROM（小米 HyperOS / MIUI 等）防漏接设置建议
为确保应用在后台或锁屏状态下能正常接收短信并弹出全屏强提醒，建议在 **应用管理 -> 短信强提醒** 中额外开启：
- **自启动（Autostart）**：允许
- **省电策略（Battery）**：设为 **无限制（No restrictions）**
- **锁屏显示（Show on Lock screen）**：允许
- **后台弹出界面（Display pop-up windows while running in the background）**：允许

### 3. 其他使用注意事项
- **通知类短信 / 验证码 / 106 服务号**：部分手机会限制第三方 App 读取此类短信的广播，请务必在首页开启**「通知使用权」**，并确保系统自带「短信 App」允许在通知栏正常弹出通知（未对目标号码静音或隐藏通知）。
- **RCS / 5G 消息**：如果发送方与接收方之间走的是 5G 消息 / RCS 网络聊天通道（而非传统 SMS），不会触发 `SMS_RECEIVED` 广播，将依赖通知栏通道或需关闭增强信息功能。

## 项目结构
- `app/src/main/java/com/smsalert/app/model/AlertModels.kt` — 数据模型
- `app/src/main/java/com/smsalert/app/data/RuleStore.kt` — 本地存储与自定义音频导入
- `app/src/main/java/com/smsalert/app/data/RuleMatcher.kt` — 规则匹配引擎
- `app/src/main/java/com/smsalert/app/data/SmsDedupFilter.kt` — 双通道短信去重过滤器
- `app/src/main/java/com/smsalert/app/service/SmsReceiver.kt` — 短信广播监听（`SMS_RECEIVED`）
- `app/src/main/java/com/smsalert/app/service/SmsNotificationListenerService.kt` — 系统短信通知栏兜底监听
- `app/src/main/java/com/smsalert/app/service/AlertForegroundService.kt` — 强提醒前台服务
- `app/src/main/java/com/smsalert/app/ui/MainActivity.kt` — 主界面（规则 / 编辑 / 记录）
- `app/src/main/java/com/smsalert/app/ui/AlarmActivity.kt` — 全屏手动关闭页
