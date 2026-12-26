# 第三方组件与参考项目说明（江农helper · 原青苗校园）

江农helper（江农定制版，原青苗校园）的应用业务代码为本项目原创，采用 Kotlin + Jetpack Compose 编写。下列组件/参考在构建或设计阶段使用：

## 运行时依赖

| 组件 | 用途 | 许可 |
| --- | --- | --- |
| AndroidX Core / Activity / Lifecycle | Android 基础能力、ViewModel、生命周期 | Apache-2.0 |
| Jetpack Compose（UI、Foundation、Material 3、Material Icons Extended） | 原生声明式界面 | Apache-2.0 |
| OkHttp 4.12.0 | 直连学校教务的 HTTPS 客户端 | Apache-2.0 |
| Kotlin Coroutines | 异步网络与状态更新 | Apache-2.0 |
| ZXing core 3.5.3（`app/libs/zxing-core-3.5.3.jar`，纯 Java 无 Android 组件） | 本地离线生成取件码 Code128 条码与校园链接二维码 | Apache-2.0 |

## 构建工具

| 组件 | 用途 | 许可 |
| --- | --- | --- |
| Gradle Wrapper 脚本与 wrapper jar | 可复现构建入口；脚本取自 Gradle 发行版 / SchedR 仓库的通用 Wrapper | Apache-2.0 |
| Android Gradle Plugin 8.7.3、Kotlin 2.0.21 | Android 与 Kotlin 编译 | Apache-2.0 |

## 产品与协议参考

- **SchedR**（Alansmaolt，MIT）：参考其校园助手的信息架构、多周课表、成绩/考试专区、本地优先与备份思路。未复制其学校适配、U净、快递、学习通等业务源码。
- **江西农业大学教务助手小程序 `sliently/jxau`**：作为旧版客户端路由与字段名的公开依据；本项目重新实现了网络层、解析器、加密存储与完整原生界面。
- **江西农业大学教务管理信息系统**：课表、成绩、学期状态等数据的官方来源；本项目与学校无隶属关系，非官方应用。
- **U净协议公开参考**：`baijuqi/ujing-mini`、`rz126/ujing-lite`、`DUT-Ujing` 等开源客户端与文档；用于核对凤凰平台网关请求头、HMAC-SHA256 验证码签名、取消订单与门店查询参数。下单支付仍跳转 U净 官方入口完成。
- **教务协议公开参考**：`Sunse666/jxautools`（URL 路径内会话 UUID 与 Cookie 双重要求）、`wuzxax/HeXu-JXAU`（空教室查询免会话 UUID 实测结论）。

## 演示数据

应用内的演示课程、姓名、成绩、考试地点均为虚构示例，仅用于无账号时体验界面与离线功能，不代表任何真实师生的信息。
