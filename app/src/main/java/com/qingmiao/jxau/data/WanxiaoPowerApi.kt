package com.qingmiao.jxau.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 完美校园智能水电 H5 接口（江西农业大学 customerCode=284）。
 * 仅查询绑定房间、剩余电量与用量，不调用任何充值/购电接口。
 */
data class WanxiaoRoom(val name: String, val verify: String, val odd: Double, val used: Double, val businessType: String)
data class WanxiaoUsage(val day: String, val weekday: String, val kwh: Double)
data class WanxiaoMeter(
    val roomName: String,
    val roomVerify: String,
    val remainingKwh: Double,
    val todayUse: Double,
    val deviceName: String,
    val deviceMac: String,
    val weekUse: List<WanxiaoUsage>,
)

class WanxiaoPowerApi {
    private val endpoint = "https://xqh5.17wanxiao.com/smartWaterAndElectricityService/SWAEServlet"
    private val ua = "Mozilla/5.0 (Linux; Android 14; REP-AN00 Build/HONORREP-AN00; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/127.0.6533.103 Mobile Safari/537.36 Wanxiao/5.8.6"

    private val stamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSSSSS").withZone(ZoneId.systemDefault())
    private fun timestamp(): String = stamp.format(Instant.now())

    private fun request(param: JSONObject, method: String, extra: Map<String, String> = emptyMap()): JSONObject {
        val form = mutableListOf("param=" + URLEncoder.encode(param.toString(), "UTF-8"), "customercode=284", "method=$method", "command=JBSWaterElecService")
        extra.forEach { (k, v) -> form += "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15_000; readTimeout = 25_000; doOutput = true
            setRequestProperty("User-Agent", ua); setRequestProperty("Accept", "*/*")
            setRequestProperty("Origin", "https://xqh5.17wanxiao.com")
            setRequestProperty("X-Requested-With", "com.newcapec.mobile.ncp")
            setRequestProperty("Referer", "https://xqh5.17wanxiao.com/userwaterelecmini/index.html")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
        }
        conn.outputStream.use { it.write(form.joinToString("&").toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (raw.isBlank()) throw IllegalStateException("完美校园服务返回为空（HTTP ${conn.responseCode}）")
        val outer = runCatching { JSONObject(raw) }.getOrElse { throw IllegalStateException("完美校园返回格式异常") }
        val body = outer.optString("body")
        val inner = runCatching { JSONObject(body) }.getOrNull() ?: throw IllegalStateException(outer.optString("message_").ifBlank { "完美校园响应缺少 body" })
        // 外层 code_=0 只代表网关成功，必须检查内层业务码
        if (inner.optString("result") !in listOf("0", "") || inner.optBoolean("result_", true).not()) {
            val msg = inner.optString("message").ifBlank { inner.optString("_message").ifBlank { inner.optString("exception_") } }
            throw IllegalStateException(msg.ifBlank { "完美校园查询失败（${inner.optInt("code_", -1)}）" })
        }
        return inner
    }

    fun boundRooms(account: String): List<WanxiaoRoom> {
        val acc = account.trim(); require(acc.isNotBlank()) { "请输入学号" }
        val inner = request(JSONObject().put("cmd", "getbindroom").put("account", acc).put("timestamp", timestamp()), "getbindroom")
        val arr = inner.optJSONArray("roomlist") ?: return emptyList()
        val out = mutableListOf<WanxiaoRoom>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val d = o.optJSONArray("detaillist")?.optJSONObject(0) ?: JSONObject()
            out += WanxiaoRoom(o.optString("roomfullname"), o.optString("roomverify"), d.optString("odd").toDoubleOrNull() ?: 0.0, d.optString("use").toDoubleOrNull() ?: 0.0, d.optString("businesstype", "0"))
        }
        return out
    }

    fun meter(account: String, room: WanxiaoRoom): WanxiaoMeter {
        val param = JSONObject().put("cmd", "h5_getstuindexpage").put("roomverify", room.verify).put("account", account.trim()).put("timestamp", timestamp())
        val inner = request(param, "h5_getstuindexpage")
        val mod = inner.optJSONArray("modlist")?.optJSONObject(0) ?: throw IllegalStateException("该房间未返回电表数据")
        val week = mutableListOf<WanxiaoUsage>()
        mod.optJSONArray("weekuselist")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                week += WanxiaoUsage(o.optString("daydate"), o.optString("weekday"), o.optString("dayuse").toDoubleOrNull() ?: o.optDouble("dayuse", 0.0))
            }
        }
        return WanxiaoMeter(inner.optString("roomfullname", room.name), inner.optString("roomverify", room.verify), mod.optString("odd").toDoubleOrNull() ?: 0.0, mod.optString("todayuse").toDoubleOrNull() ?: 0.0, mod.optString("devicename", "电控"), mod.optString("mac"), week)
    }
}
