# 江农helper · 江农定制版

> 原「青苗校园 / 汉堡学校」，现已正式更名为 **江农helper**。  
> 江西农业大学专属的简约原生 Android 校园助手：课表、成绩、考试、待办、取件、电费、U净查询、学习通作业与考试倒计时。  
> Kotlin + Jetpack Compose · 本地优先 · 直连 `jwgl.jxau.edu.cn` · Android 8.0+

**下载安装：** [GitHub Releases 最新版](https://github.com/2159166257/jxau-helper/releases/latest)（`jiangnong-helper-v2.16.0.apk`，已签名 Release，可直接覆盖升级）  
**接口调研：** [docs/API_RESEARCH.md](docs/API_RESEARCH.md) · **更新日志：** [CHANGELOG.md](CHANGELOG.md) · **发布流程：** [docs/RELEASE.md](docs/RELEASE.md)

## v2.16.0：教务洞察与稳定性加固（GPA / 课表冲突 / U净提醒 / 崩溃与漂移防护）

`versionCode 26 / versionName 2.16.0`。沿用与 v2.5.1–v2.15.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **教务数据洞察**：成绩页新增「全部 / 有效 / 专业」GPA 口径切换，标出挂科与补考/重修记录；课表页自动检测同周同节次课程冲突并给出提示；空教室查询支持自定义起止节次。
- **生活服务深化**：U净运行订单剩余 10 分钟时生成「及时下机/取衣」提醒（受提醒类型开关与免打扰控制）；快递支持超期归档、置顶与批量复制；桌面小组件增加电量与待取件摘要。
- **稳定性与可观测性**：新增崩溃日志环形缓冲（脱敏）与诊断导出；上游接口按接口维度记录结构哈希，连续失败时给出协议漂移预警；WorkManager 后台同步纳入诊断。
- **水电对账**：电费页新增分房间月度对账单、充值时间线，柱状图支持点击查看当日明细与异常日高亮。
- **隐私与安全**：梳理明文遗留域及原因并提供 HTTPS 探测；补充无障碍/安装权限说明；Keystore 明文回退时提示并支持一键加密迁移。
- **工程与验证**：迁移 Compose 弃用图标与剪贴板 API，全量 138 项 JVM 单测、Android Lint、R8 Release 构建通过，发布工作流校验发布证书指纹。

## v2.15.0：电量洞察深化（30 天趋势 / 异常突增 / 充值识别）

`versionCode 25 / versionName 2.15.0`。沿用与 v2.5.1–v2.14.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **近 30 天用电趋势**：同一房间多次查询的每日明细按日期合并去重（较新快照覆盖旧值），靠本机快照逐日累积最多 30 天；电费页可在「近 7 天 / 近 30 天」间切换，30 天柱状图每 5 天显示一组日期与用量标签避免拥挤。
- **用电异常突增提醒**：最新一天用电 ≥ 前 7 日均值 2 倍且 ≥ 3 度时，在电费页显示提示并生成通知中心告警「用电量异常增加」，同一天同一房间只提醒一次；前 7 天不足 3 天或均值为 0 时不误报。
- **充值记录识别**：同一房间相邻快照余额上升 ≥ 1 度时识别为一次充值，展示最近一次充值电量与时间（来自本机快照余额变化，仅供参考）。
- **测试**：新增 6 项单测覆盖跨快照 30 天合并去重、突增边界（倍数/绝对量/天数/零均值/乱序）、充值识别与房间隔离、告警去重。

## v2.14.0：用电趋势、月账单预测与低电量动态提醒

`versionCode 24 / versionName 2.14.0`。沿用与 v2.5.1–v2.13.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **电量历史与趋势**：每次查询自动保存电量快照（房间、余额、今日/本月用量、每日用电明细），同一天同一房间只保留最新一条、按房间最多保留 60 条；电费页新增近 7 天用电柱状趋势与「本周用电」。
- **月账单预测**：按上游返回的月用量/月电费或本月每日明细推算月底预计用量与预计电费，并展示本月已产生电费。
- **动态低电量提醒**：余额低于「日均用量 × 3 天」即视为偏低（无日均数据时回退到固定阈值），接入通知中心（含免打扰与每日去重）和首页「今日/本周」面板，显示预计可用天数。
- **后台同步完美校园**：开启后台同步后约每 6 小时自动查询一次电量并生成快照；查询失败保留上次成功数据与更新时间，连续失败 3 次起按 6/12/24 小时退避，避免频繁触发上游熔断。
- **修复**：首页电费面板不再把「度」错误显示成人民币符号，电量提醒文案统一为 `5.00 度 · 预计可用 1.3 天`。
- **验证**：JVM 单测 128 项全部通过，覆盖密钥派生、AES 往返、多表计解析、快照去重/上限、动态阈值、退避窗口、月账单预测等。

## v2.13.0：完美校园智能水电切换加密通道

`versionCode 23 / versionName 2.13.0`。沿用与 v2.5.1–v2.12.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **加密协议升级**：完美校园 284 学校的智能水电接口从明文 `SWAEServlet` 迁移到 `SWAEEncryptServlet`，请求参数 AES-128-ECB（PKCS5Padding）加密后 Base64 放入 `jmData`，配合 `randomStr`、`timestamp`、`method` 表单提交；响应同样支持 `jmData` 解密。密钥由时间戳逐位累加取模 8 的奇偶结果决定取时间戳前/后 6 位拼接 10 位随机串。
- **多表计与房间解析**：重写绑定房间解析（兼容 `existflag=1` 单房间、`existflag=2` / `roomlist` 多房间、`detaillist` 优先取电表条目）；房间内 `modlist` 全部表计按「主电表 → 其余电表 → 水表等非电表」排序，首页指标取主电表，新增「该房间其他表计」列表显示每块表的剩余、今日与 MAC。
- **可读错误文案**：对上游 9004 熔断保护、8099 返回体格式错误、8003 命令校验失败、-20003 学号不存在、学校未开通服务等分别给出中文提示，避免暴露底层异常。
- **验证**：新增 `WanxiaoContractTest` 12 项 JVM 单测（密钥派生奇偶向量、AES 参考向量往返、加密表单结构、加密响应解密、多房间与多表计解析、错误文案），全量 111 项单测通过。

## v2.12.0：U净深度接入、取件码体验升级与校园卡入口

`versionCode 22 / versionName 2.12.0`。沿用与 v2.5.1–v2.11.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **U净深度接入**：修复短信验证码双 `/api/v1/` 路径错误，接入凤凰平台 HMAC-SHA256 签名发码（BO 失败自动降级 ZA 兼容通道）；新增附近洗衣门店与空闲机位查询、按门店选机型/程序查看价格、扫码或手动输码查机器可用状态、进行中/待支付订单详情与**待支付订单二次确认取消**、暂停标记与精确剩余分钟数。下单与支付仍跳 U净 官方页面完成，应用内不代收代付。
- **取件码体验升级**：支持一次粘贴多条快递短信批量识别取件码与运单号、自动按取件码+驿站去重；每条取件记录可一键复制、打开快递100物流查询、高德地图搜索驿站位置，并用 ZXing 在本地离线生成 Code128 取件码条码。新增「取件超时提醒」（默认 24 小时，0–96 小时可调，0 为关闭）。
- **校园卡与校园码**：首页与「服务」页的「校园卡 / 校园码」占位改为真实可用的「校园卡与校园码」页：融合门户/一卡通入口直达与链接复制、本地离线生成学号 Code128 条码与自定义链接二维码（不上传学号、不生成伪造消费码）。
- **教务与空教室协议修复**：教务请求 URL 路径内会话 UUID 与 Cookie 双重要求落地持久化；空教室查询按实测免 UUID 并加固 Cookie 匹配。
- **验证**：新增 `ReleaseV212Test` JVM 单测，CI 执行 `testDebugUnitTest lintDebug assembleRelease` 并校验发布证书指纹。

## v2.11.0：隐私自检中心、课表写系统日历、三方合并冲突解决与上游变更防护

`versionCode 21 / versionName 2.11.0`。沿用与 v2.5.1–v2.10.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **隐私自检中心**：「我的」与「同步诊断」新增入口，一键只读检查本机快照/备份加密状态、云备份排除规则、凭据托管、导出无凭据与明文流量策略；支持一键清理缓存与过期自动备份（完整保留手动/保护快照）、一键清除全部登录态、导出已脱敏自检报告。`LogSanitizer` 统一脱敏诊断与同步失败文本中的 Cookie/密码/手机号/学号。
- **课表写入系统日历**：支持将课表按全部教学周展开写入系统日历（自动携带星期偏移与上课时段），写入前自动清理本应用旧事件避免重复；不支持 `uid` 写入的日历自动降级兼容。保留原有 `.ics` 文件导出方式。
- **三方合并与冲突弹窗**：导入 JSON/ZIP/口令加密备份或恢复快照时，按稳定业务键做 base/local/incoming 三方合并；双方都修改同一门课程/待办/账单且结果不一致时弹出冲突解决弹窗，支持逐项「保留本地 / 采用新数据 / 两者都保留」及整包覆盖。覆盖与合并前自动创建 `before-restore` 保护快照，且保留本机外观与提醒设置。
- **上游接口变更防护与课表防清空**：新增 `UpstreamDetector` 识别教务返回字段改名、列表结构漂移并自动回退上次加密缓存、在同步诊断标记「上游变更」并发送本地通知；课表人数级骤减（历史 ≥4 门本次 <25%）时启用防清空保护保留原课表。同步解析器兼容顶层 `rows`/`list` 与嵌套 `Data.rows` 包装。
- **验证**：新增 `ReleaseV211Test` 覆盖防重复合并、防清空保护、上游字段漂移识别、三方冲突解决、口令加密与日历周次日期展开；CI 执行 `testDebugUnitTest lintDebug assembleRelease` 并校验发布证书指纹。

## v2.10.0：提醒设置、学业进度、口令加密备份与同步诊断

`versionCode 20 / versionName 2.10.0`。沿用与 v2.5.1–v2.9.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **提醒设置**：「我的」中可按 9 类提醒独立开关，设置免打扰时段、上课前提醒分钟数与备份过期提醒天数。
- **学业进度**：成绩页新增已获学分、GPA 与毕业目标学分进度条，目标学分可自行保存。
- **数据安全**：支持 PBKDF2 + AES-256-GCM 口令加密导出与导入；导入前展示与本地数据的差异确认。
- **同步诊断 / 凭据**：集中查看教务、学习通、U净登录态与各同步源成功/失败时间，可单独清除 suspensions，便于排查同步问题。

## v2.9.0：方案 D「清透仪器舱」全站 UI 革新

`versionCode 19 / versionName 2.9.0`。沿用与 v2.5.1–v2.8.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **全局视觉**：纸白底 `#FAFBFD` + 靛蓝主强调 `#4F46E5` + 细描边卡片 + 等宽数字，统一 `PageHero` / `QmCard` / `SectionHeader` / `Pill` 组件，深色模式同步适配。
- **课表时间流**：按天分栏的时间流视图，当前周高亮、节次落位与时间线区分空档，支持周次切换、手动调课与 `.ics` 导出。
- **学业仪表**：GPA 4.0/5.0 概览、学期趋势折线、成绩分布条与可展开成绩明细。
- **底部 Dock 与服务广场**：4 个主 Tab（首页/课表/服务/我的）+ 命令入口，服务广场集中承载成绩、考试、生活、空教室、图书馆与工具箱入口。
- **验证**：76 项 JVM 单测、`lintDebug` 与开启 R8 + 资源压缩的 `assembleRelease` 全部通过。

<details>
<summary>上一版本 v2.8.0：图书馆馆藏检索与找书助手、真实教务数据修复</summary>

## v2.8.0：图书馆馆藏检索与找书助手、真实教务数据修复

`versionCode 18 / versionName 2.8.0`。沿用与 v2.5.1–v2.7.0 相同的发布签名（证书 SHA-256 `AA:71:DD:EE:…:A1:CE`），可覆盖安装旧版本。

- **图书馆馆藏检索（无需登录）**：对接学校图书馆汇文 OPAC 公开检索（`https://mfindjxau.libsp.cn`），支持全部字段 / 题名 / 作者 / 索书号检索，展示复本数、在架册数、索书号、作者与出版社；自动剥离搜索高亮 HTML 标签。
- **找书助手与位置汇总**：书目详情按「当前所在位置」汇总馆藏地（识别临时调拨/密集书库位置）、展示每册在架/借出状态与应还日期、出版发行项、载体形态与主题词；支持一键复制索书号、**一键生成「找书待办」**（带索书号与位置）、星标加入「找书清单」（独立持久化，同步课表不丢失，上限 100 条）及打开官方书目页。个人借阅信息不在本应用存凭据，「我的借阅」页签直接跳转官方统一身份认证。
- **入口整合**：生活页工具箱与首页新增「图书馆 / 查馆藏」卡片，首页同时新增「查电费」快捷入口。
- **真实教务数据修复**：
  - 任课教师去工号与粘连拆分：`Rkls` 中的 `"4676.何钢"`、`"6615.张栩宁6229.祝超超"` 统一清洗为干净的姓名列表；
  - 考试名称优先取 `Kcmc`，不再显示 `"中国近现代史纲要5106班"` 这类带班号的教学班名；
  - 考试全角冒号（`9：00-11：00`）与「晚上/下午」时段正确转换为 24 小时制（`晚上7：00` → `19:00`），卡片左侧已显示日期/星期，时间行仅显示时段；
  - 未排考试（`KsSj=null`、`Ksday=未定`）归入独立「时间待定」分组，**不再误显示为 00:00 开考**；考试「已结束」统一按结束时间判断。
- **测试与验证**：新增 `RealDataFixesTest`（5 项）与 `LibraryContractTest`（MockWebServer 契约测试 5 项），合计 **76 项 JVM 单测全部通过**，`lintDebug` 与开启 R8 + 资源压缩的 `assembleRelease` 均通过；图书馆接口另用真实网络请求核对字段与无复本边界。

</details>

<details>
<summary>上一版本 v2.7.0：空教室楼栋收藏与周次校验、契约测试、R8 与 SDK 36</summary>

`versionCode 17 / versionName 2.7.0`。

- **空教室周次校验与连续周查询**：新增「周次」输入（留空默认取按校历/日期校准后的当前教学周），支持 `6`、`6-10`、`1,3,5-8`、`1-16单周`、`1-16双周` 与中文/全角分隔符；非法输入直接提示具体原因，不再静默当成「不限周次」；填写多周时要求**每一周**该星期与节次都无课才判定为空闲，并显示「第 a–b 周均空闲 · 校历日期推算 / 手动指定」。
- **楼栋筛选与星标收藏**：按教室树归并出楼栋 Chip 多选筛选（选项与历史结果合并，筛选后仍可切回其它楼栋）；楼栋与具体教室都可点星标收藏，持久化在本地快照（schema 6，兼容旧快照默认空列表），重进应用或同步课表后仍然保留；新增「全部空教室 / 只看收藏」切换。
- **空教室排序与正确性修复**：排序按「收藏教室 → 收藏楼栋内教室 → 其余」排列，其余按自然序（`A2` 在 `A10` 前）；占用计算覆盖全部匹配教室，500 条上限只截断展示尾部，避免收藏教室被挤掉；教务会话过期时明确提示重新登录，不再被吞成「无空教室」；楼栋名称优先匹配 `N栋` 与最长教室树节点前缀。
- **MockWebServer 契约测试**：新增 `ContractTest.kt` 8 项，覆盖电费接口请求路径/URL 编码/3xx 不跟随/异常不回显手机号、更新检查强制 HTTPS（仅放行本机回环测试）/清单解析/SHA-256 不符删包/缓存清理、空教室课表接口 cookieName 路径与表单编码/登录页 HTML 检测。
- **R8、资源压缩与 SDK 36**：`compileSdk` 与 `targetSdk` 升至 `36`（minSdk 保持 `26`）；Release 开启 `isMinifyEnabled`（R8）与 `isShrinkResources` 资源压缩，并配置 WorkManager、Glance、无障碍服务与 Kotlin 反射 keep 规则；依赖升级到 Compose BOM `2025.05.01`、core-ktx `1.16.0`、lifecycle `2.9.1`、activity-compose `1.10.1`、coroutines `1.10.2`、WorkManager `2.10.1`。
- **CI 与签名发布**：`Android CI` 跑 `testDebugUnitTest lintDebug assembleDebug assembleRelease`；`Release APK` 工作流支持 `v*` tag 自动签名与发布（仓库已配置加密签名 Secrets，工作流会断言证书指纹与历史发布证书完全一致才允许发布，不匹配直接失败）。

</details>

<details>
<summary>更早版本 v2.6.0：稳定性、后台提醒与桌面能力</summary>

- 电费仅对 `jxnd.czrxdzonline.cn` 精确放行 HTTP，其余全局禁止明文；应用内更新默认指向 GitHub Releases 并强制 SHA-256 与签名/包名校验。
- WorkManager 每日定时快照 + 每 6 小时后台同步与本地通知（作业截止、考试、待办、低电费、成绩变化、登录过期）；Glance 桌面小组件与长按快捷方式。
- 课表 `.ics` 导出与周次校准、GPA 4.0/5.0 与学期趋势、首页今日聚合面板；登录「记住密码」默认不勾选。
- 完整历史见 [CHANGELOG.md](CHANGELOG.md)。

</details>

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
- 空教室查询：按楼栋归并具体教室、楼栋多选筛选、楼栋/教室星标收藏置顶、自定义周次与连续多周无课校验、会话过期明确提示；智慧能源电费只读查询与低余额提醒。
- 图书馆馆藏检索与找书助手：免登录书目检索、当前馆藏位置与在架/应还日期查询、索书号复制、找书待办与找书清单收藏。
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
│  │  ├─ ClassroomApi.kt / ClassroomLogic.kt # 空教室课表抓取与楼栋/周次纯函数判定
│  │  └─ ...（学习通、U净、赣青、融合门户、慧生活等）
│  ├─ ui/
│  │  ├─ AppViewModel.kt             # 单向状态流；教务/生活/后台设置动作
│  │  ├─ QingmiaoApp.kt              # 底部导航、返回栈、Snackbar、主题
│  │  ├─ theme/Theme.kt
│  │  ├─ components/Common.kt
│  │  └─ screens/                    # Welcome/Login/Home/Timetable/Grades/Exams/Life/Mine 等
│  └─ ...
├─ app/src/test/...                  # 66 个 JVM 单元测试（含 MockWebServer 契约测试）
├─ docs/API_RESEARCH.md              # 教务与扩展接口调研
├─ docs/RELEASE.md                   # 发布与签名流程
├─ docs/screenshots/
├─ tools/jxau_probe.py
├─ CHANGELOG.md                      # 历史版本记录
├─ LICENSE
├─ .github/workflows/android.yml     # CI：单测、Lint、Debug/Release 构建
└─ .github/workflows/release.yml     # 标签触发：签名、证书指纹校验、自动发布 Release
```

历史 APK 不再提交到仓库，统一在 [GitHub Releases](https://github.com/2159166257/jxau-helper/releases) 分发。

## 构建

环境：JDK 17、Android SDK Platform 36、Build-Tools 36.0.0。

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
# Windows
gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease
```

也可直接用 Android Studio 打开运行。依赖仓库优先走阿里云镜像，可在 `settings.gradle.kts` 调整顺序。Release 签名方式与发布步骤见 [docs/RELEASE.md](docs/RELEASE.md)。

**v2.7.0 Release APK 校验：**

- 文件大小与 SHA-256：见对应 Release 正文及附件 `jiangnong-helper-v2.7.0.apk.sha256`（CI 每次构建 zip 时间戳不同会导致字节哈希不同，故以对应 Release 附件的 `.sha256` 为准）
- 包名：`com.qingmiao.jxau`，versionCode `26`，versionName `2.16.0`，minSdk `26`，targetSdk `36`
- 应用显示名：`江农helper`
- 签名：v2/v3 校验通过，证书 SHA-256 `aa71ddeeb1263e87863452030fe0f3a4a3b5f8767ab2c5e2acb517226f41a1ce`，与 v2.5.1 / v2.6.0 一致

## 已验证与边界

**已验证（2026-12-26，本机工具链 JDK 17 + Android SDK 36）**

- `testDebugUnitTest`：**66 / 66 通过**（DomainTest 9 + JxauParserTest 6 + LifeTest 8 + ExtensionsTest 11 + UpgradeTest 15 + ClassroomLogicTest 9 + ContractTest 8）。
- `lintDebug`：**0 error**（20 条非阻断 warning，均为历史图标/剪贴板弃用提示）。
- `assembleDebug`、`assembleRelease`（R8 + 资源压缩）构建成功；Release 包 `zipalign` 后由原发布证书签名，`apksigner verify` v2/v3 通过，证书指纹与 v2.5.1 / v2.6.0 一致。
- 新增逻辑目前由 JVM 单测与静态检查覆盖；本机未运行模拟器/真机，因此后台定时调度、通知展示、小组件渲染与 `.ics` 导入系统的实际效果尚未做设备端验证。

**需要你本人账号/设备完成的一步**

- 有效江农学号下的个人信息、课表、成绩、考试真实响应仍需本人登录验证；若学校字段有调整，用 `tools/jxau_probe.py --dump` 获取实际字段即可继续适配。
- 智慧能源电费接口：上游仅 HTTP 且手机号必须走 GET query，当前仅放行该域名明文；真实账号下的绑定与余额查询需本人在设备上确认。
- Android 13+ 的通知权限、部分厂商的省电/自启动策略可能延迟或限制 WorkManager 后台同步；小组件首次使用需从桌面添加。

**当前边界**

- 账本和待办是本地工具，不接入真实支付、银行卡、食堂消费或校园卡余额；图书馆座位与网费查询尚未接入。
- 学习通作业后台同步依赖已保存的学习通会话；会话失效后后台只保留本地提醒，需重新登录。
- 更新安装仍由系统安装器完成，需要用户确认；应用内不静默安装。

## 许可与致谢

应用业务代码为本项目原创，MIT License。参考项目、运行时依赖与演示数据说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。非江西农业大学官方应用；正式教务与学校通知以学校官方为准。
