package com.courseflow.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.courseflow.app.BuildConfig
import com.courseflow.app.data.ScheduleRepository
import com.courseflow.app.importer.CourseImportService
import com.courseflow.app.importer.ImportResult
import com.courseflow.app.importer.ScheduleShareCodec
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.courseflow.app.model.CourseSession
import com.courseflow.app.model.generatePeriods
import com.courseflow.app.model.linkedSchoolPeriods
import com.courseflow.app.model.resizePeriods
import com.courseflow.app.model.periodValidationError
import com.courseflow.app.model.PeriodDefinition
import com.courseflow.app.model.SemesterConfig
import com.courseflow.app.model.ScheduleState
import com.courseflow.app.model.ScheduleCalendar
import com.courseflow.app.model.ScheduleDayKind
import com.courseflow.app.model.ScheduleDayPlan
import com.courseflow.app.model.WeekPattern
import com.courseflow.app.update.AppUpdateManager
import com.courseflow.app.update.InstallLaunchResult
import com.courseflow.app.update.ReleaseInfo
import com.courseflow.app.update.UpdateCheckResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import java.time.LocalDate
import java.time.Instant
import java.time.DayOfWeek
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.io.File

private val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
private val timetableSlotHeight = 64.dp
private val timetableHeaderHeight = 52.dp
private data class CourseColorStyle(val name: String, val background: Color, val foreground: Color)

