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
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.WidgetPalette

/** 自绘对话框（不用系统 AlertDialog：它的 Material 面板跟本应用风格割裂）。 */
object AppDialog {

    /** 对话框底层：按当前主题实时生成圆角底（⛔ 不用写死的白底 drawable，深色下会白板） */
    private fun sheetBg(activity: Activity): android.graphics.drawable.Drawable {
        return android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(activity, 22).toFloat()
            setColor(activity.getColor(R.color.cw_surface))
        }
    }

    /** 列表菜单：items 逐行点选 */
    @JvmStatic
    fun menu(activity: Activity, items: List<String>, onPick: (Int) -> Unit) {
        val dlg = baseDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = sheetBg(activity)
            clipToOutline = true
            setPadding(dp(activity, 16), dp(activity, 16), dp(activity, 16), dp(activity, 10))
        }
        // 两列宫格（2026-12-08 用户要求：列表 → 格子）
        var i = 0
        while (i < items.size) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 88)).apply {
                    bottomMargin = dp(activity, 10)
                }
            }
            for (col in 0..1) {
                val idx = i + col
                if (idx >= items.size) {
                    row.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                    })
                    continue
                }
                val tile = TextView(activity).apply {
                    text = items[idx]
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTextColor(activity.getColor(R.color.cw_on_surface))
                    background = activity.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground)).let {
                        val bg = it.getDrawable(0); it.recycle(); bg
                    }
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (col > 0) marginStart = dp(activity, 10)
                    }
                }
                val tileBox = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (col > 0) marginStart = dp(activity, 10)
                    }
                    background = GradientDrawableBase(activity)
                }
                tile.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                tileBox.addView(tile)
                tileBox.setOnClickListener { dlg.dismiss(); onPick(idx) }
                row.addView(tileBox)
            }
            box.addView(row)
            i += 2
        }
        box.addView(TextView(activity).apply {
            text = "取消"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(activity.getColor(R.color.cw_on_surface_variant))
            setPadding(0, dp(activity, 12), 0, dp(activity, 12))
            setOnClickListener { dlg.dismiss() }
        })
        dlg.setContentView(box)
        dlg.show()
        dlg.window?.apply {
            val w = Math.min(activity.resources.displayMetrics.widthPixels - dp(activity, 48), dp(activity, 380))
            setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    /** 宫格里的一块：圆角 + 细描边 + 主题底 */
    private fun GradientDrawableBase(activity: Activity): android.graphics.drawable.Drawable {
        return android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(activity, 16).toFloat()
            setColor(activity.getColor(R.color.cw_surface))
            setStroke(dp(activity, 1), activity.getColor(R.color.cw_outline))
        }
    }

    /** 带标题+说明的列表：用于"选择提醒时间"这类需要解释的场景 */
    @JvmStatic
    fun menuTitled(activity: Activity, title: String, message: String, items: List<String>, onPick: (Int) -> Unit) {
        val dlg = baseDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = sheetBg(activity)
            clipToOutline = true
        }
        val pad = dp(activity, 20)
        box.addView(TextView(activity).apply {
            text = title
            textSize = 17f
            setTextColor(activity.getColor(R.color.cw_on_surface))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(pad, dp(activity, 20), pad, dp(activity, 6))
        })
        box.addView(TextView(activity).apply {
            text = message
            textSize = 13f
            setTextColor(activity.getColor(R.color.cw_on_surface_variant))
            setPadding(pad, 0, pad, dp(activity, 10))
        })
        items.forEachIndexed { index, text ->
            if (index > 0) {
                box.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 1))
                    setBackgroundColor(activity.getColor(R.color.cw_outline))
                })
            }
            box.addView(TextView(activity).apply {
                this.text = text
                textSize = 15.5f
                setTextColor(activity.getColor(R.color.cw_on_surface))
                gravity = Gravity.CENTER_VERTICAL
                setPadding(pad, dp(activity, 15), pad, dp(activity, 15))
                setOnClickListener { dlg.dismiss(); onPick(index) }
            })
        }
        box.addView(TextView(activity).apply {
            text = "取消"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(activity.getColor(R.color.cw_on_surface_variant))
            setPadding(0, dp(activity, 15), 0, dp(activity, 15))
            setOnClickListener { dlg.dismiss() }
        })
        dlg.setContentView(box)
        dlg.show()
        dlg.window?.apply {
            val w = Math.min(activity.resources.displayMetrics.widthPixels - dp(activity, 48), dp(activity, 380))
            setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    /** 组件尺寸校准（dp） */
    @JvmStatic
    fun promptNumber(activity: Activity, title: String, hint: String, palette: WidgetPalette, onValue: (Int) -> Unit) {
        val dlg = baseDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = activity.pill(palette.page[1], radius = 22)
            val pad = dp(activity, 20)
            setPadding(pad, pad, pad, dp(activity, 14))
        }
        box.addView(TextView(activity).apply {
            text = title
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(palette.text)
        })
        box.addView(TextView(activity).apply {
            text = "输入 1 到 1440 之间的整数，单位为 dp"
            textSize = 13f
            setTextColor(palette.textVariant)
            setPadding(0, dp(activity, 6), 0, dp(activity, 10))
        })
        val input = android.widget.EditText(activity).apply {
            setText(hint)
            setSelectAllOnFocus(true)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            textSize = 16f
            setTextColor(palette.text)
            setHintTextColor(palette.textVariant)
            setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(activity, 10).toFloat()
                setColor(Accent.alpha(palette.textVariant, .15f))
            }
        }
        box.addView(input)
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(activity, 14), 0, 0)
        }
        row.addView(TextView(activity).apply {
            text = "取消"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(palette.textVariant)
            background = activity.pill(Accent.alpha(palette.textVariant, .1f))
            layoutParams = LinearLayout.LayoutParams(0, dp(activity, 46), 1f)
            setOnClickListener { dlg.dismiss() }
        })
        val okPad = dp(activity, 10)
        row.addView(TextView(activity).apply {
            text = "确定"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Accent.pickOn(palette.primary))
            background = activity.pill(palette.primary)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, dp(activity, 46), 1f).apply { marginStart = okPad }
            setOnClickListener {
                val v = input.text.toString().trim().toIntOrNull()
                if (v == null || v !in 1..1440) {
                    input.error = "请输入 1 到 1440 之间的整数"
                    return@setOnClickListener
                }
                dlg.dismiss()
                onValue(v)
            }
        })
        box.addView(row)
        dlg.setContentView(box)
        dlg.show()
        dlg.window?.apply {
            val w = Math.min(activity.resources.displayMetrics.widthPixels - dp(activity, 48), dp(activity, 360))
            setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }
    @JvmStatic
    fun confirm(activity: Activity, title: String, message: String, okText: String, onOk: Runnable?) {
        choose(activity, title, message, okText, onOk, null, null)
    }

    /** 两按钮版本（cancelText 为 null 时只有确认） */
    @JvmStatic
    fun choose(activity: Activity, title: String, message: String, okText: String,
               onOk: Runnable?, cancelText: String?, onCancel: Runnable?,
               palette: WidgetPalette = WidgetPalette.of(ThemeMode.isDark(activity), StyleStore(activity).load().accentIndex)) {
        val dlg = baseDialog(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = activity.pill(palette.page[1], radius = 22)
            val p = dp(activity, 22)
            setPadding(p, p, p, dp(activity, 16))
        }
        box.addView(TextView(activity).apply {
            text = title
            textSize = 17f
            setTextColor(palette.text)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        if (message.isNotEmpty()) {
            box.addView(TextView(activity).apply {
                text = message
                textSize = 13f
                setTextColor(palette.textVariant)
                setLineSpacing(dp(activity, 3).toFloat(), 1f)
                setPadding(0, dp(activity, 10), 0, 0)
            })
        }
        val ok = TextView(activity).apply {
            this.text = okText
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Accent.pickOn(palette.primary))
            background = activity.pill(palette.primary)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setOnClickListener { dlg.dismiss(); onOk?.run() }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 46))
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
                setTextColor(palette.textVariant)
                background = activity.pill(Accent.alpha(palette.textVariant, .1f))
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
