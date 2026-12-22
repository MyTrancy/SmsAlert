# SmsAlert 单元测试记录（v0.0.1）

- **执行时间（UTC）**：`2026-12-22T04:29:02Z`
- **测试命令**：`gradle :app:testDebugUnitTest --no-daemon`
- **构建结果**：`BUILD SUCCESSFUL`（耗时 `2m 45s`，25 个任务全部通过，包含 Debug Kotlin/Compose 主工程编译）
- **测试类**：`com.smsalert.app.data.RuleMatcherTest`（[RuleMatcherTest.kt](app/src/test/java/com/smsalert/app/data/RuleMatcherTest.kt)）
- **汇总**：**17 / 17 通过**（Failures: `0`，Errors: `0`，Skipped: `0`，套件总耗时 `0.079s`）
- **原始报告**：
  - XML：`app/build/test-results/testDebugUnitTest/TEST-com.smsalert.app.data.RuleMatcherTest.xml`
  - HTML：`app/build/reports/tests/testDebugUnitTest/index.html`

---

## 用例明细

| # | 用例名称 | 覆盖场景 | 结果 | 耗时 |
| :---: | :--- | :--- | :---: | :---: |
| 1 | `numberOnly_matchesExactNumber` | 仅号码：精确匹配目标手机号 | 通过 | `0.001s` |
| 2 | `numberOnly_matchesWithCountryCodePrefix` | 仅号码：带 `+86` 区号前缀匹配 | 通过 | `0.004s` |
| 3 | `numberOnly_matchesAnyOfMultipleNumbers` | 仅号码：多个目标号码任一命中 | 通过 | `0.000s` |
| 4 | `numberOnly_doesNotMatchDifferentNumber` | 仅号码：不相关号码不触发 | 通过 | `0.000s` |
| 5 | `numberOnly_emptyNumberListReturnsFalse` | 仅号码：号码列表为空时不触发 | 通过 | `0.000s` |
| 6 | `contentOnly_orMode_matchesWhenAnyKeywordPresent` | 仅内容（OR）：包含任一关键词即命中 | 通过 | `0.001s` |
| 7 | `contentOnly_orMode_isCaseInsensitive` | 仅内容（OR）：英文大小写不敏感匹配 | 通过 | `0.000s` |
| 8 | `contentOnly_orMode_doesNotMatchWhenNoKeywordPresent` | 仅内容（OR）：均不包含时不触发 | 通过 | `0.000s` |
| 9 | `contentOnly_andMode_matchesOnlyWhenAllKeywordsPresent` | 仅内容（AND）：同时包含全部关键词才命中 | 通过 | `0.067s` |
| 10 | `contentOnly_andMode_failsWhenOneKeywordMissing` | 仅内容（AND）：缺少任一关键词时不触发 | 通过 | `0.000s` |
| 11 | `numberAndContent_matchesOnlyWhenBothSatisfied` | 号码+内容：两者同时满足才命中 | 通过 | `0.001s` |
| 12 | `numberAndContent_failsWhenNumberMatchesButContentDoesNot` | 号码+内容：仅号码命中时不触发 | 通过 | `0.000s` |
| 13 | `numberAndContent_failsWhenContentMatchesButNumberDoesNot` | 号码+内容：仅内容命中时不触发 | 通过 | `0.000s` |
| 14 | `disabledRule_neverMatches` | 已禁用规则永不触发 | 通过 | `0.000s` |
| 15 | `differentTriggerSource_neverMatches` | 触发来源隔离（短信规则不匹配 App 通知） | 通过 | `0.000s` |
| 16 | `findFirstMatch_returnsFirstEnabledMatchingRule` | 多规则场景下按顺序返回第一条启用的命中规则 | 通过 | `0.000s` |
| 17 | `findFirstMatch_returnsNullWhenNothingMatches` | 无命中规则时返回 `null` | 通过 | `0.000s` |

---

## 环境提示（非阻塞）
- Gradle 执行时提示 `AGP 8.5.2` 官方测试上限为 `compileSdk = 34`，当前工程使用 `compileSdk = 35` 已正常编译通过；后续如需消除警告，可升级 AGP 或在 `gradle.properties` 中添加 `android.suppressUnsupportedCompileSdk=35`。
