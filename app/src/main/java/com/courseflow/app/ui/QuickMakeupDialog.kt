package com.courseflow.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.courseflow.app.model.ScheduleCalendar
import com.courseflow.app.model.ScheduleDayOverride
import com.courseflow.app.model.ScheduleState
import com.courseflow.app.model.WeekPattern
import java.time.LocalDate

private val quickMakeupWeekdays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@Composable
internal fun QuickMakeupDialog(
    state: ScheduleState,
    date: LocalDate,
    onDismiss: () -> Unit,
    onSave: (ScheduleDayOverride) -> Unit,
    onReset: () -> Unit,
) {
    val existing = state.config.dayOverrides.lastOrNull { it.date == date.toString() }
    val week = ScheduleCalendar.week(state.config, date)
    val sourceDate = existing?.replacementDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val initialWeek = sourceDate?.let { ScheduleCalendar.week(state.config, it) } ?: week
    var weekday by remember(date, existing, state.config.startDate) {
        mutableIntStateOf(existing?.replacementDayOfWeek?.takeIf { it in 1..7 }
            ?: sourceDate?.dayOfWeek?.value ?: date.dayOfWeek.value)
    }
    var pattern by remember(date, existing, state.config.startDate) {
        mutableStateOf(existing?.replacementWeekPattern?.takeIf { it in listOf(WeekPattern.ODD, WeekPattern.EVEN) }
            ?: if (initialWeek % 2 == 0) WeekPattern.EVEN else WeekPattern.ODD)
    }
    val adjustment = ScheduleDayOverride(
        date = date.toString(),
        replacementDayOfWeek = weekday,
        replacementWeekPattern = pattern,
    )
    val preview = ScheduleCalendar.day(state.copy(config = state.config.copy(
        dayOverrides = state.config.dayOverrides.filterNot { it.date == adjustment.date } + adjustment,
    )), date)
    val inSemester = week in 1..state.config.totalWeeks

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置调休课程") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("${date.monthValue}月${date.dayOfMonth}日 · 第${week}周", style = MaterialTheme.typography.titleSmall)
                Text("上哪一天的课", style = MaterialTheme.typography.bodyMedium)
                (1..7).chunked(4).forEach { days ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        days.forEach { day ->
                            FilterChip(
                                selected = weekday == day,
                                onClick = { weekday = day },
                                label = { Text(quickMakeupWeekdays[day - 1], style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (days.size == 3) Spacer(Modifier.weight(1f))
                    }
                }
                Text("选择单双周", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(WeekPattern.ODD, WeekPattern.EVEN).forEach { option ->
                        FilterChip(pattern == option, onClick = { pattern = option }, label = { Text(option.label) })
                    }
                }
                Text("每周课程会一起显示，课程起止周仍按当天周次判断。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                Text("预览 · ${quickMakeupWeekdays[weekday - 1]} · ${pattern.label} · 共${preview.courses.size}门课",
                    style = MaterialTheme.typography.titleSmall)
                if (preview.courses.isEmpty()) {
                    Text("所选课表当天没有课。", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    preview.courses.forEach { course ->
                        Text("${course.name} · ${state.config.courseTime(course)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (!inSemester) Text("该日期不在本学期内，请先检查学期设置。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (existing != null) TextButton(onClick = onReset) { Text("恢复自动安排") }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(adjustment) }, enabled = inSemester) { Text("保存安排") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
