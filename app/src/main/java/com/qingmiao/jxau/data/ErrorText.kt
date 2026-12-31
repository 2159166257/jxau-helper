package com.qingmiao.jxau.data

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * 通用异常转中文用户可读提示：保留中文业务提示（经脱敏），把纯英文 Socket/JSON/SSL 异常
 * 映射为可行动的中文建议，避免在 UI 直接暴露 `Failed to connect to /...` 等英文栈摘要。
 */
fun friendlyErrorText(e: Throwable, defaultMessage: String = "操作未完成，请稍后重试"): String {
    val raw = e.message.orEmpty().trim()
    return when {
        e is SocketTimeoutException || raw.contains("timeout", ignoreCase = true) || raw.contains("timed out", ignoreCase = true) ->
            "网络请求超时，当前网络较慢或服务器未响应，请稍后重试"
        e is UnknownHostException || raw.contains("Unable to resolve host", ignoreCase = true) ->
            "无法连接服务器（网络解析失败），请检查网络或确认已连接校园网"
        e is ConnectException || raw.contains("Failed to connect", ignoreCase = true) ->
            "无法连接服务器，请确认网络畅通（校内平台需校园网或 WebVPN）后重试"
        e is SSLException ->
            "安全连接建立失败，请检查手机系统时间是否正确或切换网络重试"
        raw.contains("HTTP 401") || raw.contains("HTTP 403") ->
            "登录状态已失效或访问受限，请重新登录后再试"
        raw.contains("HTTP 500") || raw.contains("HTTP 502") || raw.contains("HTTP 503") || raw.contains("HTTP 504") ->
            "对方服务器暂时繁忙或维护中，请稍后再试"
        raw.contains("JSONException") || raw.contains("Value ") && raw.contains("of type") || raw.contains("Expected ") ->
            "服务器返回的数据格式有变化，可能正在维护，请稍后再试"
        raw.isNotBlank() && raw.any { it.code in 0x4E00..0x9FFF } ->
            LogSanitizer.mask(raw.take(120))
        else -> defaultMessage
    }
}
