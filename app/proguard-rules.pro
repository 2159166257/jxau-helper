-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# WorkManager 通过反射按类名实例化 Worker，必须保留无参/标准构造函数。
-keep class com.qingmiao.jxau.data.DailyBackupWorker { <init>(...); }
-keep class com.qingmiao.jxau.data.SyncWorker { <init>(...); }
-keep class com.qingmiao.jxau.data.WidgetUpdateWorker { <init>(...); }

# Glance 小组件、接收器与无障碍服务由系统或框架按类名加载。
-keep class com.qingmiao.jxau.data.TodayWidget { *; }
-keep class com.qingmiao.jxau.data.TodayWidgetReceiver { *; }
-keep class com.qingmiao.jxau.data.HuishuiAccessibilityService { *; }
-keep class com.qingmiao.jxau.data.JxauApplication { *; }

# 保留行号，便于线上崩溃回溯到混淆映射（mapping.txt 随 Release 构建产出）。
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
