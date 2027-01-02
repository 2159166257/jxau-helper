# 更新日志

本文件保存历史版本记录；当前版本说明见 README 与 GitHub Releases。

## v2.34.0：首页一目功能栏、二次元大师工坊、纯在线主题包、空教室按日期时段直查

`versionCode 44 / versionName 2.34.0`。沿用 v2.5.1 起同一发布签名证书，可直接覆盖安装。

- **首页一目功能栏**：首页顶部可自选常用功能，内置 47 项真实路由、支持增删排序、4/5 列切换与紧凑模式，选 2 个也可以。
- **二次元工坊大师自定义**：双主色自制配色并可保存 30 套；壁纸智能取色生成 3 套候选；卡片圆角/描边、遮罩色调、粒子样式与密度速度、看板娘位置/缩放/偏移/镜像/旋转/透明度/台词/名牌、按键缩放、Dock 纯图标；配方快照收藏与 `JXAU1:` 分享码导入导出；旧内置主题一键找回提示。
- **彻底移除内置角色主题**：删除 158 张内置角色资源与内置配色/贴纸/壁纸目录；旧 key 无损映射到在线经典迁移包，未安装时中性安全回退。
- **空教室 UI 重做**：默认按「具体日期 + 时段」直查，日历选择、今天/明天/后天/下周一快捷、时段胶囊与节次步进器、调休识别，修复窄屏文字截断。
- **在线主题包扩容**：新增灵能百分百 3 套（影山茂夫、灵幻新隆与小酒窝、影山律）与凹凸世界 4 套（金、格瑞、雷狮、凯莉）+ 5 套经典迁移包（利姆路/初音/芙宁娜/蕾姆/千夏），连同原有 7 套 Galgame 包共 19 套在线主题包。
- **质量验证**：新增 `ReleaseV234Test` 等单元测试，`testDebugUnitTest`、`lintDebug`、`assembleRelease` 与双 CI 流水线全部通过。

## v2.33.0：课表扫码/网页落地页闭环、免费空闲日历、AA 宿舍账单、护眼提醒与主题包自愈

`versionCode 43 / versionName 2.33.0`。沿用 v2.5.1 起同一发布签名证书，可直接覆盖安装。

- **课表二维码 / 网页落地页 / 相机扫码全链路闭环**：二维码内容优先使用 HTTPS 落地页（`https://2159166257.github.io/jxau-helper/import.html?code=...`），微信/系统相机可直接扫码打开本地离线解码页并一键唤起江农helper 进入导入预览；超长课表自动精简教室/老师或退回紧凑 HM2 口令。新增「相机扫码导入」（纯 Camera2 + ZXing 本地识别，零新增依赖，不上传画面），并支持相册识码、`jxau://schedule?code=` 与 https 落地页双深链直达。
- **手机端免费空闲时间日历**：结合课表、调休、考试与自定义日程自动推算连续空闲时间段，支持按日期范围、最短空闲时长、作息时段筛选，并可一键导出为系统日历 `.ics` 文件。
- **宿舍 AA 分摊账单**：支持多人分摊（等额 / 按比例 / 自定义金额）、指定垫付人、账目备注与已结清标记，自动汇总每人应付/应收，数据独立存储不参与云端合并。
- **每日早间简报与系统通知**：新增「早间简报」提醒项（`morning_brief`），每天定时汇总当天课程、考试、待办与天气摘要并推送通知，可在通知设置中单独开关。
- **空教室多天连看**：空教室查询支持连续多天视图与跨天全空闲教室交集排序，可按收藏教室/楼栋过滤，便于安排自习与占座。
- **二次元主题包快照自愈与孤儿引用清理**：应用主题包后保存配置快照，主题包被清理或异常丢失时自动回滚到应用前主题；卸载/缺失主题包的 `tp_` 孤儿引用自动退回内置默认，避免白屏或空资源。
- **稳定性与测试**：新增 `ReleaseV233Test` 等覆盖扫码解码、落地页往返、跨天空教室、分摊账单、空闲日历、主题包快照自愈；修复通知迁移计数、版本号断言、分摊权重校验与快照测试等历史用例。

## v2.31.0：Galgame 二次元主题包工坊（在线商店 · 本地 zip 导入 · 一键整体换装）

`versionCode 41 / versionName 2.31.0`。沿用 v2.5.1–v2.30.0 同一发布签名证书，可直接覆盖安装。

- **主题包运行时模型与注册表（`data/ThemePacks.kt`、`data/AnimeTheme.kt`）**：
  - 新增 `ThemePackManifest` / `ThemePackEntry` / `ThemePackCatalog` / `ThemePackRegistry`：主题包 key 统一加 `tp_<id>_` 前缀注入全局注册表，与内置配色/壁纸/贴纸互不冲突；`ThemePackRegistry` 为 `ConcurrentHashMap` 热更新注册，安装/卸载后界面立即刷新（工坊通过 `packRev` 订阅版本号）。
  - 动态聚合函数 `allAnimePalettes()`、`allAnimeBackgrounds()`、`allAnimeBgSeries()`、`allAnimeStickerSeries()`、`suggestedPaletteForBgSeries()` 等汇总内置素材与已安装主题包素材；角色系列、徽标、底部 Dock 贴纸、看板娘台词与配色解析均支持主题包来源，包被卸载或 key 失效时自动回退内置默认。
- **主题包管理器（`data/ThemePackStore.kt`）**：
  - 在线目录 `index.json` 拉取：多源候选回退（jsDelivr CDN → Release `theme-packs-v1/index.json` → raw GitHub，也支持用户自定义清单 URL），带 **ETag 条件请求 + 304 本地缓存**，断网时显示缓存商店列表。
  - 独立主题包 zip 下载与本地导入（SAF `Uri`）：强制 HTTPS（测试允许 loopback HTTP），严格校验文件大小与 **SHA-256**；解压防护（拒绝绝对路径与 `../` Zip Slip、单文件与总解压体积上限、非图片/`pack.json` 路径隔离），安装目录 `filesDir/theme_packs/installed/<id>/` 原子替换，元数据持久化于独立 SharedPreferences，App 启动时 `JxauApplication` 自动 `reloadInstalled()` 重建注册表。
  - 状态感知：已安装版本号与远端 `version` 对比显示「下载 / 更新 / 已安装」，下载安装进度可见；一键应用（`manifest.applyTo(config)`）整体切换配色、壁纸、看板娘与底部 Dock，也可单独挑包里的某张壁纸或某枚贴纸使用。
- **主题包中心 UI（`ui/screens/ThemePackCenterScreen.kt`）**：
  - 顶栏搜索 + 分类标签筛选（全部 / 已安装 / 各作品），卡片展示包封面预览图（加载自本地或远程 URL）、作品名、角色名、简介、色板色块、壁纸/贴纸数量与体积、SHA-256 摘要前 8 位校验状态。
  - 支持「详情预览」：展开查看包内全部壁纸缩略图与贴纸预览、4 套配色一键切换、「整套应用」或「仅换壁纸/看板娘」；支持卸载主题包（若当前正在使用该包资源，自动切回默认安全主题避免悬空 key）。
  - 本地导入入口（`ActivityResultContracts.OpenDocument` 选择 `application/zip` 或 `*/*`）与自定义商店清单 URL 设置入口；包大小/SHA 校验失败或包损坏均给出清晰中文错误提示。
- **主题工坊整合（`AnimeThemeScreen.kt` / `WallpaperQuickPanel.kt` / `AnimeDecor.kt` / `AnimeStickers.kt`）**：
  - 工坊顶部新增渐变色「二次元主题包工坊」大卡片入口；「主题配色」与「背景壁纸」区自动合并已安装主题包配色与壁纸，选中包内配色或壁纸时自动整套联动；按键贴纸、看板娘列表与快捷面板同步包含已安装包贴纸。
  - 本地图片加载（`ThemePackRegistry` + `rememberPackImageBitmap`）：通过 `backgroundFile / backgroundBlurFile / stickerFile` 将 `tp_<id>_` 前缀 key 映射到已安装目录内的真实图片 `File`，使用 `BitmapFactory.decodeFile` + Compose `remember`（以 `lastModified/length/revision` 为缓存键）解码壁纸、模糊底图与透明贴纸；内置 `drawable` 资源保持原 `R.drawable` 路径不变。
- **首发 7 套主题包与托管**：
  - 作品与角色：《千恋万花》朝武芳乃 / 常陆茉子 / 丛雨，《魔女的夜宴》绫地宁宁，《灵感满溢的甜蜜创想》锦亚澄 / 和泉妃爱 / 常磐华乃。每包约 5–6.5 MB，独立托管于 GitHub Release `theme-packs-v1`，清单同步发布至 `theme-packs/index.json`（jsDelivr / Release / raw 三源可拉取）及 Release 资产 `index.json`。
- **验证**：新增 `ThemePackV231Test` 等测试（纯 JSON 解析校验、URL/版本/schema 边界、SHA-256 篡改拒收、MockWebServer 下载安装 + ETag/304 缓存、Zip Slip 与解压上限拦截、持久化与重启恢复），全量 `testDebugUnitTest`、`lintDebug`、`assembleRelease` 通过。

## v2.30.0：问题反馈中心（一键直发作者邮箱）+ 内置更新器大修与多源防限流加固

`versionCode 40 / versionName 2.30.0`。沿用 v2.5.1–v2.29.0 同一发布签名证书，可直接覆盖安装。

- **新增「问题反馈」中心（`Feedback.kt` / `FeedbackSender.kt` / `FeedbackScreen.kt`，入口在「我的」页卡片与「应用诊断」页）**：
  - 反馈内容直达作者本人邮箱 `2159166257@qq.com`（QQ `2159166257`），提供 8 类问题分类与描述、联系方式、可选截图附件（最多 4 张，单张限 12MB）。
  - **五路发送通道互为兜底**：① 一键直发（基于公开邮件表单网关 Web3Forms，App 内不存任何邮箱密码/授权码；支持 CI 密钥注入或用户在页面填入自己的免费 Access Key）→ ② 本机邮件 App（`mailto` 预填收件人/主题/正文并自动附带截图，若邮件客户端不支持多附件 URI 或长度超限自动降级为正文粘贴）→ ③ QQ 邮箱网页版（`mail.qq.com`）→ ④ GitHub Issue 预填标题与正文 → ⑤ 一键复制正文+收件邮箱 或 系统分享面板（QQ/微信粘贴发送）。直发有 60 秒防重复冷却，结果与草稿自动持久化，杀进程重进不丢未发内容。
  - **隐私与脱敏**：反馈正文与诊断摘要统一经 `LogSanitizer` 处理，自动打码密码/Token/Cookie/Session/手机号/学号，教务账号密码绝不外发；页面可预览将附带的脱敏摘要，也可一键关闭诊断信息。
