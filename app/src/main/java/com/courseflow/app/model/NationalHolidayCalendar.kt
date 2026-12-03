package com.courseflow.app.model

import java.time.LocalDate

data class HolidayPeriod(
    val name: String,
    val start: LocalDate,
    val endInclusive: LocalDate,
)

data class NationalMakeupDay(
    val date: LocalDate,
    val holidayName: String,
)

/**
 * The State Council's published public holidays and adjusted working days.
 * Adjusted working days do not specify which day's lessons a school will teach.
 */
object NationalHolidayCalendar {
    private fun holiday(name: String, start: String, end: String = start) =
        HolidayPeriod(name, LocalDate.parse(start), LocalDate.parse(end))

    private fun makeup(date: String, holidayName: String) =
        NationalMakeupDay(LocalDate.parse(date), holidayName)

    private val holidays = mapOf(
        2025 to listOf(
            holiday("元旦", "2025-01-01"),
            holiday("春节", "2025-01-28", "2025-02-04"),
            holiday("清明节", "2025-04-04", "2025-04-06"),
            holiday("劳动节", "2025-05-01", "2025-05-05"),
            holiday("端午节", "2025-05-31", "2025-06-02"),
            holiday("国庆节、中秋节", "2025-10-01", "2025-10-08"),
        ),
        2026 to listOf(
            holiday("元旦", "2026-01-01", "2026-01-03"),
            holiday("春节", "2026-02-15", "2026-02-23"),
            holiday("清明节", "2026-04-04", "2026-04-06"),
            holiday("劳动节", "2026-05-01", "2026-05-05"),
            holiday("端午节", "2026-06-19", "2026-06-21"),
            holiday("中秋节", "2026-09-25", "2026-09-27"),
            holiday("国庆节", "2026-10-01", "2026-10-07"),
        ),
        2027 to listOf(
            holiday("元旦", "2027-01-01", "2027-01-03"),
            holiday("春节", "2027-02-05", "2027-02-13"),
            holiday("清明节", "2027-04-03", "2027-04-05"),
            holiday("劳动节", "2027-05-01", "2027-05-05"),
            holiday("端午节", "2027-06-09"),
            holiday("中秋节", "2027-09-15"),
            holiday("国庆节", "2027-10-01", "2027-10-07"),
        ),
    )

    private val makeupDays = mapOf(
        2025 to listOf(
            makeup("2025-01-26", "春节"),
            makeup("2025-02-08", "春节"),
            makeup("2025-04-27", "劳动节"),
            makeup("2025-09-28", "国庆节、中秋节"),
            makeup("2025-10-11", "国庆节、中秋节"),
        ),
        2026 to listOf(
            makeup("2026-01-04", "元旦"),
            makeup("2026-02-14", "春节"),
            makeup("2026-02-28", "春节"),
            makeup("2026-05-09", "劳动节"),
            makeup("2026-09-20", "国庆节"),
            makeup("2026-10-10", "国庆节"),
        ),
        2027 to listOf(
            makeup("2027-01-31", "春节"),
            makeup("2027-02-14", "春节"),
            makeup("2027-05-08", "劳动节"),
            makeup("2027-09-26", "国庆节"),
            makeup("2027-10-09", "国庆节"),
        ),
    )

    private val officialNotices = mapOf(
        2025 to "https://www.gov.cn/zhengce/zhengceku/202411/content_6986383.htm",
        2026 to "https://www.gov.cn/zhengce/zhengceku/202511/content_7047091.htm",
        2027 to "https://www.gov.cn/zhengce/content/202611/content_7085101.htm",
    )

    val supportedYears: Set<Int> = holidays.keys.toSet()

    fun officialNoticeUrlFor(year: Int): String? = officialNotices[year]

    fun holidaysFor(year: Int): List<HolidayPeriod> = holidays[year].orEmpty()

    fun makeupDaysFor(year: Int): List<NationalMakeupDay> = makeupDays[year].orEmpty()

    fun holidayOn(date: LocalDate): HolidayPeriod? = holidaysFor(date.year).firstOrNull {
        !date.isBefore(it.start) && !date.isAfter(it.endInclusive)
    }

    fun makeupDayOn(date: LocalDate): NationalMakeupDay? =
        makeupDaysFor(date.year).firstOrNull { it.date == date }
}
