# 江农教务接口调研与适配记录

调研日期：2026-12-21。所有探测均为匿名只读请求或无效占位凭据，没有使用任何真实学生账号。

## 1. 两个参考仓库

| 仓库 | 状态 | 结论 |
| --- | --- | --- |
| `2159166257/qingmiao-campus` | GitHub API 与网页均返回 **HTTP 404**；同一账号公开仓库只有 `shadowrocket` | 当前无法读取初版源码，因此本版没有做逐行 diff，而是承接「青苗校园」的命名与方向，从零完成原生 Android 重构 |
| `Alansmaolt/SchedR` | 公开，MIT，Kotlin + Jetpack Compose，约 770 个文件 | 借鉴产品结构：多周课表、非本周淡化、成绩与考试分区、本地优先、备份恢复、卡片化视觉；没有直接搬运其 5 万行级业务代码，因为其中教务适配只覆盖天津工业大学 URP 与梧州职业学院金智，不含江西农业大学 |

SchedR 的 README 明确说明它只适配两所学校，所以对江农最关键的增量是**把教务数据源真正换成 `jwgl.jxau.edu.cn`**，并围绕江农做信息架构与视觉。

## 2. 已实测的公开接口

```http
GET https://jwgl.jxau.edu.cn/SystemService/GetSystemXueqi/
```

匿名请求即返回 JSON，2026-12-21 实际响应摘录：

```json
{
  "Result": true,
  "Data": [{
    "XxName": "江西农业大学",
    "DqXq": "20261",
    "DqXqqc": "2026-2027学年第一学期",
    "DqpkXq": "20262",
    "SkZhou": 17,
    "XhLen": 8
  }],
  "success": false
}
```

注意：该后端同时存在 `Result` 与 `success` 两个字段，且公开接口会出现 `Result=true, success=false`，所以客户端判定成功时取两者的逻辑或，不能只看 `success`。

登录页 `https://jwgl.jxau.edu.cn/user/login` 为学校自建的 ASP.NET 教务管理信息系统（页面标题「江西农业大学教务管理信息系统」）。网页登录使用图形验证码，但系统保留了客户端登录接口：

```http
POST https://jwgl.jxau.edu.cn/User/UserLoginForCline?username=<学号>&password=<密码>
```

使用无效占位凭据探测，返回 `HTTP 200 application/json`：

```json
{"Message":"null","Result":false,"Data":null,"ExtendData":null,"TotalCount":0,"success":false}
```

说明该路由仍存在且不走网页验证码；有效凭据的成功响应与 `Set-Cookie` 需由 `tools/jxau_probe.py` 在本人账号下最终确认。

## 3. 客户端接口与字段映射

以下路由、请求方法和字段名来自公开的江西农业大学教务助手 `sliently/jxau`（2018，MIT 风格公开仓库）的服务端实现，并在本机客户端做了兼容性加固：

| 功能 | 方法与路径 | 主要字段 |
| --- | --- | --- |
| 登录 | `POST /User/UserLoginForCline?username=&password=` | `Result/success`、`Set-Cookie` |
| 学期状态 | `GET /SystemService/GetSystemXueqi/` | `DqXq`、`DqXqqc`、`DqpkXq`、`SkZhou`、`XxName` |
| 个人信息 | `POST /XueJiManage/XueJiManage/GetUserInfo/{cookieName}?Xh=` | `Xh`、`Xm`、`Bjmc`、`Zymc`、`Yxmc` |
| 课表 | `POST /PaikeManage/KebiaoInfo/GetStudentKebiaoByXq/{cookieName}?xq={DqXq}` | `KcMc`、`Skdd`、`SkZhou`、`XingQi`、`Jieci`、`SjdText`、`Rkls`、`Skdx`、`KkDw` |
| 成绩 | `POST /CJManage/GetXsCjByXh/{cookieName}` | `Xq`、`Kcmc`、`Zpcj`、`Pscj`、`Kscj`、`Bkcj`、`Cxcj`、`Xf`、`Kclb`、`Xs` |
| 考试 | `POST /KaoShiAnPaiChaXunManage/GetKaoShiInfo_Student/{cookieName}?xq={DqXq}&start=0&limit=1000` | `Ksbname`、`KsSj`、`Ksdd`、`Jkls`、`Kslb`、`Ksdx`、`Kclb` |

其中 `{cookieName}` 是登录成功后 `Set-Cookie` 的第一段键名（旧助手把 `cookie.split("=")[0]` 填入路径）；请求同时带完整 `Cookie` 头。登录后客户端会自动完成这一流程，无需用户关心。

### 解析兼容