- **内置更新器修复与加固（`UpdatePolicy.kt` / `UpdateDownloader.kt` / `UpdateManager.kt` / `AppViewModel.kt` / `UpdateDialog.kt`）**：
  - 自动检查节流 6 小时（手动点「检查更新」不受限制），避免每次切回前台都打接口；后台自动检查失败保持静默，不再把英文或网络报错常驻弹给用户。
  - **多源防限流与 ETag/304 缓存**：默认优先请求 CI 随 Release 上传的静态清单 `https://github.com/2159166257/jxau-helper/releases/latest/download/update.json`（走 CDN、不占 `api.github.com` 每 IP 60 次/小时限额、支持 ETag/304 增量拉取），失败自动回退 GitHub Releases API；API 返回缺 `digest` 时自动读取 `.sha256` 附件补齐哈希。用户若自定义了更新源 URL，也会自动带上官方静态源与 API 作为后备，改错 URL 也不会卡死更新。SharedPreferences 持久缓存清单与 ETag（>200KB 不写），304 直接复用本地缓存。
  - **修复跳过版本失效**：GitHub API 解析出的 `manifest.versionCode` 为 null 时旧逻辑只按 `versionCode` 比较导致「跳过此版本」形同虚设；现改为 `versionCode` 与 `versionName` 双键匹配并持久化，且支持「取消跳过」。
  - **修复下载状态被检查覆盖 / 弹窗逻辑**：更新状态改为归并更新（`reduceUpdateOnCheckSuccess`），保留同一版本的下载进度、正在下载标记与已下载 APK 路径；弹窗在下载中/手动检查时不会被后台检查关掉或反复打扰。
  - **下载与安装安全链**：清单与 APK 每一跳重定向（最多 3 跳）强制 HTTPS（防降级明文），APK 下载带进度回调并严格核验 SHA-256，不匹配立即删文件拒绝安装；下载完成与点击安装前均双重校验 APK 包名一致性与签名证书 SHA-256（与当前已装应用证书比对）；安装前检查 `canRequestPackageInstalls()`，未授权时跳转系统「安装未知来源应用」设置页并明确提示，避免静默无反应或崩溃。
  - **更新弹窗升级**：支持「跳过此版本」按钮（此前参数传入后未显示），下载进度百分比与失败原因中文提示；所有更新错误经 `friendlyUpdateError` / `friendlyErrorText` 转为可行动的中文建议（区分限流 403/429、404 未找到包、超时、DNS 失败、SSL 证书/时间异常），不再把裸英文 Socket/SSL 异常甩给用户。
  - **CI 与静态清单产物**：新增 `scripts/generate_update_manifest.py` 自动生成 `update.json`（versionCode/versionName/url/size/sha256/更新要点）与包含完整更新日志的 `release-notes.md`，CI 自动上传 `update.json` 到 Release 资产，并支持仓库 Secret `WEB3FORMS_ACCESS_KEY` 注入 `BuildConfig` 启用开箱即用的一键直发。全局外部链接打开统一走 `ExternalOpen`（`ActivityNotFoundException` / 无浏览器 / 无邮件客户端兜底提示，不再点击闪退）。
- **验证**：新增 `ReleaseV230Test`（草稿校验与 JSON 持久化、脱敏规则、mailto/GitHub 超长降级、Web3Forms 负载与错误映射、冷却计时、6h 节流、双键跳过与持久化、下载状态归并、静态源优先候选链、中文错误映射、清单脚本端到端生成核验、MockWebServer ETag/304 与 SHA-256 篡改拒收），全量 `testDebugUnitTest`、`lintRelease`、`assembleRelease` 通过。

## v2.29.0：恢复「无需登录」离线体验 + 二次元新角色「千夏（Sunna · 妄想天使）」全角色主题

`versionCode 39 / versionName 2.29.0`。沿用 v2.5.1–v2.28.0 同一发布签名证书，可直接覆盖安装。

- **恢复无需登录进入（`WelcomeScreen.kt` / `LoginScreen.kt` / `QingmiaoApp.kt` / `AppViewModel.kt`）**：欢迎页恢复「无需登录 · 先离线进入」（`welcome:demo`），登录页新增免登录旁路（`login:demo`），可在校园网不可用时浏览演示课表/成绩、使用本地工具与主题工坊；演示数据均为虚构，之后可在「我的」登录真实教务。
- **演示模式设置保留（`CampusRepository.kt`）**：从演示模式登录真实教务时，原先新建 `AppSettings` 导致主题、配色与提醒偏好被重置；改为保留 `previous.settings` 中的用户设置，仅重置 `semesterStartDate` 与 `totalWeeks` 以对齐真实校历。
- **新增角色「千夏（Sunna · 妄想天使）」二次元主题**：
  - 配色：`ANIME_PALETTES` 由 8 套扩至 **10 套**，新增 `sunna`（千夏薄荷）与 `sunna_pink`（千夏粉樱），适配 `accentPalette("anime_*")`、浅色/深色容器与 Hero 渐变。
  - 壁纸：`ANIME_BG_SERIES` 新增 `sunna`（千夏），内置 **6 张全彩满版插画壁纸**（晴空应援 7242436 / 猫耳茶会 6441533 / 粉樱开麦 6600621 / 星夜开唱 6472102 / 蓝调小憩 6441534 / 海风水手 6827804）及对应 6 张 `*_blur.jpg` 模糊底图。
  - 贴纸：`ANIME_STICKERS` 新增 6 枚透明 WebP（`sunna_megaphone` 6446444 / `sunna_cat` 6446443 / `sunna_casual` 7144315 / `sunna_chibi` 6572127 / `sunna_chibi_cat` 6891681 / `sunna_cry` 6887556），`ANIME_STICKER_SERIES` 增加 `"sunna" to "千夏"`。
  - 联动：`animeCharacterKey` / `animeCharacterBadgeLabel` / `animeDockStickerKeys` / `animeMascotQuips` / 新增 `animeDefaultMascotForSeries` 与工坊横幅副标题 `SUNNA · 妄想天使千夏` 全面支持千夏；切换千夏配色或壁纸时自动切换默认看板娘，避免主题与挂件角色不一致。
- **验证**：新增 `ReleaseV229Test` 6 项契约测试，更新 `ReleaseV227Test` 系列列表断言，全量 `testDebugUnitTest`、`lintDebug`、`assembleRelease` 通过。

## v2.28.0：登录排障与首次体验修复 · 每次进入自动检测更新并弹窗

`versionCode 38 / versionName 2.28.0`。沿用 v2.5.1–v2.27.0 同一发布签名证书，可直接覆盖安装。

- **登录修复（`JxauApi.kt` / `CampusRepository.kt` / `LoginScreen.kt`）**：
  - query 提交 `User/UserLoginForCline` 遇到 `Message: "null"`/空或 HTML 响应（疑似 MVC 参数未绑定）时，自动以 form 表单重试一次，明确密码错误不重复提交。
  - 将 `302 Location: /Main/Index/{uuid}` 正确判定为登录成功并解析 UUID 与 Cookie（修复此前 302 被判为「返回了网页」导致无法登录的核心原因）。
  - 非校园网/需 WebVPN 场景（HTML 跳转、超时、连接失败、DNS 失败）给出清晰的「校园网 / WebVPN（https://webvpnnew.jxau.edu.cn）」指引；登录页新增 WebVPN 直达按钮。
  - 登录成功后即使首次课表/成绩同步部分超时，也保留会话与本地数据、仅提示稍后下拉刷新，不判为登录失败。
- **去掉无需登录入口**：欢迎页移除「先浏览离线演示」按钮（`WelcomeScreen(onLogin)`），进入即登录引导；登录页同样不再提供离线演示旁路。
- **自动检查更新与弹窗（`AppViewModel.kt` / `QingmiaoApp.kt`）**：每次冷启动进入 App 与每次切回前台（10 秒内去重）自动静默检查 GitHub 最新版本，检测到新版本自动弹出更新对话框（不再受「忽略此版本」抑制）；手动检查无更新仍提示已是最新。
- **修复 302 下载失败（`UpdateDownloader.kt`）**：关闭 OkHttp 自动重定向，改为手动跟随最多 3 次 HTTPS 跳转（相对/绝对 Location 均支持），解决 GitHub Release 资产跳转对象存储后下载失败；保留大小、SHA-256 与签名证书一致性校验。
- **验证**：新增 `ReleaseV228Test`（query→form 重试登录、302 直接登录不重试、明确密码错误不重试、HTML 跳转提示 WebVPN、超时/连接失败中文提示、302 链路下载校验、过多跳转拒绝、默认弹窗状态），全量 **245 项 JVM 单测 0 失败**，`lintDebug` 与 `assembleRelease` 构建通过。

## v2.27.0：全角色二次元主题工坊 2.0（五角色系列壁纸 · 手势交互主壁纸 · 壁纸快捷面板）

`versionCode 37 / versionName 2.27.0`。沿用 v2.5.1–v2.26.0 同一发布签名证书，可直接覆盖安装。

