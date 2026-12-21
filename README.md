# 汉堡学校 · 江农定制版

> 原「青苗校园」，现已改名为 **汉堡学校**。  
> 江西农业大学专属的原生 Android 校园助手：课表、成绩、考试、今日日程，以及生活费账本、月预算、待办清单与校园生活入口。  
> Kotlin + Jetpack Compose · 本地优先 · 直连 `jwgl.jxau.edu.cn` · Android 8.0+

**直接安装：** [hamburger-school-jxau-v1.6.0.apk](release/hamburger-school-jxau-v1.6.0.apk)（11.6 MB，已签名 Release）  
**接口调研：** [docs/API_RESEARCH.md](docs/API_RESEARCH.md) · **界面截图：** [docs/screenshots](docs/screenshots)

## v1.2.0 更新：校园生活与扩展 A 类本地包

> **v1.6.0 增量：宿舍电费自动查询接口（待江农服务实测）**。`versionCode 7 / 1.6.0`，APK `11,588,758` 字节，SHA-256 `343E6CAF303DBAF3892B0F092365813E14F6E028622021FF7FAF67E81B9E004B`。
>
> - 新增 `WanxiaoPowerApi`：完美校园智能水电 H5 `SWAEServlet`，学校代码 284，按学号查询绑定房间，再读取剩余电量、今日用电、最近每日用量；不调用任何充值/购电接口。
> - 电费页改为自动查询优先：学号查询绑定房间、房间选择、实时剩余电量、今日/日均用电、预计可用天数、近七日用量条形趋势、每天自动读数持久化、阈值低余额高亮；保留手动记录作备用。
> - 自动读数使用 `unit=kWh/source=wanxiao`，手动读数保留 CNY/manual，互不混淆。
> - **实测状态**：使用已授权学号请求完美校园接口时，网关返回 `code_=0` 但上游业务错误 `code_=8099 调用接口失败,body格式错误`；调整时间戳、HTTP/2、表单体后仍复现，后续请求触发 `9004 circuit breaker open`。因此本版代码、解析、编译、签名已完成，但江农完美校园自动查询尚未取得真实电量响应，不能宣称已在线验证成功。需要在用户已绑定完美校园的房间与可用网络环境实测，或改用江农智慧能源平台（空调电费）。
> - 34 个 JVM 单测、Lint 0 errors、v2/v3 签名通过；本轮未做模拟器截图与自动查询端到端成功验证。

> **v1.5.0 增量：考试倒计时中心**。`versionCode 6 / 1.5.0`，APK `11,555,990` 字节，SHA-256 `D25950D3245BF49A2319D41C7E95F89409F5D59B8AB22B2E19F5C997CE7D589C`。
>
> - 新增「考试倒计时」：四六级（四级、六级）、考研初试、教师资格证、计算机等级、期末考试、自定义模板。
> - 每个目标可填写名称、日期（严格 `YYYY-MM-DD` 校验）、备注，支持编辑与删除；首页与生活工具均有入口。
> - 首页概览卡显示最近一个进行中目标及实时剩余天数；0 天显示「今天开考」、未来 14 天内标红「冲刺中」、过去目标归入已结束并显示已过天数。
> - 日期不硬编码为官方安排：真实用户从模板添加时需填官方公布日期；演示模式内置两条明确标注「演示目标、非官方日期」的四级/六级示例。
> - 数据 schema 升为 5，新增 `countdowns`，兼容 v1.0–v1.4 备份；演示转真实同步不带入演示倒计时。
> - 单测 **34 / 34 通过**（新增今天/明天/未来/过去/非法日期与模板测试）；Lint 0 errors；v2/v3 签名验证通过；aapt 确认 label 汉堡学校、versionCode 6、versionName 1.5.0。本轮未做真机/模拟器人工界面截图。
>
> 图书馆座位：官方入口仅在开放期出现，非开放期显示说明；等下一次开放拿到真实 H5 请求后再接。U净维持只读，不提供下单或支付。

