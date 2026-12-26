package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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

/**
 * 江农智慧能源管理平台（空调/照明电费）只读查询，不包含任何缴费调用。
 *
 * 上游为遗留的微信 H5 接口，经实测：
 * - 仅支持 HTTP，HTTPS 证书主机名不匹配；
 * - getWechatUserByPass 只接受 GET query（POST 返回 400 Request method 'POST' not supported）。
 * 因此手机号只能作为 query 参数发送，这是上游限制，客户端无法改成 POST 表单。
 * 已通过 network_security_config 仅对该域名精确放行明文，其它域名仍禁止明文；
 * 不在日志、崩溃提示或异常信息中输出手机号，也不持久化密码。
 */
class JxauEnergyApi(private val base: String = DEFAULT_BASE) {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    companion object {
        const val DEFAULT_BASE = "http://jxnd.czrxdzonline.cn/wechat/wx"

        /** 纯函数：便于单测确认手机号只出现在 query、不拼进路径，且密码参数保持上游约定的占位值。 */
        fun userLookupPath(phone: String): String =
            "/getWechatUserByPass?phone=${URLEncoder.encode(phone, "UTF-8")}&password=x"
    }

    private fun get(path: String): String {
        val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
        }
        val code = conn.responseCode
        if (code in 300..399) {
            conn.disconnect()
            throw IllegalStateException("电费接口地址已变化")
        }
        val raw = (if (code >= 400) conn.errorStream else conn.inputStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) throw IllegalStateException("智慧能源平台返回 HTTP $code")
        return raw.trim()
    }

    fun bind(phone: String): Pair<EnergyUser, List<EnergyRoom>> {
        val p = phone.trim()
        require(p.matches(Regex("1\\d{10}"))) { "请输入在智慧能源平台绑定的 11 位手机号" }
        val userJson = get(userLookupPath(p))
        if (userJson.isBlank()) throw IllegalStateException("该手机号未在江农智慧能源平台登记。请确认是绑定电费的手机号，或先在官方公众号绑定房间")
        val u = JSONObject(userJson)
        val uid = u.optInt("id", 0)
        if (uid <= 0) throw IllegalStateException("平台未返回用户 ID")
        val roomsRaw = get("/findUserRoomList?userId=$uid")
        val list = mutableListOf<EnergyRoom>()
        if (roomsRaw.isNotBlank()) {
            val arr = JSONArray(roomsRaw)
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                list += EnergyRoom(
                    roomId = r.optString("roomId"),
                    fullName = r.optString("fullName").ifBlank { r.optString("roomName") },
                    roomName = r.optString("roomName"),
                )
            }
        }
        if (list.isEmpty()) throw IllegalStateException("账号已找到但尚未绑定房间。请先在江农智慧能源官方公众号「用户 → 添加房间」绑定后再试")
        return EnergyUser(uid, u.optString("userName"), p) to list
    }

    fun summary(room: EnergyRoom, userId: Int, costType: Int = 0): EnergySummary {
        require(costType in 0..3) { "计费类型应为 0–3" }
        val left = JSONObject(get("/wechatData/getLeftValue?roomId=${enc(room.roomId)}&userId=$userId"))
        if (!left.has("userBalance")) throw IllegalStateException("平台未返回余额，请核对房间或重新绑定")
        var mk = 0.0
        var mc = 0.0
        var ml = ""
        runCatching {
            val month = JSONObject(get("/wechatData/getMonthValue?roomId=${enc(room.roomId)}&userId=$userId&costType=$costType"))
            val arr = month.optJSONArray("costObj")
            if (arr != null && arr.length() > 0) {
                val c = arr.optJSONObject(0) ?: JSONObject()
                mk = c.optDouble("consumeTotal", 0.0)
                mc = c.optDouble("costTotal", 0.0)
                ml = c.optString("costTime")
            }
        }
        return EnergySummary(
            roomName = left.optString("roomName").ifBlank { room.fullName },
            balanceYuan = left.optDouble("userBalance", 0.0),
            capacityKwh = left.optDouble("remainEletricCapacity", 0.0),
            monthKwh = mk,
            monthCost = mc,
            monthLabel = ml,
            costType = costType,
            payEnabled = left.optInt("payEnable", 0) == 1,
        )
    }
}
