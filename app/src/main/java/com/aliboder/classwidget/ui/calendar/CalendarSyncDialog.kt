package com.aliboder.classwidget.ui.calendar

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.aliboder.classwidget.R
import com.aliboder.classwidget.calendar.CalendarDiff
import com.aliboder.classwidget.calendar.CalendarSyncStore
import com.aliboder.classwidget.calendar.CalendarWriter
import com.aliboder.classwidget.core.model.Timetable

/**
 * 写入系统日历：三阶段向导（① 选提醒 → ② 预览确认并显示实时状态 → ③ 结果）。
 * 顶部一条线串三个圆点，当前及之前的阶段高亮。
 */
class CalendarSyncDialog(
    private val ctx: Context,
    private val timetable: Timetable,
    private val initialMinutes: Int = 15,
    private val onFinished: (String) -> Unit = {}
) : Dialog(ctx) {

    private lateinit var body: LinearLayout
    private lateinit var dots: Array<ImageView>
    private lateinit var lines: Array<View>
    private lateinit var stageLabel: TextView
    private var stage = 1
    private var minutes = initialMinutes

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildRoot())
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setGravity(Gravity.CENTER)
        window?.setLayout(Math.min(ctx.resources.displayMetrics.widthPixels - dp(48), dp(380)),
            ViewGroup.LayoutParams.WRAP_CONTENT)
        showStage1()
    }

    private fun buildRoot(): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sheet()
            setPadding(dp(20), dp(20), dp(20), dp(14))
        }
        root.addView(TextView(ctx).apply {
            text = "写入系统日历"
            textSize = 19f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ctx.getColor(R.color.cw_on_surface))
        })

        val stepper = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)).apply { topMargin = dp(14) }
        }
        dots = Array(3) { ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10))
            setImageResource(R.drawable.bg_dot)
        } }
        lines = Array(2) { View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(2), 1f)
            setBackgroundColor(ctx.getColor(R.color.cw_outline))
        } }
        stepper.addView(dots[0]); stepper.addView(lines[0]); stepper.addView(dots[1])
        stepper.addView(lines[1]); stepper.addView(dots[2])
        root.addView(stepper)

        stageLabel = TextView(ctx).apply {
            textSize = 12f
            setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
        }
        root.addView(stageLabel)

        body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
        }
        root.addView(body)
        return root
    }

    private fun paintStage() {
        for (i in 0..2) {
            dots[i].backgroundTintList = android.content.res.ColorStateList.valueOf(
                ctx.getColor(if (i + 1 <= stage) R.color.cw_primary else R.color.cw_outline))
        }
        for (i in 0..1) {
            lines[i].setBackgroundColor(ctx.getColor(if (i + 2 <= stage) R.color.cw_primary else R.color.cw_outline))
        }
        stageLabel.text = when (stage) {
            1 -> "第 1 步 · 选择提醒时间"
            2 -> "第 2 步 · 确认写入"
            else -> "第 3 步 · 完成"
        }
    }

    private fun showStage1() {
        stage = 1; paintStage(); body.removeAllViews()
        body.addView(TextView(ctx).apply {
            text = "写入后，系统日历会在每节课开始前提醒你。请选择提前多久："
            textSize = 13f
            setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            setPadding(0, 0, 0, dp(10))
        })
        val options = listOf(
            "不提醒" to -1,
            "提前 5 分钟" to 5,
            "提前 10 分钟" to 10,
            "提前 15 分钟" to 15,
            "提前 30 分钟" to 30,
            "提前 60 分钟" to 60
        )
        for ((label, value) in options) {
            body.addView(optionRow(label) { minutes = value; showStage2() })
        }
        body.addView(optionRow("自定义分钟数…") { askCustom() })
    }

    private fun optionRow(label: String, onClick: () -> Unit): TextView = TextView(ctx).apply {
        text = label
        textSize = 15f
        gravity = Gravity.CENTER_VERTICAL
        setTextColor(ctx.getColor(R.color.cw_on_surface))
        setPadding(dp(14), dp(13), dp(14), dp(13))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
        background = boxed(ctx.getColor(R.color.cw_surface), R.color.cw_outline, 12)
        setOnClickListener { onClick() }
    }

    private fun askCustom() {
        val input = EditText(ctx).apply {
            hint = "1 ~ 1440"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(ctx.getColor(R.color.cw_on_surface))
            setHintTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = boxed(ctx.getColor(R.color.cw_surface), R.color.cw_outline, 10)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sheet()
            setPadding(dp(20), dp(20), dp(20), dp(16))
        }
        wrapper.addView(TextView(ctx).apply {
            text = "自定义提前分钟数"
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ctx.getColor(R.color.cw_on_surface))
        })
        wrapper.addView(input)
        val sub = Dialog(ctx)
        wrapper.addView(TextView(ctx).apply {
            text = "确定"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(ctx.getColor(R.color.cw_on_primary))
            setBackgroundResource(R.drawable.bg_btn_primary_tl)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(14) }
            setOnClickListener {
                val v = input.text.toString().trim().toIntOrNull()
                if (v != null && v in 1..1440) {
                    minutes = v
                    sub.dismiss()
                    showStage2()
                }
            }
        })
        sub.setContentView(wrapper)
        sub.show()
        sub.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        sub.window?.setLayout(Math.min(ctx.resources.displayMetrics.widthPixels - dp(48), dp(340)),
            ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showStage2() {
        stage = 2; paintStage(); body.removeAllViews()
        val plan = CalendarDiff.plan(timetable.sessions, CalendarSyncStore(ctx).keys())
        val remindText = if (minutes < 0) "不提醒" else "提前 " + minutes + " 分钟"
        val info = listOf(
            "提醒：" + remindText,
            "",
            "以最新课表同步整学期（含过去）：",
            "新增 " + plan.inserts.size + " 条",
            "更新 " + plan.updates.size + " 条",
            "删除 " + plan.deletes.size + " 条"
        ).joinToString("\n")
        body.addView(TextView(ctx).apply {
            text = info
            textSize = 13f
            setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            setPadding(0, 0, 0, dp(12))
        })
        val write = TextView(ctx).apply {
            text = "开始写入"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(ctx.getColor(R.color.cw_on_primary))
            setBackgroundResource(R.drawable.bg_btn_primary_tl)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
        }
        body.addView(write)
        body.addView(TextView(ctx).apply {
            text = "返回上一步"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(6) }
            setOnClickListener { showStage1() }
        })
        write.setOnClickListener {
            write.text = "正在写入…"
            write.isEnabled = false
            Thread {
                val result = try {
                    CalendarWriter(ctx.applicationContext).sync(timetable.sessions, minutes)
                } catch (e: Exception) {
                    null
                }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    showStage3(if (result == null) null else result.text())
                }
            }.start()
        }
    }

    private fun showStage3(result: String?) {
        stage = 3; paintStage(); body.removeAllViews()
        val msg = if (result == null) "写入失败：日历不可写，或系统限制了本地日历。" else "写入完成：" + result
        body.addView(TextView(ctx).apply {
            setText(msg)
            textSize = 14f
            setTextColor(ctx.getColor(R.color.cw_on_surface))
            setPadding(0, dp(4), 0, dp(14))
        })
        body.addView(TextView(ctx).apply {
            text = "完成"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(ctx.getColor(R.color.cw_on_surface))
            setBackgroundResource(R.drawable.bg_btn_ghost_tl)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener { dismiss(); onFinished(result ?: "失败") }
        })
    }

    private fun sheet(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(22).toFloat()
        setColor(ctx.getColor(R.color.cw_surface))
    }

    private fun boxed(fill: Int, strokeRes: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        setStroke(dp(1), ctx.getColor(strokeRes))
    }

    private fun dp(v: Int): Int = Math.round(v * ctx.resources.displayMetrics.density)
}
