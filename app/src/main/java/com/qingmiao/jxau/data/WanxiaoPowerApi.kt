package com.qingmiao.jxau.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 完美校园智能水电 H5 接口（江西农业大学 customerCode=284）。
 * 走 SWAEEncryptServlet：AES-128-ECB/PKCS7 加密 jmData 表单通道，密钥由 timestamp + randomStr 动态派生。
 * 仅查询绑定房间、剩余电量与用量，不调用任何充值/购电接口。
 */
data class WanxiaoRoom(val name: String, val verify: String, val odd: Double, val used: Double, val businessType: String)
data class WanxiaoUsage(val day: String, val weekday: String, val kwh: Double)

/** 同一房间内的单块表计（modlist 的一项）。 */
data class WanxiaoMeterDetail(
    val name: String,
    val accode: String,
    val remainingKwh: Double,
    val todayUse: Double,
    val deviceMac: String,
    val weekUse: List<WanxiaoUsage>,
)

data class WanxiaoMeter(
    val roomName: String,
    val roomVerify: String,
    val remainingKwh: Double,
    val todayUse: Double,
    val deviceName: String,
    val deviceMac: String,
    val weekUse: List<WanxiaoUsage>,
    /** 房间内全部表计，第一项即主电表；仅旧响应单表时可为空。 */
    val meters: List<WanxiaoMeterDetail> = emptyList(),
)

