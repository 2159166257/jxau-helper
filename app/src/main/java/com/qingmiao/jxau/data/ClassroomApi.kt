package com.qingmiao.jxau.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ClassroomSlot(val day: Int, val start: Int, val end: Int, val weeks: Set<Int>)
data class ClassroomRoom(val name: String, val occupied: Boolean, val building: String = "")

data class ClassroomFetchResult(
    val treeNodes: List<String>,
    val roomSlots: Map<String, List<ClassroomSlot>>,
)

/** 江西农业大学教务「按教室查课表」只读接口，用于本机计算空教室。 */
class ClassroomApi(base: String = DEFAULT_BASE, client: OkHttpClient? = null) {
    private val base = base.trimEnd('/')
    private val client = client ?: OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).retryOnConnectionFailure(true).build()
    private val ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36 JiangnongHelper/2.2"

    private fun post(path: String, cookieName: String, cookie: String, form: Map<String, String>, refererPath: String): String {
        val b = FormBody.Builder(); form.forEach { (k, v) -> b.add(k, v) }
        val req = Request.Builder().url(base.trimEnd('/') + "/" + path.trim('/') + "/" + cookieName)
            .header("User-Agent", ua).header("X-Requested-With", "XMLHttpRequest").header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("Referer", base + refererPath + cookieName).header("Cookie", cookie).post(b.build()).build()
        client.newCall(req).execute().use { r -> val body = r.body?.string().orEmpty(); if (body.trimStart().startsWith("<")) throw IllegalStateException("教务登录已过期，请重新登录"); if (!r.isSuccessful) throw IllegalStateException("教务服务暂时不可用（${r.code}）"); return body }
    }

    suspend fun classroomTree(cookieName: String, cookie: String): List<String> = withContext(Dispatchers.IO) {
        val raw = post("PaikeManage/Enums/GetClassroomTree", cookieName, cookie, mapOf("start" to "0", "limit" to "3000"), "PaikeManage/KebiaoInfo/GetClassroomkebiao/")
        val root = runCatching { JSONArray(raw) }.getOrNull() ?: runCatching { JSONObject(raw) }.getOrNull()?.let { it.optJSONArray("Data") ?: it.optJSONArray("data") ?: it.optJSONArray("children") } ?: JSONArray()
        val out = LinkedHashSet<String>()
        fun walk(arr: JSONArray, parent: String) {
            for (i in 0 until arr.length()) {
                val n = arr.optJSONObject(i) ?: continue
                val text = listOf("text", "Text", "name", "Name", "skdd", "Skdd").firstNotNullOfOrNull { n.optString(it).takeIf { v -> v.isNotBlank() } }.orEmpty()
                val children = n.optJSONArray("children") ?: n.optJSONArray("Children") ?: n.optJSONArray("nodes")
                if (children != null && children.length() > 0) walk(children, text) else if (text.isNotBlank() && !text.contains("全部") && text.length <= 40) { out += text; if (parent.isNotBlank() && !text.contains(parent)) { /* 保留教务原始教室名，查询时必须原样提交 */ } }
            }
        }
        walk(root, ""); out.toList()
    }

    /** 拉取教室树与课表并合并为「教室 -> 占用时段」映射，周次筛选与楼栋筛选交由 [ClassroomLogic] 纯函数完成。 */
    suspend fun fetchRoomSlots(cookieName: String, cookie: String, xq: String, selectedBuildings: Set<String> = emptySet()): ClassroomFetchResult = withContext(Dispatchers.IO) {
        val treeNodes = classroomTree(cookieName, cookie)
        val nodes = ClassroomLogic.selectTreeNodes(treeNodes, selectedBuildings)
        val gate = Semaphore(8)
        val schedules = coroutineScope {
            nodes.map { node -> async {
                gate.withPermit {
                    try {
                        val raw = post("PaikeManage/KebiaoInfo/GetkebiaoInfoBySkdd", cookieName, cookie, mapOf("start" to "0", "limit" to "1000", "skdd" to node, "xq" to xq), "PaikeManage/KebiaoInfo/GetClassroomkebiao/")
                        val root = runCatching { JSONObject(raw) }.getOrNull(); val arr = root?.optJSONArray("Data") ?: root?.optJSONArray("data") ?: (runCatching { JSONArray(raw) }.getOrNull() ?: JSONArray())
                        parseRoomSchedules(arr)
                    } catch (e: Exception) {
                        // 会话过期必须向上抛出，不能被吞成空列表而误报「没有空教室」；仅单个楼栋临时失败才降级跳过
                        if (e.message.orEmpty().contains("登录已过期")) throw e
                        emptyList()
                    }
                }
            } }.awaitAll()
        }.flatten()
        val roomMap = LinkedHashMap<String, MutableList<ClassroomSlot>>()
        schedules.forEach { (name, slots) -> roomMap.getOrPut(name) { mutableListOf() }.addAll(slots) }
        ClassroomFetchResult(treeNodes, roomMap.mapValues { it.value.toList() })
    }

    companion object {
        const val DEFAULT_BASE = "https://jwgl.jxau.edu.cn"

        /** 从按地点查询的课表行中提取具体教室编号及其占用时段；楼栋节点本身不能作为查询结果。 */
        fun parseRoomSchedules(arr: JSONArray): List<Pair<String, List<ClassroomSlot>>> {
            val result = mutableListOf<Pair<String, List<ClassroomSlot>>>()
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                fun s(vararg k: String) = k.firstNotNullOfOrNull { key -> r.optString(key).takeIf { it.isNotBlank() && it != "null" } }.orEmpty()
                val room = s("Skdd", "SKDD", "SkddText", "SkddName", "Jxdd", "JXDD", "ClassroomName", "RoomName", "Room").trim()
                if (room.isEmpty() || room == "null") continue
                val day = JxauApi.parseDay(s("XingQi", "XQJ", "xqj", "Week", "Day"))
                val periods = JxauApi.parsePeriods(s("SjdText", "Sjd", "SJD", "Jieci", "JieCi", "Jc", "JC", "JieShu"))
                val slots = mutableListOf<ClassroomSlot>()
                if (day in 1..7 && periods != null) {
                    var weeks = JxauApi.parseWeeks(s("SkZhou", "SKZHOU", "ZhouCi", "ZC", "Zc")).toSet()
                    if (weeks.isEmpty()) weeks = JxauApi.parseWeeks(s("ZhouCiText", "SkZhouText", "Zhouci")).toSet()
                    if (weeks.isEmpty()) weeks = (1..30).toSet()
                    slots += ClassroomSlot(day, periods.first, periods.second, weeks)
                }
                result += room to slots
            }
            return result
        }

        fun parseSlots(arr: JSONArray): List<ClassroomSlot> = (0 until arr.length()).mapNotNull { i ->
            val r = arr.optJSONObject(i) ?: return@mapNotNull null
            fun s(vararg k: String) = k.firstNotNullOfOrNull { key -> r.optString(key).takeIf { it.isNotBlank() && it != "null" } }.orEmpty()
            val day = JxauApi.parseDay(s("XingQi", "XQJ", "xqj", "Week", "Day"))
            val periods = JxauApi.parsePeriods(s("SjdText", "Sjd", "SJD", "Jieci", "JieCi", "Jc", "JC", "JieShu"))
            if (day !in 1..7 || periods == null) return@mapNotNull null
            var weeks = JxauApi.parseWeeks(s("SkZhou", "SKZHOU", "ZhouCi", "ZC", "Zc")).toSet()
            if (weeks.isEmpty()) weeks = JxauApi.parseWeeks(s("ZhouCiText", "SkZhouText", "Zhouci")).toSet()
            // 若教务只返回单双周或起止周，可继续按原始字段解析；无法判断周次时按全学期占用，宁可少报空教室。
            if (weeks.isEmpty()) weeks = (1..30).toSet()
            ClassroomSlot(day, periods.first, periods.second, weeks)
        }
    }
}
