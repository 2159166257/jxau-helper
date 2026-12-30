package com.qingmiao.jxau.data

/**
 * v2.27.0 壁纸适配与纯享展示的纯计算工具（无 Android 依赖，供单元测试直接验证几何与色彩逻辑）。
 */

object AnimeWallpaperMath {

    const val BLUR_FILL = "blur_fill"
    const val PAPER_FIT = "paper_fit"
    const val CROP = "crop"

    fun sanitizeFit(mode: String): String = when (mode) {
        BLUR_FILL, PAPER_FIT, CROP -> mode
        else -> BLUR_FILL
    }

    /** 是否是「完整显示原图、不裁切」模式。 */
    fun isFullFitMode(fit: String): Boolean = sanitizeFit(fit) != CROP

    /**
     * 壁纸之上的柔光遮罩不透明度：
     * 纯享展示态完全去掉遮罩（0f）；模糊底模式因底图已模糊而减半遮罩；纯色底只留极轻环境过渡。
     */
    fun scrimAlpha(fit: String, scrim: Float, pureShowcase: Boolean): Float {
        val s = scrim.coerceIn(0f, 0.85f)
        if (pureShowcase) return 0f
        return when (sanitizeFit(fit)) {
            BLUR_FILL -> (s * 0.50f).coerceIn(0f, 0.85f)
            PAPER_FIT -> (s * 0.20f).coerceIn(0f, 0.85f)
            else -> s
        }
    }

    /** ContentScale.Crop 模式下的 Alignment 水平/垂直 bias（-1..1），其余模式恒居中。 */
    fun alignmentBias(fit: String, focusX: Float, focusY: Float): Pair<Float, Float> {
        if (!isFullFitMode(fit)) {
            val bx = (focusX.coerceIn(0f, 1f) * 2f - 1f).coerceIn(-1f, 1f)
            val by = (focusY.coerceIn(0f, 1f) * 2f - 1f).coerceIn(-1f, 1f)
            return bx to by
        }
        return 0f to 0f
    }

    /** 完整显示模式下相对容器宽/高的平移比例（与 translationX = fracX * widthPx 对应）。 */
    fun panFraction(fit: String, focusX: Float, focusY: Float): Pair<Float, Float> {
        if (!isFullFitMode(fit)) return 0f to 0f
        val fx = (0.5f - focusX.coerceIn(0f, 1f)) * 0.6f
        val fy = (0.5f - focusY.coerceIn(0f, 1f)) * 0.6f
        return fx to fy
    }

    /**
     * 手势拖动后更新 focusX/focusY，保证画面移动方向与手指一致（1:1 跟手）：
     * 手指向右拖动（dxPx > 0）→ focusX 减小 → Crop 对齐偏左 / 平移量为正 → 图片内容向右移动。
     */
    fun focusAfterDrag(
        focusX: Float,
        focusY: Float,
        dxPx: Float,
        dyPx: Float,
        widthPx: Float,
        heightPx: Float,
    ): Pair<Float, Float> {
        val w = if (widthPx > 1f) widthPx else 1f
        val h = if (heightPx > 1f) heightPx else 1f
        val nx = (focusX.coerceIn(0f, 1f) - dxPx / (w * 0.6f)).coerceIn(0f, 1f)
        val ny = (focusY.coerceIn(0f, 1f) - dyPx / (h * 0.6f)).coerceIn(0f, 1f)
        return nx to ny
    }

    fun clampZoom(zoom: Float): Float = if (zoom.isFinite()) zoom.coerceIn(1.0f, 1.8f) else 1.0f

    /** 卡片在纯享模式下的可读柔光强度（0~0.6）：卡片越透明柔光越柔和地衬托文字。 */
    fun textHaloAlpha(cardOpacity: Float, backdropActive: Boolean, animeEnabled: Boolean): Float {
        if (!animeEnabled || !backdropActive || cardOpacity >= 0.35f) return 0f
        val t = (0.35f - cardOpacity.coerceIn(0.05f, 0.35f)) / 0.30f
        return (0.20f + 0.38f * t).coerceIn(0f, 0.60f)
    }

    /**
     * 三次盒式模糊（近似高斯模糊）处理 ARGB IntArray，常用于预生成自定义壁纸的低分辨率模糊底图。
     * 算法为标准滑动窗口积分，复杂度 O(w*h)，不依赖 android.graphics，可在 JVM 单测中直接跑。
     */
    fun boxBlurRgba(src: IntArray, width: Int, height: Int, radius: Int, passes: Int = 3): IntArray {
        require(width > 0 && height > 0 && src.size >= width * height) { "invalid bitmap buffer size" }
        if (radius <= 0) return src.copyOf(width * height)
        var cur = src.copyOf(width * height)
        var tmp = IntArray(width * height)
        val div = radius * 2 + 1
        repeat(passes.coerceIn(1, 5)) {
            // 水平
            for (y in 0 until height) {
                val row = y * width
                var sumA = 0L; var sumR = 0L; var sumG = 0L; var sumB = 0L
                for (x in -radius..radius) {
                    val cx = x.coerceIn(0, width - 1)
                    val c = cur[row + cx]
                    sumA += (c ushr 24) and 0xFF; sumR += (c shr 16) and 0xFF
                    sumG += (c shr 8) and 0xFF; sumB += c and 0xFF
                }
                for (x in 0 until width) {
                    val a = (sumA / div).toInt() and 0xFF
                    val r = (sumR / div).toInt() and 0xFF
                    val g = (sumG / div).toInt() and 0xFF
                    val b = (sumB / div).toInt() and 0xFF
                    tmp[row + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    val outX = (x - radius).coerceIn(0, width - 1)
                    val inX = (x + radius + 1).coerceIn(0, width - 1)
                    val co = cur[row + outX]
                    val ci = cur[row + inX]
                    sumA += ((ci ushr 24) and 0xFF) - ((co ushr 24) and 0xFF)
                    sumR += ((ci shr 16) and 0xFF) - ((co shr 16) and 0xFF)
                    sumG += ((ci shr 8) and 0xFF) - ((co shr 8) and 0xFF)
                    sumB += (ci and 0xFF) - (co and 0xFF)
                }
            }
            // 垂直
            for (x in 0 until width) {
                var sumA = 0L; var sumR = 0L; var sumG = 0L; var sumB = 0L
                for (y in -radius..radius) {
                    val cy = y.coerceIn(0, height - 1)
                    val c = tmp[cy * width + x]
                    sumA += (c ushr 24) and 0xFF; sumR += (c shr 16) and 0xFF
                    sumG += (c shr 8) and 0xFF; sumB += c and 0xFF
                }
                for (y in 0 until height) {
                    val a = (sumA / div).toInt() and 0xFF
                    val r = (sumR / div).toInt() and 0xFF
                    val g = (sumG / div).toInt() and 0xFF
                    val b = (sumB / div).toInt() and 0xFF
                    cur[y * width + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    val outY = (y - radius).coerceIn(0, height - 1)
                    val inY = (y + radius + 1).coerceIn(0, height - 1)
                    val co = tmp[outY * width + x]
                    val ci = tmp[inY * width + x]
                    sumA += ((ci ushr 24) and 0xFF) - ((co ushr 24) and 0xFF)
                    sumR += ((ci shr 16) and 0xFF) - ((co shr 16) and 0xFF)
                    sumG += ((ci shr 8) and 0xFF) - ((co shr 8) and 0xFF)
                    sumB += (ci and 0xFF) - (co and 0xFF)
                }
            }
        }
        return cur
    }
}
