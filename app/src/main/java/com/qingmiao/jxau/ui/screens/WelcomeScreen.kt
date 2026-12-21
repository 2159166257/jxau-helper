package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Restaurant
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.ui.components.BrandMark
import com.qingmiao.jxau.ui.theme.QmBrand
import com.qingmiao.jxau.ui.theme.heroBrush

@Composable
fun WelcomeScreen(onLogin: () -> Unit, onDemo: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(heroBrush())
            .clipToBounds(),
    ) {
        Box(
            Modifier
                .offset(x = 250.dp, y = (-50).dp)
                .size(230.dp)
                .background(Color.White.copy(alpha = 0.055f), CircleShape),
        )
        Box(
            Modifier
                .offset(x = (-70).dp, y = 470.dp)
                .size(210.dp)
                .background(QmBrand.Gold.copy(alpha = 0.07f), CircleShape),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp),
        ) {
            Spacer(Modifier.height(46.dp))
            BrandMark(size = 78.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                "汉堡学校",
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "江西农业大学 · 掌上课表与生活助手",
                color = QmBrand.Gold,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "把每一节课、每一餐，都安排得明明白白。",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 17.sp,
                lineHeight = 25.sp,
            )
            Spacer(Modifier.height(26.dp))
            FeatureLine(Icons.Rounded.Sync, "教务直连", "同步当前学期课表、成绩与考试安排")
            Spacer(Modifier.height(10.dp))
            FeatureLine(Icons.Rounded.CloudOff, "本地优先", "课表离线可看，账本与待办只存本机")
            Spacer(Modifier.height(10.dp))
            FeatureLine(Icons.Rounded.Restaurant, "校园生活", "生活费账本、月预算与待办清单，记录校园日常")
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onLogin,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = QmBrand.DeepGreen),
            ) {
                Text("登录教务 · 同步我的课表", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onDemo,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) {
                Text("先看离线演示", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "账号仅用于本机直连 jwgl.jxau.edu.cn\n不经过任何第三方服务器，卸载应用即清除本机数据",
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 11.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun FeatureLine(icon: ImageVector, title: String, description: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.09f),
        contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = CircleShape, color = QmBrand.Gold.copy(alpha = 0.18f), modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = QmBrand.Gold, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(description, fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f), lineHeight = 17.sp)
            }
        }
    }
}
