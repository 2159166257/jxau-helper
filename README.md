# 青苗校园 · 江农定制版

> 江西农业大学专属的原生 Android 校园助手：课表、成绩、考试、今日日程与校园入口，一个 App 收好。  
> Kotlin + Jetpack Compose · 本地优先 · 直连 `jwgl.jxau.edu.cn` · Android 8.0+

**直接安装：** [qingmiao-campus-jxau-v1.0.0.apk](release/qingmiao-campus-jxau-v1.0.0.apk)（11.3 MB，已签名 Release）  
**接口调研：** [docs/API_RESEARCH.md](docs/API_RESEARCH.md) · **界面预览：** [docs/screenshots](docs/screenshots)

## 界面预览

| 首页 · 今日课程与实时状态 | 一周课表 · 单双周与非本周淡化 | 成绩单 · 加权均分与明细 |
| :---: | :---: | :---: |
| ![首页](docs/screenshots/02-home.png) | ![课表](docs/screenshots/03-timetable.png) | ![成绩](docs/screenshots/06-grades.png) |
| **首页下半屏 · 快捷入口与本周节奏** | **课程详情 · 教务同步 / 手动添加** | **编辑 / 添加课程** |
| ![首页面板](docs/screenshots/13-home-dashboard.png) | ![课程详情](docs/screenshots/04-course-detail.png) | ![课程编辑](docs/screenshots/05-course-editor.png) |
| **考试安排 · 倒计时与考场** | **我的 · 账号、周次、主题与作息** | **深色模式** |
| ![考试](docs/screenshots/07-exams.png) | ![我的](docs/screenshots/08-mine.png) | ![深色首页](docs/screenshots/11-home-dark.png) |

更多截图：[欢迎页](docs/screenshots/01-welcome.png) · [登录页](docs/screenshots/12-login.png) · [上课时间编辑](docs/screenshots/09-period-times.png) · [深色「我的」](docs/screenshots/10-mine-dark.png) · [登录失败提示](docs/screenshots/14-login-error.png)

截图来自 Android 15（API 35）模拟器实机安装的签名 Release APK；演示数据全部虚构。

## 从 0.1.0 到 1.0.0

- **0.1.0（Flutter / Dart）**：青苗课表第一版，离线保存课程与待办，支持 ICS 日历导入、1–40 周、主题切换与官方入口，不登录教务系统。原版 Flutter 工程保留在 `legacy/flutter-v0.1.0` 分支与 `v0.1.0-flutter` 标签。
- **1.0.0（Kotlin / Jetpack Compose）**：本版原生重写，保留青禾绿品牌方向，新增江农教务直连、当前教学周自动识别、成绩与加权均分、考试倒计时、Keystore 加密、JSON 备份、深色主题与手动课程。
- `Alansmaolt/SchedR` 是面向天津工业大学 / 梧州职业学院的 Kotlin 原生校园助手，教务适配不包含江西农业大学；本版借鉴其产品结构，但教务数据源、网络层、解析器、状态管理与全部界面均为江农重新实现，没有搬运其中用不上的 U净、快递、学习通等业务代码。

### 1. 真正接入江农教务

客户端直连江西农业大学教务管理信息系统 `https://jwgl.jxau.edu.cn`：

- 学号 + 教务密码登录；客户端登录接口不经过网页验证码。
- 自动读取当前学年学期、当前教学周，不把学期写死。
- 同步 **个人课表、百分制/等级制成绩、考试安排**，首次同步后离线可看。
- 登录会话失效时：勾选过「记住密码」会使用本机加密凭据自动续期；未勾选则回到登录页，不破坏旧数据。
- 成绩或考试单项拉取失败时保留旧缓存并在「我的」列出同步提示；课表失败则不覆盖旧课表。
- 公开的学期接口已实测实时返回。登录及字段协议基于学校系统现存路由与公开的旧版江农教务助手实现，详见 [接口调研记录](docs/API_RESEARCH.md)。

### 2. 课表：从能看，到好用