class WanxiaoPowerApi(
    private val endpoint: String = ENCRYPT_ENDPOINT,
    private val now: () -> Long = System::currentTimeMillis,
    private val randomStr: () -> String = { defaultRandomStr() },
) {
    private val ua = "Mozilla/5.0 (Linux; Android 14; REP-AN00 Build/HONORREP-AN00; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/127.0.6533.103 Mobile Safari/537.36 Wanxiao/5.8.6"

    companion object {
        const val ENCRYPT_ENDPOINT = "https://xqh5.17wanxiao.com/smartWaterAndElectricityService/SWAEEncryptServlet"
        const val LEGACY_ENDPOINT = "https://xqh5.17wanxiao.com/smartWaterAndElectricityService/SWAEServlet"
        const val CUSTOMER_CODE = "284"
        const val COMMAND = "JBSWaterElecService"
        private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private val RANDOM = SecureRandom()

        fun defaultRandomStr(): String = buildString(10) { repeat(10) { append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]) } }

        /**
         * 复刻 H5 deriveKey：逐位累加 (10*n + d) % 8，奇数取时间戳前 6 位、偶数取后 6 位，再拼 10 位随机串，得到 16 字节 AES key。
         */
        fun deriveKey(timestamp: String, randomStr: String): String {
            var n = 0
            for (ch in timestamp) if (ch in '0'..'9') n = (10 * n + (ch - '0')) % 8
            val prefix = if (n % 2 == 1) timestamp.take(6) else timestamp.takeLast(6)
            return prefix + randomStr
        }

        fun encrypt(plain: String, key: String): String {
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.US_ASCII), "AES"))
            return Base64.getEncoder().encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
        }

        fun decrypt(cipherB64: String, key: String): String {
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.US_ASCII), "AES"))
            return String(cipher.doFinal(Base64.getDecoder().decode(cipherB64)), Charsets.UTF_8)
        }
    }

    private fun post(form: String): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15_000; readTimeout = 25_000; doOutput = true
            setRequestProperty("User-Agent", ua); setRequestProperty("Accept", "*/*")
            setRequestProperty("Origin", "https://xqh5.17wanxiao.com")
            setRequestProperty("X-Requested-With", "com.newcapec.mobile.ncp")
            setRequestProperty("Referer", "https://xqh5.17wanxiao.com/userwaterelecmini/index.html")
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
        }
        conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (raw.isBlank()) throw IllegalStateException("完美校园服务返回为空（HTTP ${conn.responseCode}）")
        return raw
    }

    /** 发送加密请求并解出内层业务 JSON；异常信息已转为用户可读文案。 */
    private fun request(param: JSONObject, method: String): JSONObject {
        val ts = now().toString()
        val rnd = randomStr()
        val plain = JSONObject()
            .put("param", param.toString())
            .put("customercode", CUSTOMER_CODE)
            .put("method", method)
            .put("command", COMMAND)
        val jmData = encrypt(plain.toString(), deriveKey(ts, rnd))
        val form = listOf(
            "jmData=" + URLEncoder.encode(jmData, "UTF-8"),
            "randomStr=" + URLEncoder.encode(rnd, "UTF-8"),
            "timestamp=" + URLEncoder.encode(ts, "UTF-8"),
            "method=" + URLEncoder.encode(method, "UTF-8"),
        ).joinToString("&")
        val outer = runCatching { JSONObject(post(form)) }.getOrElse { throw IllegalStateException("完美校园返回格式异常") }
        val envelopeRaw = if (outer.has("jmData")) {
            val respTs = outer.optString("timestamp")
            val respRnd = outer.optString("randomStr")
            runCatching { decrypt(outer.optString("jmData"), deriveKey(respTs, respRnd)) }.getOrElse { throw IllegalStateException("完美校园响应解密失败") }
        } else outer.toString()
        val envelope = runCatching { JSONObject(envelopeRaw) }.getOrElse { throw IllegalStateException("完美校园响应缺少 body") }
        if (envelope.optBoolean("result_", true).not() || envelope.optInt("code_", 0) != 0) {
            throw IllegalStateException(envelope.optString("message_").ifBlank { "完美校园服务暂时不可用" })
        }
        val body = envelope.optString("body")
        if (body.isBlank()) throw IllegalStateException(envelope.optString("message_").ifBlank { "完美校园响应缺少 body" })
        val inner = runCatching { JSONObject(body) }.getOrElse { throw IllegalStateException("完美校园返回格式异常") }
        val code = inner.optInt("code_", 0)
        val result = inner.optString("result")
        val ok = inner.optBoolean("result_", true) && (result in listOf("0", "", "true")) && code == 0
        if (!ok) throw IllegalStateException(describeError(inner, code, result))
        return inner
    }

    private fun describeError(inner: JSONObject, code: Int, result: String): String {
        val msg = inner.optString("message").ifBlank { inner.optString("_message").ifBlank { inner.optString("message_").ifBlank { inner.optString("exception_") } } }
        return when {
            code == 9004 || msg.contains("circuit breaker", ignoreCase = true) || msg.contains("熔断") -> "完美校园服务繁忙（熔断保护中），请稍后重试"
            code == 8099 || msg.contains("body格式错误") -> "完美校园服务返回异常（8099），请稍后重试"
            code == 8003 || msg.contains("命令验证失败") -> "完美校园接口校验失败（8003），请稍后重试"
            result == "-20003" || msg.contains("account不存在") -> "未找到该学号对应的完美校园账号，请检查学号是否正确"
            msg.contains("方法不存在") -> "完美校园暂未开通该学校的智能水电查询，请稍后重试"
            msg.isNotBlank() -> msg
            code != 0 -> "完美校园查询失败（$code）"
            else -> "完美校园查询失败，请稍后重试"
        }
    }

    fun boundRooms(account: String): List<WanxiaoRoom> {
        val acc = account.trim(); require(acc.isNotBlank()) { "请输入学号" }
        val inner = request(JSONObject().put("cmd", "getbindroom").put("account", acc).put("timestamp", now().toString()), "getbindroom")
        val out = mutableListOf<WanxiaoRoom>()
        val existFlag = inner.optInt("existflag", -1)
        val arr = inner.optJSONArray("roomlist")
        if (existFlag == 1 || (existFlag == -1 && arr == null && inner.has("roomverify"))) {
            parseRoom(inner)?.let { out += it }
        } else if (arr != null) {
            for (i in 0 until arr.length()) parseRoom(arr.optJSONObject(i) ?: continue)?.let { out += it }
        }
        return out
    }

    private fun parseRoom(o: JSONObject): WanxiaoRoom? {
        val verify = o.optString("roomverify")
        val name = o.optString("roomfullname")
        if (verify.isBlank() && name.isBlank()) return null
        val details = o.optJSONArray("detaillist")
        var picked: JSONObject? = null
        if (details != null) {
            for (i in 0 until details.length()) {
                val d = details.optJSONObject(i) ?: continue
                if (d.optString("businesstype", "0") == "0") { picked = d; break }
                if (picked == null) picked = d
            }
        }
        val d = picked ?: JSONObject()
        return WanxiaoRoom(name, verify, d.optString("odd").toDoubleOrNull() ?: 0.0, d.optString("use").toDoubleOrNull() ?: 0.0, d.optString("businesstype", "0"))
    }

    fun meter(account: String, room: WanxiaoRoom): WanxiaoMeter {
        val param = JSONObject().put("cmd", "h5_getstuindexpage").put("roomverify", room.verify).put("account", account.trim()).put("timestamp", now().toString())
        val inner = request(param, "h5_getstuindexpage")
        val mods = inner.optJSONArray("modlist")
        if (mods == null || mods.length() == 0) throw IllegalStateException("该房间未返回电表数据")
        val parsed = mutableListOf<WanxiaoMeterDetail>()
        var primaryIndex = -1
        for (i in 0 until mods.length()) {
            val mod = mods.optJSONObject(i) ?: continue
            val accode = mod.optString("accode")
            val declared = mod.optString("businesstype")
            val isElec = accode.contains("51101") || accode.contains("51102") ||
                (accode.isBlank() && (declared.isBlank() || declared == "0"))
            if (isElec && primaryIndex < 0) primaryIndex = parsed.size
            val week = mutableListOf<WanxiaoUsage>()
            mod.optJSONArray("weekuselist")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val w = arr.optJSONObject(j) ?: continue
                    val day = w.optString("date").ifBlank { w.optString("daydate") }
                    val kwh = w.optString("use").toDoubleOrNull() ?: w.optString("dayuse").toDoubleOrNull() ?: w.optDouble("use", 0.0)
                    week += WanxiaoUsage(day, w.optString("weekday"), kwh)
                }
            }
            parsed += WanxiaoMeterDetail(
                name = mod.optString("devicename").ifBlank { mod.optString("accname").ifBlank { "智能电表" } },
                accode = accode,
                remainingKwh = mod.optString("odd").toDoubleOrNull() ?: 0.0,
                todayUse = mod.optString("todayuse").toDoubleOrNull() ?: 0.0,
                deviceMac = mod.optString("mac"),
                weekUse = week,
            )
        }
        if (parsed.isEmpty()) throw IllegalStateException("该房间未返回电表数据")
        val idx = if (primaryIndex >= 0) primaryIndex else 0
        val primary = parsed[idx]
        // 电表排在前面：主电表 → 其余电表 → 水表等非电表
        val rest = parsed.filterIndexed { i, _ -> i != idx }
        val elecRest = rest.filter { it.accode.contains("51101") || it.accode.contains("51102") }
        val otherRest = rest.filter { it !in elecRest }
        val ordered = listOf(primary) + elecRest + otherRest
        return WanxiaoMeter(
            roomName = inner.optString("roomfullname").ifBlank { room.name },
            roomVerify = inner.optString("roomverify").ifBlank { room.verify },
            remainingKwh = primary.remainingKwh,
            todayUse = primary.todayUse,
            deviceName = primary.name,
            deviceMac = primary.deviceMac,
            weekUse = primary.weekUse,
            meters = ordered,
        )
    }
}
