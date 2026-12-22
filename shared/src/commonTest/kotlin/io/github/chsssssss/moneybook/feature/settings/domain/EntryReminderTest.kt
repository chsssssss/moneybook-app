package io.github.chsssssss.moneybook.feature.settings.domain

import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import io.github.chsssssss.moneybook.feature.settings.domain.service.EntryReminderPlanner
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.IsEntryReminderDueUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetEntryReminderEnabledUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SyncEntryReminderUseCase
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class EntryReminderTest {
    private val seoul = TimeZone.of("Asia/Seoul")
    private val on = EntryReminder(enabled = true)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Instant =
        LocalDateTime(year, month, day, hour, minute).toInstant(seoul)

    private fun dec(day: Int, hour: Int, minute: Int = 0) = at(2026, 12, day, hour, minute)

    private fun plan(now: Instant, recorded: Set<LocalDate> = emptySet(), reminder: EntryReminder = on) =
        EntryReminderPlanner.plan(reminder, recorded, now, seoul)

    @Test
    fun disabledReminderPlansNothing() {
        assertEquals(emptyList(), plan(dec(22, 12), reminder = EntryReminder()))
    }

    @Test
    fun plansEveryDayFromTodayAcrossYearEnd() {
        val triggers = plan(dec(22, 12))
        assertEquals(EntryReminderPlanner.HORIZON_DAYS, triggers.size)
        assertEquals(dec(22, 21), triggers.first())
        assertEquals(at(2027, 1, 1, 21), triggers[10])
    }

    @Test
    fun skipsTodayWhenTimeHasPassedOrIsNow() {
        assertEquals(dec(22, 21), plan(dec(22, 20, 59)).first())
        assertEquals(dec(23, 21), plan(dec(22, 21)).first())
    }

    @Test
    fun skipsRecordedDays() {
        val recorded = setOf(LocalDate(2026, 12, 21), LocalDate(2026, 12, 22), LocalDate(2026, 12, 24))
        assertEquals(listOf(dec(23, 21), dec(25, 21)), plan(dec(22, 12), recorded).take(2))
    }

    @Test
    fun usesLocalDateNotUtcDate() {
        // 한국 시각 23일 오전 8시 = UTC 22일 23시.
        assertEquals(dec(23, 21), plan(dec(23, 8)).first())
    }

    @Test
    fun dueOnlyOnScheduledDayWithoutRecords() {
        val late = on.copy(time = LocalTime(23, 30))
        val slot = dec(22, 23, 30)
        assertTrue(EntryReminderPlanner.isDue(late, emptySet(), slot, dec(22, 23, 40), seoul))
        assertFalse(EntryReminderPlanner.isDue(late, emptySet(), slot, dec(23, 0, 5), seoul))
        assertFalse(EntryReminderPlanner.isDue(late, setOf(LocalDate(2026, 12, 22)), slot, slot, seoul))
        assertFalse(EntryReminderPlanner.isDue(late.copy(enabled = false), emptySet(), slot, slot, seoul))
    }

    @Test
    fun timeOptionsCoverEveningIncludingDefault() {
        assertEquals(LocalTime(18, 0), EntryReminder.TIME_OPTIONS.first())
        assertEquals(LocalTime(23, 30), EntryReminder.TIME_OPTIONS.last())
        assertTrue(EntryReminder.DEFAULT_TIME in EntryReminder.TIME_OPTIONS)
    }

    @Test
    fun syncFollowsRecordsAndSettings() = runTest {
        val settings = FakeSettingsRepository().apply { entryReminder.value = on }
        val transactions = FakeTransactionRepository()
        val scheduler = RecordingScheduler()
        val sync = SyncEntryReminderUseCase(settings, transactions, scheduler, FixedClock(dec(22, 12))) { seoul }

        sync()
        assertEquals(dec(22, 21), scheduler.triggers.first())

        val today = income("bank", 1_000, LocalDate(2026, 12, 22))
        transactions.insert(today)
        sync()
        assertEquals(dec(23, 21), scheduler.triggers.first())

        // 오늘 기록을 지우면 오늘 알림이 되살아난다.
        transactions.delete(today.id)
        sync()
        assertEquals(dec(22, 21), scheduler.triggers.first())

        settings.setEntryReminderEnabled(false)
        sync()
        assertEquals(emptyList(), scheduler.triggers)
    }

    @Test
    fun dueUseCaseReadsCurrentRecords() = runTest {
        val settings = FakeSettingsRepository().apply { entryReminder.value = on }
        val transactions = FakeTransactionRepository()
        val isDue = IsEntryReminderDueUseCase(settings, transactions, FixedClock(dec(22, 21, 3)), seoul)
        assertTrue(isDue(dec(22, 21)))
        transactions.insert(income("bank", 1_000, LocalDate(2026, 12, 22)))
        assertFalse(isDue(dec(22, 21)))
    }

    @Test
    fun enablingNeedsPermissionButDisablingDoesNot() = runTest {
        val settings = FakeSettingsRepository()
        val permission = FakePermission(granted = false)
        val setEnabled = SetEntryReminderEnabledUseCase(settings, permission)

        assertFalse(setEnabled(true))
        assertFalse(settings.observeEntryReminder().first().enabled)

        permission.granted = true
        assertTrue(setEnabled(true))
        assertTrue(settings.observeEntryReminder().first().enabled)

        permission.granted = false
        assertTrue(setEnabled(false))
        assertFalse(settings.observeEntryReminder().first().enabled)
    }

    private class RecordingScheduler : EntryReminderScheduler {
        var triggers: List<Instant> = emptyList()
        override suspend fun replaceAll(triggers: List<Instant>) {
            this.triggers = triggers
        }
    }

    private class FakePermission(var granted: Boolean) : NotificationPermission {
        override suspend fun isGranted(): Boolean = granted
        override suspend fun request(): Boolean = granted
    }
}
