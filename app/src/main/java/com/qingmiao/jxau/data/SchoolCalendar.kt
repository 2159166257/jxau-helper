package com.qingmiao.jxau.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SchoolCalendarEvent(
    val id: String,
    val title: String,
    val startDate: String,
    val endDate: String = "",
    val kind: String = "holiday", // holiday / exam / term / milestone
    val note: String = "",
)

data class CalendarCountdown(
    val event: SchoolCalendarEvent,
    val daysUntil: Long,
    val daysRemaining: Long,
    val status: String, // upcoming / ongoing
) {
    val headline: String
        get() = when (status) {
            "ongoing" -> when {
                daysRemaining <= 0L && event.endDate.isBlank() -> "就是今天"
                daysRemaining <= 0L -> "最后一天"
                else -> "进行中 · 剩 $daysRemaining 天"
            }
            else -> if (daysUntil == 0L) "就是今天" else "还有 $daysUntil 天"
        }
}

/**
 * 江西农业大学 2026-2027 学年校历（教务处 2026-05-20 官方发布）。
 * 原图打包进应用保证离线可看，同时支持联网刷新官方最新原图与外链原网页。
 */
object SchoolCalendar {
    const val SOURCE_PAGE_URL = "https://jwc.jxau.edu.cn/info/1471/14561.htm"
    const val COVER_IMAGE_URL = "https://jwc.jxau.edu.cn/__local/9/C5/5D/DB07D7C64ADF58226C1F887D32B_38BB6186_2D3E1.jpg"
    const val INNER_IMAGE_URL = "https://jwc.jxau.edu.cn/__local/8/0F/51/75460CDF72A83615688DB9BB181_CA057791_2B527.jpg"
    const val TERM1_START_MONDAY = "2026-08-31"
    const val TERM2_START_MONDAY = "2027-02-22"

    val EVENTS = listOf(
        SchoolCalendarEvent("t1_staff", "第一学期教职工上班", "2026-08-28", kind = "term"),
        SchoolCalendarEvent("t1_reg", "老生报到注册", "2026-08-29", kind = "term"),
        SchoolCalendarEvent("t1_class", "老生开始上课（第 1 周）", "2026-08-31", kind = "term"),
        SchoolCalendarEvent("fresh_reg", "新生报到", "2026-09-05", "2026-09-06", "milestone", "校历原图标注"),
        SchoolCalendarEvent("fresh_class", "新生开始上课", "2026-09-23", kind = "milestone"),
        SchoolCalendarEvent("mid_autumn", "中秋节", "2026-09-25", kind = "holiday"),
        SchoolCalendarEvent("national_day", "国庆节", "2026-10-01", kind = "holiday"),
        SchoolCalendarEvent("sports", "校运会", "2026-10-21", "2026-10-23", "milestone", "10月21日—23日"),
        SchoolCalendarEvent("anniversary", "校庆日", "2026-11-20", kind = "milestone"),
        SchoolCalendarEvent("new_year", "元旦", "2027-01-01", kind = "holiday"),
        SchoolCalendarEvent("exam_t1", "第一学期期末考试", "2027-01-04", "2027-01-17", "exam", "具体场次以教务考试安排为准"),
        SchoolCalendarEvent("winter_vac", "寒假", "2027-01-18", "2027-02-18", "holiday"),
        SchoolCalendarEvent("spring_fest", "春节", "2027-02-06", kind = "holiday"),
        SchoolCalendarEvent("t2_staff", "第二学期教职工上班", "2027-02-19", kind = "term"),
        SchoolCalendarEvent("t2_reg", "学生报到注册", "2027-02-21", kind = "term"),
        SchoolCalendarEvent("t2_class", "第二学期开始上课（第 1 周）", "2027-02-22", kind = "term"),
        SchoolCalendarEvent("qingming", "清明节", "2027-04-05", kind = "holiday"),
        SchoolCalendarEvent("labor_day", "劳动节", "2027-05-01", kind = "holiday"),
        SchoolCalendarEvent("dragon_boat", "端午节", "2027-06-09", kind = "holiday"),
        SchoolCalendarEvent("exam_t2", "第二学期期末考试", "2027-06-28", "2027-07-04", "exam"),
        SchoolCalendarEvent("practice_week", "劳动实践周", "2027-07-05", "2027-07-11", "milestone"),
        SchoolCalendarEvent("summer_vac", "暑假", "2027-07-12", "2027-08-26", "holiday"),
        SchoolCalendarEvent("next_reg", "下学期老生报到注册", "2027-08-28", kind = "term", note = "以原图校历备注为准"),
        SchoolCalendarEvent("next_class", "下学期老生开始上课", "2027-08-30", kind = "term"),
    )

    fun todayWeekInfo(today: LocalDate = LocalDate.now()): Pair<String, Int>? {
        val s1 = LocalDate.parse(TERM1_START_MONDAY)
        val s2 = LocalDate.parse(TERM2_START_MONDAY)
        return when {
            !today.isBefore(s1) && today.isBefore(LocalDate.parse("2027-01-18")) -> {
                val w = (ChronoUnit.DAYS.between(s1, today).toInt() / 7) + 1
                "2026-2027-1" to w.coerceIn(1, 20)
            }
            !today.isBefore(s2) && today.isBefore(LocalDate.parse("2027-07-12")) -> {
                val w = (ChronoUnit.DAYS.between(s2, today).toInt() / 7) + 1
                "2026-2027-2" to w.coerceIn(1, 20)
            }
            else -> null
        }
    }

