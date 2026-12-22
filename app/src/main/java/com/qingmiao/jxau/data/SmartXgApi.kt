package com.qingmiao.jxau.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SmartXgProfile(val name: String = "", val studentNo: String = "", val college: String = "", val className: String = "")
data class SmartXgLeave(val range: String = "", val status: String = "", val createdAt: String = "", val raw: JSONObject = JSONObject())
data class SmartXgMessage(val title: String = "", val summary: String = "", val time: String = "", val category: String = "")
data class SmartXgSnapshot(val profile: SmartXgProfile = SmartXgProfile(), val unread: Int = 0, val leaves: List<SmartXgLeave> = emptyList(), val messages: List<SmartXgMessage> = emptyList(), val menus: List<String> = emptyList(), val warnings: List<String> = emptyList(), val updatedAt: Long = 0)
class SmartXgAuthException(message: String) : Exception(message)

/**
 * 江农智慧学工只读客户端。token 由用户从本人已授权的小程序会话提供；
 * 不调用登录、提交、审批、销假、投票、评分、签到等任何写接口。
 */
class SmartXgApi(private val token: String) {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()
    private fun get(path: String, params: Map<String, String> = emptyMap()): Any {
        val b = ("https://zhxgservice.jxau.edu.cn" + path).toHttpUrl().newBuilder()
        params.forEach { (k, v) -> b.addQueryParameter(k, v) }
        val req = Request.Builder().url(b.build()).header("Authorization", "Bearer ${token.trim()}").header("terminal", "miniprogram").header("scode", "10410")
            .header("positionID", "0").header("lat", "").header("lng", "").header("address", "").header("version", "").header("env", "").build()
        client.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (r.code == 401 || r.code == 403) throw SmartXgAuthException("学工会话已失效，请重新获取 token")
            val root = runCatching { JSONObject(text) }.getOrNull() ?: throw SmartXgAuthException("学工服务返回异常或登录已失效")
            val status = root.optInt("status", root.optInt("code", -1))
            if (status != 0 && status != 200) throw SmartXgAuthException(root.optString("message").ifBlank { root.optString("msg").ifBlank { "学工接口返回失败（$status）" } })
            return root.opt("result") ?: root.opt("data") ?: root
        }
    }
    private fun firstString(o: JSONObject?, vararg keys: String): String { if (o == null) return ""; for (k in keys) o.optString(k).takeIf { it.isNotBlank() && it != "null" }?.let { return it }; return "" }
    private fun walkNames(v: Any?, out: MutableList<String>) { when (v) { is JSONObject -> { val n = firstString(v, "name", "menuName", "title", "text", "label"); if (n.isNotBlank() && n.length < 40) out += n; for (k in v.keys()) walkNames(v.opt(k), out) }; is JSONArray -> for (i in 0 until v.length()) walkNames(v.opt(i), out) } }
    private fun listOf(result: Any?): JSONArray = when (result) { is JSONArray -> result; is JSONObject -> result.optJSONArray("list") ?: result.optJSONArray("rows") ?: result.optJSONArray("data") ?: JSONArray(); else -> JSONArray() }
    fun fetch(): SmartXgSnapshot {
        val warnings = mutableListOf<String>()
        val userObj: JSONObject = runCatching { get("/api/Common/GetUserInfo") as? JSONObject ?: JSONObject() }.getOrElse { throw it as? SmartXgAuthException ?: SmartXgAuthException("用户信息读取失败：${it.message}") }
        val profile = SmartXgProfile(firstString(userObj, "xm", "name", "userName", "realName", "studentName"), firstString(userObj, "xh", "studentNo", "userName"), firstString(userObj, "yxmc", "collegeName", "deptName", "college"), firstString(userObj, "bjmc", "className", "class"))
        var unread = 0
        runCatching { val r = get("/api/Messages/GetNoReadCount"); unread = when (r) { is Number -> r.toInt(); is String -> r.toIntOrNull() ?: 0; is JSONObject -> r.optInt("count", r.optInt("total", r.optInt("noReadCount", 0))); else -> 0 } }.onFailure { warnings += "未读消息数量暂不可用" }
        val menus = mutableListOf<String>()
        runCatching { walkNames(get("/api/Common/GetUserMenu"), menus); if (menus.isEmpty()) walkNames(get("/api/SysUserMenu/GetAppHomeMenu"), menus) }.onFailure { warnings += "菜单读取失败" }
        val leaves = mutableListOf<SmartXgLeave>()
        runCatching { val arr = listOf(get("/api/Leave/GetListMy", mapOf("page" to "1", "rows" to "50"))); for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue; leaves += SmartXgLeave(firstString(o, "qjsj", "leaveTime", "sj", "time").ifBlank { listOf(firstString(o, "kssj", "startTime"), firstString(o, "jssj", "endTime")).filter { it.isNotBlank() }.joinToString(" ~ ") }, firstString(o, "qjztText", "statusName", "zt", "stateName", "status"), firstString(o, "cjsj", "createTime", "createdAt"), o) } }.onFailure { warnings += "请假记录读取失败：${it.message?.take(80)}" }
        val messages = mutableListOf<SmartXgMessage>()
        runCatching { val arr = listOf(get("/api/Messages/GetMyPageList", mapOf("page" to "1", "rows" to "20"))); for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue; val title = firstString(o, "title", "msgTitle", "typeName", "lxmc", "name"); val summary = firstString(o, "content", "message", "msgContent", "nr", "summary"); messages += SmartXgMessage(title, summary, firstString(o, "createTime", "time", "fbsj", "sendTime"), firstString(o, "typeName", "lxmc", "category", "msgType")) } }.onFailure { warnings += "消息列表读取失败：${it.message?.take(80)}" }
        return SmartXgSnapshot(profile, unread, leaves.distinctBy { it.raw.toString() }, messages.distinctBy { it.title + it.time + it.summary }, menus.distinct(), warnings, System.currentTimeMillis())
    }
}
