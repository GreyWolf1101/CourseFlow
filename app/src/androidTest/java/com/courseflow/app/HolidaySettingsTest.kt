package com.courseflow.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import com.courseflow.app.data.ScheduleRepository
import com.courseflow.app.model.*
import com.courseflow.app.ui.CourseFlowApp
import com.courseflow.app.ui.theme.CourseFlowTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.io.File

class HolidaySettingsTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var repository: ScheduleRepository

    @Before fun prepare() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("courseflow_schedule", Context.MODE_PRIVATE).edit().clear().commit()
        repository = ScheduleRepository(context)
        repository.importCourses(listOf(
            CourseSession(name = "原周六课程", dayOfWeek = 6, startPeriod = 1),
            CourseSession(name = "偶周被补课程", dayOfWeek = 5, startPeriod = 3, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "奇周不应出现", dayOfWeek = 5, startPeriod = 3, weekPattern = WeekPattern.ODD),
        ), true, SemesterConfig(startDate = "2026-09-07"))
        compose.setContent { CourseFlowTheme { CourseFlowApp(repository, LocalDate.of(2026, 10, 3)) } }
    }

    @Test fun nationalDaySuppressesCoursesAndShowsAnnualCalendar() {
        compose.onNodeWithText("国庆节 · 放假，不用上课").assertIsDisplayed()
        compose.onAllNodesWithText("原周六课程").assertCountEquals(0)
        val holidayLabels = compose.onAllNodesWithText("放假", substring = false)
        assertTrue(holidayLabels.fetchSemanticsNodes().indices.any { index ->
            runCatching { holidayLabels[index].assertIsDisplayed() }.isSuccess
        })
        saveScreenshot("holiday-home.png")
        compose.onNodeWithContentDescription("课表设置").performClick()
        compose.onNodeWithText("查看放假与调休安排").performScrollTo().performClick()
        compose.onNodeWithText("全国放假与调休安排").assertIsDisplayed()
        compose.onNodeWithText("国庆节", substring = false).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("查看国务院通知原文").performScrollTo().assertIsDisplayed()
    }

    @Test fun makeupUsesSourceWeekAndSurvivesSavingAndReloading() {
        compose.onNodeWithContentDescription("课表设置").performClick()
        compose.onNodeWithText("设置补课或停课").performScrollTo().performClick()
        compose.onNodeWithText("上课或停课日期（yyyy-MM-dd）").performTextReplacement("2026-10-10")
        compose.onNodeWithText("补哪一天的课（yyyy-MM-dd）").performTextReplacement("2026-10-02")
        compose.onNodeWithText("应用安排").performClick()
        compose.onNodeWithText("保存", substring = false).performClick()
        compose.runOnIdle {
            val reloaded = ScheduleRepository(ApplicationProvider.getApplicationContext<Context>()).state.value
            assertEquals(listOf(ScheduleDayOverride("2026-10-10", "2026-10-02")), reloaded.config.dayOverrides)
            val plan = ScheduleCalendar.day(reloaded, LocalDate.of(2026, 10, 10))
            assertEquals(listOf("偶周被补课程"), plan.courses.map { it.name })
        }
        compose.onNodeWithContentDescription("选择周次，当前第4周").performClick()
        compose.onNode(hasText("5") and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("偶周被补课程").onFirst().assertIsDisplayed()
        compose.onNodeWithText("补课", substring = false).assertIsDisplayed()
        val originalCourses = compose.onAllNodesWithText("原周六课程")
        // Pager retains adjacent weeks, whose lessons may exist outside the visible page.
        originalCourses.fetchSemanticsNodes().indices.forEach { originalCourses[it].assertIsNotDisplayed() }
        saveScreenshot("holiday-makeup.png")
    }

    @Test fun schoolCanRestoreHolidayLessonsAndResetToAutomatic() {
        compose.onNodeWithContentDescription("课表设置").performClick()
        compose.onNodeWithText("设置补课或停课").performScrollTo().performClick()
        compose.onNodeWithText("上课或停课日期（yyyy-MM-dd）").performTextReplacement("2026-10-03")
        compose.onNodeWithText("原课表", substring = false).performClick()
        compose.onNodeWithText("应用安排").performClick()
        compose.onNodeWithText("保存", substring = false).performClick()
        compose.onNodeWithText("今天有1门课").assertIsDisplayed()
        compose.onAllNodesWithText("原周六课程").onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("课表设置").performClick()
        compose.onNodeWithContentDescription("修改2026-10-03课程安排").performScrollTo().performClick()
        compose.onNodeWithText("恢复自动安排").performClick()
        compose.onNodeWithText("保存", substring = false).performClick()
        compose.onNodeWithText("国庆节 · 放假，不用上课").assertIsDisplayed()
        compose.runOnIdle { assertTrue(repository.state.value.config.dayOverrides.isEmpty()) }
    }

    private fun saveScreenshot(name: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(context.cacheDir, name).outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
