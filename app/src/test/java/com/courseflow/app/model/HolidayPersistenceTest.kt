package com.courseflow.app.model

import com.courseflow.app.data.toJson
import com.courseflow.app.data.toScheduleState
import com.courseflow.app.importer.ScheduleShareCodec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.GZIPOutputStream

class HolidayPersistenceTest {
    private val state = ScheduleState(
        config = SemesterConfig(
            startDate = "2026-09-07",
            totalWeeks = 20,
            usePublicHolidays = false,
            dayOverrides = listOf(
                ScheduleDayOverride("2026-10-03"),
                ScheduleDayOverride("2026-10-10", "2026-10-06"),
                ScheduleDayOverride("2026-10-01", "2026-10-01"),
            ),
        ),
        courses = listOf(CourseSession(
            id = "saved-course", name = "高等数学", dayOfWeek = 2,
            startPeriod = 1, startWeek = 1, endWeek = 20, weekPattern = WeekPattern.EVEN,
        )),
    )

    @Test fun `JSON round trip preserves holiday switch closures makeup dates and original timetable overrides`() {
        val json = state.toJson()
        assertEquals(3, json.getInt("schemaVersion"))
        assertTrue(json.getJSONObject("config").getJSONArray("dayOverrides").getJSONObject(0).isNull("replacementDate"))
        assertEquals(state, JSONObject(json.toString()).toScheduleState())
    }

    @Test fun `legacy JSON defaults to national holidays without manual overrides`() {
        val json = legacyJson()
        val restored = json.toScheduleState()
        assertTrue(restored.config.usePublicHolidays)
        assertTrue(restored.config.dayOverrides.isEmpty())
        assertEquals(state.courses, restored.courses)
        assertEquals(state.config.periods, restored.config.periods)
    }

    @Test fun `local recovery filters corrupt overrides while preserving valid settings and courses`() {
        val json = state.toJson()
        json.getJSONObject("config").put("dayOverrides", JSONArray().apply {
            put(overrideRow("2026-10-10", "2026-10-06"))
            put(overrideRow("2026-10-10", "2026-10-07"))
            put(overrideRow("2026-09-31"))
            put(overrideRow("2026-10-09", "2026-10-32"))
            put(overrideRow("2026-09-06"))
            put(overrideRow("2026-10-08", "2027-01-25"))
            put(overrideRow("2026-10-9"))
            put("invalid row")
        })
        val restored = json.toScheduleState()
        assertEquals(listOf(ScheduleDayOverride("2026-10-10", "2026-10-06")), restored.config.dayOverrides)
        assertFalse(restored.config.usePublicHolidays)
        assertEquals(state.courses, restored.courses)
    }

    @Test fun `invalid local override array does not discard the saved schedule`() {
        val json = state.toJson()
        json.getJSONObject("config").put("dayOverrides", "invalid")
        val restored = json.toScheduleState()
        assertTrue(restored.config.dayOverrides.isEmpty())
        assertEquals(state.courses, restored.courses)
        assertTrue(runCatching { ScheduleShareCodec.decode(nativeToken(json)) }.isFailure)
    }

    @Test fun `native share preserves manual overrides with either holiday switch value`() {
        listOf(false, true).forEach { enabled ->
            val shared = state.copy(config = state.config.copy(usePublicHolidays = enabled))
            val imported = ScheduleShareCodec.decode(ScheduleShareCodec.encode(shared))
            assertEquals(shared.config, imported.config)
            assertEquals(shared.courses.single().copy(id = imported.courses.single().id), imported.courses.single())
        }
    }

    @Test fun `legacy native share imports holiday defaults`() {
        val imported = ScheduleShareCodec.decode(nativeToken(legacyJson()))
        assertTrue(imported.config!!.usePublicHolidays)
        assertTrue(imported.config!!.dayOverrides.isEmpty())
        assertEquals(state.courses.single().name, imported.courses.single().name)
    }

