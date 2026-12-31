# 发布与签名流程

本文说明江农helper 的版本发布步骤。仓库只保存源码，APK 与 `.idsig` 一律通过 GitHub Releases 分发，不再提交到 `release/` 目录。

## 1. 版本号

在 `app/build.gradle.kts` 中同时递增：

- `versionCode`：整数，每次发布必须比上一版大；
- `versionName`：语义化版本号，例如 `2.6.0`；
- 更新 README 顶部版本说明与校验值、`CHANGELOG.md` 与 `docs/RELEASE.md` 的版本记录。

当前最新版为 v2.30.0（`versionCode 40 / versionName 2.30.0`；上一版 v2.29.0 为 `versionCode 39`）。v2.30.0 发布包 `jiangnong-helper-v2.30.0.apk`（大小与 SHA-256 以 GitHub Releases 的 `.sha256` 资产及 release 正文为准），同时随 Release 上传静态更新清单 `update.json`（App 优先拉取，避免 GitHub API 限流），沿用发布证书校验通过（APK Signature Scheme v2 + v3）。如需 App 内无需用户配置即可一键直发反馈邮件，可在仓库 Settings → Secrets and variables → Actions 添加 `WEB3FORMS_ACCESS_KEY`（在 https://web3forms.com/ 用收件邮箱 2159166257@qq.com 免费获取的 Access Key），CI 构建时会自动注入 `BuildConfig.WEB3FORMS_ACCESS_KEY`；未配置时用户仍可使用反馈页本地填写密钥或四种 100% 免配置发送方式。

## 2. 签名证书

发布 APK 必须使用与旧版本相同的证书，否则已安装用户无法覆盖升级。

- 证书主题：`CN=Qingmiao Campus JXAU, OU=Student Project, O=Qingmiao, L=Nanchang, ST=Jiangxi, C=CN`（开发阶段 RSA-2048 自签名证书，有效期 10,000 天）；
- 证书 SHA-256：`AA:71:DD:EE:B1:26:3E:87:86:34:52:03:0F:E0:F3:A4:A3:B5:F8:76:7A:B2:C5:E2:AC:B5:17:22:6F:41:A1:CE`；
- 密钥库（PKCS12）：`qingmiao-dev-release.jks`，别名 `qingmiao`，**不进入仓库**；由发布者离线保管，并建议尽快迁移到长期发布密钥/硬件密钥库；
- 口令只保存在发布者本地，不写入仓库、脚本或 CI 日志。

## 3. 本地构建与签名

环境：JDK 17、Android SDK Platform 36、Build-Tools 36.0.0。

```powershell
# 1) 单测、Lint 与构建（未签名 Release 产物）
.\gradlew.bat --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease

# 2) 对齐
$bt = "$env:ANDROID_HOME\build-tools\36.0.0"
& "$bt\zipalign.exe" -p -f 4 `
  app\build\outputs\apk\release\app-release-unsigned.apk `
  dist\jiangnong-helper-v2.7.0-aligned.apk

# 3) 签名（口令用环境变量或交互输入，不要写进命令历史）
& "$bt\apksigner.bat" sign `
  --ks release-signing\qingmiao-dev-release.jks `
  --ks-key-alias qingmiao `
  --v2-signing-enabled true --v3-signing-enabled true `
  --out dist\jiangnong-helper-v2.7.0.apk `
  dist\jiangnong-helper-v2.7.0-aligned.apk

# 4) 校验
& "$bt\apksigner.bat" verify --verbose --print-certs dist\jiangnong-helper-v2.7.0.apk
& "$bt\aapt.exe" dump badging dist\jiangnong-helper-v2.7.0.apk | Select-String '^package:'
Get-FileHash dist\jiangnong-helper-v2.7.0.apk -Algorithm SHA256
```

签名顺序必须是先 `zipalign` 再 `apksigner`；签名后不要再次对齐或修改 APK。

## 4. 发布到 GitHub Releases

1. 确认 `apksigner verify` 显示 v2/v3 通过，且证书 SHA-256 与上文一致。
2. 推送 `main` 后，以 `v2.7.0` 格式创建并推送 tag（或在 GitHub Releases 网页基于该 tag 创建 Release）。
3. 若仓库已配置下节所述 4 个签名 Secrets，`Release APK` 工作流会在 `v*` tag 推送时自动完成构建、签名、证书指纹断言、Release 创建与 APK / `.sha256` 上传；也可本地手动创建 Release，标题 `江农helper v2.7.0`。
4. 确认 Release 资产包含 `jiangnong-helper-v2.7.0.apk` 与 `jiangnong-helper-v2.7.0.apk.sha256`。
5. 应用内「检查更新」默认读取 `https://api.github.com/repos/2159166257/jxau-helper/releases/latest`，解析 `tag_name`、`body`、`assets[].digest`（`sha256:` 前缀）；发布时确保至少有一个 `.apk` 资产带有 `digest` 字段（GitHub 会自动生成）。清单缺少合法 SHA-256 时客户端会拒绝下载。

## 5. 自动化

- `.github/workflows/android.yml`：每次 push/PR 运行 `testDebugUnitTest lintDebug assembleDebug assembleRelease`，上传 Debug APK 与未签名 Release APK 作为 CI 产物。
- `.github/workflows/release.yml`：推送 `v*` tag 或手动触发；仅当仓库 Secrets 配置齐全时签名并发布 GitHub Release。需要配置：

| Secret | 说明 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | 发布密钥库文件的 Base64（单行） |
| `ANDROID_KEYSTORE_PASSWORD` | 密钥库口令 |
| `ANDROID_KEY_ALIAS` | 密钥别名，例如 `qingmiao` |
| `ANDROID_KEY_PASSWORD` | 密钥口令 |

未配置 Secrets 时工作流只跑单测/Lint/构建并给出提示，不会失败。

## 6. v2.6.0 与 v2.7.0 发布校验值

**v2.6.0**
- 文件名：`jiangnong-helper-v2.6.0.apk`
- 大小：`13,644,406` 字节
- SHA-256：`54388433AD4692215ED4117E61653E85B8B1141CC282436076A65EF42CF092C1`
- versionCode：`16`；versionName：`2.6.0`；包名：`com.qingmiao.jxau`
- minSdk：`26`；targetSdk：`35`

**v2.7.0**
- 文件名：`jiangnong-helper-v2.7.0.apk`
- 大小：以对应 Release 正文与 `.sha256` 附件为准（本机参考构建约 2.6 MB）
- SHA-256：以对应 Release 的 `jiangnong-helper-v2.7.0.apk.sha256` 附件为准（应用内更新会强校验该摘要）
- versionCode：`17`；versionName：`2.7.0`；包名：`com.qingmiao.jxau`
- minSdk：`26`；targetSdk：`36`；Release 开启 R8 + 资源压缩

## 7. v2.8.0 发布说明

**v2.8.0**
- 文件名：`jiangnong-helper-v2.8.0.apk`（及同名 `.sha256`）
- SHA-256：以 Release 的 `.sha256` 附件与 GitHub 资产 `digest` 为准（应用内更新强校验）
- versionCode：`18`；versionName：`2.8.0`；包名：`com.qingmiao.jxau`
- minSdk：`26`；targetSdk：`36`；Release 开启 R8 + 资源压缩；证书指纹必须与 `AA71DDEE…41A1CE` 一致
