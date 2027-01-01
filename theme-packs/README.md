# 江农helper 二次元主题包仓库（Theme Packs v1）

自 **v2.31.0** 起，「江农helper」支持独立于 APK 的可插拔 **Galgame / 二次元主题包**：不用更新安装包，就能在 App 内一键下载、导入和切换整套角色主题（配色 + 壁纸 + 看板娘贴纸 + 底部 Dock 图标 + 角色专属台词）。

## 目录与下载源

- **在线商店清单（App 自动拉取，多源回退）**
  1. jsDelivr CDN：`https://cdn.jsdelivr.net/gh/2159166257/jxau-helper@main/theme-packs/index.json`
  2. GitHub Release 资产：`https://github.com/2159166257/jxau-helper/releases/download/theme-packs-v1/index.json`
  3. GitHub Raw：`https://raw.githubusercontent.com/2159166257/jxau-helper/main/theme-packs/index.json`
- **主题包 zip 文件**：托管在 GitHub Release [`theme-packs-v1`](https://github.com/2159166257/jxau-helper/releases/tag/theme-packs-v1) 的资产列表中（不把约 40 MB 的二进制 zip 塞进 Git 仓库，保持主仓库轻量）。
- App 内支持自定义清单 URL、ETag / 304 增量缓存与离线查看已缓存清单。

## 首发主题包（7 套）

| ID | 作品 | 角色 | 包内容 |
| --- | --- | --- | --- |
| `murasame` | 千恋万花 | 丛雨 | 4 套配色 · 12 张壁纸（含模糊底图）· 20 枚立绘/贴纸 · Dock · 台词 |
| `nene` | 魔女的夜宴 | 绫地宁宁 | 4 套配色 · 12 张壁纸 · 20 枚贴纸 · Dock · 台词 |
| `yoshino` | 千恋万花 | 朝武芳乃 | 4 套配色 · 12 张壁纸 · 20 枚贴纸 · Dock · 台词 |
| `mako` | 千恋万花 | 常陆茉子 | 4 套配色 · 10 张壁纸 · 20 枚贴纸 · Dock · 台词 |
| `asumi` | 灵感满溢的甜蜜创想 | 锦亚澄 | 4 套配色 · 9 张壁纸 · 18 枚贴纸 · Dock · 台词 |
| `hiyori` | 灵感满溢的甜蜜创想 | 和泉妃爱 | 4 套配色 · 12 张壁纸 · 19 枚贴纸 · Dock · 台词 |
| `kano` | 灵感满溢的甜蜜创想 | 常磐华乃 | 4 套配色 · 10 张竖屏海报壁纸（含模糊底图）· 15 枚立绘/卡片贴纸 · Dock · 台词 |

每个主题包体积约 **5–6.5 MB**，下载时 App 会严格校验 `index.json` 中声明的 `size` 与 **SHA-256**，不一致立即丢弃并报错。

## 如何在 App 中使用

1. **在线安装（推荐）**：打开 `我的 → 二次元主题工坊 → 二次元主题包工坊`（或顶栏壁纸快捷面板入口），在「商店」标签页挑选角色，点击 **下载并安装 → 一键应用**。
2. **手动本地导入**：如果 GitHub Release 下载较慢，可在浏览器/网盘下载上面对应的 `jxau-theme-<id>-v1.zip`（无需解压！），在主题包中心点击 **本地导入 zip**，用系统文件选择器选中该 zip 即可安装。第三方制作的 zip 也走同一入口导入。
3. **单独搭配**：安装后不一定要整套替换——在工坊的「主题配色」「背景壁纸」「按键贴纸/看板娘」列表或顶部壁纸快捷面板里，都可以单独选用主题包里的某套配色、某张壁纸或某枚贴纸。

## 包结构（给主题包作者）

主题包是一个标准 zip（根目录直接包含 `pack.json`，也可有一层同名包裹目录，安装器均兼容），大小与文件要求：

```
pack.json           # 必填，UTF-8 JSON，schema=1
bg/bg01.jpg         # 壁纸（jpg/png/webp），可配 blurFile 模糊底图
bg/blur_bg01.jpg
st/s01.webp         # 贴纸/立绘（透明 webp 或 png）
preview.jpg         # 可选：商店封面预览图
```

`pack.json` 关键字段：

- `schema`: `1`
- `id`: 小写字母/数字/`_`/`-`，长度 2–40，正则 `^[a-z0-9][a-z0-9_-]{1,39}$`
- `name`: 主题名称（≤40 字）；`badgeLabel` / `bannerTitle` / `work` / `tagline` / `description` / `author` / `seriesKey`
- `version`: 整数版本号（用于升级提示）
- `minAppVersionCode`: 最低 App `versionCode`（v2.31.0 为 `41`，若只使用基础字段建议保持 `1` 以兼容）
- `defaultPalette` / `defaultBackground` / `defaultMascot` / `defaultButtonIcon`: 本包内局部 key（如 `p1`、`bg01`、`s01`），安装注册时 App 自动加 `tp_<id>_` 前缀
- `palettes`: 1–12 套配色（`key/label/primary/container/darkPrimary/darkContainer/swatch/swatch2` 等 ARGB 整数色值）
- `backgrounds`: 1–40 张壁纸（`key/label/file/blurFile`）
- `stickers`: 1–60 枚贴纸（`key/label/file/circleOk/group`；`file` 扩展名限 `webp` 或 `png`）
- `dock`: 底部导航贴纸局部 key 列表；`quips`: 看板娘台词列表（≤20 条，每条 ≤120 字）

安全约束（`ThemePackStore` 强制）：

- 所有 zip 内路径禁止 `../`、盘符与绝对路径（Zip Slip 防护），拒绝非图片与 `pack.json` 以外的可执行内容；
- 单文件与整包解压后体积均有上限，清单文件限制 2 MB；
- 图片与远程 URL 校验走 HTTPS。

## 素材版权与来源说明

首发 7 套主题包内的插画与立绘来自 **Safebooru 公开同人图集**，筛选时排除 R18（仅保留 safe 分级）、单人、高分辨率图片，并在每个包的 `pack.json` 中保留 `sourceId` 等来源溯源字段（可在包详情或解压后的 JSON 中查看）。

- 角色与作品名称（《千恋万花》《魔女的夜宴》《灵感满溢的甜蜜创想》）之权利归各原作版权方（Yuzusoft / Marmalade 等）所有；同人插画著作权归对应画师所有。
- 本主题包**仅作为「江农helper」App 内个人桌面/主题装饰用途免费分发，不用于任何商业售卖**。若原作者或版权方希望下架某张素材，请通过 Issue 或邮件 `2159166257@qq.com` 联系，我们会及时处理。
