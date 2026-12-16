package io.github.chsssssss.moneybook.core.datetime

import kotlinx.datetime.LocalDate

/**
 * 날짜 선택 UI(Material DatePicker)는 UTC 자정 기준 epoch millis를 쓴다. 시간대 변환 없이 날짜만 오간다.
 */
object UtcDateMillis {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun fromDate(date: LocalDate): Long = date.toEpochDays() * MILLIS_PER_DAY

    /** 하루 중 어느 시각이든 그날 날짜로 내린다(음수 millis 포함). */
    fun toDate(millis: Long): LocalDate = LocalDate.fromEpochDays(millis.floorDiv(MILLIS_PER_DAY))
}