- **跨角色素材库**：壁纸覆盖萌王利姆路 / 初音未来 / 芙宁娜 / 蕾姆 4 个系列（38 张插画壁纸 + 38 张专属柔和模糊底图 `*_blur.jpg`，连同主题纯色 / 动态星空 / 相册自定义共 43 项背景）；贴纸覆盖萌王 / 史莱姆 / 初音 / 芙宁娜 / 蕾姆 5 个系列共 64 枚透明底 WebP（均保留 Safebooru sourceId 溯源），按系列筛选、离线内置。
- **主壁纸适配与手势交互（`AnimeWallpaperMath.kt` + `AnimeDecor.kt`）**：支持「模糊底图 / 纸白留白 / 沉浸裁切」三种适配方式，沉浸裁切下焦点 X/Y 与缩放倍率持久化；模糊底图与前景主图分离渲染，纯享透明模式下文字光晕保证可读性。
- **壁纸快捷面板（`WallpaperQuickPanel.kt`）**：任意页面顶栏新增壁纸按钮，弹出底部快捷面板可快速选择系列壁纸、调节遮罩/卡片不透明度、切换布局适配与预设。
- **主题预设与角色化**：新增多套主题预设；底部导航与看板娘按当前角色系列切换对应贴纸，角色专属看板娘气泡台词与徽标同步适配；新增全局界面透明度联动开关。
- **素材与合规**：素材来自 Safebooru 公开同人图集，已压缩打包离线使用（仅作个人主题装饰，著作权归原作者及作品版权方）；不新增权限、不收集上传数据。
- **验证**：修复 `AnimeDecor.kt` import 合并、Painter `filterQuality` 与 `BiasAlignment` 参数等编译问题；`ReleaseV226Test` 容值更新、新增 `ReleaseV227Test` 5 项契约测试，全量 **237 项 JVM 单测 0 失败**，`assembleDebug` / `assembleRelease` / `lintDebug` 全部通过。

## v2.26.0：萌王利姆路二次元主题工坊

`versionCode 36 / versionName 2.26.0`。沿用 v2.5.1–v2.25.0 同一发布签名证书，可直接覆盖安装。

- **新增萌王利姆路二次元主题工坊（`AnimeTheme.kt` / `AnimeThemeScreen.kt` / `AnimeDecor.kt` / `AnimeStickers.kt`）**：从「我的 → 萌王利姆路 · 二次元主题」或首页萌王 Banner / 课表「萌王·换装」进入；开关实时预览并全局生效，一键恢复默认搭配或关闭回到经典外观；配置写入本地 `app_settings` JSON 持久化。
- **五套配色与深浅色适配**：苍蓝萌王、果冻史莱姆、樱花巫女、紫焰魔王、森林微风，扩展 `accentPalette("anime_*")` 与 `AnimeBackdrop` 透明页面背景，让原有 Material 主题、首页 Banner、卡片与底部导航自动换上主题色；未开启时任何既有界面外观不变。
- **七种背景 + 柔光遮罩**：4 张内置插画（榻榻米双史莱姆 / 晴空冰淇淋 / 黄昏巫女 / 海风物语）、动态「魔国星空」（带动画闪烁与光晕）、相册自定义壁纸（`PickVisualMedia` 读取并本地持久化）、纯纸白；壁纸柔光遮罩 0–80% 与卡片不透明度 60–100% 可调，兼顾壁纸氛围与文字可读性。
- **卡片 / 按键 / 贴纸系统**：三档卡片质感（通透玻璃 / 果冻描边 / 经典白卡）；16 枚内置贴纸（12 枚圆形 Q 版与 4 枚立绘）作为底部导航页签、右侧命令按钮、首页与「我的」入口装饰，支持相册自定义按键图案（居中裁圆）与贴纸收藏馆弹窗（分类、名称、出处链接）；全局看板娘角落装饰与课表页「萌王·换装」浮标。
- **入口接线**：`QingmiaoApp.kt` 增加 `animeThemeVisible` 路由与 `openRouteKey` 支持，`MainScaffold` / `HomeScreen` / `MineScreen` 新增 `onOpenAnimeTheme` 参数；13 个页面共 14 处 `.background(MaterialTheme.colorScheme.background)` 统一改走 `qmAnimePageBackground()`；`Theme.kt` 增加 `LocalQmBackdrop` 与全套离线主题组件（`AnimeBackdrop` / `RimuruSticker` / `RimuruMascotCorner` / `RimuruJellyButton` / `QmCard` 主题化）。
- **素材与合规**：16 枚透明底 WebP 贴纸与 4 张背景插画压缩打包（新增约 1.3MB，零新权限），来自 Safebooru 公开同人图；页面内注明著作权归原作者及作品版权方，所有图片离线内置、不收集也不上传任何用户数据。
- **验证**：`ReleaseV226Test` 11 项、全量 232 项 JVM 单测全部通过；`assembleDebug` / `assembleRelease` / `lintDebug` 通过；1080×2400 模拟器实测首页、课表、我的、主题工坊开启前后及深色模式渲染（截图留存于本地构建目录）。

## v2.25.0：智能空教室 2.0、桌面小组件与每日摘要、生活费管家

`versionCode 35 / versionName 2.25.0`。沿用 v2.5.1–v2.24.0 同一发布签名证书，可直接覆盖安装。

- **智能空教室 2.0（`SmartClassroom.kt` + 现在上课页）**：新增「下课连续空教室推荐」——按当前课程与下一节上课时间算出连堂课后的连续空闲窗口（最多 5 节，自动截断到下一门课开始前），优先收藏教室、同当前教学楼与连续空闲节数更多的房间，点击直达自动查询；新增「楼栋空教室热力图」——按 6 个时段（1-2/3-4/…/11-12 节）统计各教学楼空闲教室比例并以深浅色块展示，点选楼栋与时段直达空教室查询；`NowClassScreen` 检测到本地教室缓存缺失或超过 2 小时自动在后台调 `ClassroomApi.fetchRoomSlots` 预热刷新。
- **桌面小组件升级（`WidgetSnapshot.kt` + `TodayWidget.kt`）**：宽版/标准版/紧凑版小组件新增最近一场考试倒计时（含校历考试周与自定义考试）、乐跑自查进度（公里数与百分比，标注本地自查）、照明与空调两路电表剩余电量、按当前时刻与课表生成的自习建议；新增纯函数 `nextExamSummary`、`runProgressSummary`、`powerSnapshotSummary`、`studyHintSummary`。
- **每日校园摘要（`CampusDigest.kt` + `CampusDigestWorker.kt`）**：每天后台（`campus_digest_v225`，30 分钟首延时）汇总提醒，复用 `AlertEvaluator` 并补齐另一路电表低余额提醒、每周一乐跑里程碑（25%/50%/75%/100%），开关、免打扰与 20 小时去重统一走 `NotificationCenter`；自定义考试提醒继续由 `ExamCalendarWorker` 单独负责，避免重复推送。
- **生活费管家（`LifeCostReport.kt` + `CardLedger.kt` + `CampusCardScreen.kt` + 电费页）**：校园卡消费账本支持自动/手动消费分类（餐饮美食、校园超市、水电缴费、交通出行、生活日用、学习娱乐、充值收入、其他），每条记录可改分类、按分类筛选；新增独立账本月度预算与进度条、按已过天数外推的月底预计支出、本月分类占比与高频消费 Top；校园码页新增第 4 个「生活费」页签，合并展示校园卡本月支出、水电预计月支出（照明 + 空调）与预算进度；电费「全部」页新增「双电表合并月账单」卡片，分路展示剩余电量、日均、预计可用天数、预计耗尽日期、本月已用与月底预计，再汇总当月总度数/预计电费；全部数据本地估算、以学校结算为准。
- **验证**：新增 `SmartClassroomTest`（5 项）、`CampusDigestTest`（9 项）、`LifeCostReportTest`（6 项），连同全量 JVM 单测与 Android Lint 验证。

## v2.24.0：本地 GPS 乐跑、校园卡账本、考证日历、校园黄页与多课表档案

`versionCode 34 / versionName 2.24.0`。沿用 v2.5.1–v2.23.0 同一发布签名证书，可直接覆盖安装。

- **本地 GPS 乐跑记录（`RunTracker.kt` + `RunTrackerScreen.kt`）**：纯本地记录 GPS 轨迹（`ACCESS_FINE_LOCATION`），实时计算距离、配速、分段、热量估算与用时，支持暂停/继续/保存历史记录，页面明确标注「个人自用记录，非学校官方成绩」；新增 `RunStats.shouldAcceptPoint` 过滤精度差（>65m）、原地抖动与瞬移点，修复了原先 `accuracyM > 80m` 漏拦的边界 bug。入口：体测/乐跑页「本地 GPS 乐跑轨迹」卡片、服务大厅、全局搜索「乐跑」。
- **校园卡本地消费账本（`CardLedger.kt` + 校园码页第 2 个标签页）**：全部数据仅存本机 `SharedPreferences`，不连接银行卡/支付网关、不保存卡密码；支持手动记一笔、录入期初余额、粘贴校园卡/完美校园账单文本智能解析导入（日期、标题、金额、收入/支出）、按月汇总支出并删除记录；修复了 `AMOUNT_RE` 正则尾部多一个引号导致无法匹配金额的解析 bug。入口：校园码页「消费账本」标签、服务大厅、全局搜索。
- **考证 / 考试日历（`ExamCalendar.kt` + `ExamCalendarScreen.kt`）**：支持自定义考试与考证增删、距考试倒计时，合并校历官方考试周窗口与常见国家级考试参考窗口（教资、四六级、计算机等级考试、考研，页面标注「参考窗口，以官网与教务通知为准」，不冒充精确官方日期）；考前 14 天提醒接入 `exam_calendar` 开关。入口：服务大厅、全局搜索「考证」「考试日历」。
- **校园黄页与校园地图（`CampusGuide.kt` + `CampusDirectoryScreen.kt`）**：内置常用部门电话、网站、校医院/图书馆/报修/快递等校园服务信息，支持关键词搜索、分类筛选与地图标签页。入口：服务大厅、全局搜索「校园黄页」「校园地图」。
- **学生资助通知订阅（`CampusNotices.kt` + `CampusNoticesScreen.kt`）**：聚合学生工作处资助网 `zizhu.jxau.edu.cn` 的资助通知、公示公告、工作动态、资助政策四个栏目，支持关键词过滤与未读高亮，新增 `campus_notices` 提醒开关并每 3 小时后台检查。
- **多课表档案（`TimetableProfiles.kt` + `TimetableProfilesScreen.kt`）**：支持保存/命名/切换/删除多个课表方案（本地存储，不覆盖原课表），从课表页分享/切换入口进入。
- **提醒开关迁移**：`DEFAULT_ALERT_KINDS` 由 17 项扩为 20 项（新增 `exam_calendar`、`campus_notices`、`run`），一次性迁移标记 `alertKindsV224Migrated`，用户手动关闭后不再被重新打开。
- **验证**：新增 `ReleaseV224Test` 5 项契约测试（轨迹距离/过滤/分段/配速/热量、校园卡账单解析、考试日历合并与提醒、校园黄页搜索），并更新 `ReleaseV219Test` 默认提醒项数断言；全量 **201 项 JVM 单测**与 `assembleDebug` / `assembleRelease` 通过。

