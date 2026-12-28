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
    val sixMonth: List<Pair<String, Double>> = emptyList(),
)

/** 从公众号链接或文本里提取空调房间的 roomId 与 userId，实现免手机号直查。 */
object EnergyInputParser {
    fun parsePhone(text: String): String? = Regex("""(?<!\d)1\d{10}(?!\d)""").find(text.trim())?.value

    fun isStudentId(text: String): Boolean = Regex("""^\d{8,10}$""").matches(text.trim()) && !text.trim().matches(Regex("""^1\d{10}$"""))

    fun parseRoomAndUser(text: String): Pair<String, Int>? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val roomId = extractParam(t, listOf("roomId", "roomid", "room_id"))
        val userIdStr = extractParam(t, listOf("userId", "userid", "user_id"))
        val userId = userIdStr?.toIntOrNull() ?: return null
        if (roomId.isNullOrBlank() || userId <= 0) return null
        return roomId to userId
    }

    private fun extractParam(text: String, keys: List<String>): String? {
        for (k in keys) {
            val m = Regex("""(?:[?&#]|\b)"?$k"?\s*[=:]\s*"?([A-Za-z0-9_-]{1,64})"?""").find(text)
            if (m != null) return m.groupValues[1]
        }
        return null
    }

    fun friendlyError(e: Throwable): String {
        val raw = (e.message ?: "").trim()
        return when {
            raw.contains("Cleartext HTTP", ignoreCase = true) -> "系统拦截了空调平台明文请求（可在网络较好的环境重试，或升级最新版）"
            raw.contains("Unable to resolve host", ignoreCase = true) || raw.contains("UnknownHost", ignoreCase = true) -> "无法解析空调平台域名，请检查网络（建议关闭校园网内网限制或切换移动数据重试）"
            raw.contains("timeout", ignoreCase = true) || raw.contains("timed out", ignoreCase = true) -> "空调平台响应超时，平台高峰时段较拥挤，请稍后重试"
            raw.contains("Failed to connect", ignoreCase = true) || raw.contains("ConnectException", ignoreCase = true) -> "暂时连不上空调平台服务器，可稍后重试或改用移动数据"
            raw.isBlank() -> "空调平台查询失败，请稍后重试"
            else -> raw.take(160)
        }
    }
}

/**
 * 江农智慧能源管理平台（宿舍空调电费）只读查询，不包含任何缴费调用。
 *
 * 上游为遗留的微信 H5 接口，经实测：
 * - 仅支持 HTTP，HTTPS 证书主机名不匹配；
 * - getWechatUserByPass 只接受 GET query（POST 返回 400）。
 * 已通过 network_security_config 仅对该域名精确放行明文。
 * 除手机号绑定外，还支持 roomId + userId 直查（免手机号）。
 */
class JxauEnergyApi(private val base: String = DEFAULT_BASE) {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    companion object {
        const val DEFAULT_BASE = "http://jxnd.czrxdzonline.cn/wechat/wx"

        fun userLookupPath(phone: String): String =
            "/getWechatUserByPass?phone=${URLEncoder.encode(phone, "UTF-8")}&password=x"