    @Test fun `sharing rejects malformed or impossible actual and source dates`() {
        val invalid = listOf(
            ScheduleDayOverride("2026-10-3"),
            ScheduleDayOverride("2026-09-31"),
            ScheduleDayOverride("2026-10-10", "2026-10-6"),
            ScheduleDayOverride("2026-10-10", "2026-09-31"),
            ScheduleDayOverride("2026-10-10", ""),
        )
        invalid.forEach { adjustment ->
            val invalidState = state.copy(config = state.config.copy(dayOverrides = listOf(adjustment)))
            assertTrue("Encode must reject $adjustment", runCatching { ScheduleShareCodec.encode(invalidState) }.isFailure)
            assertTrue("Decode must reject $adjustment", runCatching { ScheduleShareCodec.decode(nativeToken(invalidState.toJson())) }.isFailure)
        }
    }

    @Test fun `sharing rejects actual or source dates before or after the semester`() {
        listOf("2026-09-06", "2027-01-25").forEach { outside ->
            listOf(ScheduleDayOverride(outside), ScheduleDayOverride("2026-10-10", outside)).forEach { adjustment ->
                val invalidState = state.copy(config = state.config.copy(dayOverrides = listOf(adjustment)))
                assertTrue(runCatching { ScheduleShareCodec.encode(invalidState) }.isFailure)
                assertTrue(runCatching { ScheduleShareCodec.decode(nativeToken(invalidState.toJson())) }.isFailure)
            }
        }
    }

    @Test fun `sharing rejects duplicate days and excessive manual adjustments`() {
        val duplicate = state.copy(config = state.config.copy(dayOverrides = listOf(
            ScheduleDayOverride("2026-10-10"), ScheduleDayOverride("2026-10-10", "2026-10-06"),
        )))
        val excessive = state.copy(config = state.config.copy(dayOverrides = List(367) { ScheduleDayOverride("2026-10-10") }))
        listOf(duplicate, excessive).forEach { invalidState ->
            assertTrue(runCatching { ScheduleShareCodec.encode(invalidState) }.isFailure)
            assertTrue(runCatching { ScheduleShareCodec.decode(nativeToken(invalidState.toJson())) }.isFailure)
        }
    }

    @Test fun `semester boundaries are valid dates for makeup adjustments`() {
        val boundaryState = state.copy(config = state.config.copy(dayOverrides = listOf(
            ScheduleDayOverride("2026-09-07", "2027-01-24"),
            ScheduleDayOverride("2027-01-24", "2026-09-07"),
        )))
        assertEquals(boundaryState.config, ScheduleShareCodec.decode(ScheduleShareCodec.encode(boundaryState)).config)
    }

    @Test fun `WakeUp source without holiday settings uses national holidays and no manual overrides`() {
        val source = """
            {"name":"默认"}
            [{"node":1,"startTime":"8:00","endTime":"8:45"}]
            {"tableName":"秋季课表","startDate":"2026-9-7","maxWeek":20}
            [{"id":1,"courseName":"高等数学"}]
            [{"id":1,"day":2,"startNode":1,"step":1,"startWeek":1,"endWeek":20,"type":0}]
        """.trimIndent()
        val imported = ScheduleShareCodec.decodeWakeUp(source)
        assertTrue(imported.config!!.usePublicHolidays)
        assertTrue(imported.config!!.dayOverrides.isEmpty())
    }

    private fun legacyJson(): JSONObject = state.toJson().apply {
        put("schemaVersion", 2)
        getJSONObject("config").remove("usePublicHolidays")
        getJSONObject("config").remove("dayOverrides")
    }

    private fun overrideRow(date: String, replacementDate: String? = null): JSONObject = JSONObject()
        .put("date", date).put("replacementDate", replacementDate ?: JSONObject.NULL)

    /** Build unchecked payloads to verify the decoder rejects corrupt imported settings. */
    private fun nativeToken(json: JSONObject): String {
        val compressed = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
        }.toByteArray()
        val checksum = CRC32().apply { update(compressed) }.value.toString(16).padStart(8, '0')
        return "CF1.${Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)}.$checksum"
    }
}
