# 青苗课表

面向江西农业大学学生的独立、非官方课表与待办工具。第一版不登录教务系统，不使用学校校徽，课程和待办只保存在当前设备。

## 第一版功能

- 首次设置学期开始日期，可选载入示例课程；
- 今日课程、下一节课、学期周次；
- 周课表、课程新增/编辑/删除、1–40 周设置；
- ICS 日历导入，支持单次课程、每周重复、`COUNT`、`UNTIL` 和 `INTERVAL`；
- 作业待办、截止日期、完成状态和删除撤销；
- 学校官网、教务处、教务系统、图书馆、融合门户和就业入口；
- 浅色、深色、跟随系统主题；
- SharedPreferences 本地持久化，无账号和自建服务器。

## 试用

安装构建生成的 `qingmiao_campus-0.1.0.apk`。首次使用选择本学期第一周，然后添加课程或导入 ICS 文件。`example/sample_schedule.ics` 是用于验证导入功能的示例，导入前把第一周设置为 2026-09-07。

## 构建

需要 Flutter 3.50.3、JDK 17、Android SDK 36。

```bash
flutter pub get
flutter test
flutter analyze
flutter build apk --release
```

Android 8.0 及以上。本次试验包使用调试密钥签名，可多设备安装但不要用于正式商店分发；正式发布前需生成独立的发布签名。

## 当前边界

- 不自动同步教务、成绩、考试、空教室、校园卡或电费；
- ICS 暂不处理 `EXDATE`、复杂时区规则和跨天课程；
- 暂无系统通知、桌面组件、云端备份和 iOS 安装包；
- 周课表按课程实际起止时间分行，可同时显示同一天同一时间的多门课程。

## 设计参考

页面结构与课表体验参考 [adnogpu/newclass](https://github.com/adnogpu/newclass)，原项目使用 MIT 许可证。本项目重新实现界面与数据层，未包含原学校接口、校名标识或验证码组件。

## 许可证

本项目采用 MIT 许可证，详见 `LICENSE`。`third_party/newclass-LICENSE.txt` 保留参考项目的版权与许可声明。
