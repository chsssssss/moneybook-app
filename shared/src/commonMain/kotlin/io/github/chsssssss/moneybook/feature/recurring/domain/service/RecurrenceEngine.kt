package io.github.chsssssss.moneybook.feature.recurring.domain.service

import io.github.chsssssss.moneybook.feature.recurring.domain.model.Occurrence
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/**
 * Recurring Transaction Engine의 일정 계산부. UI·DB 없이 동작하는 순수 함수다.
 *
 * 불변식
 * - 회차 날짜는 회차 번호만으로 정해진다(이전 회차의 보정 결과에 끌려가지 않는다).
 *   예: 1/31 시작 매월 → 2/28(평년)·3/31·4/30.
 * - 회차 날짜는 번호가 커질수록 엄격히 늦어진다.
 * - 종료일이 있으면 종료일 이후 회차는 없다.
 */
object RecurrenceEngine {

    /** 예정 거래를 만들어 두는 기간(명세 6.8): [today]가 속한 달 1일 ~ 12개월 뒤 달 말일. */
    fun materializationWindow(today: LocalDate): ClosedRange<LocalDate> {
        val start = LocalDate(today.year, today.month.number, 1)
        val end = monthStart(monthKey(start) + MATERIALIZE_MONTHS_AHEAD + 1).minus(DatePeriod(days = 1))
        return start..end
    }

    /**
     * [index]번 회차의 날짜. 종료일은 보지 않는다(범위 확인은 [occurrencesBetween]).
     * @throws IllegalArgumentException [index]가 음수일 때
     */
    fun dateOf(pattern: RecurrencePattern, index: Int): LocalDate {
        require(index >= 0) { "회차 번호는 0 이상: $index" }
        val start = pattern.startDate
        val step = pattern.interval.toLong() * index
        return when (pattern.frequency) {
            RecurrenceFrequency.DAILY -> start.plus(DatePeriod(days = step.toIntExact()))
            RecurrenceFrequency.WEEKLY -> start.plus(DatePeriod(days = (step * DAYS_PER_WEEK).toIntExact()))
            RecurrenceFrequency.MONTHLY -> clampedDate(monthKey(start) + step, start.day)
            RecurrenceFrequency.YEARLY -> clampedDate(monthKey(start) + step * MONTHS_PER_YEAR, start.day)
        }
    }

    /**
     * [from] ~ [toInclusive] 안에 드는 회차들(날짜 오름차순). 시작일 이전·종료일 이후는 제외한다.
     * [from] > [toInclusive]이면 빈 목록.
     */
    fun occurrencesBetween(pattern: RecurrencePattern, from: LocalDate, toInclusive: LocalDate): List<Occurrence> {
        val last = pattern.endDate?.let { minOf(it, toInclusive) } ?: toInclusive
        if (from > last || pattern.startDate > last) return emptyList()
        val result = mutableListOf<Occurrence>()
        var index = firstIndexOnOrAfter(pattern, from)
        while (true) {
            val date = dateOf(pattern, index)
            if (date > last) break
            result += Occurrence(index, date)
            index++
        }
        return result
    }

    /** [date] 이후(당일 포함) 첫 회차. 종료일을 넘으면 null. */
    fun nextOccurrence(pattern: RecurrencePattern, date: LocalDate): Occurrence? {
        val index = firstIndexOnOrAfter(pattern, date)
        val next = Occurrence(index, dateOf(pattern, index))
        return next.takeIf { pattern.endDate == null || it.date <= pattern.endDate }
    }

    /**
     * [date] 이후(당일 포함) 회차 날짜를 앞에서부터 최대 [count]개. 입력 화면의 "다음 예정" 미리 보기에 쓴다.
     * 종료일을 넘는 회차는 빼므로 [count]보다 적거나 빌 수 있다.
     */
    fun nextDates(pattern: RecurrencePattern, date: LocalDate, count: Int): List<LocalDate> {
        val first = nextOccurrence(pattern, date) ?: return emptyList()
        return (0 until count).map { dateOf(pattern, first.index + it) }
            .filter { pattern.endDate == null || it <= pattern.endDate }
    }

    /** 날짜가 [date] 이상인 첫 회차 번호. */
    private fun firstIndexOnOrAfter(pattern: RecurrencePattern, date: LocalDate): Int {
        if (date <= pattern.startDate) return 0
        val stepMonths = when (pattern.frequency) {
            RecurrenceFrequency.DAILY, RecurrenceFrequency.WEEKLY -> {
                val stepDays = pattern.interval.toLong() *
                    (if (pattern.frequency == RecurrenceFrequency.WEEKLY) DAYS_PER_WEEK else 1)
                val days = pattern.startDate.daysUntil(date).toLong()
                return ((days + stepDays - 1) / stepDays).toIntExact()
            }
            RecurrenceFrequency.MONTHLY -> pattern.interval.toLong()
            RecurrenceFrequency.YEARLY -> pattern.interval.toLong() * MONTHS_PER_YEAR
        }
        // 월 단위: 달 차이로 어림잡은 뒤(보정 날짜는 같은 달 안에 있으므로 많아야 한 칸 차이) 앞으로 맞춘다.
        val months = monthKey(date) - monthKey(pattern.startDate)
        var index = (months / stepMonths).toIntExact()
        while (index > 0 && dateOf(pattern, index - 1) >= date) index--
        while (dateOf(pattern, index) < date) index++
        return index
    }

    private const val MATERIALIZE_MONTHS_AHEAD = 12
    private const val DAYS_PER_WEEK = 7L
    private const val MONTHS_PER_YEAR = 12L

    /** 0년 1월 = 0인 월 번호. */
    private fun monthKey(date: LocalDate): Long = date.year * MONTHS_PER_YEAR + (date.month.number - 1)

    private fun monthStart(key: Long): LocalDate =
        LocalDate(key.floorDiv(MONTHS_PER_YEAR).toIntExact(), (key.mod(MONTHS_PER_YEAR) + 1).toInt(), 1)

    /** [key] 달의 [day]일. 그 달에 없으면 말일. */
    private fun clampedDate(key: Long, day: Int): LocalDate {
        val first = monthStart(key)
        val lastDay = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).day
        return LocalDate(first.year, first.month.number, minOf(day, lastDay))
    }

    private fun Long.toIntExact(): Int {
        require(this in Int.MIN_VALUE..Int.MAX_VALUE) { "범위를 벗어난 값: $this" }
        return toInt()
    }
}
