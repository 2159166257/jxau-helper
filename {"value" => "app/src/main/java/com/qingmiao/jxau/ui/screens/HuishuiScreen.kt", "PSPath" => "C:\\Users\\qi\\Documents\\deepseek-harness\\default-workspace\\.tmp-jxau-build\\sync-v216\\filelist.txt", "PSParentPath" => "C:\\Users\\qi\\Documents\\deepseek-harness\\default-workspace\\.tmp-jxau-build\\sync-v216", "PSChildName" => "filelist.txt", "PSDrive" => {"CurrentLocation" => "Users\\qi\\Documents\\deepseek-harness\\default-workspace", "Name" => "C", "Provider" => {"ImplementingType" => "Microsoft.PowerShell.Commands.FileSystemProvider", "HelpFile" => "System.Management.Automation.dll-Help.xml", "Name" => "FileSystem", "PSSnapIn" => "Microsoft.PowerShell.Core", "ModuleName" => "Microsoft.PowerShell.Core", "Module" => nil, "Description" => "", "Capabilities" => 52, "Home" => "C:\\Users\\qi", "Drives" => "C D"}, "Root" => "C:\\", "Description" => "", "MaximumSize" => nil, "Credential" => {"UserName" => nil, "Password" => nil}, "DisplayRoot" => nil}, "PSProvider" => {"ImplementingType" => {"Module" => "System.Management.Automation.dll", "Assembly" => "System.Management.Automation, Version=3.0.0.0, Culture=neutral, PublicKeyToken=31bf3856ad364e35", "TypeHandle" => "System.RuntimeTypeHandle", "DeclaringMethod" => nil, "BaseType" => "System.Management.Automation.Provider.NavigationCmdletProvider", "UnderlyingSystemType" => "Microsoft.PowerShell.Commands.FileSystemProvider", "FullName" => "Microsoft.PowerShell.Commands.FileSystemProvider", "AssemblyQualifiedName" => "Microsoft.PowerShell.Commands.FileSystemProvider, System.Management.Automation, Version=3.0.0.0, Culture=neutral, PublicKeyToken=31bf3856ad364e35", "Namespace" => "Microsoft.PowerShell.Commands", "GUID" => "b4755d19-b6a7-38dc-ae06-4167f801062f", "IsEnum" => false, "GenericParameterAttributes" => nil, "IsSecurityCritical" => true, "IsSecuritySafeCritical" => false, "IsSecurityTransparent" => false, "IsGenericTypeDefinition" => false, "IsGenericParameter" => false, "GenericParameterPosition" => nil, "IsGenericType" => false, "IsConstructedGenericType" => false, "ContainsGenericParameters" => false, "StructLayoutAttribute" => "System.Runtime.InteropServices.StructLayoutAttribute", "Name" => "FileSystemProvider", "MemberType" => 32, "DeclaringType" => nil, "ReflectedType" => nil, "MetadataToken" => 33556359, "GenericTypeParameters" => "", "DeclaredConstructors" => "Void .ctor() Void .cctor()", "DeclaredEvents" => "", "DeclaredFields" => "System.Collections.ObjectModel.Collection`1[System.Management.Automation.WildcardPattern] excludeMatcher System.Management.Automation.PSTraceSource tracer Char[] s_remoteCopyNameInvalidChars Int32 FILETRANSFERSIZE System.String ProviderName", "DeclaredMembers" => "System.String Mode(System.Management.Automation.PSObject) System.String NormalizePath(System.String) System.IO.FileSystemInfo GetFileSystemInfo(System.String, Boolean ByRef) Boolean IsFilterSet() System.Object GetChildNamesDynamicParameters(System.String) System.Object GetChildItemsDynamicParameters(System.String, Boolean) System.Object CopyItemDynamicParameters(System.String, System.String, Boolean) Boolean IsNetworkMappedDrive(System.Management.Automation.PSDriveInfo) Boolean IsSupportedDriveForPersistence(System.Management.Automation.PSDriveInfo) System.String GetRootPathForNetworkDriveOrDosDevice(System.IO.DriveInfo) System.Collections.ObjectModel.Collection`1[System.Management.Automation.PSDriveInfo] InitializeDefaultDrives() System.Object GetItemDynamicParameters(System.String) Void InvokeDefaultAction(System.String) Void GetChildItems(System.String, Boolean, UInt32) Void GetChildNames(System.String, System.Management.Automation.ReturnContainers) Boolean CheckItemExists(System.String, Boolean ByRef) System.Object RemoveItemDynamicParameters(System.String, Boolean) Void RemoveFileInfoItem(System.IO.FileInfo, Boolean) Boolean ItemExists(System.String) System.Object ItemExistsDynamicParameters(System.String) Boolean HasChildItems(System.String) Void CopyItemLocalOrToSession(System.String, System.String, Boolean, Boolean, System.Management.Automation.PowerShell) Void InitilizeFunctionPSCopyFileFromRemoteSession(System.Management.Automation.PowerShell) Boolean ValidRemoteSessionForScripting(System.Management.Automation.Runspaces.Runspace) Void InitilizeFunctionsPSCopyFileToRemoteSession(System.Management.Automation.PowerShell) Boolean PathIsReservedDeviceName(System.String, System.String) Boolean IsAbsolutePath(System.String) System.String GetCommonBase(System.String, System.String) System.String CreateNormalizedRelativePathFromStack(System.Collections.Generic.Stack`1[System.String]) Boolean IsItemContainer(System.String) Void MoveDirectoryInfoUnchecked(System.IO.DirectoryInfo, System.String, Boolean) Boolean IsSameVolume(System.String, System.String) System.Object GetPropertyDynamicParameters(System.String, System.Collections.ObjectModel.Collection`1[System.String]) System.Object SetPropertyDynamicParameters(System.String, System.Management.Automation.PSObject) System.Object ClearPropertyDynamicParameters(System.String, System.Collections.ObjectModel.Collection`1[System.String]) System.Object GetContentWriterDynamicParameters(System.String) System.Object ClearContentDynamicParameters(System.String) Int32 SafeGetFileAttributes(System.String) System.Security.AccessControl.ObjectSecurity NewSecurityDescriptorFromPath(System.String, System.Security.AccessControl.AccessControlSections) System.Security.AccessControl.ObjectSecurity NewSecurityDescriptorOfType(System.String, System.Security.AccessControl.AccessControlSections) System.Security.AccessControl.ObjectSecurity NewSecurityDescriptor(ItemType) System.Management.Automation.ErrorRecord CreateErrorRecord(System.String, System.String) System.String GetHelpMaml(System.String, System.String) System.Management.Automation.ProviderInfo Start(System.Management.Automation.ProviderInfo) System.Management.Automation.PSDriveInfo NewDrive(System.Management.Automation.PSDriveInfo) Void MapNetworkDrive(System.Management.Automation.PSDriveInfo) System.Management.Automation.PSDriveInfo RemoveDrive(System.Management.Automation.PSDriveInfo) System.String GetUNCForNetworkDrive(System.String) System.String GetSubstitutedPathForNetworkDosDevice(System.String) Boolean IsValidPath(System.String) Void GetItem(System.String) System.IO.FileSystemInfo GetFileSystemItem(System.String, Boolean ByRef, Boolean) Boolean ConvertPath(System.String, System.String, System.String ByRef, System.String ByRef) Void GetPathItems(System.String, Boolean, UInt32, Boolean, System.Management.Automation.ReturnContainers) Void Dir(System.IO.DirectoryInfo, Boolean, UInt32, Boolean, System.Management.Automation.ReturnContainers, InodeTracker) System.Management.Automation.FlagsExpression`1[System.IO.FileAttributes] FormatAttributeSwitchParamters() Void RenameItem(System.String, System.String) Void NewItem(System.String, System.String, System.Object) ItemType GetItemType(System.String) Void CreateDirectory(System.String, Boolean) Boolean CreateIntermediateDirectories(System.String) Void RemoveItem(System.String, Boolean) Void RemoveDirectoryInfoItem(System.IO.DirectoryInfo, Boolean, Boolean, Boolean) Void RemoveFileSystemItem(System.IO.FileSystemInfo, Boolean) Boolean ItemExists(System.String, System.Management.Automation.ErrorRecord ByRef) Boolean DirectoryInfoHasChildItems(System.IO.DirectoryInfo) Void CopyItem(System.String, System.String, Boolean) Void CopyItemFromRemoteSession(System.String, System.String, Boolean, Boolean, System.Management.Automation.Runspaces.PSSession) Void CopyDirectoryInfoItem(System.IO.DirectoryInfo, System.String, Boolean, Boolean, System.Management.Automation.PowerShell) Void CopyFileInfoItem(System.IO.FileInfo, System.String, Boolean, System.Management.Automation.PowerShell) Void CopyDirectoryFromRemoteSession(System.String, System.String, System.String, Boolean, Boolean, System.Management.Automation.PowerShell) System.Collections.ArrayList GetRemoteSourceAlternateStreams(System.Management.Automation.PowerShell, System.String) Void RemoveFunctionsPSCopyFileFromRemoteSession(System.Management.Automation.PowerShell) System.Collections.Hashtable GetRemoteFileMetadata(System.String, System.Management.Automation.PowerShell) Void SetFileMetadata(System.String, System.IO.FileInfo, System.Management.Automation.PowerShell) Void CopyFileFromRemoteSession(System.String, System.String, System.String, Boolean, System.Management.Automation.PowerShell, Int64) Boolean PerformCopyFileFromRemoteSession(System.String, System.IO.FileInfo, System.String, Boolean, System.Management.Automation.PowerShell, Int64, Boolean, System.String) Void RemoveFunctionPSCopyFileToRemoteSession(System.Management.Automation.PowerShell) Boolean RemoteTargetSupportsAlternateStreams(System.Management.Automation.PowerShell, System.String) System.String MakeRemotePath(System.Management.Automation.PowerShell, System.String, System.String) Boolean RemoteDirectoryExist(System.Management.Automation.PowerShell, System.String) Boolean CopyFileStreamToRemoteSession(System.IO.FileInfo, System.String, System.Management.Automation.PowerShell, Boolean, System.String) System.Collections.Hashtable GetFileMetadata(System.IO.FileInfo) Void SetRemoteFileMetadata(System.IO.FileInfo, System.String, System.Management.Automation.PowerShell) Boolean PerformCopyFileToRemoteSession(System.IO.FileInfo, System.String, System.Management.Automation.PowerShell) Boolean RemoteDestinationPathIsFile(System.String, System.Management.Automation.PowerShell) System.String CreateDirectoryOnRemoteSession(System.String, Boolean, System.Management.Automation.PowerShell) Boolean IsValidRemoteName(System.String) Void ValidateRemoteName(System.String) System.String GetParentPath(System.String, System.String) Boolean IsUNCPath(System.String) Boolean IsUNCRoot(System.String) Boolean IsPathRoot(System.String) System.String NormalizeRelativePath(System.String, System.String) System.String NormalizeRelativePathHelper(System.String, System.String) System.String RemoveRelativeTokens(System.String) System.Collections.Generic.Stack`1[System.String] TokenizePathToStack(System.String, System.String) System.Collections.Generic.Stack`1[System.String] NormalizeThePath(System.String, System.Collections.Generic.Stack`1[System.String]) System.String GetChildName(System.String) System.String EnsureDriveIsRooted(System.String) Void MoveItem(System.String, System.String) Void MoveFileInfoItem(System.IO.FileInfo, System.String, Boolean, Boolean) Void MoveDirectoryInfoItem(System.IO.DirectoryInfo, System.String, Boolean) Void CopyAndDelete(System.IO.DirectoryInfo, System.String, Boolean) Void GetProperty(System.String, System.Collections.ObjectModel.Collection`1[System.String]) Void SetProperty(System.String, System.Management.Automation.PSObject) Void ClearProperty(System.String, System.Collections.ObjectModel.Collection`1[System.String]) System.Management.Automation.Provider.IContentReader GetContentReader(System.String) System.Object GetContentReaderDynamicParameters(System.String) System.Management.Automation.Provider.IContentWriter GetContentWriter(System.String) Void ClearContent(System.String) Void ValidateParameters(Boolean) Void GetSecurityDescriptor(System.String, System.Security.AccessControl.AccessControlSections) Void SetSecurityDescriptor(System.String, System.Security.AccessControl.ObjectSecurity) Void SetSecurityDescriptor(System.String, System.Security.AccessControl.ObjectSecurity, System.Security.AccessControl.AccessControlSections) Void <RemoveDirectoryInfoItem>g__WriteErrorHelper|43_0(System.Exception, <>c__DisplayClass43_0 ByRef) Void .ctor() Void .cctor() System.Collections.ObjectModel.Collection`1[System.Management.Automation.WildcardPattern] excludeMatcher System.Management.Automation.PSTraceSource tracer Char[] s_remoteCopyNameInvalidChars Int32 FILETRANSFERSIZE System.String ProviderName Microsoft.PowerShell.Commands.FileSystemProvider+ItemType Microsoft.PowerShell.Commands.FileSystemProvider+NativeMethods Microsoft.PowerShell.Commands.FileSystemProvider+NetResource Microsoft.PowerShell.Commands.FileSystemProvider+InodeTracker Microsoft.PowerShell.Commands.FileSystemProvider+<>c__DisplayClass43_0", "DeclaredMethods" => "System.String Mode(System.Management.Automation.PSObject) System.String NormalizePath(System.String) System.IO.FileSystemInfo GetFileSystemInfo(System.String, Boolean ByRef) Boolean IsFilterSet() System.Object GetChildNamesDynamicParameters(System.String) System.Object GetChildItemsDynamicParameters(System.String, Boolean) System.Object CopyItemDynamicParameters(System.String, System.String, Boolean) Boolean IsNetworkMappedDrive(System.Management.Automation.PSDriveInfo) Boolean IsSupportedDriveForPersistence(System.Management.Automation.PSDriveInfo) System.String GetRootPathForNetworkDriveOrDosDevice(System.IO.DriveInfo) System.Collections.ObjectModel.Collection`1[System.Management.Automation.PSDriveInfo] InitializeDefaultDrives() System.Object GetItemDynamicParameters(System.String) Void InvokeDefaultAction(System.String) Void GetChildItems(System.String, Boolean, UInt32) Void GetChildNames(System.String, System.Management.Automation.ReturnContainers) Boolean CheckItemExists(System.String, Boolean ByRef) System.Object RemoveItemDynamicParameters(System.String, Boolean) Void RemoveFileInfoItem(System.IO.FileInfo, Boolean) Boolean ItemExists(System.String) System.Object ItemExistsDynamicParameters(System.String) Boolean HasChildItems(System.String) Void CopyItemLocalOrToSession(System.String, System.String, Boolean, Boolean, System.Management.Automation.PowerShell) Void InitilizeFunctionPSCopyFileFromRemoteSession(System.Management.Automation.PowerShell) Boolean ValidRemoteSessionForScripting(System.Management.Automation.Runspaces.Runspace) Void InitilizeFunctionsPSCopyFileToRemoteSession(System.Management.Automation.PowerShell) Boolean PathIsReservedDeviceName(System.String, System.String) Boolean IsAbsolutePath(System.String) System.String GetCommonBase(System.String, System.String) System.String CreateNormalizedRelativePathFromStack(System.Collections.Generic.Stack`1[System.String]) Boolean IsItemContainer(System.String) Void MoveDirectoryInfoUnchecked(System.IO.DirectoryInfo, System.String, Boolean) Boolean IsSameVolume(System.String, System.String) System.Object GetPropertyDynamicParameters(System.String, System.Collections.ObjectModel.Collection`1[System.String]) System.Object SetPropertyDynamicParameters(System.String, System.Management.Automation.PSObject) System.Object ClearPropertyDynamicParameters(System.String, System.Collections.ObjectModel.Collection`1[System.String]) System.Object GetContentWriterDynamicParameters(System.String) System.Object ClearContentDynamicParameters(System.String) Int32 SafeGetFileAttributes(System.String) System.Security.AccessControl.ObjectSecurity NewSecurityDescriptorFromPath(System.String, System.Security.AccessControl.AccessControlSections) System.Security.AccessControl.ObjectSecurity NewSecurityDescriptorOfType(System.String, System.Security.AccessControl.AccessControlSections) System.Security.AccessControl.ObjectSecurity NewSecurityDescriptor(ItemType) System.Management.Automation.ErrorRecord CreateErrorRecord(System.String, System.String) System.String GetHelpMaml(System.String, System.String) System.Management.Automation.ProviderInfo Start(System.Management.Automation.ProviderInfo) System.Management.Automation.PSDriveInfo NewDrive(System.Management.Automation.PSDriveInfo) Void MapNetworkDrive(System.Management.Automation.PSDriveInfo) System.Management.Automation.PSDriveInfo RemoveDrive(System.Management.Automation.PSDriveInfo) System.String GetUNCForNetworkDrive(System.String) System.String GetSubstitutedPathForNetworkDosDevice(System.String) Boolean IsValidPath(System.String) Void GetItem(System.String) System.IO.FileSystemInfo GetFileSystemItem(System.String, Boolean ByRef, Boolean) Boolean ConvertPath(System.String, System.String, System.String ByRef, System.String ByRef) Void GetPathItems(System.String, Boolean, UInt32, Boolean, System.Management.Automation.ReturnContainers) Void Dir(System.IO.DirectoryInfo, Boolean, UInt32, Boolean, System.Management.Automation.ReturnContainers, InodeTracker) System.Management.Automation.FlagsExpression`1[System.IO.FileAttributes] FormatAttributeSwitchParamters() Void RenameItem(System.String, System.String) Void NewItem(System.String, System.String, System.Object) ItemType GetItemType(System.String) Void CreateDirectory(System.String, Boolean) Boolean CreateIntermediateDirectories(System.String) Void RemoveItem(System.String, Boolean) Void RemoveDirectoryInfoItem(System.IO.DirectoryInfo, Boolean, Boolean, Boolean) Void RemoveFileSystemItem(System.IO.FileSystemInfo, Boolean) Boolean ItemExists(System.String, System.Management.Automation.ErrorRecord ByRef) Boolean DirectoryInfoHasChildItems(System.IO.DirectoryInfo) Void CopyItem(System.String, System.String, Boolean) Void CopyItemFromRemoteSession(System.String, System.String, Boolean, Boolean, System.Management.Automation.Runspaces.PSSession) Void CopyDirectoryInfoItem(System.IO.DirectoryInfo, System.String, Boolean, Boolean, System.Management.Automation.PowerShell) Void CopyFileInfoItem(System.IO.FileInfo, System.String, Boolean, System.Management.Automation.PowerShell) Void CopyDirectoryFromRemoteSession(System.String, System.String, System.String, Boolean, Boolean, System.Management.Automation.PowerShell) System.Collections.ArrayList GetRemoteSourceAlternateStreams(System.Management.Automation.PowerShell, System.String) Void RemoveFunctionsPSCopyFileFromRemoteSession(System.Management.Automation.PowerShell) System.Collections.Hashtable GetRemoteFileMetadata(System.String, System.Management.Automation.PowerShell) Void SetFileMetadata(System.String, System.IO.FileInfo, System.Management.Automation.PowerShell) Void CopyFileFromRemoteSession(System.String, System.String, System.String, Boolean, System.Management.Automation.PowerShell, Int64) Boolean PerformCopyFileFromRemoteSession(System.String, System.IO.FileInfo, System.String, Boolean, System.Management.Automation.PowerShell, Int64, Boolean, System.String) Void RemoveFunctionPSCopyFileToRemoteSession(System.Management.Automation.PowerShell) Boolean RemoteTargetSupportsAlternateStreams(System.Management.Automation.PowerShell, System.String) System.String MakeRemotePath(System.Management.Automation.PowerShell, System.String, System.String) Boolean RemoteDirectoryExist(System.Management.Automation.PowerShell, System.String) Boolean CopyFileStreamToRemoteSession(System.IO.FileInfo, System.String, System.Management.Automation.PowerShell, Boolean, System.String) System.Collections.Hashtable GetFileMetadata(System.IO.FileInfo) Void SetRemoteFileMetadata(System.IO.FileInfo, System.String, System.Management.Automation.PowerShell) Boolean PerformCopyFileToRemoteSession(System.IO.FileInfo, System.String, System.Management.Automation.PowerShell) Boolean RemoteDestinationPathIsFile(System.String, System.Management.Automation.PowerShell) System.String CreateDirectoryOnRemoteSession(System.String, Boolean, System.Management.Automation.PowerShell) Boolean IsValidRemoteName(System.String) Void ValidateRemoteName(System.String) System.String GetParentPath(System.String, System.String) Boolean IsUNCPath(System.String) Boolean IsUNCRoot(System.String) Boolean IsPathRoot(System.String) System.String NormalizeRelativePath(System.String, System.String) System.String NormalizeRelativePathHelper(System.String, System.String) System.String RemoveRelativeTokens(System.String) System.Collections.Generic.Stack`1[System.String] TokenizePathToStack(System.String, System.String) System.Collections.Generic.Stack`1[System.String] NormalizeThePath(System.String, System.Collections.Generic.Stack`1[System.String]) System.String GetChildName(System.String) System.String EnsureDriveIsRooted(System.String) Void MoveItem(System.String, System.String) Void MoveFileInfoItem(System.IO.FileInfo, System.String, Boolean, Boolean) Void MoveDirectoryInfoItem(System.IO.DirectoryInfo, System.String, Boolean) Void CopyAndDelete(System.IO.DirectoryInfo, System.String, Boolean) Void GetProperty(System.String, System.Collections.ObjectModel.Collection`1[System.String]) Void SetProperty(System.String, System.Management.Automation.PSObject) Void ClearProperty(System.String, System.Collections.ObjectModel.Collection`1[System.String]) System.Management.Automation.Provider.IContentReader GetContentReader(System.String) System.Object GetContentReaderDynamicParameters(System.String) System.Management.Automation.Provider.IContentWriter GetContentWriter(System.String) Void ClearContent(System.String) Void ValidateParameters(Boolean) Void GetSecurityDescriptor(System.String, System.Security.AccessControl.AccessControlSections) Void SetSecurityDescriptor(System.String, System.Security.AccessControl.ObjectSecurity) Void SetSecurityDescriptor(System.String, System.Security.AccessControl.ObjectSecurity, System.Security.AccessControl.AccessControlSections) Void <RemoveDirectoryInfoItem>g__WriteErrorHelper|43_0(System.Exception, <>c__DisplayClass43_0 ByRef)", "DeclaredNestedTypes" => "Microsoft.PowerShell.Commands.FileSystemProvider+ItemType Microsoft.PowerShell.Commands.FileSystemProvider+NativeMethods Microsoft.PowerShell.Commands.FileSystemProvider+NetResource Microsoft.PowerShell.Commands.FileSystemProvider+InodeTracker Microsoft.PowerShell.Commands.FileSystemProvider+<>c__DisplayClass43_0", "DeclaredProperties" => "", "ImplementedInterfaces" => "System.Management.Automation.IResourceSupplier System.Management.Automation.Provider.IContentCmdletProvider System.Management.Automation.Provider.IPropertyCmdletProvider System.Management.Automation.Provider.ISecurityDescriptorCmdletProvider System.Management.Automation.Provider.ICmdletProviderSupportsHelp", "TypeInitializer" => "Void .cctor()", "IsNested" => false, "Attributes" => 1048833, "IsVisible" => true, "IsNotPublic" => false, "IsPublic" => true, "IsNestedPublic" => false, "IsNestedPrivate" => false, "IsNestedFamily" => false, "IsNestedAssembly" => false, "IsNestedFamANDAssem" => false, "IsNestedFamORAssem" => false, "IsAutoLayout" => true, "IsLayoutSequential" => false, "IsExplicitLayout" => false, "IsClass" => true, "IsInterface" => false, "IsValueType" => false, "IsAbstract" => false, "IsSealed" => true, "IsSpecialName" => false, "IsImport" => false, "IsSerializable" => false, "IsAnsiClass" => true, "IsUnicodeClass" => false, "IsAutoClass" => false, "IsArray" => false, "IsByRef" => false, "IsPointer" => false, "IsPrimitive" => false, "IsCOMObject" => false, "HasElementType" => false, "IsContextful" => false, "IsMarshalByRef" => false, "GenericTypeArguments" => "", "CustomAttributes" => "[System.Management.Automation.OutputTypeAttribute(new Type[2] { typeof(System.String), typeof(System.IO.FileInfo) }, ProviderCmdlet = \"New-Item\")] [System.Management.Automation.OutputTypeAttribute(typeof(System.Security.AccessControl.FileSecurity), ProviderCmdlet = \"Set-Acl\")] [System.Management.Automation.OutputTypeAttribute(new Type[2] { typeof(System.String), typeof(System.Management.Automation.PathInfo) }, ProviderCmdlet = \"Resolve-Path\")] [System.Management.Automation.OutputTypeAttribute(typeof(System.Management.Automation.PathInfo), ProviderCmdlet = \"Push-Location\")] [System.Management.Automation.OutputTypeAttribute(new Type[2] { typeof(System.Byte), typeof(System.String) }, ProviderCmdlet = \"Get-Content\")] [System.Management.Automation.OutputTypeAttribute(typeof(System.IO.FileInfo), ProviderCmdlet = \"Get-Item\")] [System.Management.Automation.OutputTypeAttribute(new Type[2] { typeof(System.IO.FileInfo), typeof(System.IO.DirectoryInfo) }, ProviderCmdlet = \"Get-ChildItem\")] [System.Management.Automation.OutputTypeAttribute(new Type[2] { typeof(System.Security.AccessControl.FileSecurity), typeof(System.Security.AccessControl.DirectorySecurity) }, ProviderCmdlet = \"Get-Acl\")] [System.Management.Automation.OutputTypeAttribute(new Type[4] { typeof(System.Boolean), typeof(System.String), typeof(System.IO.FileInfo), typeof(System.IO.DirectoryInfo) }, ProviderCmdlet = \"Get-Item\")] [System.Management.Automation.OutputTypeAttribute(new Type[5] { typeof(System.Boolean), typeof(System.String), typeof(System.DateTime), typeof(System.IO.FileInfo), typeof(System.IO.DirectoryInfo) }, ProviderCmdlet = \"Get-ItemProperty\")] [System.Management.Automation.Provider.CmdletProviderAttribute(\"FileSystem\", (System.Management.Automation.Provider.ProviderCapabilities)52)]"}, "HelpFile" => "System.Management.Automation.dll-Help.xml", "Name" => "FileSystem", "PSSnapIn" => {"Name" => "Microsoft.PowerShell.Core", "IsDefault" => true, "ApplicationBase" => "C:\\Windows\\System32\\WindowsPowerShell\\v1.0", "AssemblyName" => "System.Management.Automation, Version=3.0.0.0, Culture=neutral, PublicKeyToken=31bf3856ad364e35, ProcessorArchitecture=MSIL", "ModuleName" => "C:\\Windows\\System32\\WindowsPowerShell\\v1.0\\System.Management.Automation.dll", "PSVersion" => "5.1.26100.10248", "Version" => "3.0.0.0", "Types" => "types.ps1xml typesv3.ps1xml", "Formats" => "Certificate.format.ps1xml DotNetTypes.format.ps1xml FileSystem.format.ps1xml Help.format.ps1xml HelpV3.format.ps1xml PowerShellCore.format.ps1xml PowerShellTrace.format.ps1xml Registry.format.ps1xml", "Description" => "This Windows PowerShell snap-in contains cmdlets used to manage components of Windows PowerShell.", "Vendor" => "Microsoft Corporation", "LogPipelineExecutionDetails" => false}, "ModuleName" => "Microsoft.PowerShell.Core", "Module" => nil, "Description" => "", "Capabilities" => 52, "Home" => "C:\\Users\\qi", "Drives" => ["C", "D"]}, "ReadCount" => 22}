package com.qingmiao.jxau.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.HuishuiAccessibilityService
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.QmCard
import kotlinx.coroutines.delay
import org.json.JSONArray

