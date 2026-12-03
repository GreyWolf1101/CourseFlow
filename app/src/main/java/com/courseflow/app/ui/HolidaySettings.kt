package com.courseflow.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.courseflow.app.model.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val holidayDateFormat = DateTimeFormatter.ofPattern("M/d（EEE）", Locale.CHINA)

@Composable
internal fun HolidaySettingsSection(config: SemesterConfig, onChange: (SemesterConfig) -> Unit,
    courses: List<CourseSession> = emptyList()) {
    var annualOpen by remember { mutableStateOf(false) }
    var editingDate by remember { mutableStateOf<String?>(null) }
    val first = config.monday()
    val last = first.plusWeeks(config.totalWeeks.toLong()).minusDays(1)
    val makeupDays = (first.year..last.year).flatMap { NationalHolidayCalendar.makeupDaysFor(it) }
        .filter { it.date in first..last }
    val makeupDates = makeupDays.map { it.date.toString() }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("节假日与调休", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.fillMaxWidth().toggleable(config.usePublicHolidays, role = Role.Checkbox,
            onValueChange = { onChange(config.copy(usePublicHolidays = it)) }), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(config.usePublicHolidays, onCheckedChange = null)
            Text("全国节假日自动停课", Modifier.weight(1f))
        }
        val supportedYears = NationalHolidayCalendar.supportedYears.sorted().joinToString("、")
        Text("已收录${supportedYears}年国务院放假与调休安排，不含寒暑假。学校补哪一天的课，需要按学校通知设置。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if ((first.year..last.year).any { it !in NationalHolidayCalendar.supportedYears }) {
            Text("本学期部分年份的全国安排尚未收录，请核对学校通知，可手动设置。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(onClick = { annualOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("查看放假与调休安排") }
        OutlinedButton(onClick = { editingDate = "" }, modifier = Modifier.fillMaxWidth()) { Text("设置补课或停课") }
        if (makeupDays.isNotEmpty()) Text("本学期调休日", style = MaterialTheme.typography.titleSmall)
        makeupDays.forEach { makeup ->
            val date = makeup.date.toString()
            val override = config.dayOverrides.firstOrNull { it.date == date }
            val description = when {
                override != null -> overrideDescription(override)
                config.usePublicHolidays -> "补课安排待设置"
                else -> "按当天原课表"
            }
            HolidaySettingRow("${makeup.date.format(holidayDateFormat)} · ${makeup.holidayName}", description,
                "设置$date 调休补课", onClick = { editingDate = date })
        }
        val custom = config.dayOverrides.filterNot { it.date in makeupDates }.sortedBy { it.date }
        if (custom.isNotEmpty()) Text("学校自定安排", style = MaterialTheme.typography.titleSmall)
        custom.forEach { override ->
            HolidaySettingRow(override.date, overrideDescription(override), "修改${override.date}课程安排",
                onClick = { editingDate = override.date })
        }
        Text("修改后点击页面顶部“保存”生效。可快速选择星期和单双周，也可指定原日期补课。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (annualOpen) AnnualHolidayDialog(config, onDismiss = { annualOpen = false })
    editingDate?.let { date ->
        val existing = config.dayOverrides.firstOrNull { it.date == date }
        val onSave: (ScheduleDayOverride) -> Unit = { changed ->
            onChange(config.copy(dayOverrides = (config.dayOverrides.filterNot { it.date == changed.date || it.date == date } + changed).sortedBy { it.date }))
            editingDate = null
        }
        val onReset: () -> Unit = {
            onChange(config.copy(dayOverrides = config.dayOverrides.filterNot { it.date == date }))
            editingDate = null
        }
        val actualDate = runCatching { LocalDate.parse(date) }.getOrNull()
        val quickMode = existing?.replacementDayOfWeek != null || (existing == null && date in makeupDates)
        if (quickMode && actualDate != null) {
            QuickMakeupDialog(ScheduleState(config, courses), actualDate, onDismiss = { editingDate = null },
                onSave = onSave, onReset = onReset)
        } else {
            ScheduleDayEditorDialog(config, date, existing, onDismiss = { editingDate = null },
                onSave = onSave, onReset = onReset)
        }
    }
}

private fun overrideDescription(override: ScheduleDayOverride): String {
    val day = override.replacementDayOfWeek
    return when {
        day != null && day in 1..7 -> "上周${"一二三四五六日"[day - 1]}的课 · ${override.replacementWeekPattern?.label.orEmpty()}"
        override.replacementDate == null -> "停课，不用上课"
        override.replacementDate == override.date -> "按当天原课表"
        else -> "补${override.replacementDate}的课"
    }
}

@Composable
private fun HolidaySettingRow(title: String, subtitle: String, accessibility: String, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .4f),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).semantics { contentDescription = accessibility }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun AnnualHolidayDialog(config: SemesterConfig, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lastYear = config.monday().plusWeeks(config.totalWeeks.toLong()).minusDays(1).year
    val years = (NationalHolidayCalendar.supportedYears + (config.monday().year..lastYear) + LocalDate.now().year).sorted()
    var year by remember { mutableIntStateOf(LocalDate.now().year) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("全国放假与调休安排") }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                years.forEach { option -> FilterChip(year == option, onClick = { year = option }, label = { Text("${option}年") }) }
            }
            if (year !in NationalHolidayCalendar.supportedYears) {
                Text("${year}年的全国放假与调休安排尚未收录，请按学校通知手动设置。")
            } else {
                NationalHolidayCalendar.holidaysFor(year).forEach { holiday ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(holiday.name, style = MaterialTheme.typography.titleSmall)
                        Text("放假：${holiday.start.format(holidayDateFormat)}—${holiday.endInclusive.format(holidayDateFormat)}",
                            style = MaterialTheme.typography.bodySmall)
                        val makeup = NationalHolidayCalendar.makeupDaysFor(year).filter { it.holidayName == holiday.name }
                        Text(if (makeup.isEmpty()) "无需调休补班" else "调休补班：${makeup.joinToString("、") { it.date.format(holidayDateFormat) }}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
                Text("调休上班日期不等于学校指定的补课课表，请在设置中选择补哪一天的课。",
                    style = MaterialTheme.typography.bodySmall)
                NationalHolidayCalendar.officialNoticeUrlFor(year)?.let { url ->
                    TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
                        Text("查看国务院通知原文")
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } })
}

private enum class DayOverrideMode(val label: String) { MAKEUP("补课"), REST("停课"), NORMAL("原课表") }

@Composable
private fun ScheduleDayEditorDialog(config: SemesterConfig, initialDate: String, existing: ScheduleDayOverride?,
    onDismiss: () -> Unit, onSave: (ScheduleDayOverride) -> Unit, onReset: () -> Unit) {
    var date by remember { mutableStateOf(initialDate) }
    var source by remember { mutableStateOf(existing?.replacementDate.orEmpty()) }
    var mode by remember { mutableStateOf(when {
        existing == null -> DayOverrideMode.MAKEUP
        existing.replacementDate == null -> DayOverrideMode.REST
        existing.replacementDate == existing.date -> DayOverrideMode.NORMAL
        else -> DayOverrideMode.MAKEUP
    }) }
    val actual = runCatching { LocalDate.parse(date) }.getOrNull()
    val replacement = runCatching { LocalDate.parse(source) }.getOrNull()
    val first = config.monday()
    val last = first.plusWeeks(config.totalWeeks.toLong()).minusDays(1)
    val error = when {
        actual == null -> "请选择日期或输入 yyyy-MM-dd"
        actual !in first..last -> "日期需在本学期 $first 至 $last 以内"
        mode == DayOverrideMode.MAKEUP && replacement == null -> "请选择需要补课的原日期"
        mode == DayOverrideMode.MAKEUP && replacement !in first..last -> "被补课程日期需在本学期以内"
        mode == DayOverrideMode.MAKEUP && actual == replacement -> "补课请选择其它原日期；当天课程请选择“原课表”"
        else -> null
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("设置当天课程安排") }, text = {
        Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HolidayDateField("上课或停课日期（yyyy-MM-dd）", date, config.monday(), onChange = { date = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayOverrideMode.entries.forEach { option -> FilterChip(mode == option, onClick = { mode = option }, label = { Text(option.label) }) }
            }
            if (mode == DayOverrideMode.MAKEUP) {
                HolidayDateField("补哪一天的课（yyyy-MM-dd）", source, actual ?: first, onChange = { source = it })
                Text("按原日期的课程、周次和单双周上课。", style = MaterialTheme.typography.bodySmall)
            } else Text(if (mode == DayOverrideMode.REST) "当天停课，首页与小组件不显示课程。" else "当天按原课表上课，覆盖全国放假或调休安排。",
                style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            if (existing != null) TextButton(onClick = onReset) { Text("恢复自动安排") }
        }
    }, confirmButton = {
        TextButton(onClick = { onSave(ScheduleDayOverride(actual!!.toString(), when (mode) {
            DayOverrideMode.REST -> null
            DayOverrideMode.NORMAL -> actual.toString()
            DayOverrideMode.MAKEUP -> replacement!!.toString()
        })) }, enabled = error == null) { Text("应用安排") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayDateField(label: String, value: String, fallback: LocalDate, onChange: (String) -> Unit) {
    var pickerOpen by remember { mutableStateOf(false) }
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        trailingIcon = { IconButton(onClick = { pickerOpen = true }) { Icon(Icons.Rounded.CalendarMonth, contentDescription = "选择$label") } })
    if (pickerOpen) {
        val initial = runCatching { LocalDate.parse(value) }.getOrDefault(fallback)
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickerOpen = false }, confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                pickerOpen = false
            }, enabled = picker.selectedDateMillis != null) { Text("确定") }
        }, dismissButton = { TextButton(onClick = { pickerOpen = false }) { Text("取消") } }) { DatePicker(picker, showModeToggle = false) }
    }
}