> **v1.4.0 增量**：`versionCode 5 / 1.4.0`，APK `11,539,606` 字节，SHA-256 `A1F0A7767C25DB9D11A07B1ECE5E61F4C8C0C7EFCE868DB91AFF0CF3CF489F31`。
>
> - U净明确为**只查询、不支付、不下单**：移除支付阶段文案，保留登录、余额、门店设备、程序价格、历史与运行订单；U净会话独立加密且不进备份。
> - 新增 **取件助手**（生活工具）：粘贴取件短信，本机 `ParcelParser` 解析驿站、取件码、货架号、平台（拼多多/淘宝/菜鸟/京东/顺丰/兔喜等），多取件码、去重、待取/已取/删除；数据 schema 4 随 JSON/zip 备份，不上传，不保存身份码。
> - 新增 **宿舍电费**（生活工具）：完美校园接口尚未接入，本版明确为本地手动读数记录；记录余额与备注、计算相邻读数日均用电/预计可用天数、5/10/20/50 元低余额阈值高亮提醒、删除记录。不声称自动查询或自动充值。
> - 备份 schema 升为 4，兼容 v1.0–v1.3；`parcels`、`electricityReadings`、`lowBalanceThreshold` 缺失时使用默认值；演示模式转真实同步保留本地取件与电费记录。
> - 单测 **33 / 33 通过**（新增短信解析 2 个 + 电费趋势 2 个）；Lint 0 errors；v2/v3 签名验证通过；aapt 确认 versionCode 5 / versionName 1.4.0。未做新界面模拟器截图，交付以编译、单测、签名验证为准。

> **v1.3.0 增量**：新增「生活 → 生活工具 → U净洗衣与烘干」只读接入。`versionCode 4 / 1.3.0`，签名 APK `hamburger-school-jxau-v1.3.0.apk`（`11,506,838` 字节，SHA-256 `C56B17610C8DFCE4FDEB6D788D556B9615403302A60E86743AAC6ADAB2E69F94`）。
>
> - 官方 U净 `phoenix.ujing.online`：手机号 + 短信验证码登录、Bearer token 独立 Android Keystore AES-256-GCM 加密，不进入任何备份。
> - 真实江农主体已实测：`serviceSubjectId=61794`（江西农业大学-南区）。
> - 已接入只读数据：账户余额、赠送余额、最近运行订单、历史订单、门店与设备类型实时空闲数、官方程序价格/时长/说明。真实门店「宿舍楼20栋-1楼」返回洗鞋机、10kg 滚筒机、9kg 烘干机；烘干机走 BA 业务线 `deviceTypeId=10`，不使用吹风机控制盒 FA。
> - 当前阶段为只读查询；下单、支付、退款与扫码绑定尚未启用，界面明确标注不会产生扣款。下一步需要充值后做小额真实下单与支付联调，再开放写操作。
> - 单元测试 29/29、Lint 0 errors；签名包 v2/v3 验证通过，`aapt` 确认 label 汉堡学校、versionCode 4、versionName 1.3.0。本轮未启动模拟器做 U净界面人工截图，新增界面为标准 Compose 代码且编译通过。

`versionCode 3 / versionName 1.2.0`，可直接覆盖安装 v1.1.0，沿用包名 `com.qingmiao.jxau`、签名与 SharedPreferences，原有课程/成绩/账本/待办保留。数据 schema 升为 3，兼容旧备份。

### 好友课表与共同空闲

- 生活 → 生活工具 → **好友课表与共同空闲**。
- 「复制分享码」生成 `HM1-` 前缀的 GZIP + Base64URL 课表码，只含昵称与课程，不含学号、成绩、账单。
- 支持粘贴分享码导入，或导入好友发来的 JSON 课表文件；也可把自己的课表导出成 JSON 文件。
- 保存多位好友，点击好友查看对方课表摘要并自动计算当前周的**共同空闲连续时段（≥2 节）**；单双周、不同课程周次正确参与计算。
- 已实测：复制自己的 19 门演示课表分享码 → 粘贴导入为好友「小满」→ 自动列出双方共同空档。

### 自动备份、回滚与 zip

