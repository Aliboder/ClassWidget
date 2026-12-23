package com.aliboder.classwidget.widget2.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.DisplayMetrics
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens as T
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 只画装饰层，文字仍由 RemoteViews 原生排版。每次绑定复用同一张普通卡和胶囊，
 * 控制位图总量，避免大屏、多个不同大小的组件超过桌面传输限制。
 */
internal class TimelineSurface(
    private val m: WidgetMetrics.Metrics,
    private val p: WidgetPalette,
    dm: DisplayMetrics,
    variants: Int
) {
    val inset = T.SHADOW_PAD * m.scale
    private val w = m.cardWidthDp + 2 * inset
    private val h = m.cardHeightDp + 2 * inset
    private val budget = dm.widthPixels.toFloat() * dm.heightPixels * 0.75f / variants
    private val cards = mutableMapOf<Face, Bitmap>()
    private data class Face(val exam: Boolean, val color: Int, val progress: Int)

    /** 将 CSS 角度投影到矩形长宽，保留 145°、150° 和 160° 三种方向。 */
    private fun gradient(rect: RectF, degrees: Double, colors: IntArray, stops: FloatArray? = null): LinearGradient {
        val radians = Math.toRadians(degrees)
        val dx = sin(radians).toFloat()
        val dy = -cos(radians).toFloat()
        val half = (abs(dx) * rect.width() + abs(dy) * rect.height()) / 2f
        return LinearGradient(
            rect.centerX() - dx * half, rect.centerY() - dy * half,
            rect.centerX() + dx * half, rect.centerY() + dy * half,
            colors, stops, Shader.TileMode.CLAMP
        )
    }

    private fun layer(width: Float, height: Float, ratio: Float, draw: Canvas.(RectF, Paint) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(
            (width * ratio).roundToInt().coerceAtLeast(1),
            (height * ratio).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.scale(bitmap.width / width, bitmap.height / height)
        canvas.draw(RectF(0f, 0f, width, height), Paint(Paint.ANTI_ALIAS_FLAG))
        return bitmap
    }

    fun page(radius: Float): Bitmap {
        val width = m.widthDp.toFloat()
        val height = m.heightDp.toFloat()
        val ratio = minOf(1.25f, sqrt(budget * 0.28f / (width * height)))
        return layer(width, height, ratio) { rect, paint ->
            paint.shader = gradient(rect, 145.0, p.page, floatArrayOf(0f, 0.34f, 0.65f, 1f))
            drawRoundRect(rect, radius, radius, paint)
        }
    }

    val tag by lazy { capsule(T.TAG_TEXT * 2 + T.TAG_PAD_H * 2, T.TAG_H) }
    val endTime by lazy { capsule(T.TCOL_W, T.PILL_H) }

    private fun capsule(width: Float, height: Float) = layer(width, height, 3f) { rect, paint ->
        paint.shader = gradient(rect, 160.0, p.glass)
        drawRoundRect(rect, height / 2, height / 2, paint)
    }

    fun card(exam: Boolean, color: Int, progress: Int): Bitmap {
        val key = Face(exam, if (progress >= 0) color else 0, progress)
        return cards.getOrPut(key) {
            val ratio = minOf(3f, sqrt(budget * 0.70f / (T.MAX_ROWS * w * h)))
            layer(w, h, ratio) { rect, paint ->
                rect.inset(inset, inset)
                val r = m.cardRadiusDp
                // 只保留外侧阴影，避免投影的底色污染半透明卡片。
                save()
                clipOutPath(Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) })
                paint.setShadowLayer(T.SHADOW_BLUR * m.scale / 2, 0f, T.SHADOW_Y * m.scale, p.shadow)
                drawRoundRect(rect, r, r, paint)
                paint.clearShadowLayer()
                restore()
                if (exam) {
                    paint.color = p.dangerGlass
                    drawRoundRect(rect, r, r, paint)
                }
                paint.shader = gradient(rect, 150.0, p.glass)
                paint.alpha = 255
                drawRoundRect(rect, r, r, paint)
                paint.shader = null
                if (progress > 0) {
                    save()
                    clipRect(rect.left, rect.top, rect.left + rect.width() * progress / 100f, rect.bottom)
                    paint.color = color
                    paint.alpha = (T.FILL_ALPHA * 255).roundToInt()
                    drawRoundRect(rect, r, r, paint)
                    restore()
                }
                fun ring(width: Float, tint: Int) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = width
                    paint.color = tint
                    val box = RectF(rect).apply { inset(width / 2, width / 2) }
                    drawRoundRect(box, r - width / 2, r - width / 2, paint)
                }
                if (progress >= 0) ring(T.EDGE_W * m.scale, color)
                ring(T.GLASS_RIM * m.scale, p.rim)
            }
        }
    }
}
