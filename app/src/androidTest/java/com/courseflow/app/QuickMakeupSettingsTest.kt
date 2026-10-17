package com.courseflow.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.courseflow.app.data.ScheduleRepository
import com.courseflow.app.model.*
import com.courseflow.app.ui.CourseFlowApp
import com.courseflow.app.ui.theme.CourseFlowTheme
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class QuickMakeupSettingsTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var repository: ScheduleRepository
    private val makeupDate = LocalDate.of(2026, 10, 10)

    @Before fun prepare() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("courseflow_schedule", Context.MODE_PRIVATE).edit().clear().commit()
        repository = ScheduleRepository(context)
        repository.importCourses(listOf(
            CourseSession(name = "每周周五课", dayOfWeek = 5, startPeriod = 1),
            CourseSession(name = "双周周五课", dayOfWeek = 5, startPeriod = 3, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "单周周五课", dayOfWeek = 5, startPeriod = 5, weekPattern = WeekPattern.ODD),
            CourseSession(name = "已经结束的双周课", dayOfWeek = 5, startPeriod = 7, endWeek = 4, weekPattern = WeekPattern.EVEN),
            CourseSession(name = "原周六课", dayOfWeek = 6, startPeriod = 1),
        ), true, SemesterConfig(startDate = "2026-09-07"))
        compose.setContent { CourseFlowTheme { CourseFlowApp(repository, LocalDate.of(2026, 10, 3)) } }
    }

    @Test fun officialMakeupQuickPreviewSavesDraftAndPersistsSelectedValues() {
        val originalCourses = repository.state.value.courses
        openQuickSettings()
        compose.onNodeWithText("设置调休课程").assertIsDisplayed()
        compose.onNodeWithText("10月10日 · 第5周").assertIsDisplayed()
        compose.onAllNodesWithText("补哪一天的课（yyyy-MM-dd）").assertCountEquals(0)
        dialogChip("周六").assertIsSelected()
        dialogChip("单周").assertIsSelected()
        chooseFridayEvenAndCheckPreview()
        compose.runOnIdle { assertTrue(repository.state.value.config.dayOverrides.isEmpty()) }

        compose.onNodeWithText("保存安排", substring = false).performClick()
        compose.onNodeWithText("上周五的课 · 双周").performScrollTo().assertIsDisplayed()
        // The dialog applies the settings draft; the page's Save commits it.
        compose.runOnIdle { assertTrue(repository.state.value.config.dayOverrides.isEmpty()) }
        compose.onNodeWithText("保存", substring = false).performClick()
        compose.runOnIdle {
            val reloaded = ScheduleRepository(ApplicationProvider.getApplicationContext<Context>()).state.value
            assertEquals(listOf(ScheduleDayOverride(
                date = makeupDate.toString(), replacementDayOfWeek = 5, replacementWeekPattern = WeekPattern.EVEN,
            )), reloaded.config.dayOverrides)
            assertEquals(listOf("每周周五课", "双周周五课"), ScheduleCalendar.day(reloaded, makeupDate).courses.map { it.name })
            assertEquals(originalCourses, reloaded.courses)
        }

        openQuickSettings()
        dialogChip("周五").assertIsSelected()
        dialogChip("双周").assertIsSelected()
        dialogChip("周六").assertIsNotSelected()
        dialogChip("单周").assertIsNotSelected()
        compose.onNodeWithText("取消", substring = false).performClick()
    }

    @Test fun cancellingQuickChoicesDoesNotChangeDraftOrSavedConfiguration() {
        val original = repository.state.value
        openQuickSettings()
        chooseFridayEvenAndCheckPreview()
        compose.onNodeWithText("取消", substring = false).performClick()
        compose.runOnIdle { assertEquals(original, repository.state.value) }

        compose.onNodeWithContentDescription("设置2026-10-10 调休补课").performScrollTo().performClick()
        dialogChip("周六").assertIsSelected()
        dialogChip("单周").assertIsSelected()
        compose.onNodeWithText("取消", substring = false).performClick()
        compose.onNodeWithText("保存", substring = false).performClick()
        compose.runOnIdle {
            val reloaded = ScheduleRepository(ApplicationProvider.getApplicationContext<Context>()).state.value
            assertEquals(original, reloaded)
            assertEquals(ScheduleDayKind.MAKEUP_PENDING, ScheduleCalendar.day(reloaded, makeupDate).kind)
        }
    }

    @Test fun legacyDateMappingUsesSourceWeekdayAndParityAsQuickDefaults() {
        // Today is week 4 (even); the legacy source is Friday of week 1 (odd).
        val legacy = ScheduleDayOverride("2026-10-03", "2026-09-11")
        compose.runOnIdle {
            repository.updateConfig(repository.state.value.config.copy(dayOverrides = listOf(legacy)))
        }
        compose.onNodeWithText("修改安排", substring = false).performClick()
        dialogChip("周五").assertIsSelected()
        dialogChip("单周").assertIsSelected()
        dialogChip("双周").assertIsNotSelected()
        compose.onNodeWithText("取消", substring = false).performClick()
        compose.runOnIdle { assertEquals(listOf(legacy), repository.state.value.config.dayOverrides) }
    }

    private fun openQuickSettings() {
        compose.onNodeWithContentDescription("课表设置").performClick()
        compose.onNodeWithContentDescription("设置2026-10-10 调休补课").performScrollTo().performClick()
    }

    private fun dialogChip(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun chooseFridayEvenAndCheckPreview() {
        dialogChip("周五").performClick()
        dialogChip("双周").performClick()
        compose.onNodeWithText("预览 · 周五 · 双周 · 共2门课").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("每周周五课", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("双周周五课", substring = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("单周周五课", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("已经结束的双周课", substring = true).assertCountEquals(0)
    }
}
