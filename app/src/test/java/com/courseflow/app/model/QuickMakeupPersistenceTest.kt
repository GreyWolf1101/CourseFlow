package com.courseflow.app.model

import com.courseflow.app.data.toJson
import com.courseflow.app.data.toScheduleState
import com.courseflow.app.importer.ScheduleShareCodec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.GZIPOutputStream

class QuickMakeupPersistenceTest {
    private val state = ScheduleState(
        config = SemesterConfig(startDate = "2026-09-07", totalWeeks = 20, usePublicHolidays = false),
        courses = listOf(CourseSession(
            id = "saved-course", name = "高等数学", dayOfWeek = 2,
            startPeriod = 1, startWeek = 1, endWeek = 20, weekPattern = WeekPattern.EVEN,
        )),
    )

    @Test fun `JSON preserves every weekday with either odd or even week selection`() {
        val adjustments = listOf(WeekPattern.ODD, WeekPattern.EVEN).flatMapIndexed { patternIndex, pattern ->
            (1..7).map { day ->
                ScheduleDayOverride(
                    date = LocalDate.parse("2026-09-07").plusDays((patternIndex * 7 + day - 1).toLong()).toString(),
                    replacementDayOfWeek = day,
                    replacementWeekPattern = pattern,
                )
            }
        }
        val saved = state.copy(config = state.config.copy(dayOverrides = adjustments))
        val json = saved.toJson()
        val first = json.getJSONObject("config").getJSONArray("dayOverrides").getJSONObject(0)
        assertEquals(3, json.getInt("schemaVersion"))
        assertTrue(first.isNull("replacementDate"))
        assertEquals(1, first.getInt("replacementDayOfWeek"))
        assertEquals("ODD", first.getString("replacementWeekPattern"))
        assertEquals(saved, JSONObject(json.toString()).toScheduleState())
    }