- 我的 → 数据与备份：保留 JSON 导出，新增 **导出 zip**、**导入 JSON / zip**、**自动备份管理**。
- 自动快照保存在应用私有目录，自动保留最近 **3 份**每日/同步快照；恢复或导入前额外留存「恢复前保护/导入前保护」手动快照。
- 备份管理页显示触发来源、时间、App 版本、课程/成绩/账单/待办数量与文件大小，可立即创建快照、恢复、删除。
- zip 包含 `manifest.json`（format、version、createdAt、appVersion、sha256、bytes）与 `backup.json`；导入时校验 SHA-256，损坏包不会覆盖原数据。
- 恢复使用当前已保存快照替换内存状态，恢复前状态自动成为可回滚的保护快照；密码、Cookie、登录会话永不进入备份。

### 外观自定义

- 五套强调色：**青禾绿、汉堡橙、稻田金、图书馆蓝、樱花粉**；与浅色/深色/跟随系统独立组合，主题头部渐变、按钮、选中态同步变化。
- **底部导航顺序**可上移/下移并恢复默认，立即生效并持久化；缺失/重复/非法顺序自动回退默认。
- 品牌图形风格（标准/线稿/纯文字）经确认后续再制作，本版保留标准汉堡图形。

### 更新检测

- 我的 → 版本与更新：当前版本来自 `BuildConfig`，可配置 HTTPS 自定义 JSON 清单或公开 GitHub Release API 地址；默认留空表示未配置，不误报。
- 支持每天首次启动自动检查开关、跳过版本号。
- 新版本卡片展示版本、大小、SHA-256、更新说明；下载到私有缓存并实时显示进度，**SHA-256 不匹配自动删除并拒绝安装**，校验通过后经 FileProvider 调起系统安装器；未授权「安装未知应用」时跳转系统授权页。
- 网络异常、HTTP 错误、非法 JSON、非 HTTPS 地址均显示具体提示。

### 官方入口

- 我的校园服务新增「图书馆」；生活工具保留图书馆、官网、融合门户、教务系统、教务处、WebVPN、考试安排与预算入口。
- 现有官方链接保持原值；其余未实测的 URL 未写入内置清单。U净、完美校园、学习通属于后续 B/C 类接入。

### v1.2.0 验证

- 单元测试 **29 / 29 通过**：DomainTest 9 + JxauParserTest 6 + LifeTest 8 + ExtensionsTest 6（分享码往返/损坏拒绝、共同空闲跨周单双周、自定义与 GitHub 更新清单/版本比较、zip 往返/损坏拒绝、schema 迁移与导航顺序回退）。
- `lintDebug` **0 errors**。
- Android 15 模拟器实测：v1.2.0 首次启动、演示模式、好友课表页面、复制→粘贴导入好友、共同空闲展示、橙色主题切换、底栏课表上移至首位、自动备份管理显示每日自动快照（19 门课程/13 条成绩/7 笔账单/5 条待办，v1.2.0）、签名 Release 安装启动。
- APK：`hamburger-school-jxau-v1.2.0.apk`，`11,490,454` 字节，SHA-256 `92BC5C74F080C2F7EEE6F627FEA5B2E335651340D2686AA41ECC1BB953B3A850`，v2/v3 签名验证通过。

新增截图：[好友课表](docs/screenshots/22-friends-timetable.png) · [共同空闲](docs/screenshots/23-friends-common-free.png) · [主题与底栏自定义](docs/screenshots/24-appearance-custom.png) · [备份管理](docs/screenshots/25-backup-manager.png)

---

## v1.1.0 更新：改名汉堡学校 + 生活模块

- **全新品牌**：应用名、启动页、首页、关于页、登录页全部改为「汉堡学校」；启动图标换成芝士汉堡，保留青禾绿主色与稻穗金点缀。
- **平滑升级**：`applicationId` 仍为 `com.qingmiao.jxau`，`versionCode` 从 1 升到 2，`versionName` 为 `1.1.0`，SharedPreferences 与 Keystore 名称保持不变。已实测从 v1.0.0 覆盖安装后旧课表、成绩、演示状态完整保留，新账本与待办以空数据和默认预算无缝接入。
- **底部导航**：`首页 / 课表 / 成绩 / 生活 / 我的`。考试安排仍可从首页快捷按钮或「生活 → 生活工具」进入，带返回导航。

