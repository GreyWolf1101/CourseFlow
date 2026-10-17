package com.courseflow.app.widget

import com.courseflow.app.model.CourseSession
import com.courseflow.app.model.ScheduleCalendar
import com.courseflow.app.model.ScheduleDayKind
import com.courseflow.app.model.ScheduleDayPlan
import com.courseflow.app.model.ScheduleState
import java.time.LocalDate

internal object ScheduleWidgetContent {
    fun week(state: ScheduleState, date: LocalDate): Int =
        ScheduleCalendar.week(state.config, date)

    fun courses(state: ScheduleState, date: LocalDate): List<CourseSession> =
        ScheduleCalendar.day(state, date).courses

    fun emptyMessage(state: ScheduleState, date: LocalDate): String =
        emptyMessage(state, ScheduleCalendar.day(state, date))

    fun emptyMessage(state: ScheduleState, plan: ScheduleDayPlan): String {
        val message = if (plan.kind == ScheduleDayKind.NORMAL) "今天没有课啦" else plan.summary
        return if (state.config.usePublicHolidays && !plan.calendarSupported) {
            "$message\n${plan.date.year}年节假日安排尚未更新，请核对学校通知"
        } else message
    }

    fun statusLabel(state: ScheduleState, plan: ScheduleDayPlan): String = when (plan.kind) {
        ScheduleDayKind.HOLIDAY -> plan.holidayName?.let { name ->
            if ('、' in name) name.split('、').joinToString("/") { it.removeSuffix("节") } else name
        } ?: "节假日"
        ScheduleDayKind.MAKEUP_PENDING -> "调休"
        ScheduleDayKind.MAKEUP -> plan.sourceDate?.let {
            if (it == plan.date) "按原课表" else "补${it.monthValue}.${it.dayOfMonth}课"
        } ?: plan.replacementDayOfWeek?.takeIf { it in 1..7 }?.let {
            "周${"一二三四五六日"[it - 1]}·${plan.replacementWeekPattern?.label.orEmpty()}"
        } ?: "补课"
        ScheduleDayKind.REST -> "学校停课"
        ScheduleDayKind.OUTSIDE_SEMESTER -> if (week(state, plan.date) < 1) "未开学" else "已结课"
        ScheduleDayKind.NORMAL -> if (state.config.usePublicHolidays && !plan.calendarSupported) {
            "假日未更新"
        } else "第${week(state, plan.date)}周"
    }

    fun countLabel(plan: ScheduleDayPlan): String = when (plan.kind) {
        ScheduleDayKind.HOLIDAY -> "放假"
        ScheduleDayKind.MAKEUP_PENDING -> "待设置"
        ScheduleDayKind.REST -> "停课"
        ScheduleDayKind.OUTSIDE_SEMESTER -> "无课"
        ScheduleDayKind.MAKEUP, ScheduleDayKind.NORMAL -> "共${plan.courses.size}门课"
    }

    fun time(state: ScheduleState, course: CourseSession): String {
        return state.config.courseTime(course)
    }

}
