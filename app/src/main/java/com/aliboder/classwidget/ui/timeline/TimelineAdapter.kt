package com.aliboder.classwidget.ui.timeline

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.aliboder.classwidget.R
import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Colors

/**
 * 时间线适配器：Hero / 日期段头 / 过去折叠 / 现在标线 / 课程卡 五种行。
 * 视觉口径与桌面组件、小程序时间线一致（DiffUtil 增量更新，不再全量重建视图）。
 */
class TimelineAdapter(private val onTogglePast: () -> Unit = {}) :
    ListAdapter<TimelineUiState.Row, RecyclerView.ViewHolder>(DIFF) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is TimelineUiState.Row.HeroRow -> TYPE_HERO
        is TimelineUiState.Row.Day -> TYPE_DAY
        is TimelineUiState.Row.Past -> TYPE_PAST
        is TimelineUiState.Row.Now -> TYPE_NOW
        is TimelineUiState.Row.Course -> TYPE_COURSE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HERO -> HeroVH(inflater.inflate(R.layout.item_hero, parent, false))
            TYPE_DAY -> DayVH(inflater.inflate(R.layout.item_day_header, parent, false))
            TYPE_PAST -> PastVH(inflater.inflate(R.layout.item_past_toggle, parent, false))
            TYPE_NOW -> NowVH(inflater.inflate(R.layout.item_now, parent, false))
            else -> CourseVH(inflater.inflate(R.layout.item_session, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is TimelineUiState.Row.HeroRow -> (holder as HeroVH).bind(row.hero)
            is TimelineUiState.Row.Day -> (holder as DayVH).bind(row)
            is TimelineUiState.Row.Past -> (holder as PastVH).bind(row)
            is TimelineUiState.Row.Now -> (holder as NowVH).bind(row)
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

    /** 日期段头：12月8日 | 周二 ……… 第2周（今天整行走主色） */
    class DayVH(view: View) : RecyclerView.ViewHolder(view) {
        private val date: TextView = view.findViewById(R.id.dh_date)
        private val sep: TextView = view.findViewById(R.id.dh_sep)
        private val weekday: TextView = view.findViewById(R.id.dh_weekday)
        private val week: TextView = view.findViewById(R.id.dh_week)

        fun bind(row: TimelineUiState.Row.Day) {
            val ctx = date.context
            date.text = row.dateLabel
            weekday.text = row.weekday
            week.text = row.week
            week.visibility = if (row.week.isEmpty()) View.GONE else View.VISIBLE
            if (row.isToday) {
                val primary = ctx.getColor(R.color.cw_primary)
                date.setTextColor(primary)
                sep.setTextColor(primary)
                weekday.setTextColor(primary)
                weekday.alpha = 0.75f
                week.setTextColor(primary)
            } else {
                date.setTextColor(ctx.getColor(R.color.cw_on_surface))
                sep.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
                weekday.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
                weekday.alpha = 1f
                week.setTextColor(ctx.getColor(R.color.cw_on_surface_variant))
            }
        }
    }

    inner class PastVH(view: View) : RecyclerView.ViewHolder(view) {
        private val label: TextView = view.findViewById(R.id.pt_label)
        fun bind(row: TimelineUiState.Row.Past) {
            label.text = if (row.expanded) row.label + "   ▴" else row.label + "   ▾"
            label.setOnClickListener { onTogglePast() }
        }
    }

    /** 现在标线：● ────── [距下课 23 分钟] 现在 8:12 */
    class NowVH(view: View) : RecyclerView.ViewHolder(view) {
        private val dot: View = view.findViewById(R.id.now_dot)
        private val rail: View = view.findViewById(R.id.now_rail)
        private val hint: TextView = view.findViewById(R.id.now_hint)
        private val time: TextView = view.findViewById(R.id.now_t)

        fun bind(row: TimelineUiState.Row.Now) {
            val ctx = dot.context
            val primary = ctx.getColor(R.color.cw_primary)
            dot.background = rounded(ctx, primary, 999f)
            rail.setBackgroundColor(primary)
            hint.visibility = if (row.hint.isEmpty()) View.GONE else View.VISIBLE
            hint.text = row.hint
            hint.setBackgroundResource(R.drawable.tl_hint_pill)
            hint.setTextColor(ctx.getColor(R.color.cw_on_primary_container))
            hint.setTypeface(null, if (row.strong) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            time.text = row.timeText
            time.setTextColor(primary)
        }
    }

    class CourseVH(view: View) : RecyclerView.ViewHolder(view) {
        private val root: View = view.findViewById(R.id.sc_root)
        private val strip: ImageView = view.findViewById(R.id.sc_strip)
        private val start: TextView = view.findViewById(R.id.sc_start)
        private val end: TextView = view.findViewById(R.id.sc_end)
        private val title: TextView = view.findViewById(R.id.sc_title)
        private val tagStatus: TextView = view.findViewById(R.id.sc_tag_st)
        private val tagSource: TextView = view.findViewById(R.id.sc_tag_src)
        private val pin: ImageView = view.findViewById(R.id.sc_pin)
        private val place: TextView = view.findViewById(R.id.sc_place)
        private val person: ImageView = view.findViewById(R.id.sc_person)
        private val teacher: TextView = view.findViewById(R.id.sc_teacher)

        fun bind(row: TimelineUiState.Row.Course) {
            val ctx = root.context
            val text = ctx.getColor(R.color.cw_on_surface)
            val variant = ctx.getColor(R.color.cw_on_surface_variant)
            val danger = ctx.getColor(R.color.cw_danger)
            val primary = ctx.getColor(R.color.cw_primary)
            val surface = ctx.getColor(R.color.cw_surface)

            // 卡面：进行中 = 主色描边；考试 = 淡危险底；其余 = 普通卡
            root.background = when {
                row.live -> rounded(ctx, surface, 12f, 1f, primary)
                row.exam -> rounded(ctx, ctx.getColor(R.color.cw_danger_container), 12f, 1f, ctx.getColor(R.color.cw_card_ring))
                else -> ctx.getDrawable(R.drawable.card_session_tl)
            }
            root.alpha = 1f

            val courseColor = Colors.resolve(ctx, row.seed, danger)
            strip.setColorFilter(courseColor)
            strip.alpha = if (row.past) 0.35f else 1f

            // 开始胶囊：课程色 30% 淡底（同 .tm-pill--s）
            val pale = Accent.mixOn(surface, courseColor, 0.30f)
            start.background = rounded(ctx, pale, 999f)
            start.setTextColor(if (row.exam) ctx.getColor(R.color.cw_on_danger_container) else text)
            start.text = row.startText

            // 结束胶囊：玻璃底 + 次要字色（同 .tm-pill--e）
            end.visibility = if (row.endText.isEmpty()) View.GONE else View.VISIBLE
            end.text = row.endText
            end.setTextColor(if (row.exam) ctx.getColor(R.color.cw_on_danger_container) else variant)

            title.text = row.title
            title.setTextColor(
                when {
                    row.exam -> ctx.getColor(R.color.cw_on_danger_container)
                    row.past -> variant
                    else -> text
                }
            )

            // 状态标（进行 / 结束）
            val hasStatus = row.statusLabel.isNotEmpty()
            tagStatus.visibility = if (hasStatus) View.VISIBLE else View.GONE
            if (hasStatus) {
                val color = if (row.live) primary else variant
                tagStatus.text = row.statusLabel
                tagStatus.setTextColor(if (row.live) ctx.getColor(R.color.cw_on_primary_container) else variant)
                tagStatus.background = rounded(ctx, ctx.getColor(R.color.cw_surface), 999f, 1f, color)
            }

            // 来源标（课程 / 考试 / 日程）
            val sourceColor = when (row.kind) {
                Kind.EXAM -> danger
                Kind.SCHEDULE -> ctx.getColor(R.color.cw_schedule)
                else -> ctx.getColor(R.color.cw_on_primary_container)
            }
            tagSource.text = row.sourceLabel
            tagSource.setTextColor(sourceColor)
            tagSource.background = rounded(ctx, ctx.getColor(R.color.cw_surface), 999f, 1f, sourceColor)

            // 地点 / 教师
            pin.visibility = if (row.place.isEmpty()) View.GONE else View.VISIBLE
            place.visibility = if (row.place.isEmpty()) View.GONE else View.VISIBLE
            place.text = row.place
            place.setTextColor(if (row.exam) ctx.getColor(R.color.cw_on_danger_container) else variant)
            person.visibility = if (row.teacher.isEmpty()) View.GONE else View.VISIBLE
            teacher.visibility = if (row.teacher.isEmpty()) View.GONE else View.VISIBLE
            teacher.text = row.teacher
            teacher.setTextColor(if (row.exam) ctx.getColor(R.color.cw_on_danger_container) else variant)
            pin.setColorFilter(variant)
            person.setColorFilter(variant)
        }
    }

    private companion object {
        const val TYPE_HERO = 0
        const val TYPE_DAY = 1
        const val TYPE_PAST = 2
        const val TYPE_NOW = 3
        const val TYPE_COURSE = 4

        val DIFF = object : DiffUtil.ItemCallback<TimelineUiState.Row>() {
            override fun areItemsTheSame(a: TimelineUiState.Row, b: TimelineUiState.Row): Boolean = when {
                a is TimelineUiState.Row.HeroRow && b is TimelineUiState.Row.HeroRow -> true
                a is TimelineUiState.Row.Day && b is TimelineUiState.Row.Day -> a.key == b.key
                a is TimelineUiState.Row.Past && b is TimelineUiState.Row.Past -> a.count == b.count && a.expanded == b.expanded
                a is TimelineUiState.Row.Now && b is TimelineUiState.Row.Now -> true
                a is TimelineUiState.Row.Course && b is TimelineUiState.Row.Course -> a.id == b.id
                else -> false
            }

            override fun areContentsTheSame(a: TimelineUiState.Row, b: TimelineUiState.Row): Boolean = a == b
        }
    }
}

/** 运行时圆角背景（App 侧不是 RemoteViews，可以直接造 drawable） */
internal fun rounded(
    ctx: Context,
    color: Int,
    radiusDp: Float,
    strokeDp: Float = 0f,
    strokeColor: Int = 0
): GradientDrawable = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radiusDp * ctx.resources.displayMetrics.density
    if (strokeDp > 0f) setStroke((strokeDp * ctx.resources.displayMetrics.density).toInt(), strokeColor)
}
