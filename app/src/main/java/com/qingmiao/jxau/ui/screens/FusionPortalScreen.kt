package com.qingmiao.jxau.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingmiao.jxau.ui.components.HeroIconButton
import com.qingmiao.jxau.ui.components.PageHero
import com.qingmiao.jxau.ui.theme.qmAnimePageBackground

/**
 * 融合门户官方页面壳。登录、验证码、二次验证与 Cookie 全部由学校官方页面处理；
 * 应用不读取或保存密码，只保留 WebView 自己的官方会话。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FusionPortalScreen(onDismiss: () -> Unit, initialUrl: String = "https://portal.jxau.edu.cn/") {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var web by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) { onDispose { web?.apply { stopLoading(); removeAllViews(); destroy() }; web = null } }
    Column(Modifier.fillMaxSize().qmAnimePageBackground()) {
        PageHero("融合门户 · 校园办事", "江西农业大学官方统一认证 · 登录与会话由官方页面管理", onBack = {
            val w = web
            if (w != null && w.canGoBack()) w.goBack() else onDismiss()
        }, trailing = {
            HeroIconButton(Icons.Rounded.Refresh, "刷新官方门户", onClick = { web?.reload() })
        })
        if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.setSupportMultipleWindows(false)
                    settings.userAgentString = settings.userAgentString + " JiangnongHelper/2.4"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) { if (url != null) currentUrl = url }
                        override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean {
                            val u = request.url?.toString().orEmpty()
                            // 官方门户、统一认证及学校域名保持在内置 WebView；其它外部链接交给系统浏览器。
                            val host = request.url?.host.orEmpty().lowercase()
                            if (host.endsWith(".jxau.edu.cn") || host == "jxau.edu.cn" || host.endsWith("wanxiao.com") || host == "17wanxiao.com" || host.contains("wanxiao") || host.contains("alipay.com") || host.contains("qq.com") || host.contains("weixin") || host.contains("wx.qq.com")) return false
                            if (u.startsWith("weixin://") || u.startsWith("alipays://") || u.startsWith("intent://")) {
                                runCatching { view.context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, request.url)) }
                                return true
                            }
                            runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, request.url)) }
                            return true
                        }
                    }
                    webChromeClient = object : WebChromeClient() { override fun onProgressChanged(v: WebView?, newProgress: Int) { progress = newProgress } }
                    web = this
                    loadUrl(initialUrl)
                }
            },
            update = { view -> if (view.url.isNullOrBlank()) view.loadUrl(initialUrl) },
        )
        Text("官方页面加载中…当前地址：${currentUrl.take(72)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp), maxLines = 1)
    }
}
