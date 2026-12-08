package com.aliboder.classwidget.ui.common

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.aliboder.classwidget.R

/**
 * 统一弹窗壳（2026-12-08 重做）：圆角卡片 + 标题 + 副标题 + 内容 + 按钮区。
 * ⛔ 所有弹窗都走这里：宽度收口、主题底板、字号与间距一致，避免各自造一套导致截断/风格割裂。
 */
object Sheet {

    fun dp(ctx: Context, v: Int): Int = Math.round(v * ctx.resources.displayMetrics.density)

    class Builder(val ctx: Context) {
        private val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 24).toFloat()
                setColor(ctx.getColor(R.color.cw_surface))
            }
            setPadding(dp(ctx, 22), dp(ctx, 22), dp(ctx, 22), dp(ctx, 16))
        }

        fun title(text: String) = apply {
            root.addView(TextView(ctx).apply {
                this.text = text
                textSize = 19f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ctx.getColor(R.color.cw_on_surface))
            })
        }

        fun subtitle(text: String) = apply {
            root.addView(TextView(ctx).apply {
                this.text = text
                textSize = 13f
                setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
                setPadding(0, dp(ctx, 6), 0, 0)
            })
        }

        fun content(v: View) = apply {
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(ctx, 16)
            root.addView(v, lp)
        }

        fun spacer(height: Int = 16) = apply {
            root.addView(View(ctx), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, height)))
        }

        fun buttons(primary: String, onPrimary: () -> Unit, secondary: String?, onSecondary: (() -> Unit)? = null, onReady: (TextView) -> Unit = {}) = apply {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            if (secondary != null) {
                row.addView(TextView(ctx).apply {
                    text = secondary
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
                    setBackgroundResource(R.drawable.bg_btn_ghost_tl)
                    layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 48), 1f)
                    setOnClickListener { onSecondary?.invoke() }
                })
            }
            row.addView(TextView(ctx).apply {
                text = primary
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(ctx.getColor(R.color.cw_on_primary))
                setBackgroundResource(R.drawable.bg_btn_primary_tl)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 48), 1f).apply {
                    if (secondary != null) marginStart = dp(ctx, 10)
                }
                setOnClickListener { onPrimary() }
                onReady(this)
            })
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(ctx, 18)
            root.addView(row, lp)
        }

        fun build(): View = root
    }

    /** 显示成弹窗：底板透明、内容自带圆角、宽度收口 */
    fun show(activity: Activity, content: View): Dialog {
        val dlg = Dialog(activity)
        dlg.setContentView(content)
        dlg.setCanceledOnTouchOutside(true)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.show()
        dlg.window?.apply {
            setGravity(Gravity.CENTER)
            val max = dp(activity, 380)
            val w = Math.min(activity.resources.displayMetrics.widthPixels - dp(activity, 48), max)
            setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        return dlg
    }
}
