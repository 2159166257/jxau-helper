package com.qingmiao.jxau.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.data.Course
import com.qingmiao.jxau.data.PersistedState
import com.qingmiao.jxau.data.TimetableProfile
import com.qingmiao.jxau.data.TimetableProfileStore
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.components.Pill
import com.qingmiao.jxau.ui.components.QmCard
import com.qingmiao.jxau.ui.theme.QmD
import com.qingmiao.jxau.ui.theme.QmMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 多课表档案：把当前课表保存为独立档案（如：主修课表、辅修/考研课表、下学期预排），
 * 一键切换会替换当前课表为对应档案的课程；切换前自动把当前课表存档，避免丢失。
 */
@Composable
fun TimetableProfilesScreen(
    state: PersistedState,
    onLoadCourses: (List<Course>) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { TimetableProfileStore(context) }
    var tick by remember { mutableStateOf(0) }
    val profiles: List<TimetableProfile> = remember(tick) { store.list() }
    val activeId = remember(tick) { store.activeId() }
    var name by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }

    Column(Modifier.fillMaxSize().background(QmD.paper())) {
        PageHero(
            title = "多课表档案",
            subtitle = "当前：${if (activeId == TimetableProfileStore.DEFAULT_ID) "默认课表" else profiles.firstOrNull { it.id == activeId }?.name ?: "课表"} · 共 ${state.courses.size} 门课",
            onBack = onBack,
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = QmD.accentBg(), modifier = Modifier.fillMaxWidth()) {
                Text("把当前课表另存为档案后即可切换多套课表（例如主修/辅修、本学期/下学期预排）。切换会替换当前课表并保留各档案内容；教务同步只更新当前档案。", color = QmD.sub(), fontSize = 10.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.height(10.dp))
            QmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("将当前课表保存为新档案", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = name, onValueChange = { name = it.take(24) },
                            placeholder = { Text("档案名称（如：辅修课表）") },
                            singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            if (state.courses.isEmpty()) {
                                message = "当前课表为空，无法保存为空档案"
                            } else {
                                val p = store.create(name, state.courses)
                                name = ""
                                tick++
                                message = "已保存档案「${p.name}」（${p.courseCount} 门课）并设为当前"
                                onNotify("已保存课表档案：${p.name}")
                            }
                        }, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(46.dp)) { Text("保存", fontWeight = FontWeight.Bold) }
                    }
                    if (message.isNotBlank()) Text(message, color = QmD.sub(), fontSize = 10.5.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("我的课表档案（${profiles.size}）", color = QmD.ink(), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            if (profiles.isEmpty()) {
                Text("还没有保存的档案。先给当前课表起个名字点「保存」，即可在多个课表之间切换。", color = QmD.sub(), fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 16.dp))
            }
            profiles.forEach { p ->
                val isActive = p.id == activeId
                QmCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.name, color = QmD.ink(), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                    if (p.builtIn) { Spacer(Modifier.width(5.dp)); Pill("默认", QmD.borderSoft(), QmD.sub(), fontSize = 8) }
                                    if (isActive) { Spacer(Modifier.width(5.dp)); Pill("当前", QmD.accentBg(), QmD.accent(), fontSize = 8) }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text("${p.courseCount} 门课 · 更新于 ${fmt.format(Date(p.updatedAt))}", color = QmD.faint(), fontSize = 9.5.sp, fontFamily = QmMono)
                            }
                            if (!isActive) {
                                OutlinedButton(onClick = {
                                    val loaded = store.activate(p.id, state.courses)
                                    if (loaded != null) {
                                        onLoadCourses(loaded)
                                        tick++
                                        message = "已切换到档案「${p.name}」（${loaded.size} 门课）"
                                    } else if (p.id == TimetableProfileStore.DEFAULT_ID) {
                                        val def = store.activateDefault()
                                        if (def != null) onLoadCourses(def)
                                        tick++
                                        message = "已切回默认课表"
                                    } else {
                                        message = "档案数据缺失，无法切换"
                                    }
                                }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text("切换", fontSize = 11.sp) }
                            } else {
                                OutlinedButton(onClick = {
                                    store.update(p.id, state.courses)
                                    tick++
                                    message = "已用当前课表更新档案「${p.name}」"
                                }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text("同步保存", fontSize = 11.sp) }
                            }
                            Spacer(Modifier.width(4.dp))
                            IconButton(onClick = {
                                if (p.builtIn) {
                                    message = "默认课表为自动存档，不能删除"
                                } else {
                                    val wasActive = isActive
                                    store.remove(p.id)
                                    if (wasActive) {
                                        val def = store.activateDefault()
                                        if (def != null) onLoadCourses(def)
                                    }
                                    tick++
                                    message = "已删除档案「${p.name}」"
                                }
                            }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.DeleteOutline, "删除档案", tint = QmD.faint(), modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
            }
            Text("说明：档案仅保存在本机（随备份/换机迁移由备份机制处理）。教务同步、手动增删课程都作用于当前激活的课表；建议定期为当前档案点「同步保存」。", color = QmD.faint(), fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp, bottom = 30.dp))
        }
    }
}