private val courseColors = listOf(
    CourseColorStyle("薄荷", Color(0xFFCDEFE7), Color(0xFF07574F)),
    CourseColorStyle("杏仁", Color(0xFFFFE1C7), Color(0xFF7A3B05)),
    CourseColorStyle("雾蓝", Color(0xFFDCE5FF), Color(0xFF244A8E)),
    CourseColorStyle("藤紫", Color(0xFFF4DCF9), Color(0xFF6D327B)),
    CourseColorStyle("青柠", Color(0xFFE9F4C5), Color(0xFF445F0A)),
    CourseColorStyle("珊瑚", Color(0xFFFFDCD6), Color(0xFF87392B)),
    CourseColorStyle("天空", Color(0xFFCFEAF7), Color(0xFF174A61)),
    CourseColorStyle("樱粉", Color(0xFFFCE0EA), Color(0xFF7C2F4A)),
    CourseColorStyle("沙金", Color(0xFFF2E2B9), Color(0xFF634B00)),
    CourseColorStyle("海盐", Color(0xFFDDF0F1), Color(0xFF164F52)),
    CourseColorStyle("薰衣草", Color(0xFFE6E0F6), Color(0xFF4B3B78)),
    CourseColorStyle("石青", Color(0xFFD6E8E0), Color(0xFF1D5143)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseFlowApp(repository: ScheduleRepository, todayOverride: LocalDate? = null) {
    val state by repository.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val importer = remember { CourseImportService(context) }
    val scope = rememberCoroutineScope()
    val today = todayOverride ?: rememberCurrentDate()
    val currentWeek = state.config.weekFor(today)

    var selectedWeek by rememberSaveable { mutableIntStateOf(currentWeek) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var quickMakeupDate by rememberSaveable { mutableStateOf<String?>(null) }
    var detailCourse by remember { mutableStateOf<CourseSession?>(null) }
    var editingCourse by remember { mutableStateOf<CourseSession?>(null) }
    var newCourse by remember { mutableStateOf<CourseSession?>(null) }
    var importMenuOpen by remember { mutableStateOf(false) }
    var passphraseOpen by remember { mutableStateOf(false) }
    var shareText by remember { mutableStateOf<String?>(null) }
    var deleteCourse by remember { mutableStateOf<CourseSession?>(null) }
    var courseDeletionOpen by remember { mutableStateOf(false) }
    var clearCoursesOpen by remember { mutableStateOf(false) }
    var importResult by remember { mutableStateOf<ImportResult?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            isImporting = true
            runCatching { importer.import(uri, state.config) }
                .onSuccess { importResult = it }
                .onFailure { importError = it.message ?: "导入失败，请检查文件内容" }
            isImporting = false
        }
    }

    if (settingsOpen) {
        SettingsPage(
            config = state.config,
            courses = state.courses,
            courseCount = state.courses.size,
            minimumPeriods = state.courses.maxOfOrNull { it.startPeriod + it.periodSpan - 1 } ?: 1,
            onSelectDelete = { courseDeletionOpen = true },
            onClearCourses = { clearCoursesOpen = true },
            onBack = { settingsOpen = false },
            onImport = { importMenuOpen = true },
            onShare = {
                runCatching { ScheduleShareCodec.encode(state) }
                    .onSuccess { shareText = it }.onFailure { importError = it.message }
            },
            onAddCourse = { newCourse = CourseSession(name = "", dayOfWeek = LocalDate.now().dayOfWeek.value,
                startPeriod = 1, startWeek = selectedWeek, endWeek = state.config.totalWeeks) },
            onSave = {
                repository.updateConfig(it)
                selectedWeek = it.weekFor()
                settingsOpen = false
            },
        )
    } else {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            ScheduleHome(
                modifier = Modifier.padding(padding),
                config = state.config,
                courses = state.courses,
                today = today,
                week = selectedWeek,
                currentWeek = currentWeek,
                onWeekChange = { selectedWeek = it.coerceIn(1, state.config.totalWeeks) },
                onCourseClick = { detailCourse = it },
                onSlotClick = { day, period, week ->
                    newCourse = CourseSession(name = "", dayOfWeek = day, startPeriod = period,
                        startWeek = week, endWeek = state.config.totalWeeks, colorIndex = state.courses.size % courseColors.size)
                },
                onSettings = { settingsOpen = true },
                onMakeupClick = { quickMakeupDate = it.toString() },
            )
        }
    }

    quickMakeupDate?.let { date ->
        QuickMakeupDialog(
            state = state,
            date = LocalDate.parse(date),
            onDismiss = { quickMakeupDate = null },
            onSave = {
                repository.upsertDayOverride(it)
                quickMakeupDate = null
            },
            onReset = {
                repository.deleteDayOverride(date)
                quickMakeupDate = null
            },
        )
    }

    detailCourse?.let { course ->
        CourseDetailSheet(
            course = course,
            config = state.config,
            onDismiss = { detailCourse = null },
            onEdit = {
                detailCourse = null
                editingCourse = course
            },
            onDelete = {
                detailCourse = null
                deleteCourse = course
            },
        )
    }

    val courseToEdit = editingCourse ?: newCourse
    courseToEdit?.let { course ->
        CourseEditorDialog(
            original = course,
            totalPeriods = state.config.periods.size,
            totalWeeks = state.config.totalWeeks,
            config = state.config,
            onDismiss = {
                editingCourse = null
                newCourse = null
            },
            onSave = {
                repository.saveCourse(it)
                editingCourse = null
                newCourse = null
            },
        )
    }

    if (courseDeletionOpen) {
        CourseDeletionDialog(
            courses = state.courses,
            onDismiss = { courseDeletionOpen = false },
            onDelete = { ids ->
                repository.deleteCourses(ids)
                courseDeletionOpen = false
            },
        )
    }
    if (clearCoursesOpen) {
        AlertDialog(
            onDismissRequest = { clearCoursesOpen = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("清空整张课表？") },
            text = { Text("将删除所有周的 ${state.courses.size} 条课程安排，保留学期日期和上课时间。删除后无法撤销。") },
            confirmButton = {
                Button(onClick = { repository.clearCourses(); clearCoursesOpen = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("确认清空") }
            },
            dismissButton = { TextButton(onClick = { clearCoursesOpen = false }) { Text("取消") } },
        )
    }
    deleteCourse?.let { course ->
        AlertDialog(
            onDismissRequest = { deleteCourse = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("删除“${course.name}”？") },
            text = { Text("删除后将从所有周的课表中移除。") },
            confirmButton = {
                Button(
                    onClick = {
                        repository.deleteCourse(course.id)
                        deleteCourse = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleteCourse = null }) { Text("取消") } },
        )
    }

    importResult?.let { result ->
        ImportPreviewDialog(
            result = result,
            currentConfig = state.config,
            onChange = { importResult = it },
            onDismiss = { importResult = null },
            onImport = { replace ->
                repository.importCourses(result.parsed.courses, replace, if (replace) result.parsed.config else null)
                selectedWeek = repository.state.value.config.weekFor()
                importResult = null
            },
        )
    }
    if (importMenuOpen) {
        AlertDialog(
            onDismissRequest = { importMenuOpen = false },
            title = { Text("导入课表") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("当前第一周周一：${state.config.monday()}。文件中的周次会以此计算日期。")
                    Button(onClick = {
                        importMenuOpen = false
                        filePicker.launch(arrayOf(
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/pdf", "text/csv", "text/plain", "text/tab-separated-values", "text/html", "application/xhtml+xml",
                        ))
                    }, modifier = Modifier.fillMaxWidth()) { Text("选择文件（含 HTML）") }
                    OutlinedButton(onClick = { importMenuOpen = false; passphraseOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("口令导入 · 课序 / WakeUp")
                    }
                    Text("支持 DOCX、XLSX、PDF、HTML、CSV、TXT。导入后可逐条核对和修改。", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { importMenuOpen = false }) { Text("取消") } },
        )
    }
    if (passphraseOpen) {
        var phrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passphraseOpen = false },
            title = { Text("口令导入") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("粘贴课序或 WakeUp 的完整分享文案。WakeUp 口令需要联网读取分享课表。")
                OutlinedTextField(phrase, { phrase = it }, label = { Text("分享口令") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
            } },
            confirmButton = { Button(enabled = phrase.isNotBlank() && !isImporting, onClick = {
                passphraseOpen = false
                scope.launch {
                    isImporting = true
                    runCatching { importer.importPassphrase(phrase, state.config) }.onSuccess { importResult = it }
                        .onFailure { importError = it.message ?: "口令解析失败，请重新复制" }
                    isImporting = false
                }
            }) { Text("解析并预览") } },
            dismissButton = { TextButton(onClick = { passphraseOpen = false }) { Text("取消") } },
        )
    }
    shareText?.let { text ->
        var copied by remember(text) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { shareText = null },
            title = { Text("课序分享口令") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("口令包含完整课程、学期日期和上课时间，可在另一台设备中离线导入。")
                OutlinedTextField(text, {}, readOnly = true, label = { Text("完整口令") }, maxLines = 5)
            } },
            confirmButton = { Button(onClick = {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("课序分享口令", text))
                copied = true
            }) { Text(if (copied) "已复制" else "复制口令") } },
            dismissButton = { TextButton(onClick = { shareText = null }) { Text("关闭") } },
        )
    }
    importError?.let { message ->
        AlertDialog(
            onDismissRequest = { importError = null },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null) },
            title = { Text("没有导入成功") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { importError = null }) { Text("知道了") } },
        )
    }
    if (isImporting) LoadingDialog()
}

