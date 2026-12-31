package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.ui.components.BrandMark

/** 江农helper 欢迎页：暖白留白、低饱和松绿、只保留三项关键能力。 */
@Composable
fun WelcomeScreen(onLogin: () -> Unit, onDemo: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().background(scheme.background).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
    ) {
        Spacer(Modifier.height(44.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 56.dp)
            Spacer(Modifier.size(14.dp))
            Column {
                Text("江农helper", color = scheme.onBackground, fontSize = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
                Spacer(Modifier.height(2.dp))
                Text("江西农业大学 · 校园助手", color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp)
            }
        }
        Spacer(Modifier.height(40.dp))
        Text(
            "把校园信息，\n整理得简单一点。",
            color = scheme.onBackground,
            fontSize = 30.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text("课表、成绩、考试与常用校园工具，打开就能看到重点。", color = scheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 23.sp)
        Spacer(Modifier.height(28.dp))
        FeatureLine(Icons.Rounded.Sync, "教务直连", "同步当前学期课表、成绩与考试安排")
        Spacer(Modifier.height(9.dp))
        FeatureLine(Icons.Rounded.CloudOff, "本地优先", "离线可看，待办与生活记录只存本机")
        Spacer(Modifier.height(9.dp))
        FeatureLine(Icons.Rounded.GridView, "校园工具", "U净查询、取件助手、电费记录与考试倒计时")
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onLogin,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("welcome:login"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
        ) { Text("登录教务，同步课表", fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onDemo,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("welcome:demo"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
        ) { Text("无需登录 · 先离线进入", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = scheme.primary) }
        Spacer(Modifier.height(8.dp))
        Text(
            "校园网维护或暂时无法连接时，可先浏览示例课表、使用本地工具与主题工坊\n演示课程/成绩均为虚构数据，之后可在「我的」一键登录真实教务",
            color = scheme.onSurfaceVariant.copy(alpha = 0.88f),
            fontSize = 11.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "账号只用于本机直连 jwgl.jxau.edu.cn\n校外可先通过学校 WebVPN 访问 · 不经过第三方服务器 · 卸载应用即清除本机数据",
            color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
            fontSize = 11.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun FeatureLine(icon: ImageVector, title: String, description: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(14.dp), color = scheme.surface, contentColor = scheme.onSurface, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).background(scheme.primaryContainer, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(description, color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
    }
}
