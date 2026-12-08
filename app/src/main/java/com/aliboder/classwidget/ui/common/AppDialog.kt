package com.aliboder.classwidget.ui.common

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.aliboder.classwidget.R

/** 自绘对话框（不用系统 AlertDialog：它的 Material 面板跟本应用风格割裂）。 */
object AppDialog {

    /** 列表菜单：items 逐行点选 */
    @JvmStatic
    fun menu(activity: Activity, items: List<String>, onPick: (Int) -> Unit) {
        val dlg = baseDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_sheet_tl)
            val p = dp(activity, 8)
            setPadding(p, p, p, p)
        }
        items.forEachIndexed { index, text ->
            val row = TextView(activity).apply {
                this.text = text
                textSize = 15f
                setTextColor(activity.getColor(R.color.cw_on_surface))
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(activity, 18), dp(activity, 16), dp(activity, 18), dp(activity, 16))
                setOnClickListener { dlg.dismiss(); onPick(index) }
            }
            box.addView(row)
        }
        dlg.setContentView(box)
        dlg.show()
    }

    @JvmStatic
    fun confirm(activity: Activity, title: String, message: String, okText: String, onOk: Runnable?) {
        choose(activity, title, message, okText, onOk, null, null)
    }

    /** 两按钮版本（cancelText 为 null 时只有确认） */
    @JvmStatic
    fun choose(activity: Activity, title: String, message: String, okText: String,
               onOk: Runnable?, cancelText: String?, onCancel: Runnable?) {
        val dlg = baseDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_sheet_tl)
            val p = dp(activity, 22)
            setPadding(p, p, p, dp(activity, 16))
        }
        box.addView(TextView(activity).apply {
            text = title
            textSize = 17f
            setTextColor(activity.getColor(R.color.cw_on_surface))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        if (message.isNotEmpty()) {
            box.addView(TextView(activity).apply {
                text = message
                textSize = 13f
                setTextColor(activity.getColor(R.color.cw_on_surface_variant))
                setLineSpacing(dp(activity, 3).toFloat(), 1f)
                setPadding(0, dp(activity, 10), 0, 0)
            })
        }
        val ok = TextView(activity).apply {
            this.text = okText
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(activity.getColor(R.color.cw_on_primary))
            setBackgroundResource(R.drawable.bg_btn_primary_tl)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setOnClickListener { dlg.dismiss(); onOk?.run() }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 46))
            setPadding(0, dp(activity, 12), 0, 0)
        }
        // 上边距用一层空 View 顶出来（TextView 的 padding 会影响文字位置，这里用容器控制）
        val spacer = View(activity)
        spacer.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 20))
        box.addView(spacer)
        if (cancelText != null) {
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val cancel = TextView(activity).apply {
                text = cancelText
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(activity.getColor(R.color.cw_on_surface_variant))
                setBackgroundResource(R.drawable.bg_btn_ghost_tl)
                setOnClickListener { dlg.dismiss(); onCancel?.run() }
                layoutParams = LinearLayout.LayoutParams(0, dp(activity, 46), 1f)
            }
            ok.layoutParams = LinearLayout.LayoutParams(0, dp(activity, 46), 1f)
            (ok.layoutParams as LinearLayout.LayoutParams).marginStart = dp(activity, 10)
            row.addView(cancel)
            row.addView(ok)
            box.addView(row)
        } else {
            ok.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 46))
            box.addView(ok)
        }
        dlg.setContentView(box)
        dlg.show()
    }

    private fun baseDialog(activity: Activity): Dialog =
        Dialog(activity, R.style.Theme_PairCodeDialog).apply {
            val w = window
            if (w != null) {
                w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                w.setGravity(Gravity.CENTER)
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                w.decorView.setPadding(dp(activity, 28), 0, dp(activity, 28), 0)
            }
        }

    private fun dp(activity: Activity, v: Int): Int =
        Math.round(v * activity.resources.displayMetrics.density)
}
