package com.aliboder.classwidget.ui.pair

import android.app.Dialog
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.aliboder.classwidget.R

/**
 * 配对码输入：6 格只是视觉层，真正接键盘的是盖在上面的透明 EditText；
 * 打开时自动读剪贴板（小程序点一下码就能过来）。
 */
class PairCodeDialog(context: Context, private val onSubmit: (String) -> Unit) :
    Dialog(context, R.style.Theme_PairCodeDialog) {

    private val cells = arrayOfNulls<TextView>(6)
    private lateinit var input: EditText
    private lateinit var ok: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_pair_tl)
        // 底板：主题色圆角卡片（旧版靠布局里的白底 drawable，深色下会透明）
        findViewById<View>(R.id.pair_root).background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(context.getColor(R.color.cw_surface))
        }
        window?.setLayout(
            Math.min(context.resources.displayMetrics.widthPixels - dp(48), dp(380)),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        cells[0] = findViewById(R.id.pair_cell1)
        cells[1] = findViewById(R.id.pair_cell2)
        cells[2] = findViewById(R.id.pair_cell3)
        cells[3] = findViewById(R.id.pair_cell4)
        cells[4] = findViewById(R.id.pair_cell5)
        cells[5] = findViewById(R.id.pair_cell6)
        input = findViewById(R.id.pair_input)
        ok = findViewById(R.id.pair_ok)

        // 6 格等分铺满（原来固定宽度：窄屏会被裁掉最后一格/按钮）
        val gap = dp(6)
        for (i in 0 until 6) {
            val lp = LinearLayout.LayoutParams(0, cells[i]!!.layoutParams.height, 1f)
            if (i > 0) lp.marginStart = gap
            cells[i]!!.layoutParams = lp
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refresh()
        })

        ok.setOnClickListener {
            val code = input.text.toString().trim()
            if (code.length == 6) {
                dismiss()
                onSubmit(code)
            }
        }
        findViewById<View>(R.id.pair_cancel).setOnClickListener { dismiss() }

        readClipCode()?.let {
            input.setText(it)
            input.setSelection(it.length)
            findViewById<TextView>(R.id.pair_tip).text =
                "已从剪贴板填入配对码，确认无误后点「获取课表」"
        }
        refresh()
    }

    override fun show() {
        super.show()
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            decorView.setPadding(dp(20), 0, dp(20), 0)
        }
        input.requestFocus()
        input.postDelayed({
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }, 120)
    }

    /** 剪贴板里正好是 6 位数字才用（容忍「165 247」这种带空格的形态） */
    private fun readClipCode(): String? {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            if (!cm.hasPrimaryClip()) return null
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            val text = clip.getItemAt(0).coerceToText(context)?.toString() ?: return null
            val digits = text.replace(Regex("[^0-9]"), "")
            if (digits.length == 6) digits else null
        } catch (e: Exception) {
            null
        }
    }

    private fun refresh() {
        val code = input.text.toString()
        for (i in 0 until 6) {
            val filled = i < code.length
            cells[i]?.text = if (filled) code[i].toString() else ""
            cells[i]?.setBackgroundResource(if (filled) R.drawable.cell_pair_on_tl else R.drawable.cell_pair_tl)
        }
        val ready = code.length == 6
        ok.alpha = if (ready) 1f else 0.45f
        ok.isEnabled = ready
    }

    private fun dp(v: Int): Int = Math.round(v * context.resources.displayMetrics.density)
}
