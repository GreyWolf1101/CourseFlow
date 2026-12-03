package com.courseflow.app.widget

import com.courseflow.app.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ScheduleWidgetContentTest {
    private val monday = LocalDate.of(2026,9,7)
    private val state = ScheduleState(SemesterConfig(startDate="2026-09-07",totalWeeks=2), listOf(
        CourseSession(name="单周课",dayOfWeek=1,startPeriod=1,weekPattern=WeekPattern.ODD),
        CourseSession(name="双周课",dayOfWeek=1,startPeriod=3,weekPattern=WeekPattern.EVEN)))
    @Test fun semesterBoundariesDoNotRepeatFirstOrLastWeek() {
        assertEquals("学期尚未开始",ScheduleWidgetContent.emptyMessage(state,monday.minusDays(1)))
        assertEquals("本学期已结束",ScheduleWidgetContent.emptyMessage(state,monday.plusWeeks(2)))
        assertTrue(ScheduleWidgetContent.courses(state,monday.minusDays(1)).isEmpty())
        assertTrue(ScheduleWidgetContent.courses(state,monday.plusWeeks(2)).isEmpty())
    }
    @Test fun coursesUseDateWeekAndWeekday() {
        assertEquals(listOf("单周课"),ScheduleWidgetContent.courses(state,monday).map { it.name })
        assertEquals(listOf("双周课"),ScheduleWidgetContent.courses(state,monday.plusWeeks(1)).map { it.name })
        assertTrue(ScheduleWidgetContent.courses(state,monday.plusDays(1)).isEmpty())
    }
    @Test fun emptyDaysAndSorting() {
        assertEquals("今天没有课啦",ScheduleWidgetContent.emptyMessage(state,monday.plusDays(1)))
        val many=state.copy(courses=state.courses.reversed().map { it.copy(weekPattern=WeekPattern.EVERY) })
        assertEquals(listOf(1,3),ScheduleWidgetContent.courses(many,monday).map { it.startPeriod })
    }
    @Test fun timeUsesLastPeriodDurationIncludingBreaks() {
        val custom=state.copy(config=state.config.copy(periods=listOf(
            PeriodDefinition(1,"08:00",40),PeriodDefinition(2,"09:00",50))))
        assertEquals("08:00–09:50",ScheduleWidgetContent.time(custom,state.courses.first().copy(periodSpan=2)))
        assertEquals("第1—3节",ScheduleWidgetContent.time(custom,state.courses.first().copy(periodSpan=3)))
    }

    @Test fun nationalDaySuppressesRegularCoursesAndShowsHoliday() {
        val date = LocalDate.of(2026, 10, 3)
        val holidayState = state.copy(
            config = state.config.copy(totalWeeks = 20),
            courses = listOf(CourseSession(name = "周六课", dayOfWeek = 6, startPeriod = 1)),
        )
        val plan = ScheduleCalendar.day(holidayState, date)
        assertTrue(ScheduleWidgetContent.courses(holidayState, date).isEmpty())
        assertEquals("国庆节", ScheduleWidgetContent.statusLabel(holidayState, plan))
        assertEquals("放假", ScheduleWidgetContent.countLabel(plan))
        assertEquals(plan.summary, ScheduleWidgetContent.emptyMessage(holidayState, date))
        assertTrue(ScheduleWidgetContent.emptyMessage(holidayState, date).contains("国庆"))
    }

    @Test fun makeupWithoutSchoolNoticeIsPendingEvenIfWeekendHasCourses() {
        val makeupState = state.copy(
            config = state.config.copy(totalWeeks = 20),
            courses = listOf(CourseSession(name = "周日课", dayOfWeek = 7, startPeriod = 1)),
        )
        val date = LocalDate.of(2026, 9, 20)
        val plan = ScheduleCalendar.day(makeupState, date)
        assertTrue(ScheduleWidgetContent.courses(makeupState, date).isEmpty())
        assertEquals("调休", ScheduleWidgetContent.statusLabel(makeupState, plan))
        assertEquals("待设置", ScheduleWidgetContent.countLabel(plan))
        assertEquals(plan.summary, ScheduleWidgetContent.emptyMessage(makeupState, date))
        assertNotEquals("今天没有课啦", ScheduleWidgetContent.emptyMessage(makeupState, date))
    }

    @Test fun schoolRestAndCombinedHolidayHaveShortDistinctLabels() {
        val restState = state.copy(config = state.config.copy(
            dayOverrides = listOf(ScheduleDayOverride(monday.toString())),
        ))
        val restPlan = ScheduleCalendar.day(restState, monday)
        assertTrue(ScheduleWidgetContent.courses(restState, monday).isEmpty())
        assertEquals("学校停课", ScheduleWidgetContent.statusLabel(restState, restPlan))
        assertEquals("停课", ScheduleWidgetContent.countLabel(restPlan))
        assertEquals(restPlan.summary, ScheduleWidgetContent.emptyMessage(restState, monday))

        val combinedState = state.copy(config = state.config.copy(startDate = "2025-09-01", totalWeeks = 20))
        val combinedPlan = ScheduleCalendar.day(combinedState, LocalDate.of(2025, 10, 1))
        assertEquals("国庆/中秋", ScheduleWidgetContent.statusLabel(combinedState, combinedPlan))
        assertEquals("放假", ScheduleWidgetContent.countLabel(combinedPlan))
    }

    @Test fun makeupUsesSourceDateWeekPatternInsteadOfTodayWeek() {
        val date = LocalDate.of(2026, 10, 10) // Actual week 5; source date is week 2.
        val makeupState = state.copy(config = state.config.copy(
            totalWeeks = 20,
            dayOverrides = listOf(ScheduleDayOverride(date.toString(), "2026-09-14")),
        ))
        val plan = ScheduleCalendar.day(makeupState, date)
        assertEquals(listOf("双周课"), ScheduleWidgetContent.courses(makeupState, date).map { it.name })
        assertEquals("补9.14课", ScheduleWidgetContent.statusLabel(makeupState, plan))
        assertEquals("共1门课", ScheduleWidgetContent.countLabel(plan))
    }

    @Test fun configuredMakeupWithNoSourceCoursesStillShowsItsAssignment() {
        val date = LocalDate.of(2026, 10, 10)
        val makeupState = state.copy(config = state.config.copy(
            totalWeeks = 20,
            dayOverrides = listOf(ScheduleDayOverride(date.toString(), "2026-09-08")),
        ))
        val plan = ScheduleCalendar.day(makeupState, date)
        assertTrue(ScheduleWidgetContent.courses(makeupState, date).isEmpty())
        assertEquals("补9.8课", ScheduleWidgetContent.statusLabel(makeupState, plan))
        assertEquals("共0门课", ScheduleWidgetContent.countLabel(plan))
        assertEquals(plan.summary, ScheduleWidgetContent.emptyMessage(makeupState, date))
        assertNotEquals("今天没有课啦", ScheduleWidgetContent.emptyMessage(makeupState, date))
    }

    @Test fun quickMakeupShowsChosenWeekdayAndParityIncludingEveryWeekCourses() {
        val date = LocalDate.of(2026, 10, 10) // Week 5; explicitly use the even-week Monday timetable.
        val quickState = state.copy(
            config = state.config.copy(totalWeeks = 20, dayOverrides = listOf(ScheduleDayOverride(
                date = date.toString(), replacementDayOfWeek = 1, replacementWeekPattern = WeekPattern.EVEN,
            ))),
            courses = state.courses + listOf(
                CourseSession(name = "每周课", dayOfWeek = 1, startPeriod = 5, startWeek = 5, endWeek = 5),
                CourseSession(name = "已结束课", dayOfWeek = 1, startPeriod = 7, endWeek = 4),
            ),
        )
        val plan = ScheduleCalendar.day(quickState, date)
        assertNull(plan.sourceDate)
        assertEquals(listOf("双周课", "每周课"), ScheduleWidgetContent.courses(quickState, date).map { it.name })
        assertEquals("周一·双周", ScheduleWidgetContent.statusLabel(quickState, plan))
        assertEquals("共2门课", ScheduleWidgetContent.countLabel(plan))
    }

    @Test fun quickMakeupWithoutCoursesKeepsItsWeekdayAndParityInEmptyMessage() {
        val date = LocalDate.of(2026, 10, 10)
        val quickState = state.copy(config = state.config.copy(totalWeeks = 20,
            dayOverrides = listOf(ScheduleDayOverride(
                date = date.toString(), replacementDayOfWeek = 5, replacementWeekPattern = WeekPattern.ODD,
            )),
        ))
        val plan = ScheduleCalendar.day(quickState, date)
        assertEquals("周五·单周", ScheduleWidgetContent.statusLabel(quickState, plan))
        assertEquals("共0门课", ScheduleWidgetContent.countLabel(plan))
        assertEquals(plan.summary, ScheduleWidgetContent.emptyMessage(quickState, date))
        assertTrue(ScheduleWidgetContent.emptyMessage(quickState, date).contains("周五"))
        assertTrue(ScheduleWidgetContent.emptyMessage(quickState, date).contains("单周"))
    }

    @Test fun holidayCalendarCanBeDisabledForSchoolSpecificSchedules() {
        val date = LocalDate.of(2026, 10, 3)
        val schoolState = state.copy(
            config = state.config.copy(totalWeeks = 20, usePublicHolidays = false),
            courses = listOf(CourseSession(name = "周六课", dayOfWeek = 6, startPeriod = 1)),
        )
        val plan = ScheduleCalendar.day(schoolState, date)
        assertEquals(listOf("周六课"), ScheduleWidgetContent.courses(schoolState, date).map { it.name })
        assertEquals("第4周", ScheduleWidgetContent.statusLabel(schoolState, plan))
        assertEquals("共1门课", ScheduleWidgetContent.countLabel(plan))
    }

    @Test fun newYearHolidayClearsWidgetLessonsForCrossYearSemester() {
        val date = LocalDate.of(2027, 1, 1)
        val crossYearState = state.copy(
            config = state.config.copy(startDate = "2026-12-28"),
            courses = listOf(CourseSession(name = "周五课", dayOfWeek = 5, startPeriod = 1)),
        )
        val plan = ScheduleCalendar.day(crossYearState, date)
        assertTrue(ScheduleWidgetContent.courses(crossYearState, date).isEmpty())
        assertEquals(ScheduleDayKind.HOLIDAY, plan.kind)
        assertEquals("元旦 · 放假，不用上课", ScheduleWidgetContent.emptyMessage(crossYearState, date))
    }

    @Test fun unsupportedYearShowsVisibleHolidayWarningWithAndWithoutCourses() {
        val date = LocalDate.of(2028, 9, 4)
        val futureState = state.copy(config = state.config.copy(startDate = date.toString()))
        val plan = ScheduleCalendar.day(futureState, date)
        assertEquals(listOf("单周课"), ScheduleWidgetContent.courses(futureState, date).map { it.name })
        assertEquals("假日未更新", ScheduleWidgetContent.statusLabel(futureState, plan))
        val emptyDate = date.plusDays(1)
        assertTrue(ScheduleWidgetContent.emptyMessage(futureState, emptyDate).contains("2028年节假日安排尚未更新"))
        assertFalse(ScheduleWidgetContent.emptyMessage(
            futureState.copy(config = futureState.config.copy(usePublicHolidays = false)), emptyDate,
        ).contains("尚未更新"))
    }
}
