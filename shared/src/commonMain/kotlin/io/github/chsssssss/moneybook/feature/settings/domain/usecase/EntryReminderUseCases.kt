package io.github.chsssssss.moneybook.feature.settings.domain.usecase

import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.service.EntryReminderPlanner
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

class ObserveEntryReminderUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<EntryReminder> = repository.observeEntryReminder()
}

/** 알림을 켜고 끈다. 켤 때 알림 권한을 묻고, 거부하면 켜지 않고 false를 돌려준다. */
class SetEntryReminderEnabledUseCase(
    private val repository: SettingsRepository,
    private val permission: NotificationPermission,
) {
    suspend operator fun invoke(enabled: Boolean): Boolean {
        if (enabled && !permission.request()) return false
        repository.setEntryReminderEnabled(enabled)
        return true
    }
}

class SetEntryReminderTimeUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(time: LocalTime) = repository.setEntryReminderTime(time)
}

class IsNotificationPermittedUseCase(private val permission: NotificationPermission) {
    suspend operator fun invoke(): Boolean = permission.isGranted()
}

/**
 * 설정과 거래 기록에 맞춰 알림 예약을 다시 만든다. 멱등이고 한 번에 하나만 돈다(앱에 하나만 둔다).
 * 시간대는 바뀔 수 있어 매번 [timeZone]으로 새로 읽는다.
 */
class SyncEntryReminderUseCase(
    private val settings: SettingsRepository,
    private val transactions: TransactionRepository,
    private val scheduler: EntryReminderScheduler,
    private val clock: Clock,
    private val timeZone: () -> TimeZone,
) {
    private val lock = Mutex()

    /** 예약에 영향을 주는 값(설정, 거래가 있는 날짜)이 바뀔 때마다, 그리고 처음 한 번 알린다. */
    fun changes(): Flow<Unit> =
        combine(settings.observeEntryReminder(), transactions.observeTransactionDates()) { reminder, dates -> reminder to dates }
            .distinctUntilChanged()
            .map { }

    suspend operator fun invoke() = lock.withLock {
        val reminder = settings.observeEntryReminder().first()
        val recorded = transactions.observeTransactionDates().first()
        scheduler.replaceAll(EntryReminderPlanner.plan(reminder, recorded, clock.now(), timeZone()))
    }
}

/** 예약한 시각에 코드가 도는 플랫폼(Android)에서 알림을 띄우기 직전에 다시 확인한다. */
class IsEntryReminderDueUseCase(
    private val settings: SettingsRepository,
    private val transactions: TransactionRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(scheduledAt: Instant): Boolean = EntryReminderPlanner.isDue(
        reminder = settings.observeEntryReminder().first(),
        recordedDates = transactions.observeTransactionDates().first(),
        scheduledAt = scheduledAt,
        now = clock.now(),
        timeZone = timeZone,
    )
}
