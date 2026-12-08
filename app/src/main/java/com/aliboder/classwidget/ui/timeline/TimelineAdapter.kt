package com.aliboder.classwidget.ui.timeline

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.aliboder.classwidget.R
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Colors

/** 时间线适配器：Hero / 日期头 / 课程卡 三种行，DiffUtil 增量更新（不再全量重建视图） */
/** 运行时圆角背景（App 侧不是 RemoteViews，可以直接造 drawable） */
private fun rounded(ctx: android.content.Context, color: Int, radiusDp: Float): android.graphics.drawable.GradientDrawable {
    return android.graphics.drawable.GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusDp * ctx.resources.displayMetrics.density
    }
}

class TimelineAdapter(private val onTogglePast: () -> Unit = {}) :
    ListAdapter<TimelineUiState.Row, RecyclerView.ViewHolder>(DIFF) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is TimelineUiState.Row.HeroRow -> TYPE_HERO
        is TimelineUiState.Row.Day -> TYPE_DAY
        is TimelineUiState.Row.Past -> TYPE_PAST
        is TimelineUiState.Row.Course -> TYPE_COURSE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HERO -> HeroVH(inflater.inflate(R.layout.item_hero, parent, false))
            TYPE_DAY -> DayVH(inflater.inflate(R.layout.item_day_header, parent, false))
            TYPE_PAST -> PastVH(inflater.inflate(R.layout.item_past_toggle, parent, false))
            else -> CourseVH(inflater.inflate(R.layout.item_session, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is TimelineUiState.Row.HeroRow -> (holder as HeroVH).bind(row.hero)
            is TimelineUiState.Row.Day -> (holder as DayVH).bind(row)
            is TimelineUiState.Row.Past -> (holder as PastVH).bind(row)
            is TimelineUiState.Row.Course -> (holder as CourseVH).bind(row)
        }
    }

    class HeroVH(view: View) : RecyclerView.ViewHolder(view) {
        private val date: TextView = view.findViewById(R.id.hero_date)
        private val weekday: TextView = view.findViewById(R.id.hero_weekday)
        private val meta: TextView = view.findViewById(R.id.hero_meta)
        private val num: TextView = view.findViewById(R.id.hero_num)
        private val unit: TextView = view.findViewById(R.id.hero_unit)
        private val next: TextView = view.findViewById(R.id.hero_next)
        private val bar: ProgressBar = view.findViewById(R.id.hero_bar)

        fun bind(h: TimelineUiState.Hero) {
            date.text = h.dateText
            weekday.text = h.weekday
            meta.text = h.meta
            num.text = h.num
            unit.text = h.unit
            next.text = h.nextLine
            next.visibility = if (h.nextLine.isEmpty()) View.GONE else View.VISIBLE
            if (h.progress >= 0) {
                bar.visibility = View.VISIBLE
                bar.progress = h.progress
            } else {
                bar.visibility = View.GONE
            }
        }
    }

    class DayVH(view: View) : RecyclerView.ViewHolder(view) {
        private val title: TextView = view.findViewById(R.id.dh_title)
        private val count: TextView = view.findViewById(R.id.dh_count)
        fun bind(row: TimelineUiState.Row.Day) {
            title.text = row.title
            count.text = row.count.toString() + " 节"
        }
    }

    inner class PastVH(view: View) : RecyclerView.ViewHolder(view) {
        private val label: TextView = view.findViewById(R.id.pt_label)
        fun bind(row: TimelineUiState.Row.Past) {
            label.text = if (row.expanded) row.label + "   ▴" else row.label + "   ▾"
            label.setOnClickListener { onTogglePast() }
        }
    }

    class CourseVH(view: View) : RecyclerView.ViewHolder(view) {
        private val root: View = view.findViewById(R.id.sc_root)
        private val strip: android.widget.ImageView = view.findViewById(R.id.sc_strip)
        private val start: TextView = view.findViewById(R.id.sc_start)
        private val end: TextView = view.findViewById(R.id.sc_end)
        private val title: TextView = view.findViewById(R.id.sc_title)
        private val tag: TextView = view.findViewById(R.id.sc_tag)
        private val sub: TextView = view.findViewById(R.id.sc_sub)

        fun bind(row: TimelineUiState.Row.Course) {
            val ctx = root.context
            root.setBackgroundResource(if (row.live) R.drawable.card_session_live_tl else R.drawable.card_session_tl)
            root.alpha = if (row.dim && !row.live) 0.72f else 1f
            // ⛔ 显式下发文字色：继承色在切主题后会与卡片底色错配（浅色下白字看不见）
            title.setTextColor(ctx.getColor(R.color.cw_on_surface))
            sub.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            val courseColor = Colors.resolve(ctx, row.seed, ctx.getColor(R.color.cw_danger))
            strip.setColorFilter(courseColor)

            // 开始胶囊：课程色淡底 + 按对比度算出的字色（同小程序 .tm-pill--s）
            val pale = Accent.mixOn(ctx.getColor(R.color.cw_surface), courseColor, 0.16f)
            start.background = rounded(ctx, pale, 999f)
            start.setTextColor(Accent.pickOn(pale))
            start.text = row.startText

            // 结束胶囊：中性底 + 次要字色（同 .tm-pill--e）
            end.background = rounded(ctx, ctx.getColor(R.color.cw_surface), 999f)
            end.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            end.text = row.endText
            end.visibility = if (row.endText.isEmpty()) View.GONE else View.VISIBLE
            title.text = row.title
            sub.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            sub.text = row.sub
            sub.visibility = if (row.sub.isEmpty()) View.GONE else View.VISIBLE

            tag.text = row.tag
            when (row.tagStyle) {
                TimelineUiState.TagStyle.LIVE -> {
                    tag.setBackgroundResource(R.drawable.pill_live_tl)
                    tag.setTextColor(ctx.getColor(R.color.cw_primary))
                }
                TimelineUiState.TagStyle.EXAM -> {
                    tag.setBackgroundResource(R.drawable.pill_exam_tl)
                    tag.setTextColor(ctx.getColor(R.color.cw_on_danger_container))
                }
                TimelineUiState.TagStyle.MUTE -> {
                    tag.setBackgroundResource(R.drawable.pill_mute_tl)
                    tag.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
                }
            }
        }
    }

    private companion object {
        const val TYPE_HERO = 0
        const val TYPE_DAY = 1
        const val TYPE_PAST = 2
        const val TYPE_COURSE = 3

        val DIFF = object : DiffUtil.ItemCallback<TimelineUiState.Row>() {
            override fun areItemsTheSame(a: TimelineUiState.Row, b: TimelineUiState.Row): Boolean = when {
                a is TimelineUiState.Row.HeroRow && b is TimelineUiState.Row.HeroRow -> true
                a is TimelineUiState.Row.Day && b is TimelineUiState.Row.Day -> a.key == b.key
            a is TimelineUiState.Row.Past && b is TimelineUiState.Row.Past -> a.count == b.count && a.expanded == b.expanded
                a is TimelineUiState.Row.Course && b is TimelineUiState.Row.Course -> a.id == b.id
                else -> false
            }

            override fun areContentsTheSame(a: TimelineUiState.Row, b: TimelineUiState.Row): Boolean = a == b
        }
    }
}
