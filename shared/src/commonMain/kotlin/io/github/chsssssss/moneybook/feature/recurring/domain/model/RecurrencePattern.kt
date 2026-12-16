package io.github.chsssssss.moneybook.feature.recurring.domain.model

import kotlinx.datetime.LocalDate

/** 반복 주기(명세 6.5). 간격 N과 함께 "N일·N주·N개월·N년마다"를 표현한다. */
enum class RecurrenceFrequency { DAILY, WEEKLY, MONTHLY, YEARLY }

/** 반복 일정 입력 오류. 화면에서 필드별 메시지로 보여 준다. */
sealed interface RecurrencePatternError {
    data object IntervalOutOfRange : RecurrencePatternError
    data object EndBeforeStart : RecurrencePatternError
}

/**
 * 반복 일정. 기준일은 [startDate]에서 정한다(ADR-0005 초안).
 *
 * - 매주: 시작일의 요일. 매월: 시작일의 일자(없는 달은 말일). 매년: 시작일의 월·일(2/29는 평년에 2/28).
 * - [endDate]가 있으면 그날까지(포함)만 회차가 생긴다.
 * - 회차 번호는 시작일 = 0부터 센다. 같은 패턴이면 같은 번호는 항상 같은 날짜다.
 */
data class RecurrencePattern(
    val frequency: RecurrenceFrequency,
    val interval: Int,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
) {
    init {
        val error = validate(interval, startDate, endDate)
        require(error == null) { "잘못된 반복 일정: $error" }
    }

    companion object {
        const val MIN_INTERVAL = 1
        const val MAX_INTERVAL = 99

        /** 입력값 검증. 문제가 없으면 null. 간격 검사가 먼저다. */
        fun validate(interval: Int, startDate: LocalDate, endDate: LocalDate?): RecurrencePatternError? = when {
            interval !in MIN_INTERVAL..MAX_INTERVAL -> RecurrencePatternError.IntervalOutOfRange
            endDate != null && endDate < startDate -> RecurrencePatternError.EndBeforeStart
            else -> null
        }
    }
}

/** 반복 일정의 한 회차. [index]는 시작일 = 0 기준 회차 번호(`occurrence_index`). */
data class Occurrence(val index: Int, val date: LocalDate)