@Composable
private fun ScheduleHome(
    modifier: Modifier,
    config: SemesterConfig,
    courses: List<CourseSession>,
    today: LocalDate,
    week: Int,
    currentWeek: Int,
    onWeekChange: (Int) -> Unit,
    onCourseClick: (CourseSession) -> Unit,
    onSlotClick: (Int, Int, Int) -> Unit,
    onSettings: () -> Unit,
    onMakeupClick: (LocalDate) -> Unit,
) {
    val schedule = ScheduleState(config, courses)
    val todayPlan = ScheduleCalendar.day(schedule, today)
    // Keep the pager, time rail and course offsets on the same scale for large text.
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val slotHeight = timetableSlotHeight * fontScale
    val headerHeight = timetableHeaderHeight * fontScale
    var weekPickerOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = (week - 1).coerceIn(0, config.totalWeeks - 1),
        pageCount = { config.totalWeeks },
    )
    LaunchedEffect(week, config.totalWeeks) {
        val targetPage = (week - 1).coerceIn(0, config.totalWeeks - 1)
        if (targetPage != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(targetPage)
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { onWeekChange(it + 1) }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Header(
            week = week,
            today = today,
            onSelectWeek = { weekPickerOpen = true },
            onSettings = onSettings,
        )
        TodayScheduleStatus(todayPlan, config.usePublicHolidays) { onMakeupClick(today) }
        if (config.usePublicHolidays && (1..7).any { config.dateFor(week, it).year !in com.courseflow.app.model.NationalHolidayCalendar.supportedYears }) {
            Text("当前查看周的全国节假日安排尚未完整收录，请核对学校通知。",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, bottom = 16.dp)
                .semantics { contentDescription = "第${week}周课表，左右滑动切换周次" },
        ) {
            Column {
                val timetableHeight = headerHeight + slotHeight * config.periods.size
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().height(timetableHeight),
                    beyondViewportPageCount = 1,
                    key = { it },
                ) { page ->
                    val pageWeek = page + 1
                    ScheduleGrid(
                        config = config,
                        week = pageWeek,
                        courses = courses,
                        today = today,
                        slotHeight = slotHeight,
                        headerHeight = headerHeight,
                        onCourseClick = onCourseClick,
                        onSlotClick = { day, period -> onSlotClick(day, period, pageWeek) },
                        onMakeupClick = onMakeupClick,
                    )
                }
            }
        }
    }
    if (weekPickerOpen) {
        WeekPickerDialog(
            selectedWeek = week,
            currentWeek = currentWeek,
            totalWeeks = config.totalWeeks,
            onDismiss = { weekPickerOpen = false },
            onSelect = {
                weekPickerOpen = false
                scope.launch { pagerState.animateScrollToPage(it - 1) }
            },
        )
    }
}

@Composable
private fun rememberCurrentDate(): LocalDate {
    var date by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            date = LocalDate.now()
            delay(30_000)
        }
    }
    return date
}