/** 慧生活798只读镜像：由用户主动开启的无障碍服务读取官方页面文字，不执行任何出水或支付操作。 */
@Composable
fun HuishuiScreen(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var lines by remember { mutableStateOf(emptyList<String>()) }
    var stamp by remember { mutableStateOf(0L) }
    var enabled by remember { mutableStateOf(false) }
    fun refresh() {
        val p = ctx.getSharedPreferences(HuishuiAccessibilityService.PREFS, 0)
        stamp = p.getLong("timestamp", 0L)
        lines = runCatching { val a = JSONArray(p.getString("lines", "[]")); (0 until a.length()).map { a.optString(it) } }.getOrDefault(emptyList())
        enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().contains(ctx.packageName + "/" + HuishuiAccessibilityService::class.java.name) ||
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().contains("com.qingmiao.jxau/.data.HuishuiAccessibilityService")
    }
    LaunchedEffect(Unit) { while (true) { refresh(); delay(1500) } }
    Column(Modifier.fillMaxSize().background(scheme.background)) {
        PageHero("惠生活798 · 饮水", "只读界面镜像 · 不代登录、不出水、不支付", onBack = onDismiss)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                QmCard(Modifier.fillMaxWidth()) { Column {
                    Text(if (enabled) "只读镜像服务已开启" else "需要开启只读镜像服务", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = if (enabled) scheme.primary else scheme.onSurface)
                    Spacer(Modifier.height(5.dp))
                    Text("1. 打开系统无障碍设置，开启「江农helper · 慧生活798只读镜像」\n2. 打开官方慧生活798，登录后进入钱包或饮水设备页面\n3. 回到这里查看已镜像的页面文字；离开官方页面不会继续采集其他应用。", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, lineHeight = 19.sp)
                    Spacer(Modifier.height(11.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("无障碍设置", fontSize = 12.sp) }
                        Button(onClick = { runCatching { ctx.packageManager.getLaunchIntentForPackage(HuishuiAccessibilityService.PACKAGE)?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("打开官方App", fontSize = 12.sp) }
                    }
                } }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (stamp > 0) "最近读取 ${HuishuiAccessibilityService.formatTime(stamp)}" else "尚未读取到官方页面", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f)); IconButton(onClick = { refresh() }) { Icon(Icons.Rounded.Refresh, "刷新", tint = scheme.primary) }
                }
            }
            if (stamp == 0L) item { QmCard(Modifier.fillMaxWidth()) { Text("先打开官方慧生活798并停在目标页面，这里会自动出现页面上的可见文字。", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, lineHeight = 19.sp) } }
            items(lines.chunked(2)) { pair -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { s -> QmCard(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)) { Text(s, style = MaterialTheme.typography.bodyMedium, maxLines = 3) } }; if (pair.size == 1) Spacer(Modifier.weight(1f)) } }
            item { Text("页面内容来自官方慧生活798的可见文字，仅供本人只读查看。余额、设备状态与活动以官方为准；本功能不保存登录凭据，不执行出水、充值或支付。", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, lineHeight = 17.sp) }
        }
    }
}
