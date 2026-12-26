# 江农helper · 江农定制版

> 原「青苗校园 / 汉堡学校」，现已正式更名为 **江农helper**。  
> 江西农业大学专属的简约原生 Android 校园助手：课表、成绩、考试、待办、取件、电费、U净查询、学习通作业与考试倒计时。  
> Kotlin + Jetpack Compose · 本地优先 · 直连 `jwgl.jxau.edu.cn` · Android 8.0+

**下载安装：** [GitHub Releases 最新版](https://github.com/2159166257/jxau-helper/releases/latest)（`jiangnong-helper-v2.6.0.apk`，约 13.0 MB，已签名 Release，可直接覆盖升级）  
**接口调研：** [docs/API_RESEARCH.md](docs/API_RESEARCH.md) · **更新日志：** [CHANGELOG.md](CHANGELOG.md) · **发布流程：** [docs/RELEASE.md](docs/RELEASE.md)

## v2.6.0：稳定性、后台提醒与桌面能力

`versionCode 16 / versionName 2.6.0`，APK `13,644,406` 字节，SHA-256 `54388433AD4692215ED4117E61653E85B8B1141CC282436076A65EF42CF092C1`。沿用与 v2.5.1 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **电费查询安全加固**：`AndroidManifest` 保持 `usesCleartextTraffic="false"`，新增 `network_security_config`，仅对智慧能源遗留接口主机 `jxnd.czrxdzonline.cn` 精确放行 HTTP，其它域名仍禁止明文。上游经实测只支持 HTTP 且仅接受 GET（HTTPS 证书主机名不匹配、POST 返回 400），因此手机号查询参数无法改为 POST 表单，已在代码与文档中明确标注这一上游限制；客户端不记录手机号到日志/异常，不持久化密码。
- **应用内更新开箱可用**：默认清单指向本仓库 GitHub Releases 最新版（`DEFAULT_UPDATE_MANIFEST_URL`），老用户设置自动迁移，默认开启自动检查；下载前要求清单提供合法 SHA-256，空哈希直接拒绝；下载后与安装前均校验包名与签名证书是否与当前应用一致，不一致立即删除；缓存目录只保留当前待安装包。
- **真正的每日定时快照**：新增 `JxauApplication` + WorkManager 周期任务，每天（弹性窗口 1 小时）在未打开 App 时也会生成 `daily` 快照，与同步/保存触发共用同日去重逻辑，自动快照仍只保留最近 3 份。
- **后台同步与本地通知**：每 6 小时（联网时）尝试刷新教务与学习通作业；本地提醒覆盖学习通 24 小时内截止作业、7 天内考试与倒计时、待办逾期/今日到期、电费低余额、成绩新增或变化、教务登录过期。在 Android 13+ 上，于「我的」开启后台同步与提醒时会请求通知权限；后台提醒可在「我的 → 后台同步与提醒」关闭，关闭后不再调度同步任务。
- **桌面小组件与快捷方式**：Glance 小组件「今日江农」展示今日课程/下一节课、最近考试/截止作业与待办，数据保存或后台同步后自动刷新；长按应用图标可直达课表、空教室与学习通作业。
- **日历导出与周次校准**：课表可导出标准 RFC 5545 `.ics`（每节课每个上课周一条日程，含课前 15 分钟 VALARM 提醒），通过系统分享交给日历应用导入；支持手动校准学期开学日期/当前周。
- **GPA 与学期趋势**：成绩页新增 4.0 / 5.0 两套 GPA、学分加权与算术均分、已获学分/挂科数，以及按学期分组的均分/GPA 趋势。
- **首页「今日 / 本周」聚合**：新增今日焦点面板，集中展示即将截止作业、待办、考试、倒计时与低余额提醒，可点击跳转对应页面。
- **默认更注重隐私**：登录页「记住密码」改为默认不勾选；仍需用户主动勾选后才在 Keystore 加密保存密码用于自动续期。
- **质量**：JVM 单元测试从 34 增至 49（新增 `UpgradeTest`，覆盖 GPA、学期趋势、今日面板、提醒判定、小组件快照、ICS、更新清单校验、设置迁移与电费路径契约）；`lintDebug` 0 error；Debug 与 Release 构建成功，Release 包通过 `zipalign` 与 APK Signature Scheme v2/v3 校验。

## 功能总览

### 教务与学业

- 直连江西农业大学教务管理信息系统 `https://jwgl.jxau.edu.cn`，学号 + 教务密码登录。
- 自动读取当前学年学期与教学周；同步课表、百分制/等级制成绩、考试安排。
- 登录会话失效：仅在用户勾选「记住密码」时使用 Keystore 加密凭据自动续期；未勾选则回到登录页。
- 单项成绩或考试失败时保留旧缓存并在「我的」列出同步提示；课表失败不覆盖旧课表。
- 首页按时间显示「已结束 / 上课中 / 剩余分钟 / 下一节倒计时」、今日课程、本周课程数与加权均分。
- 1–30 周可调、自动定位当前周、手动切换周次、回到本周；课程支持手动添加/编辑/删除。
- 成绩单按学期筛选，等级制不计入均分；点击成绩卡展开平时、期末、补考、重修构成。
- 考试安排：下一场考试倒计时、按时间排序、考场、监考、考试类型、已结束分区。
- `tools/jxau_probe.py` 可用本人账号核对实际返回字段，协议细节见 [接口调研记录](docs/API_RESEARCH.md)。

### 校园生活与扩展

- 生活费账本、月预算、待办清单、取件助手、考试倒计时、好友课表分享码（HM1-）。
- 空教室查询（按楼栋归并具体教室编号）、智慧能源电费只读查询与低余额提醒。
- 学习通课程作业只读聚合（手机号短信登录，独立 Keystore 加密会话，不进备份）。
- U净只读查询、赣青二课原生学分页面、融合门户官方 WebView 壳、智慧学工只读看板。
- 慧生活798 无障碍只读镜像：默认关闭，需用户在系统设置中手动启用，仅监听 `com.cloudora.android`。

### 轻量、本地、无广告

- 依赖仅 AndroidX / Compose / Material 3 / Material Icons Extended / OkHttp / Coroutines / WorkManager / Glance，无 Room、无 Hilt、无广告或统计 SDK。
- Cookie、学号与用户主动记住的密码使用 Android Keystore 的 AES-256-GCM 密钥加密；`allowBackup=false`。
- 账本、待办、课程、成绩、考试与设置保存在应用私有 SharedPreferences；备份为 JSON，不包含密码、Cookie 或登录会话。
- 退出登录会清除本机快照与加密凭据。

## 界面预览

| 江农helper · 首页 | 生活费账本 | 待办清单 |
| :---: | :---: | :---: |
| ![首页](docs/screenshots/02-home.png) | ![生活费账本](docs/screenshots/15-life-ledger.png) | ![待办清单](docs/screenshots/18-life-todos.png) |
| **一周课表** | **成绩与加权均分** | **深色模式** |
| ![课表](docs/screenshots/03-timetable.png) | ![成绩](docs/screenshots/06-grades.png) | ![深色首页](docs/screenshots/11-home-dark.png) |

更多截图：[启动页](docs/screenshots/01-welcome.png) · [登录页](docs/screenshots/12-login.png) · [课程详情](docs/screenshots/04-course-detail.png) · [考试倒计时](docs/screenshots/07-exams.png) · [我的](docs/screenshots/08-mine.png)。截图来自早期版本的 Android 15 模拟器，演示数据均为虚构示例。

## 技术结构

```text
qingmiao-campus-jxau/                 # 目录名沿用旧项目以便交接
├─ app/src/main/java/com/qingmiao/jxau/
│  ├─ MainActivity.kt                # 启动入口、快捷方式/小组件路由
│  ├─ data/
│  │  ├─ JxauApi.kt                  # OkHttp 直连教务、登录/会话/字段解析
│  │  ├─ CampusRepository.kt         # 登录同步、续期、失败降级、保留生活数据
│  │  ├─ Storage.kt                  # SharedPreferences + Keystore AES-GCM
│  │  ├─ Models.kt                   # 课程/成绩/考试/账本/待办/设置 JSON 编解码
│  │  ├─ GradeStats.kt               # 均分、GPA 4.0/5.0、学期趋势
│  │  ├─ Alerts.kt                   # 提醒判定（前台面板与后台通知共用）
│  │  ├─ BackgroundWork.kt           # WorkManager：每日快照/后台同步/小组件刷新
│  │  ├─ NotificationCenter.kt       # 通知渠道、通知权限与去重
│  │  ├─ TodayAgenda.kt / WidgetSnapshot.kt / TodayWidget.kt  # 今日聚合与 Glance 小组件
│  │  ├─ IcsExport.kt                # RFC 5545 .ics 导出
│  │  ├─ UpdateManager.kt            # GitHub Releases 更新检查、SHA-256 与签名校验
│  │  ├─ JxauEnergyApi.kt            # 智慧能源电费只读接口
│  │  ├─ DateUtils.kt / LifeUtils.kt / SampleData.kt
│  │  └─ ...（空教室、学习通、U净、赣青、融合门户、慧生活等）
│  ├─ ui/
│  │  ├─ AppViewModel.kt             # 单向状态流；教务/生活/后台设置动作
│  │  ├─ QingmiaoApp.kt              # 底部导航、返回栈、Snackbar、主题
│  │  ├─ theme/Theme.kt
│  │  ├─ components/Common.kt
│  │  └─ screens/                    # Welcome/Login/Home/Timetable/Grades/Exams/Life/Mine 等
│  └─ ...
├─ app/src/test/...                  # 49 个 JVM 单元测试
├─ docs/API_RESEARCH.md              # 教务与扩展接口调研
├─ docs/RELEASE.md                   # 发布与签名流程
├─ docs/screenshots/
├─ tools/jxau_probe.py
├─ CHANGELOG.md                      # v2.6.0 之前的版本记录
├─ LICENSE
└─ .github/workflows/android.yml     # CI：单测、Lint、Debug/Release 构建
```

历史 APK 不再提交到仓库，统一在 [GitHub Releases](https://github.com/2159166257/jxau-helper/releases) 分发。

## 构建

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
# Windows
gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease
```

也可直接用 Android Studio 打开运行。依赖仓库优先走阿里云镜像，可在 `settings.gradle.kts` 调整顺序。Release 签名方式与发布步骤见 [docs/RELEASE.md](docs/RELEASE.md)。

**v2.6.0 Release APK 校验：**

- 文件大小：`13,644,406` 字节
- SHA-256：`54388433AD4692215ED4117E61653E85B8B1141CC282436076A65EF42CF092C1`
- 包名：`com.qingmiao.jxau`，versionCode `16`，versionName `2.6.0`，minSdk `26`，targetSdk `35`
- 应用显示名：`江农helper`
- 签名：v2/v3 校验通过，证书 SHA-256 `aa71ddeeb1263e87863452030fe0f3a4a3b5f8767ab2c5e2acb517226f41a1ce`，与 v2.5.1 一致

## 已验证与边界

**已验证（2026-12-26，本机工具链 JDK 17 + Android SDK 35）**

- `testDebugUnitTest`：**49 / 49 通过**（DomainTest 9 + JxauParserTest 6 + LifeTest 8 + ExtensionsTest 11 + UpgradeTest 15）。
- `lintDebug`：**0 error**（仅剩 7 条非阻断 warning）。
- `assembleDebug`、`assembleRelease` 构建成功；Release 包 `zipalign` 后由原发布证书签名，`apksigner verify` v2/v3 通过，证书指纹与 v2.5.1 一致。
- 新增逻辑目前由 JVM 单测与静态检查覆盖；本机未运行模拟器/真机，因此后台定时调度、通知展示、小组件渲染与 `.ics` 导入系统的实际效果尚未做设备端验证。

**需要你本人账号/设备完成的一步**

- 有效江农学号下的个人信息、课表、成绩、考试真实响应仍需本人登录验证；若学校字段有调整，用 `tools/jxau_probe.py --dump` 获取实际字段即可继续适配。
- 智慧能源电费接口：上游仅 HTTP 且手机号必须走 GET query，当前仅放行该域名明文；真实账号下的绑定与余额查询需本人在设备上确认。
- Android 13+ 的通知权限、部分厂商的省电/自启动策略可能延迟或限制 WorkManager 后台同步；小组件首次使用需从桌面添加。

**当前边界**

- 账本和待办是本地工具，不接入真实支付、银行卡、食堂消费或校园卡余额；图书馆座位、网费查询与空教室收藏尚未接入。
- 学习通作业后台同步依赖已保存的学习通会话；会话失效后后台只保留本地提醒，需重新登录。
- 更新安装仍由系统安装器完成，需要用户确认；应用内不静默安装。

## 许可与致谢

应用业务代码为本项目原创，MIT License。参考项目、运行时依赖与演示数据说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。非江西农业大学官方应用；正式教务与学校通知以学校官方为准。
