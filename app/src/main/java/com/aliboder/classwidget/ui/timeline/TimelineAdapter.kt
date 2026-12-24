package com.aliboder.classwidget.ui.timeline

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.graphics.Typeface
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.aliboder.classwidget.R
import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Colors
import com.aliboder.classwidget.design.WidgetPalette
import android.widget.LinearLayout
import com.aliboder.classwidget.ui.common.compactHeader
import com.aliboder.classwidget.ui.common.dp
import com.aliboder.classwidget.ui.common.glass
import com.aliboder.classwidget.ui.common.label
import com.aliboder.classwidget.ui.common.pill

/**
 * 时间线适配器：Hero / 日期段头 / 过去折叠 / 现在标线 / 课程卡 五种行。
 * 视觉口径与桌面组件、小程序时间线一致（DiffUtil 增量更新，不再全量重建视图）。
 */
class TimelineAdapter(private val p: WidgetPalette, private val onTogglePast: () -> Unit = {}) :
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

    private inner class HeroVH(v: View) : RecyclerView.ViewHolder(v) {
        init {
            if (v.context.compactHeader) {
                val next = v.findViewById<TextView>(R.id.hero_next)
                (next.parent as LinearLayout).removeView(next)
                v.findViewById<LinearLayout>(R.id.hero_follow).addView(next,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        .apply { topMargin = v.context.dp(8) })
            }
        }

        fun bind(hero: TimelineUiState.Hero) = with(itemView) {
            glass(p, 22, Accent.alpha(p.primary, if (p.dark) .23f else .19f))
            findViewById<TextView>(R.id.hero_label).label(hero.label, p.onPrimaryContainer)
            findViewById<TextView>(R.id.hero_title).label(hero.title, p.text)
            findViewById<TextView>(R.id.hero_detail).label(hero.detail, p.textVariant)
            findViewById<TextView>(R.id.hero_time).label(hero.time, p.text)
            findViewById<View>(R.id.hero_dial).visibility = if (hero.minutes.isEmpty()) View.GONE else View.VISIBLE
            findViewById<CountdownRing>(R.id.hero_ring).update(hero.progress, p.primary)
            findViewById<TextView>(R.id.hero_num).label(hero.minutes, p.onPrimaryContainer)
            findViewById<TextView>(R.id.hero_unit).label(hero.countdown, p.onPrimaryContainer)
            findViewById<View>(R.id.hero_follow).visibility = if (hero.nextTime.isEmpty()) View.GONE else View.VISIBLE
            findViewById<View>(R.id.hero_rule).setBackgroundColor(Accent.alpha(p.onPrimaryContainer, .12f))
            findViewById<TextView>(R.id.hero_next_label).apply {
                label(hero.nextLabel, p.onPrimaryContainer)
                background = context.pill(Accent.alpha(p.primary, .13f))
            }
            findViewById<TextView>(R.id.hero_next_time).label(hero.nextTime, p.onPrimaryContainer)
            findViewById<TextView>(R.id.hero_next).label(hero.nextTitle, p.text)
        }
    }

    private inner class DayVH(v: View) : RecyclerView.ViewHolder(v) {
        fun bind(day: TimelineUiState.Row.Day) = with(itemView) {
            val secondary = if (day.isToday) p.primary else p.textVariant
            findViewById<TextView>(R.id.day_date).label(day.dateLabel, if (day.isToday) p.primary else p.text)
            val weekday = if (day.count == 0) day.weekday + "  ·  无安排" else day.weekday
            findViewById<TextView>(R.id.day_weekday).label(weekday, secondary)
            findViewById<TextView>(R.id.day_week).label(day.week, secondary)
            findViewById<View>(R.id.day_sep).setBackgroundColor(Accent.alpha(secondary, .45f))
        }
    }

    private inner class PastVH(v: View) : RecyclerView.ViewHolder(v) {
        fun bind(row: TimelineUiState.Row.Past) = with(itemView) {
            findViewById<TextView>(R.id.past_label).label(row.label, p.textVariant)
            val line = Accent.alpha(p.textVariant, .18f)
            findViewById<View>(R.id.past_left).setBackgroundColor(line)
            findViewById<View>(R.id.past_right).setBackgroundColor(line)
            setOnClickListener { onTogglePast() }
        }
    }

    private inner class NowVH(v: View) : RecyclerView.ViewHolder(v) {
        fun bind(row: TimelineUiState.Row.Now) = with(itemView) {
            findViewById<View>(R.id.now_dot).background = context.pill(p.primary)
            findViewById<View>(R.id.now_line).setBackgroundColor(p.primary)
            findViewById<TextView>(R.id.now_hint).apply {
                label(row.hint, p.onPrimaryContainer)
                background = context.pill(Accent.alpha(p.nowPill, p.nowOpacity))
                setTypeface(null, if (row.strong) Typeface.BOLD else Typeface.NORMAL)
            }
            findViewById<TextView>(R.id.now_clock).label(row.timeText, p.primary)
        }
    }

    private inner class CourseVH(v: View) : RecyclerView.ViewHolder(v) {
        private val start = v.findViewById<TextView>(R.id.session_start)
        private val end = v.findViewById<TextView>(R.id.session_end)
        private val dash = v.findViewById<ImageView>(R.id.session_dash)
        private val strip = v.findViewById<View>(R.id.session_strip)
        private val title = v.findViewById<TextView>(R.id.session_title)
        private val status = v.findViewById<TextView>(R.id.session_status)
        private val source = v.findViewById<TextView>(R.id.session_source)
        private val place = v.findViewById<TextView>(R.id.session_place)
        private val teacher = v.findViewById<TextView>(R.id.session_teacher)
        private val pin = v.findViewById<ImageView>(R.id.session_pin)
        private val person = v.findViewById<ImageView>(R.id.session_person)
        private val meta = v.findViewById<View>(R.id.session_meta)

        init {
            if (v.context.compactHeader) {
                title.maxLines = 2
                // 大字下保留进行状态，避免两个标签把课名挤成一列。
                for (label in listOf(source, status)) {
                    label.setPaddingRelative(v.context.dp(5), v.context.dp(2), v.context.dp(5), v.context.dp(2))
                }
            }
        }

        private fun TextView.tag(text: String, ink: Int) {
            label(text, ink)
            background = context.pill(p.glass.first(), ink)
        }

        fun bind(row: TimelineUiState.Row.Course) = with(itemView) {
            val color = Colors.resolve(context, row.seed, WidgetPalette.EXAM)
            glass(p, 12, if (row.exam) p.dangerGlass else 0, row.progress, color)
            alpha = if (row.past) .62f else 1f
            start.label(row.startText, p.text)
            start.background = context.pill(Accent.alpha(color, .30f))
            end.label(row.endText, p.text)
            end.background = context.pill(p.glass.first())
            dash.visibility = end.visibility
            dash.setColorFilter(Accent.alpha(p.textVariant, .58f))
            strip.background = context.pill(color)
            title.label(row.title, if (row.exam) p.onDanger else p.text)
            status.tag(row.statusLabel, if (row.live) p.onPrimaryContainer else p.textVariant)
            source.tag(row.sourceLabel, when (row.kind) {
                Kind.COURSE -> p.tagCourse
                Kind.EXAM -> p.tagExam
                Kind.SCHEDULE -> p.tagManual
            })
            meta.visibility = if (row.place.isBlank() && row.teacher.isBlank()) View.GONE else View.VISIBLE
            place.text = row.place
            val ink = if (row.exam) p.onDanger else p.textVariant
            place.setTextColor(ink)
            pin.visibility = if (row.place.isBlank()) View.GONE else View.VISIBLE
            pin.setColorFilter(ink)
            teacher.label(row.teacher, p.textVariant)
            person.visibility = teacher.visibility
            person.setColorFilter(p.textVariant)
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
