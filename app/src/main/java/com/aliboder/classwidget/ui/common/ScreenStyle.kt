package com.aliboder.classwidget.ui.common

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.WindowInsetsController
import android.widget.TextView
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.WidgetPalette
import kotlin.math.roundToInt

fun Context.dp(value: Number) = (value.toFloat() * resources.displayMetrics.density).roundToInt()

fun Context.pill(fill: Int, stroke: Int = 0, radius: Int = 100) = GradientDrawable().apply {
    cornerRadius = dp(radius).toFloat()
    setColor(fill)
    if (stroke != 0) setStroke(dp(1), stroke)
}

fun Activity.styleScreen(root: View, palette: WidgetPalette) {
    root.background = GlassSurface(this, palette, radius = 0)
    window.statusBarColor = palette.page.first()
    window.navigationBarColor = palette.page.last()
    val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
    window.insetsController?.setSystemBarsAppearance(if (palette.dark) 0 else mask, mask)
}

fun View.glass(palette: WidgetPalette, radius: Int = 18, tint: Int = 0, progress: Int = -1, color: Int = 0) {
    background = GlassSurface(context, palette, radius, tint, progress, color)
    elevation = context.dp(3).toFloat()
    outlineSpotShadowColor = palette.shadow
    outlineAmbientShadowColor = palette.shadow
}

fun TextView.label(value: String, color: Int) {
    visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
    text = value
    setTextColor(color)
}

/** 与桌面一致的底色、玻璃、进度和亮边。适应任意行高，不给每个列表项分配位图。 */
private class GlassSurface(
    context: Context, private val palette: WidgetPalette, radius: Int,
    private val tint: Int = 0, private val progress: Int = -1, private val color: Int = 0
) : Drawable() {
    private val page = radius == 0
    private val r = context.dp(radius).toFloat()
    private val border = context.resources.displayMetrics.density * if (progress >= 0) 1f else 0.5f
    private val rect = RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onBoundsChange(bounds: Rect) {
        rect.set(bounds)
        if (bounds.isEmpty) return
        if (!page) rect.inset(border / 2, border / 2)
        // CSS 145° 页面、150° 玻璃，投影长度随宽高比变化。
        val a = Math.toRadians(if (page) 35.0 else 30.0)
        val x = Math.sin(a).toFloat()
        val y = Math.cos(a).toFloat()
        val half = (x * rect.width() + y * rect.height()) / 2
        fill.shader = LinearGradient(rect.centerX() - half*x, rect.centerY() - half*y,
            rect.centerX() + half*x, rect.centerY() + half*y,
            if (page) palette.page else palette.glass,
            if (page) floatArrayOf(0f, .34f, .65f, 1f) else null, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        paint.style = Paint.Style.FILL
        if (tint != 0) {
            paint.color = tint
            canvas.drawRoundRect(rect, r, r, paint)
        }
        canvas.drawRoundRect(rect, r, r, fill)
        if (page) return
        if (progress > 0) {
            canvas.save()
            canvas.clipRect(rect.left, rect.top, rect.left + rect.width() * progress / 100f, rect.bottom)
            paint.color = Accent.alpha(color, .38f)
            canvas.drawRoundRect(rect, r, r, paint)
            canvas.restore()
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = border
        paint.color = if (progress >= 0) color else palette.rim
        canvas.drawRoundRect(rect, r, r, paint)
    }

    override fun getOutline(outline: Outline) = outline.setRoundRect(bounds, r)
    override fun setAlpha(alpha: Int) { fill.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(filter: ColorFilter?) { fill.colorFilter = filter; invalidateSelf() }
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** 紧凑标题区保留图标，主卡的下一节换行，给放大的课程名留出空间。 */
val Context.compactHeader: Boolean
    get() = resources.configuration.run { screenWidthDp < 360 || screenWidthDp < 320 * fontScale }