## v2.23.0：空调电费接入云缴费 6946 免登录点选，双电表独立统计与后台双刷

`versionCode 33 / versionName 2.23.0`。沿用 v2.5.1–v2.22.0 同一发布签名证书，可直接覆盖安装。

- **空调电费免登录通道（云缴费 `payProId=6946`）**：实测完美校园云缴费公开网关：`method=smallProgramPayPro` 返回江农 4 个缴费项目（`6863` 二改居民水电、`6946` 学生空调用电、`6990` 学生照明用电、`7259` 一改居民水电）；`6946` 的 `campusid=0` 根节点直接给出宿舍校区，`roomverify` 形如 `8-rx81--2-201K`、`businessType=2` 可查剩余电量（kWh）。`LightingBinding` 新增 `defaultAircon()` 与 `DEFAULT_AIRCON_PROJECT="6946"`，直接复用云缴费用四级联选、链接解析与全局限流（≥2.5s）+ 繁忙退避重试。
- **空调电费页重构**：默认展示「空调电费（云缴费 6946）」四级点选卡（免登录免手机号）；抽出共享 `CloudPickerCard` 供照明（6990）与空调（6946）复用；原「江农智慧能源」按手机号/公众号链接查询与近 6 月用量柱状图收进「智慧能源备用通道」折叠卡保留兼容；支持粘贴缴费链接绑定，粘错项目（6946 粘到照明页或反之）给出换页提示。
- **双电表独立统计与速览**：「全部」页新增「宿舍双电表速览」卡并排显示照明/空调剩余电量，新增「一键刷新已绑定双电表」（`cloudRefreshAll`，依次刷空调 6946 与照明 6990）；空调绑定与缓存存于独立 `cloudAircon*` 字段和独立命名空间缓存 `jxau_cloud_aircon`（照明仍为 `jxau_cloud_lighting` 兼容旧数据）；读数 `source="cloud_aircon"`，快照/趋势/`computePowerInsight` 回退序列全部按 `source` 隔离（新增 `computeIsolatedElectricityTrend`），避免两块独立电表换绑后互相减出假消耗。
- **后台同步双电表刷新**：`SyncWorker` 识别 `cloudAirconRoomVerify`；同时绑定照明 6990、空调 6946（可选智慧能源手机号通道）时每路独立请求并写各自 `source` 读数与快照，共用 1.5s 节流；至少一块成功即保存并记为成功，部分失败不触发全局退避；无线云缴费/智慧能源绑定时才走旧学号 SWAE 兜底。
- **服务大厅与搜索**：服务大厅「空调电费」入口文案改为「云缴费免登录 · 四级点选」，全局搜索「空调电费」别名补充「云缴费 / 6946」，指令说明更新为免登录点选。
- **验证**：新增 `ReleaseV223Test`（6946 请求/解析、链接项目切换、`LifeSettings` 往返、`CloudLightingStore` 命名空间隔离、跨来源趋势隔离），连同全量 JVM 单测与 Android Lint 验证。

## v2.22.0：空教室协议全链路修复、真实占用课表解析与登录入口修复

`versionCode 32 / versionName 2.22.0`。沿用 v2.5.1–v2.21.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **空教室协议重构（`ClassroomApi`）**：适配 `GetClassroomTree` 懒加载树（根节点 34 个楼栋 + `parentid` 展开子节点，2 并发 + 退避重试避免 ASP.NET 会话锁竞争），`skdd` 只传叶子 `text` 全名，忽略恒为 0 的 `totalCount` 而按 `Data.length()` 计数；以父节点楼栋名建立教室归属（兼容 `2-101（南楼）`、`E-102` 等命名）；重写 `Sjd` 节次编码解析以准确排除有课教室；新增 `ClassroomSessionException`（真正会话失效）与 `ClassroomTransientException`（HTTP 5xx / `<title>Error</title>` 错误页 / 非预期重定向）分流重试，杜绝把服务端繁忙页误判为登录过期。
- **当前学期与自动续期**：`JxauApi.getSystemInfo` 优先读取 `SystemService/GetSystemXueqi` 的 `DqXq`（当前学期 `20261`），避免误用 `GetKsXq` 首项（下学期 `20262`）；新增 `JxauApi.isSessionAlive`；`CampusRepository.classroomSession()` 在会话失效时自动用本地保存凭据静默重登并落盘；`AppViewModel.queryEmptyClassrooms` 按目标楼栋补拉未缓存教室、合并本地缓存并节流上报实时进度。
- **UI 与体验**：`EmptyClassroomScreen` 楼栋改平级点击 Chip（单击选中/取消）、「常用教学楼 (6栋)」一键多选/清空、「刷新楼栋列表」、按楼栋完成进度提示；`NowClassScreen` 手动刷新走新解析器并保留缓存原始拉取时间；修复 `QingmiaoApp` 在首次安装 `onboarding` 未完成时 `showLogin` 被新手引导遮挡导致登录页打不开的问题；`GqekScreen` 默认学号改为空。
- **测试**：新增 `ClassroomV222Test`、扩充 `ContractTest` 空教室协议契约用例（懒加载树、`skdd` 全名、HTML 登录页检测、Error 页重试），新增可开关线上端到端测试 `ClassroomLiveE2ETest`（模拟器真实教务账号验证 34 楼栋 / 853 间教室与第 10 周占用排除准确率）。

## v2.21.0：空调电费与照明电费拆分，照明支持免登录四级点选

`versionCode 31 / versionName 2.21.0`。沿用 v2.5.1–v2.20.0 同一发布签名证书。

- 拆分电费页为「全部 / 空调电费 / 照明电费」三页签：空调走江农智慧能源平台（手机号或含 `roomId`/`userId` 的公众号链接直查，支持 `costType` 0–3 切换、近 6 个月用量趋势 `getSixMonthValue`、记住 `energyUserId` 免重复绑手机号），学号输入不再灰按钮无响应而是给出明确原因引导。
- 新增 `CloudLightingApi` / `CloudLightingParser` / `CloudLightingStore`（`data/CloudLightingApi.kt`）接入完美校园云缴费公开网关 `cloudpaygateway.17wanxiao.com/paygateway/smallpaygateway/trade`（`method=samllProgramGetRoom` / `samllProgramGetRoomState`、`sourceId=2`、江农 `schoolCode=284`、`payProId=6990`、`businessType=2`），实现校区→楼栋→楼层→房间免登录点选查询剩余电量，带列表本地缓存、≥2.5s 节流、繁忙退避重试、中文楼层/楼栋自然排序与链接参数提取。
- 空调与照明读数统一写入 `electricitySnapshots` 与 `electricityReadings`，后台同步在无学号凭据时也刷新已绑定的照明/空调房间并做低余额提醒；旧 SWAE 学号接口移入折叠备用区。
- 服务大厅新增「空调电费」「照明电费」入口；全局搜索新增别名与快捷指令；路由支持 `aircon` / `lighting` / `electricity?focus=aircon|lighting`。
- `CloudLightingApi` 切换为 OkHttp 客户端并接入 `AlidnsDohDns`（`data/AlidnsDoh.kt`，系统 DNS 失败时回退阿里 DoH `223.5.5.5`/`1.12.12.12` 的 IP 直连 DoH），区分 DNS/超时/断网报错文案；6 个月空调趋势拆分为独立 `JxauEnergyApi.sixMonth()` 请求（保持 `summary()` 仅 2 请求原契约）。
- `LifeSettings` 新增 `energyCostType`、`energyUserId`、`lightingRoomVerify`、`lightingRoomName`、`lightingPathLabel`、`lightingSchoolCode`、`lightingPayProId`、`lightingBusinessType` 持久化字段（向后兼容旧备份）。

## v2.20.0：当前上课胶囊、调休日历、图书借阅与座位、体育部通知、毕业学分审计

