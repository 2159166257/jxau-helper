package com.qingmiao.jxau.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** 江农智慧能源管理平台（空调/照明电费）只读查询，不包含任何缴费调用。 */
data class EnergyUser(val userId: Int, val name: String, val phone: String)
data class EnergyRoom(val roomId: String, val fullName: String, val roomName: String)
data class EnergySummary(
    val roomName: String,
    val balanceYuan: Double,
    val capacityKwh: Double,
    val monthKwh: Double,
    val monthCost: Double,
    val monthLabel: String,
    val costType: Int,
    val payEnabled: Boolean,
)

class JxauEnergyApi {
    private val base = "http://jxnd.czrxdzonline.cn/wechat/wx"
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun get(path: String): String {
        val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 20000; instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
        }
        val code = conn.responseCode
        if (code in 300..399) { conn.disconnect(); throw IllegalStateException("电费接口地址已变化") }
        val raw = (if (code >= 400) conn.errorStream else conn.inputStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) throw IllegalStateException("智慧能源平台返回 HTTP $code")
        return raw.trim()
    }

    fun bind(phone: String): Pair<EnergyUser, List<EnergyRoom>> {
        val p = phone.trim(); require(p.matches(Regex("1\\d{10}"))) { "请输入在智慧能源平台绑定的 11 位手机号" }
        val userJson = get("/getWechatUserByPass?phone=${enc(p)}&password=x")
        if (userJson.isBlank()) throw IllegalStateException("该手机号未在江农智慧能源平台登记。请确认是绑定电费的手机号，或先在官方公众号绑定房间")
        val u = JSONObject(userJson); val uid = u.optInt("id", 0)
        if (uid <= 0) throw IllegalStateException("平台未返回用户 ID")
        val roomsRaw = get("/findUserRoomList?userId=$uid")
        val list = mutableListOf<EnergyRoom>()
        if (roomsRaw.isNotBlank()) {
            val arr = org.json.JSONArray(roomsRaw)
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                list += EnergyRoom(r.optString("roomId"), r.optString("fullName").ifBlank { r.optString("roomName") }, r.optString("roomName"))
            }
        }
        if (list.isEmpty()) throw IllegalStateException("账号已找到但尚未绑定房间。请先在江农智慧能源官方公众号「用户 → 添加房间」绑定后再试")
        return EnergyUser(uid, u.optString("userName"), p) to list
    }

    fun summary(room: EnergyRoom, userId: Int, costType: Int = 0): EnergySummary {
        require(costType in 0..3) { "计费类型应为 0–3" }
        val left = JSONObject(get("/wechatData/getLeftValue?roomId=${enc(room.roomId)}&userId=$userId"))
        if (!left.has("userBalance")) throw IllegalStateException("平台未返回余额，请核对房间或重新绑定")
        var mk = 0.0; var mc = 0.0; var ml = ""
        runCatching {
            val month = JSONObject(get("/wechatData/getMonthValue?roomId=${enc(room.roomId)}&userId=$userId&costType=$costType"))
            val arr = month.optJSONArray("costObj")
            if (arr != null && arr.length() > 0) {
                val c = arr.optJSONObject(0) ?: JSONObject()
                mk = c.optDouble("consumeTotal", 0.0); mc = c.optDouble("costTotal", 0.0); ml = c.optString("costTime")
            }
        }
        return EnergySummary(
            roomName = left.optString("roomName").ifBlank { room.fullName },
            balanceYuan = left.optDouble("userBalance", 0.0),
            capacityKwh = left.optDouble("remainEletricCapacity", 0.0),
            monthKwh = mk, monthCost = mc, monthLabel = ml, costType = costType,
            payEnabled = left.optInt("payEnable", 0) == 1,
        )
    }
}
