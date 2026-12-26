package com.qingmiao.jxau.data

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.qingmiao.jxau.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 桌面小组件：今日课表（最多 3 节）+ 下一节课 + 到期待办数量，点击打开首页。 */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            val state = LocalStore(context).load()
            if (state == null) {
                WidgetSnapshot("江农helper", "", emptyList(), "打开应用登录教务后显示今日课表")
            } else {
                buildWidgetSnapshot(state)
            }
        }
        provideContent { WidgetBody(context, snapshot) }
    }
}

@Composable
private fun WidgetBody(context: Context, snapshot: WidgetSnapshot) {
    val bg = ColorProvider(day = Color(0xFFF7F6F1), night = Color(0xFF1B1D1A))
    val fg = ColorProvider(day = Color(0xFF1F2A24), night = Color(0xFFE6E8E3))
    val accent = ColorProvider(day = Color(0xFF2F6B4F), night = Color(0xFF8CC9A8))
    val openHome = actionStartActivity(
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationCenter.EXTRA_ROUTE, "home")
        },
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().background(bg).padding(14.dp).clickable(openHome),
    ) {
        Text(
            "江农helper · ${snapshot.weekLabel}",
            style = TextStyle(color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            "${snapshot.dateLabel} · 今日课表",
            style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(6.dp))
        if (snapshot.lines.isEmpty()) {
            Text("今天没有课", style = TextStyle(color = fg, fontSize = 13.sp), maxLines = 1)
        } else {
            snapshot.lines.forEach { line ->
                Text(line, style = TextStyle(color = fg, fontSize = 13.sp), maxLines = 1)
                Spacer(GlanceModifier.height(2.dp))
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(snapshot.footer, style = TextStyle(color = fg, fontSize = 11.sp), maxLines = 1)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
