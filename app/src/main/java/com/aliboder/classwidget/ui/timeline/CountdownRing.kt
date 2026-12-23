package com.aliboder.classwidget.ui.timeline

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.ui.common.dp

/** 课中显示已经过的比例。候课时只画底环，避免暗示不存在的进度。 */
class CountdownRing(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = context.dp(5).toFloat()
    }
    private var progress = -1
    private var color = 0

    fun update(progress: Int, color: Int) {
        this.progress = progress
        this.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val inset = paint.strokeWidth / 2
        paint.color = Accent.alpha(color, .16f)
        canvas.drawCircle(width / 2f, height / 2f, width / 2f - inset, paint)
        if (progress >= 0) {
            paint.color = color
            canvas.drawArc(inset, inset, width - inset, height - inset, -90f, progress * 3.6f, false, paint)
        }
    }
}