- 学期总周数 1–30 周可调，自动定位当前周，也支持手动切换周次与「回到本周」。
- 2026-12-21 这样的周一自动高亮，周次范围显示真实日期。
- 本周课程彩色卡片；非本周课程淡化显示；周日 / 周六浅色区分。
- 点击课程打开底部详情：时间、节次、周次、教室、教师、学分、备注、数据来源。
- 手动添加 / 编辑 / 删除课程：名称、地点、教师、学分（可选）、备注、星期、起止节次、起止周、全部 / 单周 / 双周、10 种配色。
- 自动解析教务周次写法：`1-16周`、`第1-8周(单)`、`2-14双周`、`1-4,6,8-10`、单周次。
- 教务课程和手动课程合并保存在本机；重新同步以教务为准，手动课程不会被冲掉。

### 3. 今日首页：会看时间的课表

- 按当前时间区分「已结束 / 上课中 / 即将开始」，首页顶部直接显示正在上什么、还剩多久、下一节几点开始。
- 今日课程列表、今日节数、本周课程数、加权均分三个指标。
- 四个快捷动作：登录教务 / 同步数据、成绩单、考试安排、校园工具。
- 「本周节奏」：一周七天每天几节课，自动找出最忙的一天。

### 4. 学业专区

- **成绩单**：按学期筛选；总课程数、已获学分、不及格数、百分制课程数。
- 只对百分制课程计算均分；有学分字段时显示「加权平均分」，没有时退回「平均分」并明确说明。
- 等级制（优秀 / 良好等）不混入均分，但仍计入课程数和已获学分。
- 点击成绩卡片展开平时、期末、补考、重修构成。
- **考试安排**：下一场考试倒计时、按时间排序、考场、监考、考试类型、已结束分区。

### 5. 本地优先与隐私

- 没有广告 SDK、统计 SDK、账号服务器或中转接口。
- Cookie、学号与（用户勾选记住时的）密码通过 Android Keystore 的 AES-256-GCM 密钥加密保存。
- 课表、成绩、考试、设置存入应用私有存储；`allowBackup=false`。
- 备份导出为 JSON，包含课表、成绩、考试、设置，**不包含密码、Cookie 或登录会话**；导入前校验格式并提示结果。
- 退出登录会清除本机快照与加密凭据。

### 6. 按江农习惯做的细节

