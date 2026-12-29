package com.qingmiao.jxau.data

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.qingmiao.jxau.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 自适应尺寸桌面小组件：
 *  - 紧凑（< 2x2 或高度 < 140dp）：下一节课大字 + 当前节次 + 待办提示；
 *  - 标准（默认 3x2）：今日完整课表（最多 5 条）+ 底部摘要；
 *  - 宽版（宽度 >= 300dp）：左列今日课表 + 右列明日预告与待办。
 */
class TodayWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            val state = LocalStore(context).load()
            if (state == null) {
                WidgetSnapshot("江农helper", "", emptyList(), "打开应用登录教务后显示今日课表", lifeSummary = "电量与快递暂无快照")
            } else {
                val hs = HolidayAdjustStore(context)
                buildWidgetSnapshot(
                    state,
                    holidayRules = if (hs.enabled) hs.rules() else emptyMap(),
                    weekOverrides = hs.weekOverrides(),
                    skipOfficialBreaks = hs.enabled && hs.skipOfficialBreaks,
                )
            }
        }
        provideContent { WidgetBody(context, snapshot, LocalSize.current) }
    }
}

@Composable
private fun WidgetBody(context: Context, snapshot: WidgetSnapshot, size: DpSize) {
    val bg = ColorProvider(day = Color(0xFFF9FAFC), night = Color(0xFF121521))
    val card = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1B2030))
    val fg = ColorProvider(day = Color(0xFF0B0F19), night = Color(0xFFEEF0F6))
    val sub = ColorProvider(day = Color(0xFF646B7A), night = Color(0xFF9BA3B2))
    val accent = ColorProvider(day = Color(0xFF4F46E5), night = Color(0xFFA5B4FC))
    val openHome = actionStartActivity(
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationCenter.EXTRA_ROUTE, "home")
        },
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().background(bg).padding(12.dp).clickable(openHome),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
            Text("江农helper · ${snapshot.weekLabel}", style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Spacer(GlanceModifier.width(8.dp))
            Text(snapshot.dateLabel, style = TextStyle(color = sub, fontSize = 11.sp), maxLines = 1)
        }
        Spacer(GlanceModifier.height(6.dp))

        when {
            size.width >= 290.dp -> {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(snapshot.todayEmptyHint.takeIf { snapshot.todayLines.isEmpty() } ?: "今日课程", style = TextStyle(color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        Spacer(GlanceModifier.height(4.dp))
                        snapshot.todayLines.take(4).forEach { line ->
                            Text(line, style = TextStyle(color = fg, fontSize = 11.sp), maxLines = 1)
                            Spacer(GlanceModifier.height(2.dp))
                        }
                    }
                    Spacer(GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text("明日 · ${snapshot.tomorrowLabel}", style = TextStyle(color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        Spacer(GlanceModifier.height(4.dp))
                        if (snapshot.tomorrowLines.isEmpty()) {
                            Text("明天没有课", style = TextStyle(color = sub, fontSize = 11.sp), maxLines = 1)
                        } else {
                            snapshot.tomorrowLines.forEach { line ->
                                Text(line, style = TextStyle(color = fg, fontSize = 11.sp), maxLines = 1)
                                Spacer(GlanceModifier.height(2.dp))
                            }
                        }
                        Spacer(GlanceModifier.height(4.dp))
                        Text(snapshot.todoSummary, style = TextStyle(color = sub, fontSize = 10.sp), maxLines = 1)
                        Text(snapshot.lifeSummary, style = TextStyle(color = accent, fontSize = 10.sp), maxLines = 1)
                        if (snapshot.focusText.isNotBlank()) Text(snapshot.focusText, style = TextStyle(color = fg, fontSize = 10.sp), maxLines = 1)
                        if (snapshot.progressText.isNotBlank()) Text(snapshot.progressText, style = TextStyle(color = sub, fontSize = 9.sp), maxLines = 1)
                    }
                }
            }
            size.height < 135.dp -> {
                Text(snapshot.focusText.ifBlank { snapshot.footer }, style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                Spacer(GlanceModifier.height(4.dp))
                val first = snapshot.lines.firstOrNull()
                if (first != null) Text(first, style = TextStyle(color = sub, fontSize = 11.sp), maxLines = 1)
                Text(listOf(snapshot.todoSummary, snapshot.lifeSummary, snapshot.progressText).filter { it.isNotBlank() }.joinToString(" · "), style = TextStyle(color = sub, fontSize = 9.sp), maxLines = 1)
            }
            else -> {
                if (snapshot.todayLines.isEmpty()) {
                    Text(snapshot.todayEmptyHint, style = TextStyle(color = fg, fontSize = 13.sp), maxLines = 1)
                } else {
                    snapshot.todayLines.forEach { line ->
                        Text(line, style = TextStyle(color = fg, fontSize = 12.sp), maxLines = 1)
                        Spacer(GlanceModifier.height(2.dp))
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(snapshot.footer, style = TextStyle(color = sub, fontSize = 10.sp), maxLines = 1)
                Text(snapshot.lifeSummary, style = TextStyle(color = accent, fontSize = 10.sp), maxLines = 1)
                if (snapshot.focusText.isNotBlank() && snapshot.todayLines.size <= 3) Text(snapshot.focusText, style = TextStyle(color = fg, fontSize = 10.sp), maxLines = 1)
                if (snapshot.progressText.isNotBlank()) Text(snapshot.progressText, style = TextStyle(color = sub, fontSize = 9.sp), maxLines = 1)
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