### 生活费账本

- 记录每一笔 **支出 / 收入**：金额、分类、备注、时间。
- 支出分类：餐饮、交通、购物、学习、娱乐、通讯、医疗、其他；收入分类：生活费、奖学金、兼职、其他。
- 自动生成本月概览：**可用余额、已支出、本月收入、日均可用、本月剩余天数、预算使用进度**。
- 超预算时自动变为「已超出预算」并用警示色显示负余额；预算为 0 时不会误报超支。
- 按类别汇总本月支出，横向比例条按金额从高到低排序。
- 最近账单列表显示分类图标、备注、时间、正负金额；点击任意记录可编辑金额/分类/备注或删除。
- 所有金额以 `Double` 本地计算、展示保留两位小数，不连接银行卡、支付宝、微信或任何支付接口。

### 月预算

- 默认月预算 `¥1500.00`，可在账本顶部、概览卡或生活工具中修改。
- 修改后即时重算可用余额、预算使用百分比与日均可用额度。
- 预算仅是本机记账参考值，不会产生扣款或额度冻结。

### 待办清单

- 新增、编辑、完成/恢复、删除待办；支持标题、分类（学习 / 生活 / 社团 / 其他）和截止日期。
- 截止日期快捷选择：无截止、今天、明天、3 天后、7 天后。
- 自动标识 **已逾期 / 今天截止 / 明天截止 / 具体日期截止**，逾期项使用警示色。
- 待办进度卡：待完成数量、已完成数量、逾期数量与完成进度条。
- 支持「全部 / 待完成 / 已完成」筛选；未完成按截止日期优先排序，已完成自动沉底并加删除线。

### 生活工具与首页联动

- 首页新增「校园生活」卡片：直接看到本月可用余额、未完成待办和逾期提醒；快捷按钮第四项改为「生活助手」。
- 生活工具页聚合：每月预算、考试安排快捷入口、图书馆、学校官网、融合门户、教务系统、教务处、WebVPN。
- 账本、待办、预算随 JSON 备份一起导出/导入，**旧版 v1.0 的备份文件没有这些字段也能正常加载**。
- 真实教务账号重新同步时保留本机账本、待办与预算；从演示模式登录真实教务时自动清空演示生活数据，避免混入真实账本。

## 界面预览

| 汉堡学校 · 首页 | 生活费账本 · 预算与分类统计 | 待办清单 · 进度与截止提醒 |
| :---: | :---: | :---: |
| ![首页](docs/screenshots/02-home.png) | ![生活费账本](docs/screenshots/15-life-ledger.png) | ![待办清单](docs/screenshots/18-life-todos.png) |
| **首页下半屏 · 校园生活入口** | **记一笔 · 支出/收入与分类** | **新增待办 · 分类与截止日期** |
| ![首页校园生活](docs/screenshots/13-home-dashboard.png) | ![记账面板](docs/screenshots/16-life-ledger-editor.png) | ![待办编辑](docs/screenshots/19-life-todo-editor.png) |
| **最近账单 · 分类图标与金额** | **生活工具 · 官方服务入口** | **月预算调整** |
| ![最近账单](docs/screenshots/17-life-ledger-list.png) | ![生活工具](docs/screenshots/20-life-tools.png) | ![预算](docs/screenshots/21-life-budget.png) |
| **一周课表** | **成绩与加权均分** | **深色模式** |
| ![课表](docs/screenshots/03-timetable.png) | ![成绩](docs/screenshots/06-grades.png) | ![深色首页](docs/screenshots/11-home-dark.png) |