- 青禾绿 + 稻穗金视觉，自适应启动图标，浅色 / 深色 / 跟随系统三套主题。
- 12 节课默认参考作息可逐节编辑；默认时间明确标注「参考作息」，以实际课表为准。
- 校园服务一屏直达：[教务系统](https://jwgl.jxau.edu.cn/) · [教务处](https://jwc.jxau.edu.cn/) · [学校官网](https://www.jxau.edu.cn/) · [融合门户](https://portal.jxau.edu.cn/) · [WebVPN](https://webvpn.jxau.edu.cn/)。
- 离线演示模式：没有教务账号也能完整体验课表、成绩、考试、编辑课程、主题与备份。

## 技术结构

```text
qingmiao-campus-jxau/
├─ app/src/main/java/com/qingmiao/jxau/
│  ├─ MainActivity.kt
│  ├─ data/
│  │  ├─ JxauApi.kt           # OkHttp 直连教务、登录/会话/字段解析
│  │  ├─ CampusRepository.kt  # 登录同步、续期、失败降级、缓存
│  │  ├─ Storage.kt           # SharedPreferences + Keystore AES-GCM
│  │  ├─ Models.kt            # Course / Grade / Exam / Settings 与 JSON 编解码
│  │  ├─ DateUtils.kt         # 教学周、日期、考试时间、节次
│  │  ├─ GradeStats.kt        # 加权 / 算术均分与学分统计
│  │  └─ SampleData.kt        # 虚构离线演示数据
│  ├─ ui/
│  │  ├─ AppViewModel.kt      # 单向状态流与业务动作
│  │  ├─ QingmiaoApp.kt       # 五 Tab、返回栈、Snackbar、主题
│  │  ├─ theme/Theme.kt       # 品牌配色、课程色板、深浅主题
│  │  ├─ components/Common.kt # 卡片、Hero、标签、空状态
│  │  └─ screens/             # Welcome / Login / Home / Timetable / Editor / Grades / Exams / Mine
│  └─ ...
├─ app/src/test/...           # 15 个 JVM 单元测试
├─ docs/API_RESEARCH.md       # 实测接口、字段映射、验证边界
├─ docs/screenshots/          # 模拟器真实截图
├─ tools/jxau_probe.py        # 只读教务接口探针（仅 Python 标准库）
└─ release/qingmiao-campus-jxau-v1.0.0.apk
```

依赖只有 AndroidX / Compose / Material 3 / Material Icons Extended / OkHttp / Coroutines，无 Room、无 Hilt、无 WebView 外壳，安装包约 11 MB。

## 构建

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

```bash
# Linux / macOS
./gradlew testDebugUnitTest lintDebug assembleRelease

# Windows
gradlew.bat testDebugUnitTest lintDebug assembleRelease
```

也可以直接用 Android Studio 打开本目录运行。依赖仓库优先走阿里云镜像，海外网络可自行调整 `settings.gradle.kts` 中的顺序。

签名：交付的 APK 已使用开发阶段 RSA-2048 自签名证书完成 zipalign 与 APK Signature Scheme v2 / v3 签名，可直接侧载安装。正式对外分发前请换成你自己的长期发布密钥并妥善保管。

交付 APK 校验：`SHA-256 44834F232D8716930032B8C2F880E475729E3A137572856D3F002396632CF6E3`。

## 接口探针

想验证本人账号能取到哪些字段，可在电脑上运行：

```bash
python tools/jxau_probe.py
# 只检查公开学期状态，不登录、不传凭据

JXAU_PASSWORD='你的密码' python tools/jxau_probe.py --student-id 2026xxxxxxxx --dump ./dump
# 登录并查询本人课表/成绩/考试；密码不会写入磁盘，结果 JSON 不含 Cookie
```

PowerShell：

```powershell
$env:JXAU_PASSWORD = Read-Host '教务密码'
python tools/jxau_probe.py --student-id 2026xxxxxxxx --dump .\dump
```

## 已验证与边界

**已实际验证**

- `testDebugUnitTest`：15 / 15 通过（9 个领域与统计测试 + 6 个教务解析测试）。
- `lintDebug`：0 error；剩余 1 条无害提示（`mipmap-anydpi-v26` 目录限定，自适应图标必须放在这里）。
- 签名 Release APK 在 **Android 15（API 35）x86_64 模拟器**安装并运行：
  - 首次启动 → 离线演示 → 首页、课表、成绩、考试、我的全部正常渲染；
  - 课程详情 → 编辑 → 保存成功；手动添加一门周日课程后写入本机并显示在课表中；
  - 成绩卡片展开显示平时 / 考试 / 补考 / 重修；考试倒计时正确；
  - 深色与浅色主题即时切换；作息时间面板与单节编辑弹窗正常；
  - 登录页输入测试凭据后，应用真实请求了 `jwgl.jxau.edu.cn` 并优雅显示「登录未成功：请核对学号与密码，或稍后重试」，未崩溃、未破坏演示数据。
- 匿名实测：`/SystemService/GetSystemXueqi/` 返回 2026-2027 学年第一学期、当前教学周 17、`DqXq=20261`。
- `apksigner verify`：v2/v3 签名通过，包名 `com.qingmiao.jxau`，版本 1.0.0，minSdk 26，targetSdk 35。

**需要你本人账号完成的一步**

- 工作区没有真实江农学号与密码，因此「有效账号下个人信息 / 课表 / 成绩 / 考试四个接口的实际返回」没有冒充实测。装到手机后用本人账号点一次「登录并同步」即可；若学校近期调整了字段名，运行上面的探针脚本把 `--dump` 的字段名发回，就能按真实返回补充映射。

**本版范围**

- 已实现课表、成绩、考试、首页、手动课程、主题、作息、备份、离线演示与原生同步，足以作为第一版正式交付。
- 旧版 Flutter 的 ICS 日历导入与待办清单暂未迁移到原生 1.0.0；需要旧功能可切到 `legacy/flutter-v0.1.0` 分支，后续版本可继续补齐。
- SchedR 里的桌面小组件、课前提醒、空教室、学习通作业、U净支付等依赖其它平台或额外权限，本版未纳入，因为它们在江农的可用性与接口尚未核实。

## 许可与致谢

应用业务代码为本项目原创。参考项目、运行时依赖与演示数据说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。非江西农业大学官方应用；数据来源为学校教务系统，正式信息以学校通知为准。
