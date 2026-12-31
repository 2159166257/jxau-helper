package com.qingmiao.jxau.data

import org.json.JSONObject

/** 反馈收件箱与通道常量（纯 JVM 定义，便于单元测试直接校验）。 */
const val AUTHOR_FEEDBACK_EMAIL = "2159166257@qq.com"
const val AUTHOR_FEEDBACK_QQ = "2159166257"
const val FEEDBACK_ISSUES_URL = "https://github.com/2159166257/jxau-helper/issues/new"
const val QQ_MAIL_WEB_URL = "https://mail.qq.com/"
const val WEB3FORMS_SUBMIT_URL = "https://api.web3forms.com/submit"
const val WEB3FORMS_HOME_URL = "https://web3forms.com/"

/** 一键直发防重复冷却：60 秒内只允许成功提交一次。 */
const val FEEDBACK_DIRECT_COOLDOWN_MS = 60_000L

/**
 * 随安装包内置的 Web3Forms Access Key（客户端公开密钥，只用于向开发者邮箱发信，无读信/改站权限）。
 * 留空时用户可在反馈页「直发设置」里本地填写一次，或直接使用下方四种免配置 M1 通道。
 */
const val BUNDLED_WEB3FORMS_ACCESS_KEY = ""

enum class FeedbackCategory(val label: String) {
    LOGIN("登录教务失败 / 报错"),
    TIMETABLE("课表 / 成绩 / 考试不准"),
    CAMPUS("水电 / 充电 / 洗衣 / 校园生活"),
    UPDATE("下载更新 / 安装失败"),
    THEME("二次元主题 / 界面显示异常"),
    CRASH("闪退 / 卡死 / 点了没反应"),
    SUGGESTION("功能建议 / 新需求"),
    OTHER("其他问题"),
}

data class FeedbackDraft(
    val category: FeedbackCategory = FeedbackCategory.LOGIN,
    val description: String = "",
    val contact: String = "",
    val includeDiagnostic: Boolean = true,
    val includeCrashes: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("category", category.name)
        .put("description", description)
        .put("contact", contact)
        .put("includeDiagnostic", includeDiagnostic)
        .put("includeCrashes", includeCrashes)

    companion object {
        fun fromJson(o: JSONObject?): FeedbackDraft {
            if (o == null) return FeedbackDraft()
            val cat = runCatching { FeedbackCategory.valueOf(o.optString("category", FeedbackCategory.OTHER.name)) }
                .getOrDefault(FeedbackCategory.OTHER)
            return FeedbackDraft(
                category = cat,
                description = o.optString("description").orEmpty().take(4000),
                contact = o.optString("contact").orEmpty().take(120),
                includeDiagnostic = o.optBoolean("includeDiagnostic", true),
                includeCrashes = o.optBoolean("includeCrashes", true),
            )
        }
    }
}

data class FeedbackUiState(
    val draft: FeedbackDraft = FeedbackDraft(),
    val customAccessKey: String = "",
    val sending: Boolean = false,
    val resultMessage: String? = null,
    val resultOk: Boolean = false,
    val lastDirectSubmitAt: Long = 0L,
)

data class FeedbackSendResult(val ok: Boolean, val message: String)

object FeedbackBuilder {
    private val uuidRegex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private val emailRegex = Regex("^[^@\\s]{1,64}@[^@\\s]{1,190}\\.[^@\\s]{2,24}$")
    private const val MAX_DESCRIPTION = 4000
    private const val MAX_DIAGNOSTIC_CHARS = 14_000

    fun isValidAccessKey(key: String): Boolean = uuidRegex.matches(key.trim())

    fun isEmail(value: String): Boolean = emailRegex.matches(value.trim())

    /** 返回 null 表示可提交，否则返回中文校验提示。 */
    fun validate(draft: FeedbackDraft): String? {
        val desc = draft.description.trim()
        if (desc.length < 4) return "请至少写 4 个字描述遇到的问题（例如：登录提示验证码错误）"
        if (desc.length > MAX_DESCRIPTION) return "问题描述请控制在 $MAX_DESCRIPTION 字以内"
        if (draft.contact.length > 120) return "联系方式太长，请控制在 120 字以内"
        return null
    }

    fun buildSubject(draft: FeedbackDraft, versionName: String): String =
        "[江农helper反馈] ${draft.category.label} - v${versionName.removePrefix("v")}".take(120)

    fun buildFullBody(draft: FeedbackDraft, versionName: String, versionCode: Int, diagnosticText: String?): String {
        val sb = StringBuilder()
        sb.appendLine("【问题分类】${draft.category.label}")
        sb.appendLine("【应用版本】v${versionName.removePrefix("v")} ($versionCode)")
        sb.appendLine("【联系方式】${draft.contact.trim().ifBlank { "未填写" }}")
        sb.appendLine()
        sb.appendLine("【问题描述】")
        sb.appendLine(draft.description.trim())
        if (draft.includeDiagnostic && !diagnosticText.isNullOrBlank()) {
            val safe = LogSanitizer.mask(diagnosticText).let {
                if (it.length > MAX_DIAGNOSTIC_CHARS) it.take(MAX_DIAGNOSTIC_CHARS) + "\n…（诊断摘要过长已截断）" else it
            }
            sb.appendLine()
            sb.appendLine("—— 以下为自动附带的已脱敏诊断摘要（已隐藏学号与敏感凭证） ——")
            sb.appendLine(safe.trim())
        }
        return sb.toString().trim()
    }

