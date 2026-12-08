package com.aliboder.classwidget.ui.pair

import android.app.Activity
import android.app.Dialog
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.aliboder.classwidget.R
import com.aliboder.classwidget.ui.common.Sheet

/**
 * 配对码输入（2026-12-08 整体重做，程序化布局、不再用 XML）。
 * 结构：标题 / 说明 / 6 格等分 / 状态提示 / 主次按钮；打开即读剪贴板。
 */
class PairCodeDialog(
    private val activity: Activity,
    private val onSubmit: (String) -> Unit
) : Dialog(activity) {

    private val ctx: Context get() = context
    private val dp = { v: Int -> Sheet.dp(ctx, v) }
    private lateinit var cells: Array<TextView>
    private lateinit var input: EditText
    private lateinit var tip: TextView
    private lateinit var dlgRef: Dialog

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)

        cells = Array(6) { i -> cellView(i) }
        input = EditText(ctx).apply {
            background = null
            setTextColor(android.graphics.Color.TRANSPARENT)
            setCursorVisible(false)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(android.text.InputFilter.LengthFilter(6))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        tip = TextView(ctx).apply {
            text = "粘贴或输入 6 位数字"
            textSize = 12f
            setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            setPadding(0, dp(10), 0, 0)
        }

        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        cells.forEachIndexed { i, cell ->
            val lp = LinearLayout.LayoutParams(0, dp(54), 1f).apply { if (i > 0) marginStart = dp(6) }
            grid.addView(cell, lp)
        }
        val gridWrap = FrameLayout(ctx).apply {
            addView(grid)
            addView(input)
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refresh()
        })

        val view = Sheet.Builder(ctx)
            .title("输入配对码")
            .subtitle("在小程序「导出日历」里生成，6 位数字")
            .content(gridWrap)
            .content(tip)
            .buttons(
                primary = "读取课表",
                onPrimary = {
                    val code = input.text.toString().trim()
                    if (code.length == 6) {
                        dismiss()
                        onSubmit(code)
                    } else {
                        tip.text = "配对码是 6 位数字，还差 " + (6 - code.length) + " 位"
                    }
                },
                secondary = "取消",
                onSecondary = { dismiss() },
                onReady = { dlgRef = this@PairCodeDialog }
            )
            .build()

        setContentView(view)
        window?.setLayout(
            Math.min(activity.resources.displayMetrics.widthPixels - dp(48), dp(380)),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        clipCode()?.let {
            input.setText(it)
            input.setSelection(it.length)
            tip.text = "已从剪贴板填入，确认无误后点「读取课表」"
        }
        refresh()
        input.requestFocus()
    }

    private fun cellView(index: Int): TextView = TextView(ctx).apply {
        gravity = Gravity.CENTER
        textSize = 22f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(ctx.getColor(R.color.cw_on_surface))
        background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(ctx.getColor(R.color.cw_surface))
            setStroke(dp(1), ctx.getColor(R.color.cw_outline))
        }
        setOnClickListener { input.requestFocus() }
    }

    private fun refresh() {
        val code = input.text.toString().filter { it.isDigit() }
        for (i in 0 until 6) {
            cells[i].text = if (i < code.length) code[i].toString() else ""
            val active = i == code.length.coerceAtMost(5)
            (cells[i].background as? GradientDrawable)?.setStroke(
                dp(if (active) 2 else 1),
                ctx.getColor(if (active) R.color.cw_primary else R.color.cw_outline)
            )
        }
    }

    private fun clipCode(): String? {
        return try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: return null
            val digits = text.filter { it.isDigit() }
            if (digits.length == 6 && text.length <= 12) digits else null
        } catch (e: Exception) {
            null
        }
    }
}
