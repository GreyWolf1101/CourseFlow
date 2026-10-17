package com.courseflow.app

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.courseflow.app.data.ScheduleRepository
import com.courseflow.app.model.*
import com.courseflow.app.ui.CourseFlowApp
import com.courseflow.app.ui.theme.CourseFlowTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

class QuickMakeupHomeTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var repository: ScheduleRepository

    @Before fun prepare() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("courseflow_schedule", Context.MODE_PRIVATE).edit().clear().commit()
        repository = ScheduleRepository(context)
        repository.importCourses(listOf(
            CourseSession(name = "周五每周课程", dayOfWeek = 5, startPeriod = 1),
            CourseSession(name = "周五双周课程", dayOfWeek = 5, startPeriod = 3, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "周五单周课程", dayOfWeek = 5, startPeriod = 5, weekPattern = WeekPattern.ODD),
            CourseSession(name = "第六周才开始", dayOfWeek = 5, startPeriod = 7, startWeek = 6),
            CourseSession(name = "周六原课程", dayOfWeek = 6, startPeriod = 1),
        ), true, SemesterConfig(startDate = "2026-09-07"))
    }

    private fun launch(today: LocalDate = LocalDate.of(2026, 10, 10)) {
        compose.setContent { CourseFlowTheme { CourseFlowApp(repository, today) } }
    }

    @Test fun pendingRowSavesWeekdayAndParityImmediately() {
        launch()
        compose.onNodeWithContentDescription("今日调休课程设置").performClick()
        compose.onNodeWithText("设置调休课程").assertIsDisplayed()
        compose.onNodeWithText("10月10日 · 第5周").assertIsDisplayed()
        compose.onNode(hasText("周五") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("双周", substring = false).performClick()
        compose.onNodeWithText("预览 · 周五 · 双周 · 共2门课").assertIsDisplayed()
        saveScreenshot("quick-makeup-dialog.png", dialog = true)
        compose.onNodeWithText("保存安排").performClick()
        compose.onNodeWithText("上周五的课 · 双周 · 共2门课").assertIsDisplayed()
        assertVisible("周五每周课程")
        assertVisible("周五双周课程")
        assertNotVisible("周五单周课程")
        assertNotVisible("第六周才开始")
        assertNotVisible("周六原课程")
        compose.runOnIdle {
            val reloaded = ScheduleRepository(ApplicationProvider.getApplicationContext<Context>()).state.value
            assertEquals(listOf(ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 5,
                replacementWeekPattern = WeekPattern.EVEN)), reloaded.config.dayOverrides)
            assertEquals(listOf("周五每周课程", "周五双周课程"),
                ScheduleCalendar.day(reloaded, LocalDate.of(2026, 10, 10)).courses.map { it.name })
        }
        saveScreenshot("quick-makeup-home.png")
    }

    @Test fun headerSupportsEditingCancelAndRestore() {
        repository.upsertDayOverride(ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 5,
            replacementWeekPattern = WeekPattern.EVEN))
        launch()
        compose.onNodeWithContentDescription("设置2026-10-10调休课程").performClick()
        compose.onNode(hasText("周五") and hasAnyAncestor(isDialog())).assertIsSelected()
        compose.onNodeWithText("双周", substring = false).assertIsSelected()
        compose.onNodeWithText("单周", substring = false).performClick()
        compose.onNodeWithText("预览 · 周五 · 单周 · 共2门课").assertIsDisplayed()
        compose.onNodeWithText("取消", substring = false).performClick()
        compose.runOnIdle { assertEquals(WeekPattern.EVEN, repository.state.value.config.dayOverrides.single().replacementWeekPattern) }
        compose.onNodeWithText("修改安排").performClick()
        compose.onNodeWithText("单周", substring = false).performClick()
        compose.onNodeWithText("保存安排").performClick()
        compose.onNodeWithText("上周五的课 · 单周 · 共2门课").assertIsDisplayed()
        assertVisible("周五单周课程")
        assertNotVisible("周五双周课程")
        compose.onNodeWithContentDescription("设置2026-10-10调休课程").performClick()
        compose.onNodeWithText("恢复自动安排").performScrollTo().performClick()
        compose.onNodeWithText("国庆节调休 · 补课安排待设置").assertIsDisplayed()
        compose.runOnIdle { assertTrue(repository.state.value.config.dayOverrides.isEmpty()) }
    }

    @Test fun futurePendingColumnSetsItsDateWhileTodayRemainsHoliday() {
        launch(LocalDate.of(2026, 10, 4))
        compose.onNodeWithContentDescription("选择周次，当前第4周").performClick()
        compose.onNode(hasText("5") and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("设置2026-10-10调休课程，点击空白时段").performClick()
        compose.onNodeWithText("10月10日 · 第5周").assertIsDisplayed()
        compose.onNode(hasText("周五") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("双周", substring = false).performClick()
        compose.onNodeWithText("保存安排").performClick()
        compose.onNodeWithText("国庆节 · 放假，不用上课").assertIsDisplayed()
        assertVisible("周五双周课程")
        compose.runOnIdle {
            assertEquals("2026-10-10", repository.state.value.config.dayOverrides.single().date)
            assertEquals(ScheduleDayKind.HOLIDAY,
                ScheduleCalendar.day(repository.state.value, LocalDate.of(2026, 10, 4)).kind)
        }
    }

    private fun assertVisible(text: String) {
        val matches = compose.onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag("schedule-day-2026-10-10")))
        assertTrue(matches.fetchSemanticsNodes().indices.any { runCatching { matches[it].assertIsDisplayed() }.isSuccess })
    }

    private fun assertNotVisible(text: String) {
        compose.onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag("schedule-day-2026-10-10"))).assertCountEquals(0)
    }

    private fun saveScreenshot(name: String, dialog: Boolean = false) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val node = if (dialog) compose.onNode(isDialog()) else compose.onRoot()
        val bitmap = node.captureToImage().asAndroidBitmap()
        File(context.cacheDir, name).outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