- **周次**：`1-16周`、`第1-8周(单)`、`2-14双周`、`1-4,6,8-10`、单周次 `5` 均能转为周次列表；解析失败时保守回退到 1–20 周。
- **星期**：兼容 `1.星期一`、`3`、`星期三`、`周日/周天`。
- **节次**：兼容 `1-2`、`第3-4节`、四位紧凑写法 `0102`。
- **成绩**：百分制与 `优秀/良好/及格/不及格` 等等级制并存；均分只统计有数值的百分制课程。只有存在学分字段时才显示「加权平均分」，否则显示「平均分」并明确说明。
- **学分与学时**：旧助手的成绩详情把 `Xs` 标注为「学时」，因此客户端优先读取 `Xf/Credit` 作为学分，不把 `Xs` 误作学分。
- **响应双键**：成功既可读 `Result` 也可读 `success`；`Data` 同时兼容数组与 `{rows/list/...}` 包装。
- **接口变更**：若返回 HTML 或字段缺失，会给出可读错误并保留上次缓存；`tools/jxau_probe.py --dump` 可打印真实字段名，便于后续按实际返回补充别名。

## 4. 本机存储与隐私

- 教务请求全部由手机直连 `https://jwgl.jxau.edu.cn`，没有自建中转、统计或广告 SDK。
- 登录后的 Cookie、学号与（用户主动勾选「记住密码」时的）密码，使用 Android Keystore 中不可导出的 AES-256-GCM 密钥加密后保存。
- 课表、成绩、考试安排与设置保存在应用私有 SharedPreferences。
- 导出的 JSON 备份只含业务数据，不含 Cookie、密码或登录会话。
- `android:allowBackup="false"`，云备份与设备迁移规则也排除了 SharedPreferences。

## 5. 验证边界

- 已验证：公开学期接口实时返回、登录路由存在并返回结构化 JSON、单元测试覆盖字段解析/周次/统计/备份、APK 编译与签名。
- 未使用真实学号验证：个人信息、课表、成绩、考试四接口的有效会话响应。原因是工作区没有可用的本人教务凭据；这类验证必须由账号本人在安装后完成。若学校近期改了字段名，应用会保留错误提示且不破坏旧数据。
- 成绩查询可能受「先评教后查成绩」限制，这是教务系统业务规则，不是客户端故障。
- WebVPN 入口仅作为官方外链提供，校外直接访问失败属正常现象。

## 6. 智慧能源电费接口（只读）

- 基地址：`http://jxnd.czrxdzonline.cn/wechat/wx`，仅用于查询宿舍电费，不包含任何缴费调用。
- 实测限制：该遗留微信 H5 接口仅支持 HTTP（HTTPS 证书主机名不匹配），且 `getWechatUserByPass` 只接受 GET query（POST 返回 400）。因此手机号只能作为 GET 查询参数发送，这是上游限制，客户端无法改成 POST 表单。
- 缓解措施：`AndroidManifest` 保持 `usesCleartextTraffic="false"`，`res/xml/network_security_config.xml` 仅对 `jxnd.czrxdzonline.cn` 精确放行明文，其它域名仍禁止；客户端不把手机号写入日志、异常提示或持久化密码；`JxauEnergyApi.userLookupPath` 由单测锁定「手机号只出现在 query、不进入路径、密码保持上游约定的占位值」。
- 接口序列：
  1. `GET /getWechatUserByPass?phone=<11位手机号>&password=x` → 用户 JSON（`id`、`userName`）；
  2. `GET /findUserRoomList?userId=<id>` → 房间数组（`roomId`、`fullName`、`roomName`）；
  3. `GET /wechatData/getLeftValue?roomId=<id>&userId=<id>` → 余额 `userBalance`、剩余电量 `remainEletricCapacity`、`roomName`、`payEnable`；
  4. `GET /wechatData/getMonthValue?roomId=<id>&userId=<id>&costType=<0..3>` → `costObj[0]` 的 `consumeTotal`、`costTotal`、`costTime`（失败不影响余额展示）。
- 余额提醒：最近一次电费记录 `balance <= lowBalanceThreshold`（默认 10.0）时，首页今日面板与本地通知会生成低余额提醒；阈值可在生活设置中调整，设为 0 关闭。
- 验证边界：接口字段来自公开探测与历史记录，未使用真实账号在设备上完成绑定与余额查询；如上游变更字段，会给出「平台未返回用户 ID」「平台未返回余额」等可读错误。

## 7. 参考来源

- 江西农业大学教务管理信息系统：<https://jwgl.jxau.edu.cn/>
- 江西农业大学教务处：<https://jwc.jxau.edu.cn/>
- `Alansmaolt/SchedR`：<https://github.com/Alansmaolt/SchedR>
- `sliently/jxau` 江西农业大学教务助手小程序：<https://github.com/sliently/jxau>
