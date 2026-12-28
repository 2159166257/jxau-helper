package com.qingmiao.jxau.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * 系统 DNS 解析失败时回退阿里公共 DNS 的 DoH（IP 直连，不依赖二次域名解析）。
 * 解决部分校园网/代理/VPN 环境下默认 DNS 对云缴费网关返回空应答导致"未知主机"的问题。
 */
object AlidnsDohDns : Dns {
    private val system: Dns = Dns.SYSTEM
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val first = runCatching { system.lookup(hostname) }.getOrDefault(emptyList())
        if (first.isNotEmpty()) return first
        val doh = lookupDoh(hostname)
        if (doh.isNotEmpty()) return doh
        throw UnknownHostException(hostname)
    }

    private fun lookupDoh(hostname: String): List<InetAddress> {
        for (base in listOf("https://223.5.5.5/resolve", "https://1.12.12.12/resolve")) {
            try {
                val url = "$base?name=$hostname&type=A"
                client.newCall(Request.Builder().url(url).header("Accept", "application/dns-json").build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    val o = JSONObject(body)
                    if (o.optInt("Status", -1) != 0) return@use
                    val arr = o.optJSONArray("Answer") ?: return@use
                    val out = mutableListOf<InetAddress>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        if (item.optInt("type") == 1) {
                            runCatching { InetAddress.getByName(item.optString("data")) }.getOrNull()?.let { out += it }
                        }
                    }
                    if (out.isNotEmpty()) return out
                }
            } catch (_: Exception) {
                // 继续尝试备用 DoH 地址
            }
        }
        return emptyList()
    }
}
