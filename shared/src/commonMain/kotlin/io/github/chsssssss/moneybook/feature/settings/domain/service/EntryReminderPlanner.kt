package io.github.chsssssss.moneybook.feature.settings.domain.service

import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** 저녁 기록 알림을 언제 띄울지 정하는 순수 함수. */
object EntryReminderPlanner {
    /** 미리 예약하는 날 수(오늘 포함). iOS는 예약 알림을 64개까지만 보관한다. */
    const val HORIZON_DAYS: Int = 30

    /**
     * 오늘부터 [HORIZON_DAYS]일 중 확정 거래가 없는 날의 알림 시각을 이른 순서로 돌려준다.
     *
     * @param recordedDates 확정 거래가 하나라도 있는 날짜. 이 날짜에는 알리지 않는다.
     * @return 모두 [now]보다 뒤. 알림이 꺼져 있으면 빈 목록.
     */
    fun plan(reminder: EntryReminder, recordedDates: Set<LocalDate>, now: Instant, timeZone: TimeZone): List<Instant> {
        if (!reminder.enabled) return emptyList()
        val today = now.toLocalDateTime(timeZone).date
        return (0 until HORIZON_DAYS)
            .map { today.plus(it, DateTimeUnit.DAY) }
            .filter { it !in recordedDates }
            .map { LocalDateTime(it, reminder.time).toInstant(timeZone) }
            .filter { it > now }
    }

    /**
     * [scheduledAt]에 예약한 알림을 [now]에 띄워도 되는지. 늦게 울려 날짜가 넘어갔거나, 그사이 알림을 껐거나,
     * 오늘 거래가 생겼으면 띄우지 않는다.
     */
    fun isDue(
        reminder: EntryReminder,
        recordedDates: Set<LocalDate>,
        scheduledAt: Instant,
        now: Instant,
        timeZone: TimeZone,
    ): Boolean {
        val today = now.toLocalDateTime(timeZone).date
        return reminder.enabled && scheduledAt.toLocalDateTime(timeZone).date == today && today !in recordedDates
    }
}
