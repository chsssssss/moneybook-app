package io.github.chsssssss.moneybook.core.datetime

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/** 날짜 선택 달력의 칸 계산. UI 없이 테스트할 수 있게 순수 함수로 둔다. */
object CalendarGrid {
    /**
     * [month]를 일요일부터 시작하는 7칸 주 단위로 펼친다.
     *
     * - 1일 앞의 빈칸과 말일 뒤의 빈칸은 null로 채워 길이가 항상 7의 배수가 된다.
     * - 날짜는 1일부터 말일까지 순서대로 한 번씩 들어간다(윤년 2월 29일 포함).
     */
    fun cells(month: YearMonth): List<LocalDate?> {
        val first = LocalDate(month.year, month.month, 1)
        val next = first.plus(DatePeriod(months = 1))
        val days = generateSequence(first) { it.plus(DatePeriod(days = 1)) }.takeWhile { it < next }.toList()
        val leading = first.dayOfWeek.isoDayNumber % DAYS_PER_WEEK // 일요일 = 0
        val trailing = (DAYS_PER_WEEK - (leading + days.size) % DAYS_PER_WEEK) % DAYS_PER_WEEK
        return List(leading) { null } + days + List(trailing) { null }
    }

    /** [month]에서 [delta]달 옮긴 달. 음수면 이전 달. */
    fun shift(month: YearMonth, delta: Int): YearMonth {
        val moved = LocalDate(month.year, month.month, 1).plus(DatePeriod(months = delta))
        return YearMonth(moved.year, moved.month)
    }

    private const val DAYS_PER_WEEK = 7
}
