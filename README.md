# SmsAlert（短信强提醒）v0.0.1

> [!IMPORTANT]
> **AI 生成声明**：本仓库及项目源码、设计文档与单元测试均由 **AI 编程助手 Google Antigravity** 辅助生成。使用前请根据实际设备环境完成真机测试与安全检查。

收到指定号码或包含指定关键词的短信后，绕过系统静音/震动模式进行持续强提醒（铃声与震动至少选一项，支持导入手机本地音频），并在指定时间后自动停止或由用户手动关闭。

完整设计说明请查看 [DESIGN.md](DESIGN.md)，单元测试记录请查看 [TEST_REPORT.md](TEST_REPORT.md)。

## 项目结构
- `app/src/main/java/com/smsalert/app/model/AlertModels.kt` — 数据模型
- `app/src/main/java/com/smsalert/app/data/RuleStore.kt` — 本地存储与自定义音频导入
- `app/src/main/java/com/smsalert/app/data/RuleMatcher.kt` — 规则匹配引擎
- `app/src/main/java/com/smsalert/app/service/SmsReceiver.kt` — 短信广播监听
- `app/src/main/java/com/smsalert/app/service/AlertForegroundService.kt` — 强提醒前台服务
- `app/src/main/java/com/smsalert/app/ui/MainActivity.kt` — 主界面（规则 / 编辑 / 记录）
- `app/src/main/java/com/smsalert/app/ui/AlarmActivity.kt` — 全屏手动关闭页

## 使用 Android Studio 打开与运行
1. 使用 Android Studio 打开 `SmsAlert` 目录。
2. 等待 Gradle Sync 完成（建议 JDK 17/21）。
3. 连接 Android 8.0+ 真机运行。
4. 首次打开后，在顶部权限提示栏授予防漏接所需的 **短信** 与 **通知** 权限，点击「模拟测试提醒」即可验证响铃、震动和手动关闭流程。

## 常见问题：安装 APK 后无法授予短信权限（受限设置）

由于 Android 13+ 系统（如小米 HyperOS / MIUI）对非应用商店安装的 APK 默认启用了**受限设置（Restricted Settings）**保护，可能会拦截「读取/接收短信」等敏感权限。请按以下步骤解除限制：

1. **打开应用信息页**：
   进入手机 **Settings（设置）** -> **Apps（应用设置）** -> **Manage apps（应用管理）** -> 找到 **短信强提醒**。
2. **解除受限设置**：
   点击应用信息页右上角的 **`⋮`（三个点）**（或菜单按钮）-> 选择 **Allow restricted settings（允许受限设置）** -> 输入锁屏密码或指纹确认。
   > 如果右上角没有该选项，可直接点击权限拦截弹窗中的蓝色链接 **How to unblock permissions**，按系统引导操作。
3. **重新授权短信权限**：
   解除限制后，返回 **Permissions（权限）** 页面，即可正常开启 **Read SMS and MMS** 与 **Receive SMS and MMS** 权限。