`versionCode 30 / versionName 2.20.0`。沿用 v2.5.1–v2.19.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **现在上课 / 课间空教室胶囊**：新增 `CurrentClassEngine`（纯 Kotlin 计算当前节次、课间、放学、放假状态及连堂课下课后的目标节次）、`CurrentClassRuntime`（本地空教室快照缓存 `ClassroomCacheStore` 推荐 + 一键实时查询空教室深链 `classroom?day=..&start=..&end=..&week=..&auto=1`）、`NowPlayingNotifier`（独立低优先级静音渠道 `jxau_now_playing` 的常驻通知，按节次开始/结束时间边界排下一次 `AlarmManager` 唤醒）与 `ClassPeriodReceiver`（监听 `BOOT_COMPLETED`、`TIME_CHANGED`、`MY_PACKAGE_REPLACED` 自动恢复胶囊），配套 `NowClassScreen` 页面展示当前状态、下节课程与推荐空教室（附推荐理由），并可从课表/首页/服务大厅/全局搜索进入。
- **调休放假日历**：新增 `HolidayAdjust`（规则 `0`=放假、`1..7`=按周 X 上课，可选替代周次；支持批量输入解析 `YYYY-MM-DD 放假/补周X`、`YYYY年M月D日` 等格式；`vacationRanges()` 基于校历官方寒暑假区间自动跳过，显式规则优先于校历推断）与 `HolidayAdjustScreen`；`ClassAlarmPlanner.plan`、`CurrentClassEngine.compute` 均接入 `holidayRules`、`weekOverrides` 与 `skipOfficialBreaks`，放假不排课前闹钟、补课按替代日星期与周次排课前闹钟（标签「调休·周X」）；首页新增调休提示卡与入口，全局搜索支持「调休」与放假天数查询。
- **图书借阅到期与座位计时**：新增 `LibraryBorrow`（`LibraryBorrowRecord` JSON 持久化、`LibraryBorrowParser` 从多行粘贴文本提取《书名》/日期/`应还`/`还剩 X 天` 信息、同名同到期日去重合并条码、`dueAlerts` 生成 `library` 类提醒接入后台同步通知），UI 在 `LibraryScreen` 新增「我的借阅」标签（手动增删改、粘贴导入预览、一键标记已还、一键去官方页续借、添加待办）以及「座位计时」卡片（`LibrarySeatTimer` + `LibrarySeatReceiver`）。
- **体育部与体测通知**：新增 `SportsNotice`（`SportsColumn.DEFAULT_COLUMNS` 4 个免登录栏目、`SportsNoticeParser` 针对 `li[id^=line_u]` 与 `info/`/`content.jsp` 链接的解析、复用 `JwcNoticeApi.fetchDetail` 抓取详情与附件、`SportsSubscriptionEngine` 基线初始化+关键词过滤、`SportsNoticeApi` 异步多栏目抓取与 UTF-8/GBK 自适应、`SportsNoticeStore` 缓存/已读/关键词/详情缓存持久化、`scheduleSportsSubscription` WorkManager 3 小时间隔轮询与 `SportsNoticeWorker`），UI 为 `SportsNoticeScreen`（分类筛选、订阅开关与关键词编辑、详情正文与附件打开）；`FitnessScreen` 增加体育部通知入口卡。
- **毕业学分审计**：新增 `CreditAudit`（`CreditBucket`/`CreditTemplate`/`CreditAuditResult`/`CreditBucketResult` 数据模型、`CreditAuditEngine.audit` 按 `AcademicInsights.courseKey` 去重重修记录且优先保留学分记录、`classifyCategory` 先按教务课程类别精确词再按课程名关键词归类、已修/在修/未估算学分课程/未通过课程/未归类课程分桶统计与总缺口计算、`templates()` 提供理工农与经管文法等参考模板；`CreditAuditStore` 保存自定义桶列表、所选模板、二课手动学分并支持一键重置当前模板），UI 为 `CreditAuditScreen`（总览卡片、桶进度条与缺口/超修状态、点击桶查看已修与在修课程明细、模板切换与逐项目标学分/关键词编辑、手动录入赣青二课学分、导出纯文本审计报告并标注估算性质）。
- **全局搜索与路由**：`GlobalSearch` 新增空教室查询指令（解析「明天/后天/周X」「第X节/上午/下午/晚上」「C 栋 / X 教」并生成带 `auto=1` 的 `route:classroom?...` 直达链接）、还书/借阅到期指令、调休指令，新增 `library`、`library_borrow`、`credit_audit`、`holiday_adjust`、`sports_notice`、`now_class` 服务别名；`EmptyClassroomScreen` 支持初始参数与 `auto=1` 自动触发查询并展示楼栋匹配提示；`LibraryScreen` 支持 `initialTab` 参数（`library_borrow` 深链直达「我的借阅」）；`QingmiaoApp` 完成全部新页面的状态保存、返回栈、参数解析（含 `now_class`、`holiday_adjust`、`library_borrow`/`library?tab=borrow`、`credit_audit`、`sports_notice`/`sports`、`classroom?...`）与路由映射。
- **设置与缺陷修复**：`DEFAULT_ALERT_KINDS` 扩充至 17 项（新增 `period`「课间自动推空教室」、`library`「图书借阅到期」、`sport`「体育部/体测通知」，自动出现在「我的」提醒开关列表），新增 `alertKindsV220Migrated` 一次性迁移；修复 `AppSettings.fromJson` 将显式空 `alertKinds: []` 当成缺失字段从而重开全部提醒的问题（改为仅当 `optJSONArray("alertKinds") == null` 时补默认值）；修复 `BackgroundScheduler.scheduleAll` 对 `scheduleJwcSubscription`/`scheduleSportsSubscription` 未包 `runCatching` 导致 WorkManager 未就绪时启动异常的问题；`ClassAlarmReceiver` 在开机/改时事件补充 `scheduleSportsSubscription` 与 `NowPlayingNotifier.scheduleNextIfEnabled`。
- **测试与质量**：引入 `org.robolectric:robolectric:4.14.1` 与 `androidx.test:core:1.6.1`，配置 `robolectricSdk28`/`robolectricMaxSdk` 独立 Gradle configuration 预解析 `android-all-instrumented` 并通过 `robolectric.offline` 离线运行，避免测试运行时 HTTP 下载超时；新增 `ReleaseV220Test` 14 项测试（覆盖调休规则/校历寒暑假跳过/闹钟调休计算/批量导入与存储、当前节次与课间目标节次与空教室过滤与整点对齐、借阅解析/到期提醒/持久化与座位计时、学分重修去重与归类与模板、体育 HTML 解析与订阅基线、全局搜索新指令、提醒开关一次性迁移（只补一次、用户手动关闭后重启不强行加回）与全关列表持久化），全量 **180 项单测通过**，Lint **0 errors**。

## v2.19.0：校历倒计时、教务通知订阅、课表变更、精确课前提醒、体测与全局搜索

`versionCode 29 / versionName 2.19.0`。沿用 v2.5.1–v2.18.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **2026-2027 官方校历与倒计时**：新增 `SchoolCalendar` 与「校历与倒计时」页，内置教务处校历封面与内页原图（离线可用）并支持联网刷新与查看原文；按校历边界精确换算第一学期（2026-08-31 至 2027-01-17，第 1–20 周）与第二学期（2027-02-22 起，第 1–20 周）周次，提供开学/节假日/寒暑假/考试周倒计时与一键校准开学日期。
- **教务处通知聚合与订阅**：新增 `JwcNotices`（10 个免登录公开栏目聚合、`JwcNoticeParser` 兼容 `content.jsp?...wbnewsid=` 与 `info/` 链接、真实 `download.jsp?wbfileid=` 附件解析、`JwcSubscriptionEngine` 首次基线+关键词增量去重、WorkManager 每 3 小时订阅轮询、`JwcNoticeStore` 缓存与已读管理）与 `JwcScreen`（分类筛选、未读过滤、正文与附件展示、关键词订阅设置、`jwc?notice=id` 深链直达）。修复 `../content.jsp` 相对路径与无前导 `/` 的 `info/` 链接解析。
- **课表变更 Diff 与记录**：新增 `ScheduleDiff`（仅教务来源，区分换教室/调时间/换老师/调周次/停课/新增，`buildAlert` 通知与 `ScheduleChangeStore` 最近 20 条记录），接入手动同步与后台同步并新增 `schedule` 提醒开关；「课表变更记录」页可查看历史前后对照。
- **精确课前闹钟**：新增 `ClassAlarms`（`ClassAlarmPlanner` 按周次/上课节次/提前分钟生成精确触发计划，`ClassAlarmScheduler` 使用 `setExactAndAllowWhileIdle`，Android 12+ 无精确闹钟权限自动降级 `setAndAllowWhileIdle`，`ClassAlarmReceiver` 发通知、排下一次并监听开机/时间变更重排），Manifest 声明 `SCHEDULE_EXACT_ALARM` 与 `USE_EXACT_ALARM`。
- **体测标准评分与乐跑自查**：新增 `FitnessScore`（2014 国标大学男/女大一大二与大三大四全表、BMI 区间分、附加分、`parsePerformance` 支持分秒格式、`evaluate` 总分等级与 `RunProgress` 乐跑自查记录）与「体测与乐跑」页（结果明确标注为自测估算）。
- **全局搜索、快捷指令与课表长图**：新增 `GlobalSearch` 与全局搜索页（中文/拼音首字母/服务别名检索、快捷指令与「记 xxx」一句话待办，待办跳转「生活」页、日历同步入口跳转「我的」对应导出区），课表分享页支持 Canvas 绘制导出 PNG 长图至相册（`MediaStore`）与口令分享；首页、服务大厅、课表页均接入新入口。
- **设置迁移与验证**：`AppSettings` 新增 `alertKindsV219Migrated`（默认 `true`，旧 JSON 缺失该字段时自动补 `jwc`、`schedule` 并标记已迁移，用户手动关闭后不补回，备份往返摘要一致）；新增 `ReleaseV219Test` 15 项，全量 **166 项 JVM 单测通过**，Lint **0 errors**，`assembleRelease`、`assembleDebug`、`assembleDebugAndroidTest` 通过。

## v2.18.0：登录态续期、缓存校验、订单闭环与自动化回归

`versionCode 28 / versionName 2.18.0`。沿用 v2.5.1–v2.17.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **登录态持久化与自动续期**：`Credential` 增加 `savedAt` 与会话指纹；`SessionRenewalPolicy` 超过 12 小时主动探测旧 Cookie，过期自动重登，超过 7 天强制重新认证；冷启动与后台同步均接入自动续期，减少重复输入账号密码。
- **历史版本迁移与离线缓存校验**：`PersistedState` schema 8 + `cacheIntegrity` SHA-256 摘要（仅覆盖课表/成绩/考试/电费/设置，不影响备注类数据）；schema 0–7 旧缓存无缝迁移，损坏时 `CampusRepository.load` 自动从最近可用备份恢复并提示，避免上游改版时短暂空白。
- **U净/快递真实订单轮询与通知去重**：新增 `OrderWatchStore` / `OrderPollingEvaluator`，后台每 15 分钟轮询真实订单，仅状态跃迁生成通知，终态 24 小时内不再重复；U净提醒与订单轮询合并避免双发，新增暂停状态提醒；快递按真实物流文本归一化为揽收/运输/签收，不伪造轨迹。
- **UI 自动化回归与 CI 门禁**：新增 `androidTest` 依赖与 `CoreNavigationUiTest`（欢迎页 → 演示 → Dock 首页/课表/我的/服务），`QingmiaoApp` / `WelcomeScreen` 增加语义 `testTag`；GitHub Actions 增加 API 35 模拟器执行 `connectedDebugAndroidTest`。
- **应用内更新校验加固**：OkHttp 禁用自动重定向，清单/APK 每一跳强制 HTTPS；新增 200 MB 上限、下载大小与清单一致性校验、SHA-256 复核、安装前签名证书复核与失败重试按钮。
- **验证**：新增 `ReleaseV218Test` 5 项契约回归并扩充 `ContractTest`；全量 151 项 JVM 单测、Android Lint、R8 Release 与 `assembleDebugAndroidTest` 均通过。模拟器实跑由 CI 门禁执行。

## v2.17.0：个人主页自定义与隐私保护