        /** 从 6 个月用量响应中提取 (月份标签, 用量kWh) 序列；解析失败返回空列表。 */
        fun parseSixMonth(raw: String?): List<Pair<String, Double>> {
            if (raw.isNullOrBlank()) return emptyList()
            val arr: JSONArray = runCatching {
                val trimmed = raw.trim()
                when {
                    trimmed.startsWith("[") -> JSONArray(trimmed)
                    trimmed.startsWith("{") -> {
                        val o = JSONObject(trimmed)
                        o.optJSONArray("costObj") ?: o.optJSONArray("list") ?: o.optJSONArray("data")
                    }
                    else -> null
                }
            }.getOrNull() ?: return emptyList()
            val out = ArrayList<Pair<String, Double>>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val label = item.optString("costTime").ifBlank { item.optString("month") }.ifBlank { item.optString("time") }
                val use = when {
                    item.has("consumeTotal") && !item.isNull("consumeTotal") -> item.optDouble("consumeTotal", Double.NaN)
                    item.has("electricity") && !item.isNull("electricity") -> item.optDouble("electricity", Double.NaN)
                    item.has("value") && !item.isNull("value") -> item.optDouble("value", Double.NaN)
                    else -> Double.NaN
                }
                if (use.isFinite() && use >= 0.0) out += label to use
            }
            return out.takeLast(6)
        }
    }

    private fun get(path: String): String {
        val conn = try {
            (URL(base + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 MicroMessenger/8.0.49")
            }
        } catch (e: Exception) {
            throw IllegalStateException(EnergyInputParser.friendlyError(e))
        }
        try {
            val code = conn.responseCode
            if (code in 300..399) throw IllegalStateException("电费接口地址已变化")
            if (code == 204) return ""
            val raw = (if (code >= 400) conn.errorStream else conn.inputStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("智慧能源平台返回 HTTP $code")
            return raw.trim()
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(EnergyInputParser.friendlyError(e))
        } finally {
            conn.disconnect()
        }
    }

    fun bind(phone: String): Pair<EnergyUser, List<EnergyRoom>> {
        val p = phone.trim()
        require(p.matches(Regex("1\\d{10}"))) { "空调电费按手机号查询：请输入在「江农智慧能源」公众号绑定的 11 位手机号（学号不能用于该平台）" }
        val userJson = try {
            get(userLookupPath(p))
        } catch (e: Exception) {
            throw IllegalStateException(EnergyInputParser.friendlyError(e))
        }
        if (userJson.isBlank()) throw IllegalStateException("该手机号未在江农智慧能源平台登记，请确认是不是在公众号绑定过的手机号")
        val u = runCatching { JSONObject(userJson) }.getOrElse { throw IllegalStateException("平台返回的用户信息格式异常") }
        val uid = u.optInt("id", 0)
        if (uid <= 0) throw IllegalStateException("平台未返回用户 ID")
        val roomsRaw = get("/findUserRoomList?userId=$uid")
        val list = parseRoomList(roomsRaw)
        if (list.isEmpty()) throw IllegalStateException("账号已找到但尚未绑定房间。请先在「江农智慧能源」微信公众号绑定宿舍后再查")
        return EnergyUser(uid, u.optString("userName"), p) to list
    }

    fun parseRoomList(roomsRaw: String): List<EnergyRoom> {
        val list = mutableListOf<EnergyRoom>()
        if (roomsRaw.isBlank()) return list
        runCatching {
            val arr = JSONArray(roomsRaw)
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                val rid = r.optString("roomId").ifBlank { r.optString("id") }
                if (rid.isNotBlank()) {
                    list += EnergyRoom(
                        roomId = rid,
                        fullName = r.optString("fullName").ifBlank { r.optString("roomName") },
                        roomName = r.optString("roomName"),
                    )
                }
            }
        }
        return list
    }

    /** 免手机号直查：已知 roomId 与 userId 时直接查询余额与用量。 */
    fun summaryByIds(roomId: String, userId: Int, roomNameHint: String = "", costType: Int = 0): EnergySummary {
        require(roomId.isNotBlank() && userId > 0) { "请先填写有效的 roomId 与 userId（可从公众号房间链接中提取）" }
        val hint = roomNameHint.trim().ifBlank { "宿舍 $roomId" }
        return summary(EnergyRoom(roomId, hint, hint), userId, costType)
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
            sixMonth = emptyList(),
        )
    }

    /** 单独拉取近 6 个月趋势（可选增强，不放进 summary 以免影响主查询响应时序）。 */
    fun sixMonth(roomId: String, userId: Int, costType: Int = 0): List<Pair<String, Double>> {
        if (roomId.isBlank() || userId <= 0 || costType !in 0..3) return emptyList()
        return runCatching {
            JxauEnergyApi.parseSixMonth(get("/wechatData/getSixMonthValue?roomId=${enc(roomId)}&userId=$userId&costType=$costType"))
        }.getOrDefault(emptyList())
    }
}
