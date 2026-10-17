package com.courseflow.app.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Choose either a source date or a weekday and parity; no replacement means no lessons. */
data class ScheduleDayOverride(
    val date: String,
    val replacementDate: String? = null,
    val replacementDayOfWeek: Int? = null,
    val replacementWeekPattern: WeekPattern? = null,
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
    val replacementDayOfWeek: Int? = null,
    val replacementWeekPattern: WeekPattern? = null,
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
            parseDate(entry.date) == date && validReplacement(entry)
        }
        if (override != null) {
            override.replacementDayOfWeek?.let { selectedDay ->
                val selectedPattern = requireNotNull(override.replacementWeekPattern)
                val courses = coursesForWeekday(state, selectedDay, selectedPattern, currentWeek)
                return ScheduleDayPlan(
                    date = date,
                    kind = ScheduleDayKind.MAKEUP,
                    courses = courses,
                    calendarSupported = supported,
                    summary = "上周${weekday(selectedDay)}的课 · ${selectedPattern.label} · 共${courses.size}门课" +
                        if (courses.isEmpty()) "（当天无课）" else "",
                    replacementDayOfWeek = selectedDay,
                    replacementWeekPattern = selectedPattern,
                )
            }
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

    private fun validReplacement(entry: ScheduleDayOverride): Boolean = when {
        entry.replacementDate != null ->
            entry.replacementDayOfWeek == null && entry.replacementWeekPattern == null &&
                parseDate(entry.replacementDate) != null
        entry.replacementDayOfWeek == null && entry.replacementWeekPattern == null -> true
        else -> entry.replacementDayOfWeek != null && entry.replacementDayOfWeek in 1..7 &&
            (entry.replacementWeekPattern == WeekPattern.ODD || entry.replacementWeekPattern == WeekPattern.EVEN)
    }

    /** Keep the actual semester week range; parity comes from the user's explicit selection. */
    private fun coursesForWeekday(
        state: ScheduleState,
        selectedDay: Int,
        selectedPattern: WeekPattern,
        actualWeek: Int,
    ): List<CourseSession> = state.courses.filter {
        it.dayOfWeek == selectedDay && actualWeek in it.startWeek..it.endWeek &&
            (it.weekPattern == WeekPattern.EVERY || it.weekPattern == selectedPattern)
    }.sortedWith(compareBy<CourseSession> { it.startPeriod }.thenBy { it.name })

    private fun coursesFor(state: ScheduleState, sourceDate: LocalDate): List<CourseSession> {
        val sourceWeek = week(state.config, sourceDate)
        if (sourceWeek !in 1..state.config.totalWeeks) return emptyList()
        return state.courses.filter {
            it.dayOfWeek == sourceDate.dayOfWeek.value && it.occursInWeek(sourceWeek)
        }.sortedWith(compareBy<CourseSession> { it.startPeriod }.thenBy { it.name })
    }

    private fun normalSummary(courses: List<CourseSession>): String =
        if (courses.isEmpty()) "今天没有课啦" else "今天有${courses.size}门课"

    private fun weekday(date: LocalDate): String = weekday(date.dayOfWeek.value)

    private fun weekday(dayOfWeek: Int): String =
        listOf("一", "二", "三", "四", "五", "六", "日")[dayOfWeek - 1]
}