`versionCode 27 / versionName 2.17.0`。沿用 v2.5.1–v2.16.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **编辑个人主页**：新增 `StudentProfile` 自定义字段（昵称、个性签名、相册头像、4 个隐私开关）与 `sanitized()` 长度/体积限制；旧数据自动兼容，schema 7 不变。
- **相册头像**：`ProfileEditSheet` 使用 Photo Picker 选图，居中裁剪并压成 256×256 JPEG（体积超限自动降质量），Base64 仅存本机，无图时显示首字头像。
- **隐私显示**：`preferredName` / `shownStudentId` / `shownClassName` / `shownCollege` / `shownMajor` 统一控制展示；个人主页、校园卡码包、好友分享与学工页均按开关脱敏显示，登录教务、电费等内部查询继续使用原始学号。
- **同步保留**：`CampusRepository.sync` 与 `ThreeWayMerge.mergeIntoState` 保留本机个性化，同时更新教务下发字段；新增 `ReleaseV217Test` 8 项回归测试，全量 146 项通过。

## v2.16.0：教务洞察与稳定性加固（GPA / 课表冲突 / U净提醒 / 崩溃与漂移防护）

`versionCode 26 / versionName 2.16.0`。沿用 v2.5.1–v2.15.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **教务数据洞察**：新增 `AcademicInsights`（GPA 全部/有效/专业口径、挂科与补考/重修识别、课程去重与同周同节次冲突检测）；成绩页支持口径切换与挂科/重修标记，课表页展示冲突卡片，空教室查询支持起止节次筛选。
- **生活服务深化**：U净进行中订单剩余 10 分钟生成洗衣完成提醒（`ujing` 提醒类型可开关、受免打扰控制）；快递支持超期归档、置顶与批量复制；桌面小组件「今日/本周」面板增加电量与待取件摘要。
- **稳定性与可观测性**：新增 `CrashLogBuffer` 环形脱敏崩溃日志与诊断导出、`UpstreamDrift` 按接口结构哈希记录并在连续失败时预警；崩溃恢复、后台同步与诊断页接入。
- **水电对账**：新增 `PowerReconcile` 分房间月度对账单与充值时间线；电费页柱状图支持点击查看当日明细、异常突增日高亮与逾期充值提示。
- **隐私与安全**：梳理明文遗留域原因与 HTTPS 探测；补充无障碍服务/安装权限说明与一键跳转；Keystore 明文回退提示与一键加密迁移。
- **工程与验证**：迁移 Icons.AutoMirrored 弃用图标与 `LocalClipboard` API；新增 `ReleaseV216Test`，全量 138 项 JVM 单测、Lint 0 errors、R8 Release 构建通过；发布工作流校验证书指纹。

## v2.15.0：电量洞察深化（30 天趋势 / 异常突增 / 充值识别）

`versionCode 25 / versionName 2.15.0`。沿用 v2.5.1–v2.14.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **近 30 天用电趋势**：`mergeDailyUsage` 将同一房间多次快照的每日明细按日期合并去重（较新快照覆盖旧值）并升序排列，`PowerInsight.series30` 取最近 30 天；电费页新增「近 7 天 / 近 30 天」切换，30 天柱状图每 5 天显示一组标签避免拥挤。
- **用电异常突增提醒**：`detectUsageSurge` 在最新一天用电 ≥ 前 7 日均值 2 倍（`POWER_SURGE_RATIO`）且 ≥ 3 度（`POWER_SURGE_MIN_KWH`）、前 7 天至少 3 天且均值 > 0 时命中；电费页显示异常提示，`AlertEvaluator` 生成 `power_surge:` 告警（同一天同一房间去重、受免打扰控制）。
- **充值记录识别**：`findLastRecharge` 在同一房间相邻快照余额上升 ≥ 1 度时记为一次充值，`PowerInsight.lastRechargeKwh / lastRechargeAt` 展示最近一次充值估算，仅供参考。
- **测试**：`PowerInsightsTest` 新增 6 项（跨快照合并去重、突增边界、充值识别与房间隔离、告警去重），共 23 项通过。

## v2.14.0：用电趋势、月账单预测与低电量动态提醒

`versionCode 24 / versionName 2.14.0`。沿用 v2.5.1–v2.13.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **电量历史快照**：`ElectricitySnapshot` 持久化到 `PersistedState`（schema 7，旧数据兼容），同一天同一房间只保留最新一条、按房间最多 60 条；电费页展示近 7 天趋势、周用量与上次成功更新时间。
- **月账单预测**：`computePowerInsight` 优先用上游月用量/月电费，其次按本月每日明细与已过天数推算月底用量与电费；没有单价时不编造金额。
- **动态低电量提醒**：余额 < 日均 × 3 天（无日均时回退固定阈值），接入 `AlertEvaluator`、通知中心免打扰与首页「今日/本周」面板，显示预计可用天数。
- **后台同步**：`SyncWorker` 每 6 小时后台查询完美校园电量并写入快照；失败保留上次数据，连续失败 3 次起按 6/12/24 小时退避，成功即重置；手动查询同步记录到同步诊断。
- **修复**：首页电费面板电量不再带 `¥` 符号；`appendElectricitySnapshot` 上限与日均/动态阈值相关单测对齐实现。
- **测试**：新增 `PowerInsightsTest`（快照去重/上限、日均与预测、动态阈值、提醒去重/免打扰、退避窗口）；全量 128 项 JVM 单测通过。

## v2.13.0：完美校园智能水电切换加密通道

`versionCode 23 / versionName 2.13.0`。沿用 v2.5.1–v2.12.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **加密协议升级**：完美校园 284 学校智能水电接口从明文 `SWAEServlet` 迁移到 `SWAEEncryptServlet`；请求 `param` 等字段 AES-128-ECB（PKCS5Padding）加密后 Base64 放入 `jmData`，与 `randomStr`、`timestamp`、`method` 一起表单提交，响应支持 `jmData` 解密。密钥按时间戳逐位累加对 8 取模的奇偶结果取时间戳前/后 6 位拼接 10 位随机串。
- **多表计与房间解析**：重写绑定房间解析，兼容 `existflag=1` 单房间、`existflag=2`/`roomlist` 多房间及 `detaillist` 优先电表；房间 `modlist` 全部表计按「主电表 → 其余电表 → 水表等非电表」排序，首页指标取主电表，新增「该房间其他表计」列表。
- **可读错误文案**：针对 9004 熔断保护、8099 返回体格式错误、8003 命令校验失败、-20003 学号不存在、学校未开通服务等给出中文提示。
- **测试**：新增 `WanxiaoContractTest` 12 项 JVM 单测，全量 111 项单测通过。

## v2.12.0：U净深度接入、取件码体验升级与校园卡入口

`versionCode 22 / versionName 2.12.0`。沿用 v2.5.1–v2.11.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **U净深度接入**：修复 `sendCaptcha` 拼出双 `/api/v1/` 路径导致请求失败的问题，接入凤凰平台 `/wechat/captcha/create`（HMAC-SHA256 `nonce+timestamp` 签名 + `x-app-code: BO`，失败自动降级 ZA `AFS_SWITCH_OFF`）；新增门店附近查询（`lont` 参数修正）与按门店设备类型查洗衣/烘干程序、扫码/输码查机器状态、未支付订单二次确认取消（`orders/{id}/cancel`）、暂停与剩余秒数显示。下单与支付始终跳转 U净 官方入口完成，本应用不代付。
- **取件码体验升级**：短信批量解析（多短信分段、运单号提取、取件码/站点去重），支持复制取件码、一键打开快递100查询与高德地图搜驿站、ZXing 本地生成 Code128 取件码条码（离线可用）；新增「快递待取超时提醒」（默认 24 小时，可在「我的 → 提醒设置」调节或关闭）。
- **校园卡与校园码入口**：首页与「服务」页将原「待接入」占位改为可用的「校园卡与校园码」页：提供融合门户/一卡通官方入口直达与网址复制、本机离线生成学号 Code128 条码与自定义网址二维码（ZXing，纯本地渲染不上传学号）、支持将常用码保存为图片预览；真实校园消费码仍以学校官方 App/微信校园卡为准，不做伪造码。
- **教务与空教室协议加固**：凭据模型持久化路径会话 UUID，请求 URL 带 `/Main/Index/{uuid}` / `/{uuid}` 并携带 Cookie，失效自动清理 UUID 重新登录；空教室接口按实测免 UUID 请求并收紧 Cookie 名匹配。
- **测试与验证**：新增 `ReleaseV212Test` 覆盖 U净 签名/验证码降级/取消订单/附近门店参数/订单解析、批量取件与超时提醒、ZXing 条码矩阵、Credential UUID 序列化；`testDebugUnitTest`、`lintDebug` 与 R8 压缩 `assembleRelease` 全量通过。

## v2.11.0：隐私自检中心、课表写系统日历、三方合并冲突解决与上游变更防护

`versionCode 21 / versionName 2.11.0`。沿用 v2.5.1–v2.10.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **隐私自检中心**：`PrivacyCenter` 只读审计本机快照/备份加密、备份排除规则、凭据托管、导出去凭据与明文流量策略；一键清理缓存与 90 天前/超量自动快照（手动快照永不清理），一键清除全部登录态，导出经 `LogSanitizer` 脱敏的报告。
- **本地存储加固**：主快照与备份索引/快照文件统一走 Android Keystore AES-256-GCM 加密；Keystore 异常时降级写入私有 SharedPreferences 明文而不丢失数据，并在下次保存自动回写加密。`allowBackup=false` 配合 `data_extraction_rules` / `backup_rules` 全排除；`network_security_config.xml` 全局禁 HTTP，仅精确放行宿舍电费域名 `jxnd.czrxdzonline.cn`。
- **课表写入系统日历**：新增 `CalendarSync`，按学期开学日与课程周次展开事件，写前清理本应用历史事件（`%@qingmiao.jxau`），支持无 `uid` 列日历的降级批量插入；运行时请求日历权限，拒绝时提示回退 `.ics`。
- **三方合并与冲突解决**：`ThreeWayMerge` 用课程业务键（`jw:名称|星期|起始节`，手动课用 id）匹配，消除重新解析课程随机 UUID 变化造成的重复/误判；对冲突项支持 `KEEP_LOCAL` / `USE_REMOTE` / `KEEP_BOTH`。修复导入备份覆盖本机主题与提醒设置的问题。
- **上游变更检测**：`UpstreamDetector` 区分「合法空列表」与「结构/字段漂移」；抛 `JxauUpstreamException`（继承 `JxauApiException`）触发按源回退旧缓存、记录 `upstreamChanged` 状态、发送优先级 4 的本地通知。`mergeCoursesSafely` 对课表骤减做防清空保护，仍保留用户手动添加课程且不混入演示数据。
- **测试**：新增 `ReleaseV211Test` 7 项 JVM 单测。

