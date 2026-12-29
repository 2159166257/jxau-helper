# 江农教务接口调研与适配记录

调研日期：2026-12-21（v2.20.0 增补体育部栏目实测 2026-12-28）。所有探测均为匿名只读请求或无效占位凭据，没有使用任何真实学生账号。

## v2.23.0 云缴费空调项目 `payProId=6946` 与 `smallProgramPayPro` 实测（2026-12-29）

- 网关：`POST https://cloudpaygateway.17wanxiao.com/paygateway/smallpaygateway/trade`，请求体 JSON `{"method":"...","bizcontent":"<json 字符串>","timestamp":"yy-MM-dd HH:mm:ss","sourceId":2}`（`CloudLightingApi` 既有实现格式），无需学号密码或登录态；客户端配 `AlidnsDohDns` 防校园网 DNS 异常。
- `method = smallProgramPayPro`，`bizcontent = {"schoolcode":"284","channelno":"30"}` 实测返回江农 4 个公开缴费项目（`returncode = SUCCESS`）：
  - `id=6863`：二改居民水电缴费
  - `id=6946`：**学生空调用电缴费**（`amtflag="0"` 自定义金额）
  - `id=6990`：学生照明用电缴费
  - `id=7259`：一改居民水电缴费
- 空调房间树与余额沿用 `CloudLightingApi` 的 `samllProgramGetRoom`（`optype=1/2/3/4` 分别拉校区/楼栋/楼层/房间，`schoolno="284"`、`payproid="6946"`、`businesstype="2"`）与 `samllProgramGetRoomState`（`payproid`/`schoolcode`/`roomverify`/`businesstype`），响应 `businessData.quantity` 为剩余电量（kWh）。照明 `6990` 与空调 `6946` 因此共用同一 `CloudLightingApi`（客户端限速 ≥2.5s + 繁忙退避重试），但必须在 `LifeSettings`、缓存命名空间（`jxau_cloud_aircon` vs `jxau_cloud_lighting`）和 `ElectricityReading.source`（`"cloud_aircon"` vs `"lighting"`）上彻底隔离，避免两块独立电表读数互相混算。
- SWAE 学号通道复核：`xqh5.17wanxiao.com/smartWaterAndElectricityService` 未登录环境下 `AloneEntrance`/`SWAEEncryptServlet` 对非会话请求返回 `{"code_":55,"message_":"无效的参数"}` 或加密包装但业务参数受限；且官方 H5 JS 中「空调开/关」只出现在旧版调试 mock，真实 `getstuindexpage` 需要完美校园 App 内登录态/绑定关系，因此 v2.23.0 主通道采用免登录云缴费 `6946`，SWAE 仅作未绑定时的旧版兜底。

## 0. v2.20.0 新增公开栏目调研（2026-12-28 实测）

| 来源 | URL | 实测结果与解析要点 |
| --- | --- | --- |
| 体育部官网（江农体测与体育教学通知主发布站） | `https://junti.jxau.edu.cn/` | HTTP 200，UTF-8（服务端 `text/html;charset=UTF-8`），免登录可直接访问。栏目页（体育通知、体测通知与政策 `https://junti.jxau.edu.cn/tcgz/tcgz1.htm` 等）列表项使用维普 CMS `<li id="line_u10_0"><span>2026-12-20</span><a href="../info/1441/xxxx.htm" title="...">` 结构，`../info/...` 相对路径按 RFC 3986 解析为 `https://junti.jxau.edu.cn/info/1441/xxxx.htm`（实测旧通知 `../info/1441/4759.htm`「体质测试免测申请表」正常返回）。正文与附件复用 `JwcNoticeApi.fetchDetail`。 |
| 教务处列表链接兼容（v2.19.0 实测修正延续） | `https://jwc.jxau.edu.cn/tzgg.htm`、`https://jwc.jxau.edu.cn/tzgg/26.htm` | 首页分页 `tzgg/26.htm` 对应 `../content.jsp?urltype=news.NewsContentUrl&wbtreeid=1121&wbnewsid=14231`，内嵌列表 `list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1111` 对应 `content.jsp?...`，均已纳入解析与测试夹具。 |
| 图书馆借阅与体育部账号 | — | 「我的借阅」不做模拟登录抓取或验证码绕过，由用户复制官方「我的借阅」文本一键智能识别导入，数据仅存本机 `SharedPreferences`（不上传）；续借跳转图书馆官方统一认证入口。学分审计仅离线基于本地成绩与自定义培养模板估算，明确提示以学院正式培养方案为准。 |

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

## 7. 图书馆汇文 OPAC 公开接口（v2.8.0 新增，已实测）

学校图书馆「我的图书馆 / 统一检索」前端为汇文 libsp（`https://mfindjxau.libsp.cn`，桌面端 `https://findjxau.libsp.cn`），检索与馆藏位置接口**无需登录**，返回 JSON。

公共请求头（缺一不可，否则后端按默认分馆返回或拒绝）：
- `groupCode: 200446`（江农馆代码）
- `mappingPath: ""`
- `Origin: https://mfindjxau.libsp.cn`、`Referer: https://mfindjxau.libsp.cn/`、`Content-Type: application/json;charset=UTF-8`（POST）

接口序列：
1. `POST /find/unify/search`
   - 请求体：`{"searchField":"keyWord|title|author|callNo","searchFieldContent":"<关键词>","page":1,"rows":20,"platform":0,"docCode":[null],"sortField":"relevance","sortClause":"desc"}`。
   - 响应：`data.numFound`（总条数）、`data.searchResult[]`，常用字段：`recordId`、`title`、`author`、`publisher`、`publishYear`、`isbn`、`callNo`（数组）/ `callNoOne`、`physicalCount`（纸本复本数）、`onShelfCountI`（在架册数）、`adstract`（摘要，注意拼写就是 `adstract`）、`docName`。标题/作者/摘要可能含 `<b>`、`<em>` 高亮标签与 `&nbsp;`，客户端已清洗。
