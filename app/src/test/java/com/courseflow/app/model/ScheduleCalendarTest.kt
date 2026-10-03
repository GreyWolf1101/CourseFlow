package com.courseflow.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleCalendarTest {
    private fun date(value: String): LocalDate = LocalDate.parse(value)

    private fun allDaysState(year: Int = 2026) = ScheduleState(
        config = SemesterConfig(startDate = "$year-01-01", totalWeeks = 54),
        courses = (1..7).map {
            CourseSession(name = "星期${it}课", dayOfWeek = it, startPeriod = 1, endWeek = 54)
        },
    )

    @Test
    fun `National Day 2026 cancels Saturday lessons`() {
        val state = allDaysState().copy(config = SemesterConfig(startDate = "2026-08-31"))
        val day = ScheduleCalendar.day(state, date("2026-10-03"))
        assertEquals(ScheduleDayKind.HOLIDAY, day.kind)
        assertEquals("国庆节", day.holidayName)
        assertEquals("国庆节 · 放假，不用上课", day.summary)
        assertTrue(day.courses.isEmpty())
        assertTrue(day.calendarSupported)
    }

    @Test
    fun `published holiday periods include every boundary and exclude adjacent days`() {
        val expected = mapOf(
            2025 to listOf(
                Triple("元旦", "2025-01-01", "2025-01-01"),
                Triple("春节", "2025-01-28", "2025-02-04"),
                Triple("清明节", "2025-04-04", "2025-04-06"),
                Triple("劳动节", "2025-05-01", "2025-05-05"),
                Triple("端午节", "2025-05-31", "2025-06-02"),
                Triple("国庆节、中秋节", "2025-10-01", "2025-10-08"),
            ),
            2026 to listOf(
                Triple("元旦", "2026-01-01", "2026-01-03"),
                Triple("春节", "2026-02-15", "2026-02-23"),
                Triple("清明节", "2026-04-04", "2026-04-06"),
                Triple("劳动节", "2026-05-01", "2026-05-05"),
                Triple("端午节", "2026-06-19", "2026-06-21"),
                Triple("中秋节", "2026-09-25", "2026-09-27"),
                Triple("国庆节", "2026-10-01", "2026-10-07"),
            ),
        )
        assertEquals(expected.keys, NationalHolidayCalendar.supportedYears)
        expected.forEach { (year, periods) ->
            assertEquals(periods.size, NationalHolidayCalendar.holidaysFor(year).size)
            periods.forEach { (name, start, end) ->
                var cursor = date(start)
                while (!cursor.isAfter(date(end))) {
                    assertEquals(name, NationalHolidayCalendar.holidayOn(cursor)?.name)
                    assertEquals(ScheduleDayKind.HOLIDAY, ScheduleCalendar.day(allDaysState(year), cursor).kind)
                    cursor = cursor.plusDays(1)
                }
                assertNull(NationalHolidayCalendar.holidayOn(date(start).minusDays(1)))
                assertNull(NationalHolidayCalendar.holidayOn(date(end).plusDays(1)))
            }
        }
    }

    @Test
    fun `all official adjusted workdays require a school lesson mapping`() {
        val expected = mapOf(
            2025 to listOf("2025-01-26", "2025-02-08", "2025-04-27", "2025-09-28", "2025-10-11"),
            2026 to listOf("2026-01-04", "2026-02-14", "2026-02-28", "2026-05-09", "2026-09-20", "2026-10-10"),
        )
        expected.forEach { (year, dates) ->
            assertEquals(dates.map(::date), NationalHolidayCalendar.makeupDaysFor(year).map { it.date })
            dates.forEach {
                val day = ScheduleCalendar.day(allDaysState(year), date(it))
                assertEquals(ScheduleDayKind.MAKEUP_PENDING, day.kind)
                assertTrue(day.courses.isEmpty())
                assertTrue(day.summary.contains("补课安排待设置"))
                assertNull(NationalHolidayCalendar.holidayOn(date(it)))
                assertNull(NationalHolidayCalendar.makeupDayOn(date(it).minusDays(1)))
                assertNull(NationalHolidayCalendar.makeupDayOn(date(it).plusDays(1)))
            }
        }
    }

    @Test
    fun `replacement uses source weekday week range and odd even pattern`() {
        val state = ScheduleState(
            config = SemesterConfig(
                startDate = "2026-08-31",
                dayOverrides = listOf(ScheduleDayOverride("2026-10-10", "2026-10-02")),
            ),
            courses = listOf(
                CourseSession(name = "Source odd", dayOfWeek = 5, startPeriod = 1, weekPattern = WeekPattern.ODD),
                CourseSession(name = "Actual even", dayOfWeek = 5, startPeriod = 1, weekPattern = WeekPattern.EVEN),
                CourseSession(name = "Wrong weekday", dayOfWeek = 6, startPeriod = 1),
                CourseSession(name = "Expired", dayOfWeek = 5, startPeriod = 1, endWeek = 4),
                CourseSession(name = "Not begun", dayOfWeek = 5, startPeriod = 1, startWeek = 6),
            ),
        )
        assertEquals(6, ScheduleCalendar.week(state.config, date("2026-10-10")))
        assertEquals(5, ScheduleCalendar.week(state.config, date("2026-10-02")))
        val day = ScheduleCalendar.day(state, date("2026-10-10"))
        assertEquals(ScheduleDayKind.MAKEUP, day.kind)
        assertEquals(date("2026-10-02"), day.sourceDate)
        assertEquals(listOf("Source odd"), day.courses.map { it.name })
        assertEquals("补10/2（周五）的课 · 共1门课", day.summary)
    }

    @Test
    fun `replacement reads ordinary lessons without resolving source overrides or holidays`() {
        val state = allDaysState().copy(
            config = allDaysState().config.copy(
                dayOverrides = listOf(
                    ScheduleDayOverride("2026-10-10", "2026-10-02"),
                    ScheduleDayOverride("2026-10-02", "2026-10-10"),
                ),
            ),
        )
        val day = ScheduleCalendar.day(state, date("2026-10-10"))
        assertEquals(listOf("星期5课"), day.courses.map { it.name })
    }

    @Test
    fun `manual same day override restores lessons on a holiday and null suspends lessons`() {
        val normalState = allDaysState().let { state ->
            state.copy(config = state.config.copy(dayOverrides = listOf(ScheduleDayOverride("2026-10-03", "2026-10-03"))))
        }
        val normal = ScheduleCalendar.day(normalState, date("2026-10-03"))
        assertEquals(ScheduleDayKind.NORMAL, normal.kind)
        assertEquals(1, normal.courses.size)
        val restState = normalState.copy(config = normalState.config.copy(dayOverrides = listOf(ScheduleDayOverride("2026-10-03"))))
        val rest = ScheduleCalendar.day(restState, date("2026-10-03"))
        assertEquals(ScheduleDayKind.REST, rest.kind)
        assertEquals("今天停课，不用上课", rest.summary)
        assertTrue(rest.courses.isEmpty())
    }

    @Test
    fun `semester boundaries take priority over holidays and overrides`() {
        val state = allDaysState().copy(
            config = SemesterConfig(
                startDate = "2026-09-07", totalWeeks = 4,
                dayOverrides = listOf(ScheduleDayOverride("2026-10-10", "2026-09-08")),
            ),
        )
        val before = ScheduleCalendar.day(state, date("2026-09-06"))
        assertEquals(0, ScheduleCalendar.week(state.config, before.date))
        assertEquals(ScheduleDayKind.OUTSIDE_SEMESTER, before.kind)
        assertEquals("学期尚未开始", before.summary)
        assertEquals(ScheduleDayKind.HOLIDAY, ScheduleCalendar.day(state, date("2026-10-04")).kind)
        val after = ScheduleCalendar.day(state, date("2026-10-10"))
        assertEquals(5, ScheduleCalendar.week(state.config, after.date))
        assertEquals(ScheduleDayKind.OUTSIDE_SEMESTER, after.kind)
        assertEquals("本学期已结束", after.summary)
        assertTrue(after.courses.isEmpty())
    }

    @Test
    fun `disabling national calendar uses original lessons and keeps manual overrides`() {
        val state = allDaysState().let { it.copy(config = it.config.copy(usePublicHolidays = false)) }
        assertEquals(ScheduleDayKind.NORMAL, ScheduleCalendar.day(state, date("2026-10-03")).kind)
        assertEquals(1, ScheduleCalendar.day(state, date("2026-10-10")).courses.size)
        val rest = state.copy(config = state.config.copy(dayOverrides = listOf(ScheduleDayOverride("2026-10-03"))))
        assertEquals(ScheduleDayKind.REST, ScheduleCalendar.day(rest, date("2026-10-03")).kind)
    }

    @Test
    fun `unsupported year reports uncertainty and retains ordinary lessons`() {
        val state = allDaysState(2027)
        val day = ScheduleCalendar.day(state, date("2027-10-01"))
        assertFalse(day.calendarSupported)
        assertEquals(ScheduleDayKind.NORMAL, day.kind)
        assertEquals(1, day.courses.size)
        assertTrue(NationalHolidayCalendar.holidaysFor(2027).isEmpty())
        assertTrue(NationalHolidayCalendar.makeupDaysFor(2027).isEmpty())
    }

    @Test
    fun `malformed overrides are ignored without crashing`() {
        val state = allDaysState().let {
            it.copy(config = it.config.copy(dayOverrides = listOf(
                ScheduleDayOverride("bad date"),
                ScheduleDayOverride("2026-10-03", "2026-02-30"),
                ScheduleDayOverride("2026-10-03", "bad date"),
            )))
        }
        assertEquals(ScheduleDayKind.HOLIDAY, ScheduleCalendar.day(state, date("2026-10-03")).kind)
    }

    @Test
    fun `later malformed override does not hide an earlier valid override`() {
        val state = allDaysState().let {
            it.copy(config = it.config.copy(dayOverrides = listOf(
                ScheduleDayOverride("2026-10-03", "2026-10-03"),
                ScheduleDayOverride("2026-10-03", "not a date"),
            )))
        }
        val day = ScheduleCalendar.day(state, date("2026-10-03"))
        assertEquals(ScheduleDayKind.NORMAL, day.kind)
        assertEquals(1, day.courses.size)
    }

    @Test
    fun `source outside semester cannot create lessons by clamping its week`() {
        val state = allDaysState().copy(
            config = SemesterConfig(
                startDate = "2026-08-31",
                dayOverrides = listOf(ScheduleDayOverride("2026-10-10", "2026-08-28")),
            ),
        )
        val day = ScheduleCalendar.day(state, date("2026-10-10"))
        assertEquals(ScheduleDayKind.MAKEUP, day.kind)
        assertEquals(date("2026-08-28"), day.sourceDate)
        assertTrue(day.courses.isEmpty())
        assertTrue(day.summary.contains("当天无课"))
    }

    @Test
    fun `courses are ordered by period then name and empty makeup is explicit`() {
        val state = ScheduleState(
            config = SemesterConfig(startDate = "2026-08-31", dayOverrides = listOf(ScheduleDayOverride("2026-10-10", "2026-09-29"))),
            courses = listOf(
                CourseSession(name = "Z", dayOfWeek = 2, startPeriod = 3),
                CourseSession(name = "B", dayOfWeek = 2, startPeriod = 1),
                CourseSession(name = "A", dayOfWeek = 2, startPeriod = 1),
            ),
        )
        assertEquals(listOf("A", "B", "Z"), ScheduleCalendar.day(state, date("2026-10-10")).courses.map { it.name })
        val empty = ScheduleCalendar.day(state.copy(courses = emptyList()), date("2026-10-10"))
        assertEquals(ScheduleDayKind.MAKEUP, empty.kind)
        assertTrue(empty.summary.contains("当天无课"))
        assertEquals("今天没有课啦", ScheduleCalendar.day(state.copy(courses = emptyList()), date("2026-09-29")).summary)
    }
}
