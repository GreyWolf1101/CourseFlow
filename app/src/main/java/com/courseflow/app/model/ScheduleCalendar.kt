package com.courseflow.app.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Null means no lessons; the same date restores its ordinary timetable. */
data class ScheduleDayOverride(
    val date: String,
    val replacementDate: String? = null,
)

enum class ScheduleDayKind {
    NORMAL, HOLIDAY, MAKEUP_PENDING, MAKEUP, REST, OUTSIDE_SEMESTER,
}

data class ScheduleDayPlan(
    val date: LocalDate,
    val kind: ScheduleDayKind,
    val holidayName: String? = null,
    val sourceDate: LocalDate? = null,
    val courses: List<CourseSession> = emptyList(),
    val calendarSupported: Boolean,
    val summary: String,
)

/** Resolve lessons for a real date, without clamping it into the semester. */
object ScheduleCalendar {
    fun week(config: SemesterConfig, date: LocalDate): Int =
        (Math.floorDiv(ChronoUnit.DAYS.between(config.monday(), date), 7) + 1).toInt()

    fun day(state: ScheduleState, date: LocalDate = LocalDate.now()): ScheduleDayPlan {
        val config = state.config
        val supported = date.year in NationalHolidayCalendar.supportedYears
        val currentWeek = week(config, date)
        if (currentWeek < 1 || currentWeek > config.totalWeeks) {
            return ScheduleDayPlan(
                date = date,
                kind = ScheduleDayKind.OUTSIDE_SEMESTER,
                calendarSupported = supported,
                summary = if (currentWeek < 1) "学期尚未开始" else "本学期已结束",
            )
        }

        // Ignore malformed stored overrides. The last valid entry wins.
        val override = config.dayOverrides.lastOrNull { entry ->
            parseDate(entry.date) == date &&
                (entry.replacementDate == null || parseDate(entry.replacementDate) != null)
        }
        if (override != null) {
            val sourceDate = override.replacementDate?.let(::parseDate)
            if (sourceDate == null) {
                return ScheduleDayPlan(
                    date = date,
                    kind = ScheduleDayKind.REST,
                    calendarSupported = supported,
                    summary = "今天停课，不用上课",
                )
            }
            val courses = coursesFor(state, sourceDate)
            val sameDay = sourceDate == date
            return ScheduleDayPlan(
                date = date,
                kind = if (sameDay) ScheduleDayKind.NORMAL else ScheduleDayKind.MAKEUP,
                sourceDate = sourceDate,
                courses = courses,
                calendarSupported = supported,
                summary = if (sameDay) normalSummary(courses) else
                    "补${sourceDate.monthValue}/${sourceDate.dayOfMonth}（周${weekday(sourceDate)}）的课 · 共${courses.size}门课" +
                        if (courses.isEmpty()) "（当天无课）" else "",
            )
        }

        if (config.usePublicHolidays) {
            NationalHolidayCalendar.holidayOn(date)?.let { holiday ->
                return ScheduleDayPlan(
                    date = date,
                    kind = ScheduleDayKind.HOLIDAY,
                    holidayName = holiday.name,
                    calendarSupported = supported,
                    summary = "${holiday.name} · 放假，不用上课",
                )
            }
            NationalHolidayCalendar.makeupDayOn(date)?.let { makeup ->
                return ScheduleDayPlan(
                    date = date,
                    kind = ScheduleDayKind.MAKEUP_PENDING,
                    holidayName = makeup.holidayName,
                    calendarSupported = supported,
                    summary = "${makeup.holidayName}调休 · 补课安排待设置",
                )
            }
        }

        val courses = coursesFor(state, date)
        return ScheduleDayPlan(
            date = date,
            kind = ScheduleDayKind.NORMAL,
            sourceDate = date,
            courses = courses,
            calendarSupported = supported,
            summary = normalSummary(courses),
        )
    }

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value) }.getOrNull()

    private fun coursesFor(state: ScheduleState, sourceDate: LocalDate): List<CourseSession> {
        val sourceWeek = week(state.config, sourceDate)
        if (sourceWeek !in 1..state.config.totalWeeks) return emptyList()
        return state.courses.filter {
            it.dayOfWeek == sourceDate.dayOfWeek.value && it.occursInWeek(sourceWeek)
        }.sortedWith(compareBy<CourseSession> { it.startPeriod }.thenBy { it.name })
    }

    private fun normalSummary(courses: List<CourseSession>): String =
        if (courses.isEmpty()) "今天没有课啦" else "今天有${courses.size}门课"

    private fun weekday(date: LocalDate): String =
        listOf("一", "二", "三", "四", "五", "六", "日")[date.dayOfWeek.value - 1]
}
