package com.qingmiao.jxau.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/** 使用 Android Canvas 绘制高清单周课表长图（支持双指外的分享与保存相册，尊重昵称/隐私设置）。 */
object TimetableImageExporter {
    private val PALETTE = listOf(
        "#2E7D5B" to "#E7F3ED",
        "#2B6CB0" to "#E6F0FA",
        "#B45309" to "#FDF1E1",
        "#7C3AED" to "#F0EAFD",
        "#BE185D" to "#FCE7F1",
        "#0F766E" to "#E0F4F2",
        "#4338CA" to "#E9E8FD",
    )

    fun render(state: PersistedState, week: Int, now: Long = System.currentTimeMillis()): Bitmap {
        val w = 1260
        val margin = 36f
        val leftCol = 104f
        val dayColW = (w - margin * 2 - leftCol) / 7f
        val headerH = 196f
        val dayHeaderH = 76f
        val periods = state.settings.periodTimes
        val maxPeriod = state.courses.filter { it.activeIn(week) }.maxOfOrNull { it.end }?.coerceIn(6, 12)
            ?: periods.size.coerceIn(6, 12)
        val rowH = 152f
        val footerH = 110f
        val h = (headerH + dayHeaderH + rowH * maxPeriod + footerH).toInt()

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#F6F7F3"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#17211B") }

        // 顶栏卡片
        val heroRect = RectF(margin, 28f, w - margin, headerH - 8f)
        paint.color = Color.parseColor("#1E6B4F")
        canvas.drawRoundRect(heroRect, 28f, 28f, paint)
        paint.color = Color.WHITE
        paint.isFakeBoldText = true
        paint.textSize = 46f
        val term = state.semester.termName.ifBlank { "江西农业大学" }
        canvas.drawText("$term · 第 $week 周课表", margin + 32f, 100f, paint)
        paint.isFakeBoldText = false
        paint.textSize = 27f
        paint.color = Color.parseColor("#D5EFE4")
        val s = DateUtils.dateFor(state.settings, week, 0)
        val e = DateUtils.dateFor(state.settings, week, 6)
        val dateRange = if (s != null && e != null) "$s — $e" else "单周视图"
        val owner = state.profile.preferredName.let { if (it.isBlank() || it == "江农同学") "" else it }
        canvas.drawText(listOf(dateRange, if (owner.isNotBlank()) "$owner 的课程表" else "江农helper 导出").joinToString("  ·  "), margin + 32f, 152f, paint)

        // 表头
        paint.color = Color.parseColor("#6B756E")
        paint.textSize = 24f
        paint.isFakeBoldText = true
        canvas.drawText("节次", margin + 24f, headerH + 48f, paint)
        for (d in 1..7) {
            val x = margin + leftCol + (d - 1) * dayColW
            val dt = DateUtils.dateFor(state.settings, week, d - 1)
            val label = "周" + "一二三四五六日"[d - 1] + (dt?.let { " ${it.monthValue}/${it.dayOfMonth}" } ?: "")
            paint.color = if (dt == java.time.LocalDate.now()) Color.parseColor("#1E6B4F") else Color.parseColor("#24342B")
            canvas.drawText(label, x + 12f, headerH + 48f, paint)
        }

        // 网格与节次
        val gridTop = headerH + dayHeaderH
        val gridBottom = gridTop + maxPeriod * rowH
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DDE3DE")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val bgCard = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(margin, gridTop - 8f, w - margin, gridBottom + 4f), 22f, 22f, bgCard)

        paint.isFakeBoldText = false
        for (p in 1..maxPeriod) {
            val top = gridTop + (p - 1) * rowH
            canvas.drawLine(margin, top, w - margin, top, borderPaint)
            paint.color = Color.parseColor("#2B3A31")
            paint.isFakeBoldText = true
            paint.textSize = 30f
            canvas.drawText("$p", margin + 42f, top + 56f, paint)
            paint.isFakeBoldText = false
            paint.color = Color.parseColor("#7A857E")
            paint.textSize = 20f
            val st = periods.getOrNull(p - 1)?.start.orEmpty()
            val en = periods.getOrNull(p - 1)?.end.orEmpty()
            if (st.isNotBlank()) canvas.drawText(st, margin + 12f, top + 96f, paint)
            if (en.isNotBlank()) canvas.drawText(en, margin + 12f, top + 122f, paint)
        }
        for (d in 0..7) {
            val x = margin + leftCol + d * dayColW
            canvas.drawLine(x, gridTop, x, gridBottom, borderPaint)
        }

        // 课程块（同一天重叠时按列并排）
        val courses = state.courses.filter { it.activeIn(week) && it.start in 1..maxPeriod && it.end >= it.start }
        for (d in 1..7) {
            val dayCourses = courses.filter { it.day == d }.sortedWith(compareBy<Course> { it.start }.thenBy { it.end })
            val columns = mutableListOf<MutableList<Course>>()
            for (c in dayCourses) {
                val colIdx = columns.indexOfFirst { col -> col.none { it.end >= c.start && it.start <= c.end } }
                if (colIdx >= 0) columns[colIdx] += c else columns += mutableListOf(c)
            }
            dayCourses.forEach { c ->
                val colIdx = columns.indexOfFirst { it.any { col -> col === c } }.coerceAtLeast(0)
                val colCount = columns.size.coerceAtLeast(1)
                val rawLeft = margin + leftCol + (d - 1) * dayColW + 5f
                val subW = dayColW / colCount
                val left = rawLeft + colIdx * subW
                val right = left + subW - 9f
                val top = gridTop + (c.start - 1) * rowH + 6f
                val bottom = (gridTop + c.end * rowH - 6f).coerceAtLeast(top + rowH * 0.6f)
                val pair = PALETTE[c.colorIndex.mod(PALETTE.size)]
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(pair.second) }
                canvas.drawRoundRect(RectF(left, top, right, bottom), 16f, 16f, fill)
                val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(pair.first) }
                canvas.drawRoundRect(RectF(left, top + 12f, left + 7f, bottom - 12f), 3f, 3f, accentBar)

                // 文本按宽度自动折行（最多 5 行标题）
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(pair.first)
                    isFakeBoldText = true
                    textSize = if (colCount > 1) 22f else 25f
                }
                var y = top + 38f
                for (line in wrapText(c.name, right - left - 24f, titlePaint).take(5)) {
                    if (y + 22f > bottom) break
                    canvas.drawText(line, left + 16f, y, paintWith(titlePaint))
                    y += 31f
                }
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#4A5A51")
                    textSize = if (colCount > 1) 18f else 21f
                }
                if (c.room.isNotBlank() && y + 20f <= bottom) {
                    canvas.drawText(fitLine(c.room, right - left - 24f, subPaint), left + 16f, y, subPaint)
                    y += 28f
                }
                if (c.teacher.isNotBlank() && y + 20f <= bottom) {
                    canvas.drawText(fitLine(c.teacher, right - left - 24f, subPaint), left + 16f, y, subPaint)
                }
            }
        }

        // 页脚
        paint.color = Color.parseColor("#7C877F")
        paint.textSize = 23f
        paint.isFakeBoldText = false
        canvas.drawText("江农helper 导出 · 共 ${courses.size} 节课 · 数据来自个人课表，仅供参考", margin + 8f, gridBottom + 56f, paint)
        canvas.drawText(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Asia/Shanghai"))), margin + 8f, gridBottom + 90f, paint)
        return bmp
    }

    private fun paintWith(src: Paint): Paint = Paint(src)

    private fun fitLine(text: String, maxW: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxW) return text
        var s = text
        while (s.isNotEmpty() && paint.measureText("$s…") > maxW) s = s.dropLast(1)
        return "$s…"
    }

    private fun wrapText(text: String, maxW: Float, paint: Paint): List<String> {
        val out = mutableListOf<String>()
        var line = StringBuilder()
        for (ch in text) {
            val candidate = line.toString() + ch
            if (line.isNotEmpty() && paint.measureText(candidate) > maxW) {
                out += line.toString()
                line = StringBuilder().append(ch)
            } else {
                line.append(ch)
            }
        }
        if (line.isNotEmpty()) out += line.toString()
        return out
    }

    fun renderToFile(context: Context, state: PersistedState, week: Int): File {
        val bmp = render(state, week)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "timetable-week-$week-${System.currentTimeMillis()}.png")
        file.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        bmp.recycle()
        // 清理超过 1 小时的旧导出缓存
        dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 3600_000L }?.forEach { runCatching { it.delete() } }
        return file
    }

    fun share(context: Context, state: PersistedState, week: Int) {
        val file = renderToFile(context, state, week)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "第 $week 周课表")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享第 $week 周课表长图").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun saveToGallery(context: Context, state: PersistedState, week: Int): String {
        val bmp = render(state, week)
        val name = "江农课表-第${week}周-${java.time.LocalDate.now()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/江农helper")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法创建相册图片")
            try {
                resolver.openOutputStream(uri)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                    ?: throw IllegalStateException("写入相册失败")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            } finally {
                bmp.recycle()
            }
            return "已保存到相册 Pictures/江农helper"
        }
        @Suppress("DEPRECATION")
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val targetDir = File(dir, "江农helper").apply { mkdirs() }
        val file = File(targetDir, name)
        file.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        MediaStore.Images.Media.insertImage(context.contentResolver, file.absolutePath, name, "江农课表")
        bmp.recycle()
        return "已保存到相册"
    }
}
