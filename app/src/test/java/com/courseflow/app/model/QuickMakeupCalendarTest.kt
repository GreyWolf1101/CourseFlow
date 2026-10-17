package com.courseflow.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuickMakeupCalendarTest {
    private val fifthWeekSunday = LocalDate.parse("2026-10-04")

    private fun quickOverride(
        date: String = fifthWeekSunday.toString(),
        day: Int = 2,
        pattern: WeekPattern = WeekPattern.EVEN,
    ) = ScheduleDayOverride(date, replacementDayOfWeek = day, replacementWeekPattern = pattern)

    private fun state(
        override: ScheduleDayOverride = quickOverride(),
        courses: List<CourseSession> = emptyList(),
        enabled: Boolean = true,
        totalWeeks: Int = 20,
    ) = ScheduleState(
        config = SemesterConfig(
            startDate = "2026-08-31", totalWeeks = totalWeeks,
            usePublicHolidays = enabled, dayOverrides = listOf(override),
        ),
        courses = courses,
    )

    @Test
    fun `fifth actual week can explicitly teach Tuesday even week lessons`() {
        val state = state(courses = listOf(
            CourseSession(name = "Every week", dayOfWeek = 2, startPeriod = 2),
            CourseSession(name = "Even week", dayOfWeek = 2, startPeriod = 1, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "Odd week", dayOfWeek = 2, startPeriod = 1, weekPattern = WeekPattern.ODD),
            CourseSession(name = "Original Sunday", dayOfWeek = 7, startPeriod = 1),
        ))
        assertEquals(5, ScheduleCalendar.week(state.config, fifthWeekSunday))
        val day = ScheduleCalendar.day(state, fifthWeekSunday)
        assertEquals(ScheduleDayKind.MAKEUP, day.kind)
        assertEquals(listOf("Even week", "Every week"), day.courses.map { it.name })
        assertNull(day.sourceDate)
        assertEquals(2, day.replacementDayOfWeek)
        assertEquals(WeekPattern.EVEN, day.replacementWeekPattern)
        assertEquals("上周二的课 · 双周 · 共2门课", day.summary)
    }

    @Test
    fun `lesson start and end weeks follow the fifth actual week instead of fabricated parity`() {
        val state = state(courses = listOf(
            CourseSession(name = "Only week five", dayOfWeek = 2, startPeriod = 1, startWeek = 5, endWeek = 5, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "Expired", dayOfWeek = 2, startPeriod = 1, endWeek = 4, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "Not started", dayOfWeek = 2, startPeriod = 1, startWeek = 6, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "Every week expired", dayOfWeek = 2, startPeriod = 1, endWeek = 4),
            CourseSession(name = "Every week not started", dayOfWeek = 2, startPeriod = 1, startWeek = 6),
        ))
        val day = ScheduleCalendar.day(state, fifthWeekSunday)
        assertEquals(listOf("Only week five"), day.courses.map { it.name })
        assertNull(day.sourceDate)
    }

    @Test
    fun `sixth actual week can explicitly teach Monday odd lessons even with holidays disabled`() {
        val actual = LocalDate.parse("2026-10-10")
        val state = state(
            override = quickOverride(actual.toString(), 1, WeekPattern.ODD),
            enabled = false,
            courses = listOf(
                CourseSession(name = "Odd", dayOfWeek = 1, startPeriod = 2, weekPattern = WeekPattern.ODD),
                CourseSession(name = "Every", dayOfWeek = 1, startPeriod = 1),
                CourseSession(name = "Even", dayOfWeek = 1, startPeriod = 1, weekPattern = WeekPattern.EVEN),
            ),
        )
        assertEquals(6, ScheduleCalendar.week(state.config, actual))
        val day = ScheduleCalendar.day(state, actual)
        assertEquals(ScheduleDayKind.MAKEUP, day.kind)
        assertEquals(listOf("Every", "Odd"), day.courses.map { it.name })
        assertEquals("上周一的课 · 单周 · 共2门课", day.summary)
    }

    @Test
    fun `choosing actual weekday still produces an explicit makeup plan with empty message`() {
        val day = ScheduleCalendar.day(state(override = quickOverride(day = 7, pattern = WeekPattern.ODD)), fifthWeekSunday)
        assertEquals(ScheduleDayKind.MAKEUP, day.kind)
        assertNull(day.sourceDate)
        assertTrue(day.courses.isEmpty())
        assertEquals("上周日的课 · 单周 · 共0门课（当天无课）", day.summary)
    }

    @Test
    fun `invalid weekday modes and mixed modes fall back to holiday rules`() {
        val actual = fifthWeekSunday.toString()
        val invalid = listOf(
            ScheduleDayOverride(actual, replacementDayOfWeek = 0, replacementWeekPattern = WeekPattern.ODD),
            ScheduleDayOverride(actual, replacementDayOfWeek = 8, replacementWeekPattern = WeekPattern.EVEN),
            ScheduleDayOverride(actual, replacementDayOfWeek = 2),
            ScheduleDayOverride(actual, replacementWeekPattern = WeekPattern.ODD),
            ScheduleDayOverride(actual, replacementDayOfWeek = 2, replacementWeekPattern = WeekPattern.EVERY),
            ScheduleDayOverride(actual, "2026-09-29", 2, WeekPattern.EVEN),
            ScheduleDayOverride(actual, "2026-09-29", replacementDayOfWeek = 2),
            ScheduleDayOverride(actual, "2026-09-29", replacementWeekPattern = WeekPattern.EVEN),
            ScheduleDayOverride(actual, "bad date"),
            ScheduleDayOverride("bad date", replacementDayOfWeek = 2, replacementWeekPattern = WeekPattern.EVEN),
        )
        invalid.forEach { override ->
            val day = ScheduleCalendar.day(state(override), fifthWeekSunday)
            assertEquals(override.toString(), ScheduleDayKind.HOLIDAY, day.kind)
            assertTrue(day.courses.isEmpty())
            assertNull(day.replacementDayOfWeek)
            assertNull(day.replacementWeekPattern)
        }
    }

    @Test
    fun `invalid weekday override does not become a rest day when holidays are disabled`() {
        val state = state(
            override = ScheduleDayOverride(fifthWeekSunday.toString(), replacementDayOfWeek = 2),
            courses = listOf(CourseSession(name = "Original", dayOfWeek = 7, startPeriod = 1)),
            enabled = false,
        )
        val day = ScheduleCalendar.day(state, fifthWeekSunday)
        assertEquals(ScheduleDayKind.NORMAL, day.kind)
        assertEquals(listOf("Original"), day.courses.map { it.name })
    }

    @Test
    fun `invalid later weekday override retains an earlier valid mode`() {
        val base = state(courses = listOf(CourseSession(name = "Chosen", dayOfWeek = 2, startPeriod = 1)))
        val state = base.copy(config = base.config.copy(dayOverrides = listOf(
            quickOverride(),
            ScheduleDayOverride(fifthWeekSunday.toString(), replacementDayOfWeek = 2, replacementWeekPattern = WeekPattern.EVERY),
        )))
        val day = ScheduleCalendar.day(state, fifthWeekSunday)
        assertEquals(ScheduleDayKind.MAKEUP, day.kind)
        assertEquals(listOf("Chosen"), day.courses.map { it.name })
    }

    @Test
    fun `semester boundaries take priority over quick makeup both before and after semester`() {
        val before = LocalDate.parse("2026-08-30")
        val beforeDay = ScheduleCalendar.day(state(override = quickOverride(before.toString())), before)
        assertEquals(ScheduleDayKind.OUTSIDE_SEMESTER, beforeDay.kind)
        assertEquals("学期尚未开始", beforeDay.summary)
        val afterDay = ScheduleCalendar.day(state(totalWeeks = 4), fifthWeekSunday)
        assertEquals(ScheduleDayKind.OUTSIDE_SEMESTER, afterDay.kind)
        assertEquals("本学期已结束", afterDay.summary)
        assertTrue(beforeDay.courses.isEmpty())
        assertTrue(afterDay.courses.isEmpty())
        assertNull(afterDay.replacementDayOfWeek)
    }

    @Test
    fun `legacy source dates use source parity and legacy rest or normal remain distinct`() {
        val courses = listOf(
            CourseSession(name = "Source even", dayOfWeek = 1, startPeriod = 1, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "Actual odd", dayOfWeek = 1, startPeriod = 1, weekPattern = WeekPattern.ODD),
            CourseSession(name = "Sunday", dayOfWeek = 7, startPeriod = 1),
        )
        val oldDate = ScheduleCalendar.day(state(ScheduleDayOverride(fifthWeekSunday.toString(), "2026-09-21"), courses), fifthWeekSunday)
        assertEquals(ScheduleDayKind.MAKEUP, oldDate.kind)
        assertEquals(LocalDate.parse("2026-09-21"), oldDate.sourceDate)
        assertEquals(listOf("Source even"), oldDate.courses.map { it.name })
        assertNull(oldDate.replacementDayOfWeek)
        assertNull(oldDate.replacementWeekPattern)

        val rest = ScheduleCalendar.day(state(ScheduleDayOverride(fifthWeekSunday.toString()), courses), fifthWeekSunday)
        assertEquals(ScheduleDayKind.REST, rest.kind)
        val normal = ScheduleCalendar.day(state(ScheduleDayOverride(fifthWeekSunday.toString(), fifthWeekSunday.toString()), courses), fifthWeekSunday)
        assertEquals(ScheduleDayKind.NORMAL, normal.kind)
        assertEquals(listOf("Sunday"), normal.courses.map { it.name })
    }
}
