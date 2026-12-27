package com.qingmiao.jxau.data

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 用户主动开启的只读镜像：仅当官方慧生活798（com.cloudora.android）在屏幕上显示时，
 * 读取可见文字并保存到本机；不执行点击、出水、支付，也不采集其他应用。
 */
class HuishuiAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != PACKAGE) return
        val root = rootInActiveWindow ?: return
        val texts = LinkedHashSet<String>()
        collect(root, texts, 0)
        if (texts.size < 2) return
        val arr = JSONArray(); texts.forEach { arr.put(it.take(240)) }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString("lines", arr.toString())
            .putLong("timestamp", System.currentTimeMillis()).apply()
    }

    private fun collect(node: AccessibilityNodeInfo?, out: MutableSet<String>, depth: Int) {
        if (node == null || depth > 40 || out.size > 180) return
        val t = node.text?.toString()?.trim().orEmpty()
        if (t.isNotEmpty()) out += t
        val d = node.contentDescription?.toString()?.trim().orEmpty()
        if (d.isNotEmpty() && d != t) out += d
        for (i in 0 until node.childCount) collect(node.getChild(i), out, depth + 1)
    }

    override fun onInterrupt() = Unit
    companion object {
        const val PACKAGE = "com.cloudora.android"
        const val PREFS = "huishui_mirror"
        fun formatTime(ms: Long): String = if (ms <= 0) "" else SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date(ms))
        fun isEnabled(context: Context): Boolean = runCatching {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val target = "${context.packageName}/${HuishuiAccessibilityService::class.java.name}"
            TextUtils.SimpleStringSplitter(':').apply { setString(enabled) }.any { it.equals(target, ignoreCase = true) }
        }.getOrDefault(false)
    }
}
