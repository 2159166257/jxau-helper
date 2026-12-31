package com.qingmiao.jxau.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * 统一的外部跳转与分享入口：任何 startActivity / openUri 失败都必须给用户明确中文反馈，
 * 杜绝 `runCatching { ... }` 静默吞掉 ActivityNotFoundException 导致的「点了没反应」。
 */
object ExternalOpen {
    fun toast(context: Context, message: String) {
        runCatching { Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show() }
    }

    fun openUrl(context: Context, rawUrl: String, onNotice: ((String) -> Unit)? = null): Boolean {
        val url = rawUrl.trim()
        val lower = url.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://") && !lower.startsWith("mailto:") && !lower.startsWith("tel:")) {
            val msg = "链接格式不受支持，已为你复制链接"
            if (lower.isNotBlank()) copyText(context, "链接", url)
            notify(context, if (lower.isNotBlank()) msg else "链接为空，无法打开", onNotice)
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            val msg = if (lower.startsWith("mailto:")) "未找到可用的邮件应用，请改用 QQ 邮箱网页版或复制邮箱地址"
            else "未找到可打开链接的应用（请确认已安装浏览器），已为你复制链接"
            if (!lower.startsWith("mailto:")) copyText(context, "链接", url)
            notify(context, msg, onNotice)
            false
        } catch (e: Exception) {
            notify(context, "无法打开链接：${friendlyErrorText(e, "请稍后重试或复制链接到浏览器")}", onNotice)
            false
        }
    }

    fun shareText(context: Context, text: String, chooserTitle: String, subject: String? = null, onNotice: ((String) -> Unit)? = null): Boolean {
        return try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                if (!subject.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            }
            val chooser = Intent.createChooser(send, chooserTitle).apply {
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            copyText(context, "分享内容", text)
            notify(context, "未找到可分享的应用，完整内容已复制到剪贴板", onNotice)
            false
        }
    }

    fun copyText(context: Context, label: String, text: String): Boolean = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)

    /**
     * M1 邮件 App 唤起：优先 ACTION_SENDTO mailto（带收件人/主题/正文），若附带截图或诊断 txt 则走
     * ACTION_SEND(_MULTIPLE) + FileProvider；所有方式都预先复制完整反馈单到剪贴板兜底，返回给用户的说明文案。
     */
    fun launchFeedbackEmail(
        context: Context,
        subject: String,
        fullBody: String,
        compactBody: String,
        mailtoUriString: String,
        attachments: List<Uri> = emptyList(),
    ): String {
        copyText(context, "江农helper反馈内容", "收件人：$AUTHOR_FEEDBACK_EMAIL\n主题：$subject\n\n$fullBody")

        fun baseIntent(action: String): Intent = Intent(action).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(AUTHOR_FEEDBACK_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, fullBody)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val attempts = mutableListOf<Intent>()
        if (attachments.isEmpty()) {
            attempts += Intent(Intent.ACTION_SENDTO, Uri.parse(mailtoUriString)).apply {
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else if (attachments.size == 1) {
            attempts += baseIntent(Intent.ACTION_SEND).apply {
                setData(Uri.parse("mailto:"))
                type = "message/rfc822"
                putExtra(Intent.EXTRA_STREAM, attachments.first())
                clipData = ClipData.newRawUri("附件", attachments.first())
            }
        } else {
            attempts += baseIntent(Intent.ACTION_SEND_MULTIPLE).apply {
                setData(Uri.parse("mailto:"))
                type = "message/rfc822"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(attachments))
                clipData = ClipData.newRawUri("附件1", attachments.first()).apply {
                    attachments.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
            }
        }
        // 兜底再试一次不带附件的 mailto（某些定制 ROM 邮件客户端只响应 SENDTO）
        attempts += Intent(Intent.ACTION_SENDTO, Uri.parse(mailtoUriString)).apply {
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        for (intent in attempts) {
            try {
                context.startActivity(intent)
                return if (attachments.isNotEmpty()) {
                    "已唤起邮件应用（收件人已填 $AUTHOR_FEEDBACK_EMAIL）。如收件人或正文未自动填入，可直接粘贴剪贴板中的完整内容后发送"
                } else {
                    "已唤起邮件应用，收件人已填 $AUTHOR_FEEDBACK_EMAIL（完整正文也已复制到剪贴板，若被截断可直接粘贴）"
                }
            } catch (_: Exception) {
                // 继续尝试下一个候选 Intent
            }
        }
        return "本机未找到可用的邮件 App。完整反馈单和邮箱地址已复制到剪贴板，请打开 QQ 邮箱网页版或任意邮箱粘贴发送"
    }

    private fun notify(context: Context, msg: String, onNotice: ((String) -> Unit)?) {
        if (onNotice != null) onNotice(msg) else toast(context, msg)
    }
}
