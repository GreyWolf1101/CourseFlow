package com.courseflow.app.importer

import com.courseflow.app.data.toJson
import com.courseflow.app.data.toScheduleState
import com.courseflow.app.model.CourseSession
import com.courseflow.app.model.PeriodDefinition
import com.courseflow.app.model.ScheduleState
import com.courseflow.app.model.SemesterConfig
import com.courseflow.app.model.WeekPattern
import com.courseflow.app.model.defaultPeriods
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object ScheduleShareCodec {
    private const val MAX_BYTES = 1024 * 1024
    private val localToken = Regex("CF[12]\\.([A-Za-z0-9_-]+)\\.([a-fA-F0-9]{8})(?![a-fA-F0-9])")
    private val wakeToken = Regex("(?<![a-fA-F0-9])([a-fA-F0-9]{32})(?![a-fA-F0-9])")

    fun encode(state: ScheduleState): String {
        validate(state)
        val bytes = state.toJson().toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "课表内容过大，无法生成口令" }
        val compressed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()
        val checksum = CRC32().apply { update(compressed) }.value.toString(16).padStart(8, '0')
        val hasQuickMakeup = state.config.dayOverrides.any { it.replacementDayOfWeek != null || it.replacementWeekPattern != null }
        val prefix = if (hasQuickMakeup) "CF2" else "CF1"
        val versionNotice = if (hasQuickMakeup) "包含快捷调休安排，请使用课序1.4.1或更新版本导入。\n" else ""
        return "【课序课表分享】\n$prefix.${Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)}.$checksum\n${versionNotice}复制完整口令，在课序中选择“口令导入”。"
    }

    fun isLocal(text: String): Boolean = text.contains("CF1.") || text.contains("CF2.")
    fun wakeUpKey(text: String): String = wakeToken.find(text)?.groupValues?.get(1)?.lowercase()
        ?: throw IllegalArgumentException("未找到 WakeUp 口令，请粘贴完整分享文案或32位分享口令")

    fun decode(text: String): ParsedSchedule {
        require(text.length <= MAX_BYTES * 2) { "口令过长，请检查内容" }
        val match = localToken.find(text) ?: error("课序口令不完整，请重新复制完整口令")
        val bytes = Base64.getUrlDecoder().decode(match.groupValues[1])
        require(CRC32().apply { update(bytes) }.value == match.groupValues[2].toLong(16)) { "口令校验失败，内容可能被截断或修改" }
        val json = GZIPInputStream(ByteArrayInputStream(bytes)).use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                require(out.size() + count <= MAX_BYTES) { "口令内容过大" }
                out.write(buffer, 0, count)
            }
            out.toString("UTF-8")
        }
        val state = JSONObject(json).toScheduleState(strictDayOverrides = true)
        validate(state)
        return ParsedSchedule(state.courses.map { it.copy(id = UUID.randomUUID().toString()) }, config = state.config)
    }

    /** WakeUp shares contain five newline-separated JSON values; join courses by ID. */
    fun decodeWakeUp(shareData: String, fallbackPeriods: List<PeriodDefinition> = defaultPeriods()): ParsedSchedule {
        require(shareData.length <= MAX_BYTES) { "WakeUp 课表内容过大" }
        val parts = shareData.lines().filter { it.isNotBlank() }
        require(parts.size >= 5) { "WakeUp 分享数据不完整，请重新分享" }
        val times = JSONArray(parts[1])
        val settings = JSONObject(parts[2])
        val bases = JSONArray(parts[3])
        val details = JSONArray(parts[4])
        val warnings = mutableListOf<String>()
        val coursesById = (0 until bases.length()).associate { bases.getJSONObject(it).let { item -> item.getInt("id") to item } }
        val usedNodes = (0 until details.length()).maxOfOrNull { index ->
            val detail = details.getJSONObject(index)
            detail.getInt("startNode").toLong() + detail.getInt("step") - 1
        } ?: 0L
        val timeRows = (0 until times.length()).map { times.getJSONObject(it) }
        val declaredNodes = settings.optInt("nodes", 0)
        val nodeCount = maxOf(usedNodes, if (declaredNodes > 0) declaredNodes.toLong() else
            timeRows.maxOfOrNull { it.getInt("node") }?.toLong() ?: fallbackPeriods.size.toLong())
        require(nodeCount in 1..30) { "WakeUp 课表实际需要 $nodeCount 节，当前支持每天1—30节；显示设置为 $declaredNodes 节" }
        val relevantTimes = timeRows.filter { it.getInt("node").toLong() in 1..nodeCount }
        val importedTimes = relevantTimes.map { time ->
            val start = LocalTime.parse(time.getString("startTime"), DateTimeFormatter.ofPattern("H:mm"))
            val end = LocalTime.parse(time.getString("endTime"), DateTimeFormatter.ofPattern("H:mm"))
            PeriodDefinition(time.getInt("node"), start.toString(), ChronoUnit.MINUTES.between(start, end).toInt())
        }.groupBy { it.index }
        require(importedTimes.values.all { it.distinct().size == 1 }) { "WakeUp 同一节次附带了多套不同上课时间，请在 WakeUp 选择正确的时间表后重新分享" }
        val missingTimes = mutableListOf<Int>()
        val periods = (1..nodeCount.toInt()).map { node ->
            importedTimes[node]?.first() ?: fallbackPeriods.firstOrNull { it.index == node }?.also { missingTimes += node }
                ?: error("WakeUp 未附带第${node}节上课时间，当前课表也未配置该节；请先在设置补充上课时间")
        }
        if (missingTimes.isNotEmpty()) warnings += "WakeUp 未附带第${missingTimes.joinToString("、")}节的上课时间，暂沿用本应用当前配置，请在设置中核对；星期、周次和课程节次仍采用原课表。"
        if (relevantTimes.size < timeRows.size) warnings += "按课表显示设置及实际课程导入${nodeCount}节，未使用额外的备用时间记录。"
        val startDate = LocalDate.parse(settings.getString("startDate"), DateTimeFormatter.ofPattern("uuuu-M-d").withResolverStyle(ResolverStyle.STRICT))
        val config = SemesterConfig(name = settings.optString("tableName", "WakeUp 课表"), startDate = startDate.toString(),
            totalWeeks = settings.getInt("maxWeek"), periods = periods)
        val courses = (0 until details.length()).map { index ->
            val detail = details.getJSONObject(index)
            val base = coursesById[detail.getInt("id")] ?: error("WakeUp 课程名称数据缺失")
            CourseSession(name = base.getString("courseName"), teacher = detail.optString("teacher"), room = detail.optString("room"),
                note = base.optString("note"), dayOfWeek = detail.getInt("day"), startPeriod = detail.getInt("startNode"),
                periodSpan = detail.getInt("step"), startWeek = detail.getInt("startWeek"), endWeek = detail.getInt("endWeek"),
                weekPattern = when (detail.getInt("type")) { 0 -> WeekPattern.EVERY; 1 -> WeekPattern.ODD; 2 -> WeekPattern.EVEN; else -> error("WakeUp 单双周类型不支持") },
                colorIndex = Math.floorMod(base.getString("courseName").hashCode(), 12))
        }
        validate(ScheduleState(config, courses))
        return ParsedSchedule(courses, warnings = warnings, config = config.copy(startDate = config.monday().toString()))
    }

    private fun validate(state: ScheduleState) {
        val config = state.config
        LocalDate.parse(config.startDate)
        require(config.totalWeeks in 1..30) { "课表学期总周数为${config.totalWeeks}，当前支持1—30周" }
        require(config.dayOverrides.size <= 366) { "课表调休设置过多，最多支持366条" }
        require(config.dayOverrides.map { it.date }.distinct().size == config.dayOverrides.size) { "同一天存在重复的调休设置" }
        val semesterStart = config.monday()
        val semesterEnd = semesterStart.plusWeeks(config.totalWeeks.toLong()).minusDays(1)
        config.dayOverrides.forEach { adjustment ->
            require(dayOverrideDate(adjustment.date) in semesterStart..semesterEnd) { "调休日期不在本学期范围内" }
            require((adjustment.replacementDayOfWeek == null) == (adjustment.replacementWeekPattern == null)) { "补课星期与单双周须同时设置" }
            adjustment.replacementDayOfWeek?.let { day ->
                require(day in 1..7) { "补课星期须为1—7的整数" }
                require(adjustment.replacementWeekPattern == WeekPattern.ODD || adjustment.replacementWeekPattern == WeekPattern.EVEN) { "补课周型须为单周或双周" }
                require(adjustment.replacementDate == null) { "补课日期与星期单双周不能同时设置" }
            }
            adjustment.replacementDate?.let { source ->
                require(dayOverrideDate(source) in semesterStart..semesterEnd) { "补课来源日期不在本学期范围内" }
            }
        }
        require(config.periods.size in 1..30) { "课表上课时间配置为${config.periods.size}节，当前支持1—30节" }
        require(config.periods.map { it.index } == (1..config.periods.size).toList()) { "上课节次不连续，请先修正源课表" }
        config.periods.forEach { LocalTime.parse(it.startTime); require(it.durationMinutes in 1..240) { "上课时间无效" } }
        require(state.courses.size <= 3000) { "课程数量过多" }
        state.courses.forEach {
            require(it.name.isNotBlank() && it.name.length <= 200 && it.dayOfWeek in 1..7 &&
                it.startPeriod in 1..config.periods.size && it.periodSpan >= 1 && it.startPeriod.toLong() + it.periodSpan - 1 <= config.periods.size &&
                it.startWeek in 1..config.totalWeeks && it.endWeek in it.startWeek..config.totalWeeks) { "课程“${it.name.take(30)}”的星期、节次或周数无效" }
        }
    }

    private fun dayOverrideDate(value: String): LocalDate {
        require(value.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "调休日期须使用 YYYY-MM-DD 格式" }
        return runCatching { LocalDate.parse(value) }.getOrElse { throw IllegalArgumentException("调休日期无效：$value", it) }
    }
}
