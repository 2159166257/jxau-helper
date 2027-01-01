package com.qingmiao.jxau

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import com.qingmiao.jxau.data.NotificationCenter
import com.qingmiao.jxau.ui.AppViewModel
import com.qingmiao.jxau.ui.QingmiaoApp
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private val pendingRoute = mutableStateOf<String?>(null)

    /** 将系统深链 jxau://... 转换为 QingmiaoApp.openRouteKey 可识别的内部路由串。 */
    internal fun resolveRouteFromIntent(source: Intent?): String? {
        source?.getStringExtra(NotificationCenter.EXTRA_ROUTE)?.takeIf { it.isNotBlank() }?.let { return it }
        val uri: Uri = source?.data ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "https" || scheme == "http") {
            val host = uri.host?.lowercase().orEmpty()
            if (host == "2159166257.github.io" && uri.path.orEmpty().startsWith("/jxau-helper/import.html")) {
                val code = uri.getQueryParameter("code")
                return if (!code.isNullOrBlank()) "friends?code=" + URLEncoder.encode(code, "UTF-8") else "friends"
            }
            return null
        }
        if (scheme != "jxau") return null
        val host = uri.host?.lowercase().orEmpty()
        return when (host) {
            "schedule" -> {
                val code = uri.getQueryParameter("code")
                if (!code.isNullOrBlank()) "friends?code=" + URLEncoder.encode(code, "UTF-8") else "friends"
            }
            "split" -> {
                "split_bill?share=" + URLEncoder.encode(uri.toString(), "UTF-8")
            }
            "" -> null
            else -> {
                // 通用 jxau://<routeKey> 深链，仅放行安全字符避免注入；透传白名单格式的查询参数（如 scan=1、openQr=1）
                val clean = host.filter { it.isLetterOrDigit() || it == '_' }
                if (clean.isBlank()) null else {
                    val safeKey = Regex("^[A-Za-z_]{1,24}$")
                    val qs = uri.queryParameterNames
                        .filter { it.matches(safeKey) }
                        .sorted()
                        .mapNotNull { k ->
                            val v = uri.getQueryParameter(k) ?: return@mapNotNull null
                            if (v.length > 600) return@mapNotNull null
                            "$k=" + URLEncoder.encode(v, "UTF-8")
                        }
                        .joinToString("&")
                    if (qs.isNotEmpty()) "$clean?$qs" else clean
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingRoute.value = resolveRouteFromIntent(intent)
        enableEdgeToEdge()
        setContent {
            QingmiaoApp(
                vm = viewModel,
                route = pendingRoute.value,
                onRouteConsumed = { pendingRoute.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute.value = resolveRouteFromIntent(intent)
    }
}
