package io.github.chsssssss.moneybook.feature.ledger.domain.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class EntryLineParserTest {
    /** 수요일. */
    private val today = LocalDate(2026, 12, 23)

    private fun parse(text: String, defaultDate: LocalDate = today) = EntryLineParser.parse(text, today, defaultDate)

    private fun one(text: String, on: LocalDate = today) = EntryLineParser.parse(text, on, on).single()

    @Test
    fun linesBecomeSeparateEntries() {
        val lines = parse("점심 12000\n스벅 4500\r\n\n  어제 택시 9000  ")
        assertEquals(listOf("점심", "스벅", "택시"), lines.map { it.text })
        assertEquals(listOf<Long?>(12_000, 4_500, 9_000), lines.map { it.amount })
        assertEquals(listOf(today, today, LocalDate(2026, 12, 22)), lines.map { it.date })
    }

    @Test
    fun spacedSlashSplitsButDateSlashDoesNot() {
        val lines = parse("점심 12000 / 12/20 스벅 4500 / 택시 9000 /")
        assertEquals(listOf("점심", "스벅", "택시"), lines.map { it.text })
        assertEquals(LocalDate(2026, 12, 20), lines[1].date)
    }

    @Test
    fun amountNotations() {
        mapOf(
            "점심 12000" to 12_000L,
            "점심 12,000원" to 12_000L,
            "점심12000원" to 12_000L,
            "점심 12000 원" to 12_000L,
            "김밥 4천원" to 4_000L,
            "김밥 4천" to 4_000L,
            "다이소 1만2천" to 12_000L,
            "다이소 1만 2천원" to 12_000L,
            "다이소 1만 2,000원" to 12_000L,
            "다이소 1만2500" to 12_500L,
            "마트 1.5만" to 15_000L,
            "마트 3만5천5백원" to 35_500L,
            "월급 300만" to 3_000_000L,
            "월급 3백만원" to 3_000_000L,
            "전세 1억2천만원" to 120_000_000L,
            "껌 50" to 50L,
        ).forEach { (text, amount) -> assertEquals(amount, one(text).amount, text) }
    }

    @Test
    fun numbersWithOtherUnitsAreNotAmounts() {
        assertEquals(9_000L, one("커피 2잔 9000").amount)
        assertEquals("커피 2잔", one("커피 2잔 9000").text)
        assertEquals(3_200L, one("GS25 3200").amount)
        assertEquals("GS25", one("GS25 3200").text)
        assertEquals(9_000L, one("9000 커피 2").amount)
        assertEquals(3_000L, one("아이스크림 3000원 500").amount)
        listOf("철수 생일", "커피 2잔", "GS25", "마트 1.5", "마트 1.23456만", "할인 10%", "02-1234", "점심 0원", "1,2 점심", "5000x2", "행사 3만5천명")
            .forEach { assertNull(one(it).amount, it) }
    }

    @Test
    fun tooLargeAmountIsNotRead() {
        assertEquals(999_999_999_999_999L, one("집 999999999999999").amount)
        assertNull(one("집 1000000000000000").amount)
        assertNull(one("집 99999999999억").amount)
    }

    @Test
    fun relativeDates() {
        mapOf(
            "오늘 점심 1000" to today,
            "어제 점심 1000" to LocalDate(2026, 12, 22),
            "그저께 점심 1000" to LocalDate(2026, 12, 21),
            "3일 전 점심 1000" to LocalDate(2026, 12, 20),
            "30일전 점심 1000" to LocalDate(2026, 11, 23),
            "월요일 점심 1000" to LocalDate(2026, 12, 21),
            "수요일 점심 1000" to today,
            "목요일 점심 1000" to LocalDate(2026, 12, 17),
            "지난주 월요일 점심 1000" to LocalDate(2026, 12, 14),
            "지난주 일요일 점심 1000" to LocalDate(2026, 12, 20),
        ).forEach { (text, date) ->
            assertEquals(date, one(text).date, text)
            assertEquals("점심", one(text).text, text)
            assertEquals(1_000L, one(text).amount, text)
        }
    }

    @Test
    fun calendarDatesUseMostRecentPast() {
        mapOf(
            "12/22 점심 1000" to LocalDate(2026, 12, 22),
            "12.22 점심 1000" to LocalDate(2026, 12, 22),
            "12월 22일 점심 1000" to LocalDate(2026, 12, 22),
            "점심 12월22일 1000" to LocalDate(2026, 12, 22),
            "12/25 점심 1000" to LocalDate(2025, 12, 25),
            "22일 점심 1000" to LocalDate(2026, 12, 22),
            "24일 점심 1000" to LocalDate(2026, 11, 24),
            "31일 점심 1000" to LocalDate(2026, 10, 31),
            "2026-12-25 점심 1000" to LocalDate(2026, 12, 25),
            "2025년 1월 2일 점심 1000" to LocalDate(2025, 1, 2),
        ).forEach { (text, date) ->
            assertEquals(date, one(text).date, text)
            assertEquals("점심", one(text).text, text)
        }
    }

    @Test
    fun leapDayAndInvalidDates() {
        assertEquals(LocalDate(2024, 2, 29), one("2/29 점심 1000").date)
        assertEquals(LocalDate(2028, 2, 29), one("2/29 점심 1000", LocalDate(2028, 3, 1)).date)
        assertEquals(LocalDate(2026, 2, 28), one("어제 점심 1000", LocalDate(2026, 3, 1)).date)
        val invalid = one("13/45 점심 1000")
        assertEquals(today, invalid.date)
        assertEquals(1_000L, invalid.amount)
    }

    @Test
    fun dateOnlyLineAppliesToFollowingLines() {
        val day = LocalDate(2026, 12, 10)
        val lines = parse("커피 1000\n12/20\n점심 2000\n어제 저녁 3000\n간식 4000", defaultDate = day)
        assertEquals(
            listOf(day, LocalDate(2026, 12, 20), LocalDate(2026, 12, 22), LocalDate(2026, 12, 20)),
            lines.map { it.date },
        )
    }

    @Test
    fun plusSignAndSeveralAmounts() {
        assertTrue(one("당근 +20000").hasPlus)
        assertEquals("당근", one("당근 + 20000").text)
        assertFalse(one("당근 -20000").hasPlus)
        assertEquals(20_000L, one("당근 -20000").amount)
        assertTrue(one("점심 12000 커피 4500").hasSeveralAmounts)
        assertFalse(one("커피 2 9000").hasSeveralAmounts)
    }

    @Test
    fun removingLineKeepsOthers() {
        fun removed(text: String, index: Int) = EntryLineParser.remove(text, parse(text)[index].range)
        val text = "점심 1000\n커피 2000\n택시 3000"
        assertEquals("커피 2000\n택시 3000", removed(text, 0))
        assertEquals("점심 1000\n택시 3000", removed(text, 1))
        assertEquals("점심 1000\n커피 2000", removed(text, 2))
        assertEquals("", removed("점심 1000", 0))
        val slashes = removed("점심 1000 / 커피 2000 / 택시 3000", 1)
        assertEquals(listOf("점심", "택시"), parse(slashes).map { it.text })
        assertEquals("점심 1000", removed("점심 1000 / 커피 2000", 1))
    }
}