    @Test fun `native shares preserve quick makeup together with legacy date overrides`() {
        val mixed = state.copy(config = state.config.copy(dayOverrides = listOf(
            ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 4, replacementWeekPattern = WeekPattern.ODD),
            ScheduleDayOverride("2026-10-11", replacementDayOfWeek = 2, replacementWeekPattern = WeekPattern.EVEN),
            ScheduleDayOverride("2026-10-03"),
            ScheduleDayOverride("2026-10-04", "2026-09-29"),
            ScheduleDayOverride("2026-10-01", "2026-10-01"),
        )))
        val token = ScheduleShareCodec.encode(mixed)
        assertTrue(token.contains("\nCF2."))
        assertTrue(token.contains("包含快捷调休安排，请使用课序1.4.1或更新版本导入"))
        assertTrue(ScheduleShareCodec.isLocal(token))
        val imported = ScheduleShareCodec.decode(token)
        assertEquals(mixed.config, imported.config)
        assertEquals(mixed.courses.single().copy(id = imported.courses.single().id), imported.courses.single())
    }

    @Test fun `ordinary and date based shares keep CF1 compatibility`() {
        val dated = state.copy(config = state.config.copy(dayOverrides = listOf(
            ScheduleDayOverride("2026-10-03"), ScheduleDayOverride("2026-10-10", "2026-10-06"),
        )))
        listOf(state, dated).forEach { compatible ->
            val token = ScheduleShareCodec.encode(compatible)
            assertTrue(token.contains("\nCF1."))
            assertTrue(ScheduleShareCodec.isLocal(token))
            assertEquals(compatible.config, ScheduleShareCodec.decode(token).config)
        }
    }

    @Test fun `local protocol detection accepts CF1 and CF2 but rejects unknown versions`() {
        assertTrue(ScheduleShareCodec.isLocal("CF1.payload.checksum"))
        assertTrue(ScheduleShareCodec.isLocal("CF2.payload.checksum"))
        assertTrue(!ScheduleShareCodec.isLocal("CF3.payload.checksum"))
        val unsupported = ScheduleShareCodec.encode(state).replace("CF1.", "CF3.")
        assertTrue(runCatching { ScheduleShareCodec.decode(unsupported) }.isFailure)
    }

    @Test fun `older records missing both quick fields retain rest source date and restored timetable semantics`() {
        val old = state.copy(config = state.config.copy(dayOverrides = listOf(
            ScheduleDayOverride("2026-10-03"),
            ScheduleDayOverride("2026-10-10", "2026-10-06"),
            ScheduleDayOverride("2026-10-01", "2026-10-01"),
        )))
        val json = old.toJson()
        val rows = json.getJSONObject("config").getJSONArray("dayOverrides")
        (0 until rows.length()).forEach { index ->
            rows.getJSONObject(index).remove("replacementDayOfWeek")
            rows.getJSONObject(index).remove("replacementWeekPattern")
        }
        assertEquals(old, json.toScheduleState())
        val imported = ScheduleShareCodec.decode(nativeToken(json))
        assertEquals(old.config, imported.config)
        imported.config!!.dayOverrides.forEach { adjustment ->
            assertNull(adjustment.replacementDayOfWeek)
            assertNull(adjustment.replacementWeekPattern)
        }
    }

    @Test fun `sharing rejects incomplete invalid or mixed quick makeup model records`() {
        val invalid = listOf(
            ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 2),
            ScheduleDayOverride("2026-10-10", replacementWeekPattern = WeekPattern.ODD),
            ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 0, replacementWeekPattern = WeekPattern.ODD),
            ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 8, replacementWeekPattern = WeekPattern.EVEN),
            ScheduleDayOverride("2026-10-10", replacementDayOfWeek = 2, replacementWeekPattern = WeekPattern.EVERY),
            ScheduleDayOverride("2026-10-10", "2026-10-06", 2, WeekPattern.ODD),
            ScheduleDayOverride("2026-10-10", "2026-10-10", 2, WeekPattern.EVEN),
        )
        invalid.forEach { adjustment ->
            val invalidState = state.copy(config = state.config.copy(dayOverrides = listOf(adjustment)))
            assertTrue("Encode must reject $adjustment", runCatching { ScheduleShareCodec.encode(invalidState) }.isFailure)
            assertTrue("Decode must reject $adjustment", runCatching { ScheduleShareCodec.decode(nativeToken(invalidState.toJson())) }.isFailure)
        }
    }

    @Test fun `strict native decode rejects invalid raw JSON types and missing quick fields`() {
        invalidRows().forEach { row ->
            val json = state.toJson()
            json.getJSONObject("config").put("dayOverrides", JSONArray().put(row))
            assertTrue("Decode must reject $row", runCatching { ScheduleShareCodec.decode(nativeToken(json)) }.isFailure)
        }
    }

    @Test fun `strict native decode rejects decimal and exponential weekday literals`() {
        val json = state.toJson()
        json.getJSONObject("config").put("dayOverrides", JSONArray().put(quickRow()))
        listOf("2.0", "2e0", "2.1").forEach { literal ->
            val raw = json.toString().replace("\"replacementDayOfWeek\":2", "\"replacementDayOfWeek\":$literal")
            assertTrue("Decode must reject weekday $literal", runCatching { ScheduleShareCodec.decode(nativeToken(raw)) }.isFailure)
        }
    }

    @Test fun `local recovery drops invalid quick records without dropping other settings or courses`() {
        invalidRows().forEach { invalidRow ->
            val json = state.toJson()
            json.getJSONObject("config").put("dayOverrides", JSONArray()
                .put(quickRow().put("date", "2026-10-09"))
                .put(invalidRow))
            val restored = json.toScheduleState()
            assertEquals("Invalid row: $invalidRow", listOf(
                ScheduleDayOverride("2026-10-09", replacementDayOfWeek = 2, replacementWeekPattern = WeekPattern.ODD),
            ), restored.config.dayOverrides)
            assertEquals(state.courses, restored.courses)
            assertEquals(state.config.usePublicHolidays, restored.config.usePublicHolidays)
        }
    }

    private fun quickRow(): JSONObject = JSONObject()
        .put("date", "2026-10-10")
        .put("replacementDate", JSONObject.NULL)
        .put("replacementDayOfWeek", 2)
        .put("replacementWeekPattern", "ODD")

    private fun invalidRows(): List<JSONObject> = buildList {
        add(quickRow().apply { remove("replacementDayOfWeek") })
        add(quickRow().apply { remove("replacementWeekPattern") })
        listOf(0, 8, -1, 1.5, "2", true, JSONArray(), JSONObject(), Long.MAX_VALUE, JSONObject.NULL).forEach { value ->
            add(quickRow().put("replacementDayOfWeek", value))
        }
        listOf("EVERY", "odd", "unknown", 1, true, JSONArray(), JSONObject(), JSONObject.NULL).forEach { value ->
            add(quickRow().put("replacementWeekPattern", value))
        }
        add(quickRow().put("replacementDate", "2026-10-06"))
    }

    /** Use unchecked JSON payloads so integer coercion and partial settings are tested. */
    private fun nativeToken(json: JSONObject): String = nativeToken(json.toString())

    private fun nativeToken(raw: String): String {
        val compressed = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(raw.toByteArray(Charsets.UTF_8)) }
        }.toByteArray()
        val checksum = CRC32().apply { update(compressed) }.value.toString(16).padStart(8, '0')
        return "CF1.${Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)}.$checksum"
    }
}