    /** RFC 3986 百分号编码（空格编码为 %20 而不是 +，避免部分邮件客户端把正文显示成带加号的乱码）。 */
    fun percentEncode(value: String): String {
        val unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val sb = StringBuilder(value.length + 32)
        for (b in value.toByteArray(Charsets.UTF_8)) {
            val ch = (b.toInt() and 0xFF).toChar()
            if (ch in unreserved) sb.append(ch)
            else sb.append('%').append(String.format(java.util.Locale.US, "%02X", b.toInt() and 0xFF))
        }
        return sb.toString()
    }

    /**
     * 构造 mailto 链接；返回 (链接, 是否因长度限制改用了精简正文)。
     * 部分邮件客户端对 mailto URL 有约 8K 的长度上限，超限自动降级为精简正文并提示从剪贴板粘贴。
     */
    fun mailtoUriString(subject: String, fullBody: String, compactBody: String, maxLength: Int = 6800): Pair<String, Boolean> {
        fun build(body: String) = "mailto:$AUTHOR_FEEDBACK_EMAIL?subject=${percentEncode(subject)}&body=${percentEncode(body)}"
        val full = build(fullBody)
        if (full.length <= maxLength) return full to false
        return build(compactBody) to true
    }

    /** 构造 GitHub Issues 预填链接；超长时降级精简正文，防止浏览器或 GitHub 拒绝超长 query。 */
    fun githubIssueUrl(subject: String, fullBody: String, compactBody: String, maxLength: Int = 6400): Pair<String, Boolean> {
        fun build(body: String) = "$FEEDBACK_ISSUES_URL?title=${percentEncode(subject)}&body=${percentEncode(body)}"
        val full = build(fullBody)
        if (full.length <= maxLength) return full to false
        return build(compactBody) to true
    }

    fun buildCompactBody(draft: FeedbackDraft, versionName: String, versionCode: Int, hint: String): String = buildString {
        appendLine("【问题分类】${draft.category.label}")
        appendLine("【应用版本】v${versionName.removePrefix("v")} ($versionCode)")
        appendLine("【联系方式】${draft.contact.trim().ifBlank { "未填写" }}")
        appendLine()
        appendLine(draft.description.trim())
        appendLine()
        appendLine("（注：$hint）")
    }.trim()

    /** Web3Forms JSON 负载：message 为完整正文；contact 非邮箱时回退发件人 email 以保证表单校验通过。 */
    fun web3FormsPayload(
        accessKey: String,
        draft: FeedbackDraft,
        versionName: String,
        versionCode: Int,
        fullBody: String,
    ): JSONObject {
        val contact = draft.contact.trim()
        val replyEmail = if (isEmail(contact)) contact else AUTHOR_FEEDBACK_EMAIL
        return JSONObject()
            .put("access_key", accessKey.trim())
            .put("subject", buildSubject(draft, versionName))
            .put("from_name", "江农helper 用户反馈")
            .put("message", fullBody)
            .put("email", replyEmail)
            .put("replyto", replyEmail)
            .put("category", draft.category.label)
            .put("contact", contact.ifBlank { "未填写" })
            .put("app_version", "v${versionName.removePrefix("v")} ($versionCode)")
            .put("botcheck", false)
    }

    fun parseWeb3FormsResponse(httpCode: Int, body: String): FeedbackSendResult {
        val json = runCatching { JSONObject(body) }.getOrNull()
        val successVal = json?.opt("success")
        val success = httpCode in 200..299 && (successVal == true || successVal?.toString() == "true")
        if (success) return FeedbackSendResult(true, "已直发到作者邮箱（$AUTHOR_FEEDBACK_EMAIL），感谢你的反馈！")
        val rawMsg = json?.optString("message").orEmpty()
        val friendly = when {
            rawMsg.contains("access_key", ignoreCase = true) || rawMsg.contains("form_id", ignoreCase = true) ||
                rawMsg.contains("Invalid", ignoreCase = true) && rawMsg.contains("key", ignoreCase = true) ->
                "直发密钥无效或未激活，请核对密钥或改用下方免配置通道"
            httpCode == 429 || rawMsg.contains("rate", ignoreCase = true) || rawMsg.contains("too many", ignoreCase = true) ->
                "提交过于频繁（服务器限流），请 1 分钟后再试或使用下方免配置通道"
            httpCode == 403 && rawMsg.contains("domain", ignoreCase = true) ->
                "该密钥开启了域名白名单限制，无法从手机 App 直发，请关闭域名限制或使用下方通道"
            httpCode in 500..599 -> "直发服务器暂时繁忙（HTTP $httpCode），请稍后重试或使用下方通道"
            rawMsg.isNotBlank() -> "直发未通过：${LogSanitizer.mask(rawMsg.take(90))}"
            else -> "直发未成功（HTTP $httpCode）"
        }
        return FeedbackSendResult(false, friendly)
    }

    fun cooldownRemainingMs(lastSubmitAt: Long, now: Long, cooldownMs: Long = FEEDBACK_DIRECT_COOLDOWN_MS): Long {
        if (lastSubmitAt <= 0L || now < lastSubmitAt) return 0L
        return (lastSubmitAt + cooldownMs - now).coerceAtLeast(0L)
    }
}