    fun suggestedSemesterStart(today: LocalDate = LocalDate.now()): String = when {
        today.isBefore(LocalDate.parse("2027-02-01")) -> TERM1_START_MONDAY
        else -> TERM2_START_MONDAY
    }

    fun countdowns(today: LocalDate = LocalDate.now(), includePassed: Boolean = false): List<CalendarCountdown> {
        val list = mutableListOf<CalendarCountdown>()
        val ended = mutableListOf<CalendarCountdown>()
        for (e in EVENTS) {
            val start = DateUtils.parseDate(e.startDate) ?: continue
            val end = DateUtils.parseDate(e.endDate.ifBlank { e.startDate }) ?: start
            val until = ChronoUnit.DAYS.between(today, start)
            val remaining = ChronoUnit.DAYS.between(today, end)
            when {
                today.isAfter(end) -> if (includePassed) ended += CalendarCountdown(e, until, 0L, "passed")
                today.isBefore(start) -> list += CalendarCountdown(e, until, remaining, "upcoming")
                else -> list += CalendarCountdown(e, 0L, remaining, "ongoing")
            }
        }
        val activeSorted = list.sortedWith(
            compareBy<CalendarCountdown> { if (it.status == "ongoing") 0 else 1 }
                .thenBy { if (it.status == "ongoing") -it.daysRemaining else it.daysUntil },
        )
        return activeSorted + ended.sortedByDescending { it.event.startDate }
    }

    /** 读取校历内页 Bitmap：优先本地缓存的最新下载图，其次打包内置原图。 */
    fun loadInnerBitmap(context: Context): Bitmap? {
        val cached = File(context.filesDir, "calendar/cal_inner_latest.jpg")
        if (cached.exists() && cached.length() > 10_000L) {
            BitmapFactory.decodeFile(cached.absolutePath)?.let { return it }
        }
        return context.resources.openRawResource(com.qingmiao.jxau.R.raw.cal_inner_2026).use { BitmapFactory.decodeStream(it) }
    }

    fun loadCoverBitmap(context: Context): Bitmap? {
        return context.resources.openRawResource(com.qingmiao.jxau.R.raw.cal_cover_2026).use { BitmapFactory.decodeStream(it) }
    }

    fun hasFreshInner(context: Context): Boolean = File(context.filesDir, "calendar/cal_inner_latest.jpg").exists()

    /** 从教务处校历页面提取最新校历内页 JPG URL（优先带图大附件/原图链接），找不到则用已知官方地址。 */
    suspend fun refreshInnerImage(context: Context): File = withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder().build()
        val pageReq = Request.Builder().url(SOURCE_PAGE_URL).build()
        var imgUrl = INNER_IMAGE_URL
        client.newCall(pageReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val html = resp.body?.string().orEmpty()
                val matches = Regex("""/__local/[0-9A-F/]+_[0-9A-F_]+\.(?:jpg|jpeg|png)""", RegexOption.IGNORE_CASE)
                    .findAll(html).map { it.value }.toList()
                val preferred = matches.lastOrNull { it.endsWith(".jpg", true) } ?: matches.lastOrNull()
                if (preferred != null) imgUrl = "https://jwc.jxau.edu.cn" + preferred
            }
        }
        val req = Request.Builder().url(imgUrl).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("原图下载失败（HTTP ${resp.code}）")
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("原图内容为空")
            val check = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IllegalStateException("原图格式异常")
            if (check.width < 600) throw IllegalStateException("下载到的并非校历高清原图")
            check.recycle()
            val dir = File(context.filesDir, "calendar").apply { mkdirs() }
            val target = File(dir, "cal_inner_latest.jpg")
            val tmp = File(dir, "cal_inner_latest.tmp")
            tmp.writeBytes(bytes)
            tmp.renameTo(target)
            target
        }
    }

    fun clearLatestInner(context: Context) {
        File(context.filesDir, "calendar/cal_inner_latest.jpg").delete()
    }

    /** 保存 Bitmap 到系统相册（API 29+ 免权限走 MediaStore，26-28 走公共图片目录）。 */
    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, displayName: String): String {
        val outName = displayName.replace(Regex("""[^\w一-龥.-]"""), "_")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, outName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/江农helper")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法创建相册文件")
            try {
                resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out) }
                    ?: throw IllegalStateException("无法写入相册")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            return "已保存到相册 Pictures/江农helper"
        }
        @Suppress("DEPRECATION")
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val targetDir = File(dir, "江农helper").apply { mkdirs() }
        val file = File(targetDir, outName)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 96, it) }
        MediaStore.Images.Media.insertImage(context.contentResolver, file.absolutePath, outName, "江农校历")
        return "已保存：${file.absolutePath}"
    }
}