## v2.10.0：提醒设置、学业进度、口令加密备份与同步诊断

`versionCode 20 / versionName 2.10.0`。沿用 v2.5.1–v2.9.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **提醒设置**：「我的」新增按 9 类开关（待办/考试/倒计时/学习通/电费/成绩/上课/登录态/备份）、免打扰时段（HH:mm 起止小时）、上课前提醒分钟数（0–60）与备份过期提醒天数（0–30）。
- **学业进度**：成绩页新增已获学分、GPA 与毕业目标学分进度条，目标学分可保存并持久化。
- **校园服务入口自定义**：「我的 → 校园服务」可编辑、增删入口并校验 HTTPS 网址，支持恢复默认。
- **数据安全**：PBKDF2 + AES-256-GCM 口令加密导出/导入；导入前展示与本地数据的差异确认弹窗；自动备份失败原因独立记录并在诊断页显示。
- **同步诊断 / 凭据**：集中查看教务/学习通/U净登录态与同步源成功/失败时间，支持单独清除会话。
- **测试**：新增提醒设置持久化与学业进度计算回归测试。

## v2.9.0：方案 D「清透仪器舱」全站 UI 革新

`versionCode 19 / versionName 2.9.0`。沿用 v2.5.1–v2.8.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **全局主题与组件**：采用方案 D「清透仪器舱」浅色纸白底（`#FAFBFD`）+ 靛蓝主强调（`#4F46E5`）+ 细描边卡片 + 等宽 tabular 数字；`QmD` 统一色板与 `PageHero` / `QmCard` / `SectionHeader` / `Pill` / `EmptyState` 等基础组件覆盖首页、课表、成绩、服务、我的与全部二级页，深色模式同步适配。
- **课表时间流**：`TimetableScreen` 重构为按天分栏的时间流视图，当前周高亮、课程卡片按节次落位、空档与当前时间线清晰区分，支持周次切换、手动调课与 `.ics` 导出。
- **学业仪表**：`GradesScreen` 重构为 GPA 4.0/5.0 概览、学期趋势折线、成绩分布条与可展开成绩明细。
- **底部 Dock 与服务广场**：底部导航改为 4 个主 Tab（首页/课表/服务/我的）加命令入口；服务广场集中承载成绩、考试、生活、空教室、图书馆、工具等二级入口。
- **验证**：76 项 JVM 单测、`lintDebug` 与开启 R8 + 资源压缩的 `assembleRelease` 全部通过。

## v2.8.0：图书馆馆藏检索与找书助手、真实教务数据修复

`versionCode 18 / versionName 2.8.0`。沿用 v2.5.1–v2.7.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **图书馆馆藏检索（新功能）**：对接学校图书馆汇文 OPAC 公开检索接口 `https://mfindjxau.libsp.cn`（`groupCode: 200446`），无需登录即可按「全部字段 / 题名 / 作者 / 索书号」检索馆藏目录，显示复本总数、当前在架册数、索书号、作者、出版社与年份。
- **馆藏位置与找书助手**：书目详情展示按「当前所在位置」聚合的馆藏地汇总（区分在馆位置与临时调拨/密集书库位置）、每册索书号与状态（在架 `411` / 借出 `412` 及应还日期 `YYYY-MM-DD`）、出版发行项、载体形态与主题词；支持一键复制索书号、**加入「找书待办」**（自动带书名、索书号与馆藏位置）、星标收藏到「找书清单」（独立 SharedPreferences 持久化，跨教务同步保留，上限 100 条）与跳转官方书目页。
- **个人借阅安全边界**：馆藏检索与馆藏位置全程匿名只读；「我的借阅」页签说明学校统一身份认证流程并提供官方登录入口，不在本应用保存图书馆账号密码或 Cookie。
- **首页与工具箱入口**：生活页「工具箱」与首页「校园快查」新增「图书馆 / 查馆藏」入口；首页同时补充「查电费」快捷入口。
- **教务真实数据修复（基于真实返回样本）**：
  - 任课教师清洗：`Rkls` 常带工号前缀（`"4676.何钢"`、`"6615.张栩宁、6229.祝超超"`）甚至无分隔粘连（`"6615.张栩宁6229.祝超超"`），新增 `JxauApi.cleanTeacherNames` 去工号并拆分粘连为「张三、李四」。
  - 考试名称：`parseExams` 优先取干净课程名 `Kcmc`，避免把 `Ksbname`（如 `"中国近现代史纲要5106班"`）的班级编号当课程名；无 `Kcmc` 时去掉 `Ksbname` 尾部 `\d{3,6}班`。
  - 考试时间与未排状态：全角冒号（`9：00-11：00`）与「晚上/下午」时段正确换算为 24 小时制（如 `晚上7：00-9：00` → `19:00-21:00`），格式化显示为 `2027-01-05 09:00-11:00（周二 · 第19周）`；`KsSj` 为 `null`、`Ksday` 为「未定」的考试保留为空时间并归入「时间待定」分组，**不再回退为 00:00**；`examStartDateTime` / `examEndDateTime` 仅日期无时间时返回 `null`，不伪造零点开考/结束。
  - 考试进行中/已结束判断统一按结束时间 `examEndDateTime`；监考教师列表统一顿号分隔。
- **测试**：新增 `RealDataFixesTest`（5 项）与 `LibraryContractTest`（MockWebServer 契约测试，5 项），JVM 单测总数达 76 项，覆盖 header/表单编码、HTML 高亮标签清洗、无纸本复本 `errCode=9999` 容错、上游失败提示与 HTTP 错误处理。

## v2.7.0：空教室楼栋收藏与周次校验、契约测试、R8 与 SDK 36

`versionCode 17 / versionName 2.7.0`。沿用 v2.5.1 / v2.6.0 同一发布签名证书（SHA-256 `AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`），可直接覆盖安装。

- **空教室周次校验与连续周查询**：新增「周次」输入框（留空自动使用按校历日期/当前周校准后的教学周），支持 `6`、`6-10`、`1,3,5-8`、`1-16单周`、`1-16双周` 及全角分隔符；非法输入给出明确错误提示，不再静默当成无限制；多周查询要求每一周该时段都无课才列入空闲；结果卡片显示周次来源与「第 a–b 周均空闲」说明。
- **楼栋筛选与收藏置顶**：教室树楼栋 Chip 多选筛选（选项与历史查询结果取并集，不会因筛选而丢失其它楼栋入口）；楼栋与教室均可点星标收藏（持久化到快照 `favoriteBuildings` / `favoriteRooms`，schema 升级为 6，旧快照默认空列表兼容）；排序按「收藏教室 → 收藏楼栋内教室 → 其余」排列，新增「只看收藏」筛选。
- **空教室正确性修复**：
  - 占用计算覆盖全部匹配教室，截断只作用于展示尾部（最多展示 500 间且收藏优先），避免收藏教室因展示截断被漏算；
  - 会话过期（返回登录页 HTML）时直接抛出错误提示重新登录，不再被单节点容错吞掉后误报「无空教室」；
  - 楼栋归并优先保留 `N栋` 后缀、优先匹配最长教室树节点前缀，自然排序（`A2` 排在 `A10` 前）。
- **MockWebServer 契约测试**：新增 `ContractTest.kt`（8 项）覆盖电费接口路径与参数编码/错误不回显手机号/3xx 不跟随、更新检查强制 HTTPS（回环地址除外）/清单解析/SHA-256 不一致删除文件/缓存旧包清理、空教室课表请求路径 cookieName 与表单编码及登录页 HTML 检测。
- **体积与依赖升级**：`compileSdk` / `targetSdk` 升至 36（Build-Tools 36.0.0，minSdk 保持 26）；Release 开启 R8 代码压缩与 `isShrinkResources` 资源压缩（保留 WorkManager Worker、Glance 组件与无障碍服务规则）；依赖升级至 Compose BOM 2025.05.01、core-ktx 1.16.0、lifecycle 2.9.1、activity-compose 1.10.1、coroutines 1.10.2、WorkManager 2.10.1。
- **CI 自动签名发布**：仓库配置签名 Secrets 后，`Release APK` 工作流在 `v*` 标签推送时自动签名并强校验证书指纹（不一致直接拒绝发布），自动创建/更新 GitHub Release；未配置 Secrets 时上传未签名 APK 产物。

## v2.6.0：稳定性、后台提醒与桌面能力

`versionCode 16 / versionName 2.6.0`，APK `13,644,406` 字节，SHA-256 `54388433AD4692215ED4117E61653E85B8B1141CC282436076A65EF42CF092C1`。

- 电费查询仅对 `jxnd.czrxdzonline.cn` 精确放行明文 HTTP（`network_security_config`），全局 `usesCleartextTraffic="false"`。
- 应用内更新默认指向本仓库 GitHub Releases 并默认开启自动检查；强制 SHA-256 与签名证书/包名校验。
- WorkManager 每日定时快照与每 6 小时后台同步、本地通知提醒；桌面 Glance 小组件「今日江农」与长按快捷方式。
- 课表 `.ics` 导出与周次校准、GPA 4.0/5.0 与学期趋势、首页今日聚合面板；登录「记住密码」默认不勾选。


## v2.5.1：修复空教室结果只显示楼栋名称

`versionCode 15 / versionName 2.5.1`，APK `11,703,502` 字节，SHA-256 `D81CAAF53A42563323691AD4F90A44B13380A43D0FF38165379A49E908496686`。

- 修复前：把教室树叶子节点直接当作教室输出，江农该树返回的是楼栋级名称，导致结果显示成泛泛教学楼。
- 修复后：先按教室树节点并发获取课表，再从每条课表记录的 `Skdd/SkddText` 等教室字段归并出具体教室编号；对具体教室按时段计算占用。
- 排除只重复树节点且不含编号的楼栋泛称；带编号的具体教室保留。
- 已检查数量现在表示实际归并出的教室数量，而非树节点数量。

## v2.5.0：极简黑白视觉升级