更多截图：[启动页](docs/screenshots/01-welcome.png) · [登录页](docs/screenshots/12-login.png) · [课程详情](docs/screenshots/04-course-detail.png) · [课程编辑](docs/screenshots/05-course-editor.png) · [考试倒计时](docs/screenshots/07-exams.png) · [我的](docs/screenshots/08-mine.png) · [参考作息](docs/screenshots/09-period-times.png) · [深色「我的」](docs/screenshots/10-mine-dark.png)

截图来自 Android 15（API 35）模拟器实际安装的 v1.1.0；演示课程、姓名、成绩、账单、待办均为虚构示例。

## 教务与学业能力

### 真正接入江农教务

- 直连江西农业大学教务管理信息系统 `https://jwgl.jxau.edu.cn`，学号 + 教务密码登录。
- 自动读取当前学年学期、当前教学周；同步课表、百分制/等级制成绩、考试安排。
- 登录会话失效：勾选「记住密码」时使用 Keystore 中加密凭据自动续期；未勾选则回到登录页。
- 单项成绩或考试失败时保留旧缓存并在「我的」列出同步提示；课表失败不覆盖旧课表。
- `tools/jxau_probe.py` 可用本人账号核对实际返回字段，协议细节见 [接口调研记录](docs/API_RESEARCH.md)。

### 课表

- 1–30 周可调、自动定位当前周、手动切换周次、回到本周。
- 周一至周日真实日期、今日高亮、本周彩色卡片、非本周淡化、周末浅色区分。
- 点击课程查看时间、节次、周次、教室、教师、学分、备注与数据来源。
- 手动添加/编辑/删除：课程名称、地点、教师、学分、备注、星期、起止节次、起止周、全部/单周/双周、10 种配色。
- 教务周次兼容 `1-16周`、`第1-8周(单)`、`2-14双周`、`1-4,6,8-10`。

### 今日与学业

- 首页按时间显示「已结束 / 上课中 / 剩余分钟 / 下一节倒计时」，今日课程列表、本周课程数、加权均分。
- 「本周节奏」七天课程数量与最忙一天。
- 成绩单按学期筛选，只对百分制课程计算均分；有学分字段才显示加权均分，否则显示算术平均并明确提示。
- 等级制不计入均分；点击成绩卡展开平时、期末、补考、重修构成。
- 考试安排：下一场考试倒计时、按时间排序、考场、监考、考试类型、已结束分区。

### 轻量、本地、无广告

- 依赖只有 AndroidX / Compose / Material 3 / Material Icons Extended / OkHttp / Coroutines，无 Room、无 Hilt、无广告或统计 SDK。
- Cookie、学号与用户主动记住的密码使用 Android Keystore 的 AES-256-GCM 密钥加密。
- 账本、待办、课程、成绩、考试与设置保存在应用私有 SharedPreferences；`allowBackup=false`。
- 备份为 JSON，包含课程、成绩、考试、设置、账本、待办、预算，不包含密码、Cookie 或登录会话。
- 退出登录会清除本机快照与加密凭据。

## 技术结构

```text
qingmiao-campus-jxau/                 # 目录名沿用旧项目以便交接
├─ app/src/main/java/com/qingmiao/jxau/
│  ├─ MainActivity.kt
│  ├─ data/
│  │  ├─ JxauApi.kt           # OkHttp 直连教务、登录/会话/字段解析
│  │  ├─ CampusRepository.kt  # 登录同步、续期、失败降级、保留生活数据
│  │  ├─ Storage.kt           # SharedPreferences + Keystore AES-GCM
│  │  ├─ Models.kt            # 课程/成绩/考试/账本/待办/预算 JSON 编解码
│  │  ├─ LifeUtils.kt         # 月度收支、预算进度、分类汇总、待办截止状态
│  │  ├─ DateUtils.kt         # 教学周、日期、节次、考试时间
│  │  ├─ GradeStats.kt        # 加权 / 算术均分与学分统计
│  │  └─ SampleData.kt        # 虚构演示数据（含示例账单与待办）
│  ├─ ui/
│  │  ├─ AppViewModel.kt      # 单向状态流；账本/待办/预算/教务动作
│  │  ├─ QingmiaoApp.kt       # 五 Tab、返回栈、Snackbar、主题
│  │  ├─ theme/Theme.kt       # 品牌配色、课程色板、深浅主题
│  │  ├─ components/Common.kt
│  │  └─ screens/             # Welcome/Login/Home/Timetable/Editor/Grades/Exams/Life/Mine
│  └─ ...
├─ app/src/test/...           # 23 个 JVM 单元测试
├─ docs/API_RESEARCH.md
├─ docs/screenshots/
├─ tools/jxau_probe.py
├─ release/hamburger-school-jxau-v1.1.0.apk
├─ LICENSE
└─ .github/workflows/android.yml
```

