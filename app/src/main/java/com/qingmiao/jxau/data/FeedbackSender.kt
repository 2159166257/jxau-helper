package com.qingmiao.jxau.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** 反馈直发网络请求与附件落盘（Android 侧薄封装，文案与解析逻辑均在纯 JVM 的 [FeedbackBuilder]）。 */
class FeedbackSender(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun sendDirect(
        accessKey: String,
        draft: FeedbackDraft,
        diagnosticText: String?,
        versionName: String,
        versionCode: Int,
    ): FeedbackSendResult = withContext(Dispatchers.IO) {
        val fullBody = FeedbackBuilder.buildFullBody(draft, versionName, versionCode, diagnosticText)
        val payload = FeedbackBuilder.web3FormsPayload(accessKey, draft, versionName, versionCode, fullBody)
        try {
            val req = Request.Builder()
                .url(WEB3FORMS_SUBMIT_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "JiangnongHelper/$versionName (Android)")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string()?.take(64 * 1024).orEmpty()
                FeedbackBuilder.parseWeb3FormsResponse(resp.code, text)
            }
        } catch (e: SocketTimeoutException) {
            FeedbackSendResult(false, "直发请求超时，当前网络较慢或无法连接外部服务")
        } catch (e: UnknownHostException) {
            FeedbackSendResult(false, "无法连接直发服务器（域名解析失败，请检查网络或流量/Wi-Fi 开关）")
        } catch (e: ConnectException) {
            FeedbackSendResult(false, "无法连接直发服务器，请切换网络后重试")
        } catch (e: SSLException) {
            FeedbackSendResult(false, "安全连接建立失败，请检查系统时间是否正确或切换网络")
        } catch (e: Exception) {
            FeedbackSendResult(false, "直发网络异常：${friendlyErrorText(e, "请稍后重试")}")
        }
    }

    /** 把脱敏诊断报告写入 cacheDir/feedback（已在 file_paths.xml 注册），供邮件/分享附带 .txt 附件。 */
    fun writeDiagnosticFile(text: String): File {
        val dir = File(context.cacheDir, "feedback").apply { mkdirs() }
        cleanOldFiles(dir)
        val out = File(dir, "jxau-feedback-diagnostic-${System.currentTimeMillis()}.txt")
        out.writeText(text, Charsets.UTF_8)
        return out
    }

    /** 把用户选择的截图复制到私有缓存目录并通过 FileProvider 授权，避免部分邮件客户端读不到原图权限。 */
    fun stageImageAttachments(sourceUris: List<Uri>): List<File> {
        val dir = File(context.cacheDir, "feedback").apply { mkdirs() }
        cleanOldFiles(dir)
        val out = mutableListOf<File>()
        for (uri in sourceUris.distinct().take(4)) {
            try {
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                val ext = when {
                    mime.contains("png", ignoreCase = true) -> ".png"
                    mime.contains("webp", ignoreCase = true) -> ".webp"
                    else -> ".jpg"
                }
                val dest = File(dir, "screenshot-${System.currentTimeMillis()}-${out.size + 1}$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        val buf = ByteArray(32 * 1024)
                        var copied = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            copied += n
                            if (copied > 12L * 1024 * 1024) throw IllegalArgumentException("图片过大")
                            output.write(buf, 0, n)
                        }
                    }
                } ?: continue
                if (dest.length() > 0L) out += dest else dest.delete()
            } catch (_: Exception) {
                // 单张图片读取失败不影响其余附件
            }
        }
        return out
    }

    fun toProviderUris(files: List<File>): List<Uri> = files.mapNotNull { f ->
        runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f) }.getOrNull()
    }

    private fun cleanOldFiles(dir: File) {
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { f ->
            if (f.isFile && now - f.lastModified() > 24L * 60 * 60 * 1000) runCatching { f.delete() }
        }
    }
}