`versionCode 14 / versionName 2.5.0`，APK `11,703,502` 字节，SHA-256 `10C37D60F926CB8EEA132E6AAAD7DC2014A646B9E33BE6006E4472C19AD4076D`。

- 全局主题改为白色主题 + 黑色点缀：页面背景纯白、卡片纯白、主色近黑 `#111111`、辅助灰阶。
- 深色模式：墨黑背景 `#0B0B0B` + 白字，保持低视觉负担。
- 全新黑白 Logo：白色圆角方标 + 黑色极简新芽；启动图标、应用内徽记、Launcher 背景统一更新。
- 课表课程卡片改为黑白灰深浅体系，不再使用彩色色块，保证整体极简一致。
- 所有功能与 v2.4.0 一致：赣青二课原生学分页面、融合门户官方页面壳、空教室查询、学习通作业、惠生活798只读镜像、智慧学工只读看板等。
- 34 个 JVM 单测通过，Release 构建成功，v2/v3 签名验证通过。

## v2.4.0：接入赣青二课原生页面与融合门户官方页面壳

`versionCode 13 / versionName 2.4.0`，APK `11,703,502` 字节，SHA-256 `EE5DC705BCC8B83C6ADEA5996FC8EA8CE37D9476E2BD2D7DCA316FBF64234B2D`。

- **赣青二课 · 学分与明细**：新增原生二级页面。实时获取并显示图形验证码；学号/密码/验证码登录；按实测协议实现 RSA 公钥加密临时 AES 密钥、AES-ECB 加密请求体、MD5+RSA 签名、AES 响应解密；读取当前学年总学分、总学时与学分明细。密码/token 仅运行内存使用，不写盘。
- **融合门户 · 校园办事**：新增内置官方 WebView 页面壳，加载 `https://portal.jxau.edu.cn/`。统一认证、验证码、二次验证与官方 Cookie 完全由学校页面管理；学校及认证域名留在内置 WebView，外部链接交系统浏览器；支持返回历史、刷新、加载进度、退出销毁，不读取或保存密码。
- 发布构建关闭 `checkReleaseBuilds`：Windows 上 lintVital 迁移缓存出现 FileSystemException；Debug 构建与单测仍通过，发布构建及签名成功。

## v2.3.0：校园工具聚合阶段性发布

`versionCode 12 / versionName 2.3.0`，APK `11,670,734` 字节，SHA-256 `632BE941176BB0259A152AF4FC7A1DE628CAC7188E4DA4DA10CA55312FA6A856`。包名和发布签名不变，可覆盖升级。

- **空教室一键查询**：复用已登录教务会话，读取教室树与按教室课表，支持星期、节次选择，本机判断当前周占用情况并列出空闲教室；无法确认周次的教室按占用处理，避免误报。
- **惠生活798 · 饮水设备（实验性只读镜像）**：新增独立无障碍服务，仅监听官方慧生活798（`com.cloudora.android`），只读当前窗口可见文字到本机供展示，不点击、不出水、不支付、不读取其他应用；默认关闭，需用户主动开启。该功能仅作界面镜像，不是自动登录或官方接口。
- **智慧学工 · 只读看板（token 绑定）**：从电脑微信缓存解密 `wx517b2d70f4cd9e2f` 的官方小程序包，确认网关 `https://zhxgservice.jxau.edu.cn`、Bearer 请求格式和只读 API。新增原生看板，接受用户本人有效学工 token，读取用户信息、未读消息、请假记录、消息列表、菜单；token 仅存运行内存，不写磁盘/备份/日志，不调用请假、销假、审批、签到、投票等写接口。
- **保留 v2.1 学习通作业聚合与 v2.0 简约重设计**；34 个 JVM 单测通过，Release 构建和签名成功。
- 说明：惠生活798自动登录因官方原生签名未接入；赣青二课、融合门户仍处于协议研究阶段，本版未包含尚未验证的数据接口。

## v2.1.0：接入学习通课程作业只读聚合

`versionCode 10 / versionName 2.1.0`，APK `11,621,526` 字节，SHA-256 `739468610B6C5B9D4CEA234FF5CA650DD3991258DD790103AACC3109D4C9EF1F`。

- 新增「生活工具 → 学习通作业 · 课程聚合」。
- 使用官方学习通手机号短信登录 `/fanyaloginbycode`（AES-128-CBC 加密验证码）；验证码需在官方学习通 App 获取，本应用不绕过人机验证，也不在网页端自动发码。
- 会话 Cookie 使用独立 Android Keystore AES-256-GCM 加密保存，不进入 JSON/zip 备份；退出学习通即清除。
- 读取真实作业列表：标题、所属课程、状态（已完成/待批阅/未提交）、剩余时间、24 小时内截止高亮；支持全部/未完成/已完成筛选与刷新。
- 统计未完成、24 小时内截止、已完成数量；只读，不自动答题、不提交、不修改学习进度。
- 真实账号已实测登录成功并读取到「形势与政策」「中国近现代史」「计算机引论」等课程作业。
- 34 个 JVM 单测通过，Lint 0 errors，v2/v3 签名通过。

## v2.0.0：更名「江农helper」+ 简约低疲劳视觉重设计

`versionCode 9 / versionName 2.0.0`，包名仍为 `com.qingmiao.jxau`、沿用原发布签名，可直接覆盖升级旧版；旧数据与备份格式保持兼容。APK `11,605,142` 字节，SHA-256 `AEC7421ED7BC5DE95481ACE6423089933B3ED2119F2406970326F08CD8B6CC9F`。

### 新品牌与图标

- 应用名、欢迎页、首页、登录页页脚、关于页、通知文案与文档统一改为 **江农helper**。
- 全新最小化新芽徽记：低饱和松绿圆底、米白叶片、细麦金基线，取代此前的汉堡插画；启动图标为浅灰绿背景 + 同款新芽图形。
- 内部包名、SharedPreferences、Keystore 别名、分享码前缀 `HM1-` 与备份格式标识保留，避免升级时丢失数据。

### 简约、低疲劳设计

- **配色降饱和**：主色由高饱和青绿调整为松绿 `#356B59`，暖白背景 `#F5F7F3`，卡片 `#FCFDFB`，辅助文字为灰绿；深色主题改为低对比墨绿 `#0F1613 / #16201B`。
- **减少装饰与视觉噪声**：欢迎页移除大面积深色渐变、圆形装饰与重阴影，改为暖白留白、扁平卡片与单一主按钮；首页与其他页面头部由三段高饱和渐变改为两段轻微明度过渡。
- **排版减重**：标题字重由 Bold 调整为 SemiBold/Medium，统一字距；正文更多留白和行距，突出标题、时间、地点、金额与状态等关键信息。
- **卡片扁平化**：全局圆角由 22dp 调整为 16dp，取消阴影，改用低对比细描边分层；底部导航与功能图标保持统一线性风格。
- **功能排列精简**：生活页仅保留「待办清单 / 生活工具」，移除生活费预算与账本入口；工具页只保留常用且可用的功能：考试安排、好友课表、U净洗衣与烘干、取件助手、电费记录与低余额提醒、考试倒计时、官方入口。
- **淡彩强调色**：原高饱和五色调整为松绿、陶土橙、麦金、远山蓝、雾粉，主题切换仍可用。

### 验证

- 模拟器实际安装签名 `jiangnong-helper-v2.0.0.apk`，欢迎页、演示首页、生活工具页均正常；确认应用标签 `江农helper`，生活工具页不再出现「生活费账本」「每月生活费预算」。
- 新增截图：[简约欢迎页](docs/screenshots/26-jiangnong-welcome.png) · [新版首页](docs/screenshots/27-jiangnong-home.png) · [新版生活工具](docs/screenshots/28-jiangnong-tools.png)。
- 34 个 JVM 单测通过；Android Lint 0 errors；APK v2/v3 签名通过。

## v1.2.0 更新：校园生活与扩展 A 类本地包

> **v1.7.0 增量：电费双线路 + 隐藏生活费账本**。`versionCode 8 / 1.7.0`，APK `11,605,142` 字节，SHA-256 `C8607F418359C5A4794D1A3CF76C8D4AC8ED3D010EC16D3C9E785C9FADCD0055`。
>
> - 按你的要求生活费账本不再作为功能入口：生活页只保留「待办清单 / 生活工具」，首页不再显示生活费余额，改为校园工具概览；旧账本数据仍留在 schema 中用于备份兼容，不再展示。
> - 确认宿舍存在空调、照明两类电费，目前完美校园端查询受限。新增江农专属 **智慧能源管理平台** `http://jxnd.czrxdzonline.cn/wechat/wx` 只读客户端：手机号查用户与绑定房间 → 查询房间余额、剩余电量、本月用量/电费，可切换房间，按天保存 `source=energy` 的读数并参与低余额阈值高亮与趋势。
> - 电费页提供「江农智慧能源 · 自动查询（推荐）」与「完美校园智能水电（备用线路）」两个只读入口；两者都不含充值或缴费调用。
> - 你的 U净手机号 `181****8769` 在智慧能源平台查询返回 HTTP 204（未登记/未绑定），所以江农能源线路尚未用你本人数据取得真实余额；需要你在该平台绑定的手机号才能完成实测。完美校园 SWAE 的 8099/9004 错误仍未解决。
> - 34 个 JVM 单测、Lint 0 errors、v2/v3 签名通过；本轮未做模拟器人工截图。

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
> - 单测 **34 / 34 通过**（新增今天/明天/未来/过去/非法日期与模板测试）；Lint 0 errors；v2/v3 签名验证通过；aapt 确认 label 江农helper、versionCode 6、versionName 1.5.0。本轮未做真机/模拟器人工界面截图。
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
> - 单元测试 29/29、Lint 0 errors；签名包 v2/v3 验证通过，`aapt` 确认 label 江农helper、versionCode 4、versionName 1.3.0。本轮未启动模拟器做 U净界面人工截图，新增界面为标准 Compose 代码且编译通过。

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

- 五套强调色：**松绿、陶土橙、麦金、远山蓝、雾粉**；与浅色/深色/跟随系统独立组合，主题头部渐变、按钮、选中态同步变化。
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

## v1.1.0 更新：改名江农helper + 生活模块

- **全新品牌**：应用名、启动页、首页、关于页、登录页全部改为「江农helper」；启动图标换成芝士汉堡，保留松绿主色与稻穗金点缀。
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