## 构建

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
# Windows
gradlew.bat testDebugUnitTest lintDebug assembleRelease
```

也可直接用 Android Studio 打开运行。依赖仓库优先走阿里云镜像，可在 `settings.gradle.kts` 调整顺序。

签名：交付 APK 使用开发阶段 RSA-2048 自签名证书完成 zipalign 与 APK Signature Scheme v2/v3 签名，可直接侧载。正式分发前替换为长期发布密钥并妥善保管。

**v1.1.0 APK 校验：**

- 文件大小：`11,408,478` 字节
- SHA-256：`39F47F1288A08BA943940AD7D910B7C70788A9C6C13014F9FE514F0C1C276698`
- 包名：`com.qingmiao.jxau`，versionCode `2`，versionName `1.1.0`，minSdk `26`，targetSdk `35`
- 应用显示名：`汉堡学校`

## 已验证与边界

**已实际验证（Android 15 / API 35 模拟器，1080×2400）**

- `testDebugUnitTest`：**23 / 23 通过**（DomainTest 9 + JxauParserTest 6 + LifeTest 8）。
- `lintDebug`：**0 error**；仅剩 1 条自适应图标目录的无害提示。
- 汉堡学校启动页、首页、底部五栏与生活页全部正常渲染；深色与浅色主题切换正常。
- 账本：新增 `MilkTea ¥12.50` 后本月支出从 `¥173.30` 变为 `¥185.80`、可用余额从 `¥1326.70` 变为 `¥1314.20`，写入 SharedPreferences；重新打开编辑面板删除后恢复 7 笔示例账单。
- 待办：勾选逾期项后待完成从 4 → 3、已完成 1/5 → 2/5、逾期提示消失；新增 `BuyMilk`（生活/明天截止）后已完成 2/6、持久化成功；删除后恢复 2/5。
- 预算：从 `¥1500.00` 改为 `¥1800.00` 后持久化并即时重算。
- 生活工具 → 考试安排快捷入口带返回按钮，系统返回键回到首页。
- **升级验证**：先安装 v1.0.0 签名包并进入演示，再直接覆盖安装 v1.1.0 签名包成功；旧课程/演示状态保留，新生活模块以 `¥0.00` 账本、空待办、默认 `¥1500.00` 预算打开，无崩溃。
- 最终签名包 `apksigner verify`：v2/v3 通过；`aapt dump badging` 显示 label `汉堡学校`、versionName `1.1.0`、versionCode `2`。

**需要你本人账号完成的一步**

- 有效江农学号下的个人信息、课表、成绩、考试真实响应仍需本人登录验证；v1.0.0 发布时已在应用内真实请求过教务接口并验证错误凭据可优雅提示。若学校字段有调整，用 `tools/jxau_probe.py --dump` 获取实际字段即可继续适配。

**当前边界**

- 账本和待办是本地工具，不接入真实支付、银行卡、食堂消费或校园卡余额。
- 待办的截止日期是本地标记，暂不发送系统通知；桌面小组件、课前提醒仍在后续路线中。
- 旧版 Flutter 0.1.0 的 ICS 日历导入暂未迁移到原生版；旧 Flutter 工程仍在 `legacy/flutter-v0.1.0` 分支与 `v0.1.0-flutter` 标签。

## 许可与致谢

应用业务代码为本项目原创，MIT License。参考项目、运行时依赖与演示数据说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。非江西农业大学官方应用；正式教务与学校通知以学校官方为准。