2. `POST /find/physical/groupitems`
   - 请求体：`{"recordId":"<recordId>","page":1,"rows":200,"isUnify":true}`。
   - 响应：`data.totalCount`、`data.list[]`，字段：`itemId`、`callNo`、`locationName`（固定馆藏地）、`curLocationName`（当前实际所在馆藏地，可能为临时书库/密集书库，展示时优先于 `locationName`）、`processType`（如 `"在架"`、`"借出-应还日期:2027-02-16"`）、`processTypeCode`（`411`=在架可借，`412`=借出）、`itemPolicyName`。
   - 边界实测：没有纸本复本的书目（`physicalCount=0`，例如部分电子/随书资源）该接口返回 `{"success":false,"errCode":9999,"message":"系统访问中断，请稍后再试！","data":null}`，客户端将其按「暂无纸本馆藏位置」空列表处理而非报错；`search` 接口遇到 `success=false` 则抛出可读 `message`。
3. `GET /find/searchResultDetail/getDetail?recordId=<recordId>&isUnify=true`
   - 响应：`data.baseMarcInfoDto`（`title`、`author`/`cleanAuthor`、`publisher`、`publishYear`、`isbn`、`pubPlace` 等，空值为字符串 `"None"` 或 JSON null，客户端已过滤）与 `data.bean2List[]`（`{key, description, fieldVal}`，如 `cnb04` 出版发行项、`cnb17` 载体形态项、`cnb29` 主题词），客户端提取后拼入详情页并去除 HTML 标签。

个人借阅与登录（v2.8.0 仅外链，不在 App 内保存凭据）：
- 馆配配置 `/find/findConfig/getFindConfig` 实测 `normalLogin=1`、`passportLogin=0`、`unifieAuthen=1`，推荐统一身份认证入口：`https://unified-auth.chaoxing.com/login_auth/jxau/init?refer=https://findjxau.libsp.cn/find/sso/login/jxau/0?pageType=0%26navigation=1`。
- 读者借阅查询需先经 SSO 建立会话后调读者服务接口；为避免在第三方客户端保存图书馆密码/会话，本版「我的借阅」仅提供官方认证跳转与操作指引。

## 8. 教务接口真实返回字段修正（v2.8.0）

用真实账号返回的 `timetable.json` / `exams.json` 样本核对后修正：
- 课表教师字段 `Rkls` 带工号前缀（`4676.何钢`）且多教师可能无分隔粘连（`6615.张栩宁6229.祝超超`），`JxauApi.cleanTeacherNames` 以工号边界切分并去重；周次 `SkZhou` 形如 `"5,7-13"`（`5,7-13` 不含第 6 周），由 `parseWeeks` 精确展开。
- 考试字段：`Kcmc` 为干净课程名，`Ksbname` 为教学班名（含 `5106班` 后缀）；`KsSj` 形如 `"2027-1-5第19周星期二上午9：00-11：00"`（全角冒号，晚间写作 `晚上7：00-9：00`），未排考时 `KsSj=null`、`Ksday="未定"`、`Kszhou="未定"`、`Ksdd=null`。`formatExamTime` 规范全角冒号并按上午/下午/晚上换算 24 小时制；`DateUtils.examStartDateTime` / `examEndDateTime` 要求同时存在日期与有效时间区间，缺失时返回 `null`，UI 归入「时间待定」。

## 10. v2.24.0 新增数据源与本地模块

- **学生资助通知（公开网页，无需登录）**：`CampusNoticeSources` 抓取 `https://zizhu.jxau.edu.cn/` 四个栏目列表页——`jqtz.htm`（资助通知）、`gsgg.htm`（公示公告）、`gzdt.htm`（工作动态）、`zzzc.htm`（资助政策），解析列表链接与标题，正文按需抓取并去除 HTML 标签；后台 WorkManager 每 3 小时检查一次，默认只对新增通知发提醒。
- **考证/考试日历**：`ExamCalendarEngine` 合并 `SchoolCalendar.EVENTS` 中的考试周区间、用户自定义考试（`ExamCalendarStore`，SharedPreferences `exam_calendar_v224`）与 `annualReferenceEvents` 生成的国家级考试参考窗口（教资、四六级、NCRE、考研；均为参考日期，页面与通知明确标注以官方公告为准）。
- **本地 GPS 乐跑**：`RunTracker.kt` 仅使用系统定位回调，不经任何网络接口上传轨迹；`RunStats` 的 Haversine 距离、漂移过滤（精度 >65m、抖动 <1.5m、速度 >12m/s 拦截）、分段与热量估算均为本地纯函数。
- **校园卡消费账本**：`CardLedgerParser` 纯本地解析用户粘贴的账单文本，金额正则支持 `+/-` 前缀与 `元/¥/RMB` 可选后缀；数据保存在本机 SharedPreferences（`card_ledger_v224`），不调用任何银行或支付接口。
- **校园黄页**：`CampusGuide` 内置离线条目，不依赖线上接口；关键词搜索按空格分词对标题、分类、摘要、关键词、地点字段计分过滤。

## 9. 参考来源

- 江西农业大学教务管理信息系统：<https://jwgl.jxau.edu.cn/>
- 江西农业大学教务处：<https://jwc.jxau.edu.cn/>
- `Alansmaolt/SchedR`：<https://github.com/Alansmaolt/SchedR>
- `sliently/jxau` 江西农业大学教务助手小程序：<https://github.com/sliently/jxau>