@Composable
private fun TodayScheduleStatus(plan: ScheduleDayPlan, usePublicHolidays: Boolean, onMakeupClick: () -> Unit) {
    val canEdit = plan.kind in setOf(ScheduleDayKind.MAKEUP_PENDING, ScheduleDayKind.MAKEUP, ScheduleDayKind.REST)
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .38f), shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .then(if (canEdit) Modifier.clickable(onClickLabel = "设置调休课程", onClick = onMakeupClick)
                .semantics { contentDescription = "今日调休课程设置" } else Modifier)) {
        Row(Modifier.heightIn(min = 38.dp).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(plan.summary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                if (usePublicHolidays && !plan.calendarSupported && plan.kind != ScheduleDayKind.OUTSIDE_SEMESTER) {
                    Text("${plan.date.year}年全国节假日安排尚未收录，请核对学校通知，可手动设置。", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (canEdit) TextButton(onClick = onMakeupClick, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(if (plan.kind == ScheduleDayKind.MAKEUP_PENDING) "设置补课" else "修改安排",
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Header(
    week: Int,
    today: LocalDate,
    onSelectWeek: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onSelectWeek,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f),
            contentColor = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.semantics { contentDescription = "选择周次，当前第${week}周" },
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("第${week}周", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            today.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.CHINA)),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onSettings, modifier = Modifier.semantics { contentDescription = "课表设置" }) {
            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(21.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeekPickerDialog(
    selectedWeek: Int,
    currentWeek: Int,
    totalWeeks: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
        title = { Text("选择要查看的周次") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (1..totalWeeks).chunked(5).forEach { rowWeeks ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowWeeks.forEach { week ->
                            FilterChip(
                                selected = week == selectedWeek,
                                onClick = { onSelect(week) },
                                label = { Text(week.toString(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(5 - rowWeeks.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        dismissButton = if (selectedWeek != currentWeek) {
            { TextButton(onClick = { onSelect(currentWeek) }) { Text("回到本周") } }
        } else null,
    )
}

@Composable
private fun ScheduleGrid(
    config: SemesterConfig,
    week: Int,
    courses: List<CourseSession>,
    today: LocalDate,
    slotHeight: Dp,
    headerHeight: Dp,
    onCourseClick: (CourseSession) -> Unit,
    onSlotClick: (Int, Int) -> Unit,
    onMakeupClick: (LocalDate) -> Unit,
) {
    val railWidth = 44.dp
    val totalHeight = slotHeight * config.periods.size
    val plans = (1..7).associateWith { day -> ScheduleCalendar.day(ScheduleState(config, courses), config.dateFor(week, day)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val dayWidth = (maxWidth - railWidth) / 7f
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(railWidth)) {
                Box(Modifier.height(headerHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("节次", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TimeRail(config.periods, slotHeight)
            }
            Column {
                Row {
                    (1..7).forEach { day ->
                        val date = config.dateFor(week, day)
                        DayHeader(date, dayWidth, headerHeight, date == today, plans.getValue(day)) { onMakeupClick(date) }
                    }
                }
                Row(Modifier.requiredHeight(totalHeight)) {
                    (1..7).forEach { day ->
                        DayColumn(
                            width = dayWidth,
                            height = totalHeight,
                            slotHeight = slotHeight,
                            periodCount = config.periods.size,
                            courses = plans.getValue(day).courses,
                            isToday = config.dateFor(week, day) == today,
                            onCourseClick = onCourseClick,
                            onSlotClick = { period -> onSlotClick(day, period) },
                            day = day,
                            week = week,
                            dayPlan = plans.getValue(day),
                            onMakeupClick = { onMakeupClick(config.dateFor(week, day)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, width: Dp, height: Dp, isToday: Boolean, plan: ScheduleDayPlan, onMakeupClick: () -> Unit) {
    val canEdit = plan.kind in setOf(ScheduleDayKind.MAKEUP_PENDING, ScheduleDayKind.MAKEUP, ScheduleDayKind.REST)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val dateLabel = "${date.monthValue}/${date.dayOfMonth}"
    val dateStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, lineHeight = 12.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    val textMeasurer = rememberTextMeasurer()
    val dateWidth = textMeasurer.measure(dateLabel, dateStyle, maxLines = 1).size.width
    val availableDateWidth = with(LocalDensity.current) { (width - 6.dp).toPx() }
    val dateFontSize = 10.sp * (availableDateWidth / dateWidth.coerceAtLeast(1)).coerceIn(.5f, 1f)
    Box(Modifier.width(width).height(height)
        .then(if (canEdit) Modifier.clickable(onClickLabel = "设置调休课程", onClick = onMakeupClick)
            .semantics { contentDescription = "设置${date}调休课程" } else Modifier), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(top = 4.dp * fontScale), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("周${dayNames[date.dayOfWeek.value - 1]}", fontSize = 10.sp, lineHeight = 12.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1)
            Surface(
                color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(22.dp * fontScale).fillMaxWidth().padding(horizontal = 2.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(dateLabel, style = dateStyle, fontSize = dateFontSize,
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1)
                }
            }
            val status = when (plan.kind) {
                ScheduleDayKind.HOLIDAY -> "放假"
                ScheduleDayKind.MAKEUP_PENDING -> "调休待设置"
                ScheduleDayKind.MAKEUP -> plan.replacementDayOfWeek?.let {
                    "周${dayNames[it - 1]}·${if (plan.replacementWeekPattern == WeekPattern.ODD) "单" else "双"}"
                } ?: "补课"
                ScheduleDayKind.REST -> "停课"
                else -> null
            }
            if (status != null) {
                Text(status, fontSize = 8.sp, lineHeight = 10.sp, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TimeRail(periods: List<PeriodDefinition>, slotHeight: Dp) {
    Column {
        periods.forEach { period ->
            Column(
                Modifier.height(slotHeight).fillMaxWidth().padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(period.index.toString(), fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(period.startTime, fontSize = 9.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(period.endTime(), fontSize = 8.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .8f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun DayColumn(
    width: Dp,
    height: Dp,
    slotHeight: Dp,
    periodCount: Int,
    courses: List<CourseSession>,
    isToday: Boolean,
    onCourseClick: (CourseSession) -> Unit,
    onSlotClick: (Int) -> Unit,
    day: Int,
    week: Int,
    dayPlan: ScheduleDayPlan,
    onMakeupClick: () -> Unit,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val darkSurface = surfaceColor.luminance() < .5f
    Box(
        Modifier.width(width).height(height)
            .testTag("schedule-day-${dayPlan.date}")
            .background(if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = .045f) else Color.Transparent)
            .drawBehind {
                val stroke = .5.dp.toPx()
                drawLine(gridColor.copy(alpha = .35f), Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                repeat(periodCount + 1) { index ->
                    val y = slotHeight.toPx() * index
                    drawLine(gridColor.copy(alpha = .6f), Offset(0f, y), Offset(size.width, y), stroke)
                }
            }
            .then(if (dayPlan.kind == ScheduleDayKind.MAKEUP_PENDING)
                Modifier.clickable(onClickLabel = "设置调休课程", onClick = onMakeupClick)
                    .semantics { contentDescription = "设置${dayPlan.date}调休课程，点击空白时段" }
                else Modifier),
    ) {
        Column(Modifier.fillMaxSize()) {
            repeat(periodCount) { index ->
                val occupied = courses.any { index + 1 in it.startPeriod until it.startPeriod + it.periodSpan }
                Box(Modifier.height(slotHeight).fillMaxWidth()
                    .then(if (!occupied && dayPlan.kind == ScheduleDayKind.NORMAL) Modifier.clickable(onClickLabel = "添加课程") { onSlotClick(index + 1) }
                        .semantics { contentDescription = "第${week}周，周${dayNames[day - 1]}第${index + 1}节，添加课程" } else Modifier))
            }
        }
        if (dayPlan.kind in setOf(ScheduleDayKind.HOLIDAY, ScheduleDayKind.MAKEUP_PENDING, ScheduleDayKind.REST)) {
            Text(when (dayPlan.kind) {
                ScheduleDayKind.HOLIDAY -> "${dayPlan.holidayName.orEmpty()}\n放假"
                ScheduleDayKind.MAKEUP_PENDING -> "调休\n待设置"
                else -> "停课"
            }, modifier = Modifier.fillMaxWidth().padding(top = 18.dp, start = 2.dp, end = 2.dp),
                fontSize = 10.sp, lineHeight = 15.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        courses.forEach { course ->
            val style = courseColors[Math.floorMod(course.colorIndex, courseColors.size)]
            CourseCard(
                course = course,
                background = lerp(surfaceColor, style.background, if (darkSurface) .22f else .82f),
                foreground = if (darkSurface) lerp(style.foreground, style.background, .88f) else style.foreground,
                modifier = Modifier
                    .offset(y = slotHeight * (course.startPeriod - 1))
                    .padding(2.dp)
                    .fillMaxWidth()
                    .height((slotHeight * course.periodSpan) - 4.dp),
                onClick = { onCourseClick(course) },
            )
        }
    }
}

@Composable
private fun CourseCard(
    course: CourseSession,
    background: Color,
    foreground: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        color = background,
        contentColor = foreground,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(.5.dp, foreground.copy(alpha = .1f)),
        modifier = modifier
            .clickable(onClick = onClick)
            .semantics { contentDescription = "${course.name}，${course.room}，点击查看详情" },
    ) {
        Box(Modifier.drawBehind {
            drawLine(foreground.copy(alpha = .32f), Offset(1.dp.toPx(), 8.dp.toPx()),
                Offset(1.dp.toPx(), size.height - 8.dp.toPx()), 2.dp.toPx())
        }) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 3.dp,
                vertical = if (course.periodSpan == 1) 4.dp else 6.dp)) {
                val density = LocalDensity.current
                val showRoom = course.room.isNotBlank() && course.periodSpan >= 2
                val showPattern = course.weekPattern != WeekPattern.EVERY
                val nameLineHeight = with(density) { 13.sp.toDp() }
                val roomHeight = if (showRoom) with(density) { 22.sp.toDp() } + 4.dp else 0.dp
                val patternHeight = if (showPattern) with(density) { 10.sp.toDp() } + 2.dp else 0.dp
                val nameLines = ((maxHeight - roomHeight - patternHeight) / nameLineHeight).toInt()
                    .coerceIn(1, if (course.periodSpan == 1) 3 else 6)
                Column {
                    Text(course.name, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = nameLines, overflow = TextOverflow.Ellipsis)
                    if (showRoom) {
                        Spacer(Modifier.height(4.dp))
                        Text(course.room, fontSize = 8.sp, lineHeight = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (showPattern) {
                        Spacer(Modifier.height(2.dp))
                        Text(course.weekPattern.label.take(1), fontSize = 8.sp, lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: CourseSession,
    config: SemesterConfig,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(course.name, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                        Text(course.weekPattern.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "编辑课程") }
            }
            Spacer(Modifier.height(20.dp))
            DetailRow(Icons.Rounded.CalendarMonth, "周${dayNames[course.dayOfWeek - 1]} · 第${course.startPeriod}—${course.startPeriod + course.periodSpan - 1}节")
            DetailRow(Icons.Rounded.Schedule, config.courseTime(course))
            DetailRow(Icons.Rounded.LocationOn, course.room.ifBlank { "未填写教室" })
            DetailRow(Icons.Rounded.Person, course.teacher.ifBlank { "未填写任课教师" })
            DetailRow(Icons.Rounded.Info, "第${course.startWeek}—${course.endWeek}周")
            if (course.note.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("备注", style = MaterialTheme.typography.labelLarge)
                            Text(course.note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(6.dp)); Text("删除")
                }
                Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                    Spacer(Modifier.width(6.dp)); Text("编辑")
                }
            }
        }
    }
}

@Composable
private fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CourseEditorDialog(
    original: CourseSession,
    totalPeriods: Int,
    totalWeeks: Int,
    config: SemesterConfig,
    onDismiss: () -> Unit,
    onSave: (CourseSession) -> Unit,
) {
    var name by remember(original.id) { mutableStateOf(original.name) }
    var teacher by remember(original.id) { mutableStateOf(original.teacher) }
    var room by remember(original.id) { mutableStateOf(original.room) }
    var note by remember(original.id) { mutableStateOf(original.note) }
    var day by remember(original.id) { mutableIntStateOf(original.dayOfWeek) }
    var startPeriod by remember(original.id) { mutableIntStateOf(original.startPeriod) }
    var span by remember(original.id) { mutableIntStateOf(original.periodSpan) }
    var startWeek by remember(original.id) { mutableIntStateOf(original.startWeek) }
    var endWeek by remember(original.id) { mutableIntStateOf(original.endWeek) }
    var pattern by remember(original.id) { mutableStateOf(original.weekPattern) }
    var color by remember(original.id) { mutableIntStateOf(original.colorIndex) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().fillMaxHeight(.92f)) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (original.name.isBlank()) "添加课程" else "编辑课程", style = MaterialTheme.typography.headlineSmall)
                        Text("课程、周次和节数都可以随时调整", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "关闭") }
                }
                HorizontalDivider()
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("课程名称 *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(teacher, { teacher = it }, label = { Text("任课教师") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(room, { room = it }, label = { Text("上课教室") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    FieldLabel("上课星期")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dayNames.forEachIndexed { index, label ->
                            FilterChip(selected = day == index + 1, onClick = { day = index + 1 }, label = { Text("周$label") })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepperCard("开始节次", startPeriod, 1, totalPeriods, { startPeriod = it; span = span.coerceAtMost(totalPeriods - it + 1) }, Modifier.weight(1f))
                        StepperCard("连续节数", span, 1, totalPeriods - startPeriod + 1, { span = it }, Modifier.weight(1f))
                    }
                    Text("周${dayNames[day - 1]} · 第${startPeriod}—${startPeriod + span - 1}节 · ${config.dateFor(startWeek, day)} 起", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Text(config.courseTime(original.copy(startPeriod = startPeriod, periodSpan = span)), style = MaterialTheme.typography.bodyMedium)
                    Text("连续课程会合并成一张完整卡片显示。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FieldLabel("上课周数")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepperCard("开始周", startWeek, 1, totalWeeks, { startWeek = it; endWeek = endWeek.coerceAtLeast(it) }, Modifier.weight(1f))
                        StepperCard("结束周", endWeek, startWeek, totalWeeks, { endWeek = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeekPattern.entries.forEach { value ->
                            FilterChip(selected = pattern == value, onClick = { pattern = value }, label = { Text(value.label) })
                        }
                    }
                    FieldLabel("课程颜色")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        courseColors.chunked(6).forEachIndexed { rowIndex, rowColors ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                rowColors.forEachIndexed { itemIndex, style ->
                                    val index = rowIndex * 6 + itemIndex
                                    Surface(
                                        color = style.background,
                                        shape = CircleShape,
                                        border = if (color == index) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clickable { color = index }
                                            .semantics { contentDescription = "课程颜色：${style.name}" },
                                    ) {
                                        if (color == index) Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Check, null, tint = style.foreground, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "已选择：${courseColors[Math.floorMod(color, courseColors.size)].name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(note, { note = it }, label = { Text("自由备注") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(original.copy(
                                name = name.trim(), teacher = teacher.trim(), room = room.trim(), note = note.trim(),
                                dayOfWeek = day, startPeriod = startPeriod, periodSpan = span,
                                startWeek = startWeek, endWeek = endWeek, weekPattern = pattern, colorIndex = color,
                            ))
                        },
                        enabled = name.isNotBlank(),
                    ) { Text("保存课程") }
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun StepperCard(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }, enabled = value > min, modifier = Modifier.semantics { contentDescription = "减少$label" }) { Text("−", fontSize = 22.sp) }
                Text(value.toString(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.width(30.dp))
                IconButton(onClick = { onChange((value + 1).coerceAtMost(max)) }, enabled = value < max, modifier = Modifier.semantics { contentDescription = "增加$label" }) { Text("+", fontSize = 22.sp) }
            }
        }
    }
}

@Composable
private fun UpdatePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember(context) { AppUpdateManager(context) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("通过 GitHub Release 获取正式更新") }
    var isError by remember { mutableStateOf(false) }

    val buttonText = when {
        checking -> "检查中"
        downloading -> "$progress%"
        downloadedApk != null -> "安装更新"
        release != null -> "下载 v${release?.versionName}"
        else -> "检查更新"
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("课序", style = MaterialTheme.typography.titleMedium)
                    Text("当前版本 v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    enabled = !checking && !downloading,
                    onClick = {
                        when {
                            downloadedApk != null -> {
                                runCatching { updateManager.launchInstaller(downloadedApk!!) }
                                    .onSuccess { result ->
                                        isError = false
                                        status = if (result == InstallLaunchResult.PermissionRequired) {
                                            "请允许课序安装应用，然后返回再点一次安装更新"
                                        } else {
                                            "正在打开系统安装界面"
                                        }
                                    }
                                    .onFailure {
                                        isError = true
                                        status = it.message ?: "无法打开安装界面"
                                    }
                            }
                            release != null -> {
                                downloading = true
                                progress = 0
                                isError = false
                                status = "正在下载安装包，请保持网络连接"
                                scope.launch {
                                    runCatching { updateManager.downloadUpdate(release!!) { progress = it } }
                                        .onSuccess {
                                            downloadedApk = it
                                            status = "下载与安全校验完成，可以安装"
                                        }
                                        .onFailure {
                                            isError = true
                                            status = it.message ?: "更新下载失败"
                                        }
                                    downloading = false
                                }
                            }
                            else -> {
                                checking = true
                                isError = false
                                status = "正在连接 GitHub 检查新版本"
                                scope.launch {
                                    runCatching { updateManager.checkForUpdate() }
                                        .onSuccess { result ->
                                            when (result) {
                                                is UpdateCheckResult.Available -> {
                                                    release = result.release
                                                    status = "发现新版本 v${result.release.versionName}"
                                                }
                                                is UpdateCheckResult.UpToDate -> {
                                                    release = null
                                                    downloadedApk = null
                                                    status = "已经是最新版本 v${result.latestVersion}"
                                                }
                                            }
                                        }
                                        .onFailure {
                                            isError = true
                                            status = it.message ?: "检查更新失败，请稍后重试"
                                        }
                                    checking = false
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                ) { Text(buttonText) }
            }
            if (downloading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "更新下载进度 $progress%" },
                )
            }
            Text(
                status,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            release?.releaseNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                Text(notes, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPage(
    config: SemesterConfig,
    courses: List<CourseSession>,
    courseCount: Int,
    minimumPeriods: Int,
    onSelectDelete: () -> Unit,
    onClearCourses: () -> Unit,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onShare: () -> Unit,
    onAddCourse: () -> Unit,
    onSave: (SemesterConfig) -> Unit,
) {
    BackHandler(onBack = onBack)
    val widgetContext = LocalContext.current
    var name by remember(config) { mutableStateOf(config.name) }
    var startDate by remember(config) { mutableStateOf(config.monday()) }
    var totalWeeks by remember(config) { mutableIntStateOf(config.totalWeeks) }
    var periods by remember(config) { mutableStateOf(config.periods) }
    var continuousTeaching by remember(config) { mutableStateOf(config.continuousTeaching) }
    var usePublicHolidays by remember(config) { mutableStateOf(config.usePublicHolidays) }
    var dayOverrides by remember(config) { mutableStateOf(config.dayOverrides) }
    val draftConfig = config.copy(name = name.trim(), startDate = startDate.toString(), totalWeeks = totalWeeks,
        periods = periods, continuousTeaching = continuousTeaching, usePublicHolidays = usePublicHolidays, dayOverrides = dayOverrides)
    val semesterEnd = draftConfig.monday().plusWeeks(totalWeeks.toLong()).minusDays(1)
    val calendarError = if (dayOverrides.any { override ->
        val actual = runCatching { LocalDate.parse(override.date) }.getOrNull()
        val source = override.replacementDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        actual == null || actual !in draftConfig.monday()..semesterEnd ||
            (override.replacementDate != null && (source == null || source !in draftConfig.monday()..semesterEnd))
    }) "部分补课或停课日期不在当前学期内，请修改或恢复自动安排后保存。" else null
    var batchOpen by remember { mutableStateOf(false) }
    val timeError = periodValidationError(periods)
    var editingPeriod by remember { mutableStateOf<PeriodDefinition?>(null) }
    var calendarOpen by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.systemBarsPadding(),
        topBar = {
            Surface(shadowElevation = 1.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回") }
                    Column(Modifier.weight(1f)) {
                        Text("课表设置", style = MaterialTheme.typography.titleLarge)
                        Text("导入、课程、学期与上课时间", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onSave(draftConfig) }, enabled = name.isNotBlank() && timeError == null && calendarError == null) { Text("保存") }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("快捷操作", style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onImport,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, Modifier.size(19.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("导入课表")
                }
                OutlinedButton(
                    onClick = onAddCourse,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, Modifier.size(19.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("添加课程")
                }
            }
            OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) { Text("生成课序分享口令") }
            OutlinedButton(onClick = {
                val manager = android.appwidget.AppWidgetManager.getInstance(widgetContext)
                if (android.os.Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported) {
                    manager.requestPinAppWidget(android.content.ComponentName(widgetContext, com.courseflow.app.widget.ScheduleWidgetProvider::class.java), null, null)
                } else {
                    android.widget.Toast.makeText(widgetContext, "请长按桌面空白处，选择小组件 → 课序 → 今日课程", android.widget.Toast.LENGTH_LONG).show()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("添加桌面小组件") }
            Text("也可以在首页点击空白时段，直接添加该时段的课程。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HolidaySettingsSection(draftConfig, courses = courses, onChange = {
                usePublicHolidays = it.usePublicHolidays
                dayOverrides = it.dayOverrides
            })
            calendarError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("课程管理", style = MaterialTheme.typography.headlineSmall)
            Text(if (courseCount == 0) "课表为空，点击首页空白时段即可添加课程。" else "共 $courseCount 条课程安排，可选择删除或清空整张课表。",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onSelectDelete, enabled = courseCount > 0, modifier = Modifier.weight(1f)) { Text("选择课程删除") }
                OutlinedButton(onClick = onClearCourses, enabled = courseCount > 0, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("清空课表") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("关于与更新", style = MaterialTheme.typography.headlineSmall)
            UpdatePanel()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("学期信息", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(name, { name = it }, label = { Text("学期名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { calendarOpen = true }
                    .semantics { contentDescription = "选择第一周日期，当前为$startDate" },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("第一周周一", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            startDate.format(DateTimeFormatter.ofPattern("yyyy年M月d日 · EEEE", Locale.CHINA)),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
            Text("点击日历选择日期；选择一周中的任意一天都会自动定位到该周周一。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StepperCard("学期总周数", totalWeeks, 1, 30, { totalWeeks = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("上课时间", style = MaterialTheme.typography.headlineSmall)
            StepperCard("每天上课节数", periods.size, minimumPeriods, 30,
                { periods = resizePeriods(periods, it) }, Modifier.fillMaxWidth())
            Text("支持每天1—30节；已有课程占用的节次不能移除。新增节次后请核对时间。", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { batchOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("批量设置上课时间") }
            OutlinedButton(onClick = { periods = linkedSchoolPeriods(); continuousTeaching = true },
                enabled = minimumPeriods <= 14, modifier = Modifier.fillMaxWidth()) { Text("应用14节联排模板") }
            Text("模板：上午1—5节，下午6—10节，晚上11—14节；每节45分钟，晚间两组之间休息10分钟。应用后点击保存生效。", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().toggleable(value = continuousTeaching, role = Role.Checkbox,
                onValueChange = { continuousTeaching = it }), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = continuousTeaching, onCheckedChange = null)
                Text("联排课程中间不休息", modifier = Modifier.weight(1f))
            }
            Text("开启后，连续课程按各节时长相加计算结束时间。例如模板第4节连上2节为10:30–12:00。关闭时按末节下课时间计算。", style = MaterialTheme.typography.bodySmall)
            timeError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("点击任意节次，可修改开始时间和一节课的分钟数。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            periods.forEach { period ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { editingPeriod = period },
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Text(period.index.toString(), fontWeight = FontWeight.Bold) }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("第${period.index}节", style = MaterialTheme.typography.titleMedium)
                            Text("${period.startTime}—${period.endTime()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${period.durationMinutes}分钟", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
    if (batchOpen) {
        BatchPeriodDialog(periods, onDismiss = { batchOpen = false }, onApply = { generated ->
            periods = periods.map { old -> generated.firstOrNull { it.index == old.index } ?: old }
            batchOpen = false
        })
    }
    editingPeriod?.let { period ->
        PeriodEditorDialog(
            period = period,
            onDismiss = { editingPeriod = null },
            onSave = { changed ->
                periods = periods.map { if (it.index == changed.index) changed else it }
                editingPeriod = null
            },
        )
    }
    if (calendarOpen) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 2020..2100,
        )
        DatePickerDialog(
            onDismissRequest = { calendarOpen = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val selected = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        startDate = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    }
                    calendarOpen = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { calendarOpen = false }) { Text("取消") } },
        ) {
            DatePicker(
                state = pickerState,
                showModeToggle = false,
                title = { Text("选择第一周日期", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, top = 20.dp)) },
            )
        }
    }
}

@Composable
private fun BatchPeriodDialog(periods: List<PeriodDefinition>, onDismiss: () -> Unit, onApply: (List<PeriodDefinition>) -> Unit) {
    var first by remember { mutableIntStateOf(1) }
    var last by remember { mutableIntStateOf(periods.size) }
    var time by remember { mutableStateOf(periods.first().startTime) }
    var duration by remember { mutableIntStateOf(45) }
    var group by remember { mutableIntStateOf(1) }
    var rest by remember { mutableIntStateOf(10) }
    val generated = runCatching { generatePeriods(first, last, time, duration, group, rest) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量设置上课时间") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("可设置全天，也可分别设置上午、下午和晚上。所选范围内的原时间会被替换。")
                StepperCard("起始节次", first, 1, periods.size, { first = it; last = maxOf(last, it); time = periods[it - 1].startTime }, Modifier.fillMaxWidth())
                StepperCard("结束节次", last, first, periods.size, { last = it }, Modifier.fillMaxWidth())
                OutlinedTextField(time, { time = it }, label = { Text("首节开始时间（HH:mm）") }, singleLine = true)
                StepperCard("每节分钟数", duration, 1, 240, { duration = it }, Modifier.fillMaxWidth())
                StepperCard("每组连续节数", group, 1, 30, { group = it }, Modifier.fillMaxWidth())
                StepperCard("组间休息（分钟）", rest, 0, 240, { rest = it }, Modifier.fillMaxWidth())
                Text("每组内不休息，从所选起始节次开始分组；普通课间休息请将每组设为1节。")
                generated.fold(onSuccess = { items ->
                    Text("预览：第${items.first().index}节 ${items.first().startTime} → 第${items.last().index}节 ${items.last().endTime()}下课")
                }, onFailure = { Text("时间格式须为HH:mm，且所有课程须在当天结束。", color = MaterialTheme.colorScheme.error) })
            }
        },
        confirmButton = { Button(onClick = { onApply(generated.getOrThrow()) }, enabled = generated.isSuccess) { Text("应用到所选节次") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun PeriodEditorDialog(period: PeriodDefinition, onDismiss: () -> Unit, onSave: (PeriodDefinition) -> Unit) {
    var time by remember(period) { mutableStateOf(period.startTime) }
    var duration by remember(period) { mutableIntStateOf(period.durationMinutes) }
    val timeValid = Regex("(?:[01]\\d|2[0-3]):[0-5]\\d").matches(time)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("第${period.index}节时间") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(time, { time = it }, label = { Text("开始时间（HH:mm）") }, isError = !timeValid, singleLine = true)
                StepperCard("一节课时长（分钟）", duration, 1, 240, { duration = it }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onSave(period.copy(startTime = time, durationMinutes = duration)) }, enabled = timeValid && periodValidationError(listOf(period.copy(startTime = time, durationMinutes = duration))) == null) { Text("应用") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun CourseDeletionDialog(courses: List<CourseSession>, onDismiss: () -> Unit, onDelete: (Set<String>) -> Unit) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirming by remember { mutableStateOf(false) }
    val selectedCourses = courses.filter { it.id in selected }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(.8f)) {
            Column(Modifier.padding(20.dp)) {
                Text("选择课程删除", style = MaterialTheme.typography.headlineSmall)
                Text("勾选要删除的课程安排，将从其所有上课周中移除。", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("已选择 ${selectedCourses.size} 条", modifier = Modifier.weight(1f))
                    TextButton(onClick = { selected = if (selectedCourses.size == courses.size) emptySet() else courses.map { it.id }.toSet() }) {
                        Text(if (selectedCourses.size == courses.size) "取消全选" else "全选")
                    }
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(courses.sortedWith(compareBy<CourseSession> { it.name }.thenBy { it.dayOfWeek }.thenBy { it.startPeriod }), key = { it.id }) { course ->
                        Row(Modifier.fillMaxWidth()
                            .toggleable(value = course.id in selected, role = Role.Checkbox) {
                                selected = if (it) selected + course.id else selected - course.id
                            }
                            .semantics { contentDescription = "选择删除${course.name}，周${dayNames[course.dayOfWeek - 1]}第${course.startPeriod}节" }
                            .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = course.id in selected, onCheckedChange = null)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(course.name, style = MaterialTheme.typography.titleSmall)
                                Text("周${dayNames[course.dayOfWeek - 1]} · 第${course.startPeriod}—${course.startPeriod + course.periodSpan - 1}节 · ${course.startWeek}—${course.endWeek}周 ${course.weekPattern.label}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (course.teacher.isNotBlank() || course.room.isNotBlank()) Text(
                                    listOf(course.teacher, course.room).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider()
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Button(onClick = { confirming = true }, enabled = selectedCourses.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("删除所选（${selectedCourses.size}）") }
                }
            }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("删除选中的 ${selectedCourses.size} 条课程安排？") },
        text = { Text(selectedCourses.take(5).joinToString("、") { it.name } +
            (if (selectedCourses.size > 5) "等课程" else "") + "将从课表中移除，删除后无法撤销。") },
        confirmButton = { Button(onClick = { onDelete(selectedCourses.map { it.id }.toSet()) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("确认删除") } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("取消") } },
    )
}

@Composable
private fun ImportPreviewDialog(
    result: ImportResult,
    currentConfig: SemesterConfig,
    onChange: (ImportResult) -> Unit,
    onDismiss: () -> Unit,
    onImport: (Boolean) -> Unit,
) {
    var editing by remember { mutableStateOf<CourseSession?>(null) }
    val config = result.parsed.config ?: currentConfig
    var firstMonday by remember(config.startDate) { mutableStateOf(config.monday().toString()) }
    val enteredDate = runCatching { LocalDate.parse(firstMonday) }.getOrNull()
    val canAppend = config.monday() == currentConfig.monday() && config.totalWeeks == currentConfig.totalWeeks && config.periods == currentConfig.periods && config.continuousTeaching == currentConfig.continuousTeaching
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Column(Modifier.padding(20.dp)) {
                Text("导入预览", style = MaterialTheme.typography.headlineSmall)
                Text(result.fileName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Text("识别到 ${result.parsed.courses.size} 条课程安排", style = MaterialTheme.typography.titleMedium)
                        Text("第一周周一：${config.monday()} · 共${config.totalWeeks}周", style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(firstMonday, { firstMonday = it }, label = { Text("第一周周一（yyyy-MM-dd）") }, singleLine = true,
                            isError = enteredDate == null || enteredDate.dayOfWeek != DayOfWeek.MONDAY, modifier = Modifier.fillMaxWidth())
                        TextButton(onClick = { enteredDate?.let { date -> onChange(result.copy(parsed = result.parsed.copy(config = config.copy(startDate = date.toString())))) } },
                            enabled = enteredDate?.dayOfWeek == DayOfWeek.MONDAY && enteredDate != config.monday()) { Text("应用日期") }
                        if (result.parsed.config != null) Text("覆盖导入将同时应用预览中的学期日期和上课时间。", style = MaterialTheme.typography.bodySmall)
                        if (!canAppend) Text("来源课表的日期或上课时间与当前课表不同，无法直接追加；可核对后覆盖导入。", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    items(result.parsed.warnings) { warning ->
                        Text(warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    items(result.parsed.courses, key = { it.id }) { course ->
                        Column(Modifier.fillMaxWidth().clickable { editing = course }.padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(course.name, style = MaterialTheme.typography.titleSmall)
                                    Text("周${dayNames[course.dayOfWeek - 1]} · 第${course.startPeriod}—${course.startPeriod + course.periodSpan - 1}节", style = MaterialTheme.typography.bodySmall)
                                    Text("第${course.startWeek}—${course.endWeek}周 · ${course.weekPattern.label}", style = MaterialTheme.typography.bodySmall)
                                    val firstWeek = (course.startWeek..course.endWeek).firstOrNull { course.occursInWeek(it) }
                                    Text(if (firstWeek != null) "按学期推算首次上课：${config.dateFor(firstWeek, course.dayOfWeek)}" else "所选周数内没有符合单双周规则的课程", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text(listOf(course.teacher, course.room).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "教师 / 教室未识别，可点击补充" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { editing = course }) { Icon(Icons.Rounded.Edit, contentDescription = "修改${course.name}") }
                                IconButton(onClick = { onChange(result.copy(parsed = result.parsed.copy(courses = result.parsed.courses.filterNot { it.id == course.id }))) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "移除${course.name}")
                                }
                            }
                            HorizontalDivider(Modifier.padding(top = 8.dp))
                        }
                    }
                    if (result.parsed.courses.isEmpty()) item {
                        Text("识别文字预览", style = MaterialTheme.typography.labelLarge)
                        Text(result.rawPreview.ifBlank { "没有可导入的课程" }, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    OutlinedButton(onClick = { onImport(false) }, enabled = result.parsed.courses.isNotEmpty() && canAppend && firstMonday == config.monday().toString()) { Text("追加") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onImport(true) }, enabled = result.parsed.courses.isNotEmpty() && firstMonday == config.monday().toString()) { Text("覆盖导入") }
                }
            }
        }
    }
    editing?.let { course ->
        CourseEditorDialog(original = course, totalPeriods = config.periods.size, totalWeeks = config.totalWeeks, config = config,
            onDismiss = { editing = null }, onSave = { changed ->
                onChange(result.copy(parsed = result.parsed.copy(courses = result.parsed.courses.map { if (it.id == changed.id) changed else it })))
                editing = null
            })
    }
}

@Composable
private fun LoadingDialog() {
    Dialog(onDismissRequest = {}) {
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.widthIn(min = 260.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("正在识别课表…", style = MaterialTheme.typography.titleMedium)
                Text("PDF OCR 可能需要一点时间", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
}
