package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class SpendingSummaryUseCasesTest {
    private class MovableClock(var now: Instant) : Clock {
        override fun now(): Instant = now
    }

    private val bank = PaymentMethod.Account("bank")
    private val clock = MovableClock(Instant.parse("2026-12-31T03:00:00Z"))
    private val settings = FakeSettingsRepository()
    private var zone: TimeZone = TimeZone.UTC

    private fun useCase(transactions: FakeTransactionRepository) =
        ObserveSpendingSummaryUseCase(transactions, settings, clock) { zone }

    @Test
    fun countsExpenseIncomeAndRefundOnly() = runTest {
        val today = LocalDate(2026, 12, 31)
        val lunch = expense(bank, 12_000, date = today)
        val transactions = FakeTransactionRepository(
            listOf(
                income("bank", 3_000_000, date = LocalDate(2026, 12, 1)),
                expense(PaymentMethod.CreditCard("credit"), 50_000, date = LocalDate(2026, 12, 1)),
                lunch,
                refund(lunch, 2_000),
                expense(bank, 7_000, date = today).copy(excludedFromStats = true),
                transfer("bank", "sav", 100_000, date = today),
                cardPayment("bank", "credit", 50_000, date = today),
                expense(bank, 999, date = LocalDate(2026, 11, 30)),
                expense(bank, 999, date = LocalDate(2027, 1, 1)),
            ),
        )

        assertEquals(SpendingSummary(12, 60_000, 3_000_000, 10_000), useCase(transactions)().first())
    }

    @Test
    fun monthFollowsTheStartDaySetting() = runTest {
        settings.monthStartDay.value = 25
        clock.now = Instant.parse("2027-01-24T03:00:00Z")
        val transactions = FakeTransactionRepository(
            listOf(
                expense(bank, 1, date = LocalDate(2026, 12, 24)),
                expense(bank, 20, date = LocalDate(2026, 12, 25)),
                expense(bank, 300, date = LocalDate(2027, 1, 24)),
                expense(bank, 4_000, date = LocalDate(2027, 1, 25)),
            ),
        )

        assertEquals(SpendingSummary(12, 320, 0, 300), useCase(transactions)().first())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun refreshMovesToTheNewDayAndMonth() = runTest {
        val transactions = FakeTransactionRepository(listOf(expense(bank, 5_000, date = LocalDate(2026, 12, 31))))
        val refresh = MutableStateFlow(0)
        val seen = mutableListOf<SpendingSummary>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { useCase(transactions)(refresh).collect(seen::add) }
        refresh.value = 1
        assertEquals(listOf(SpendingSummary(12, 5_000, 0, 5_000)), seen)

        clock.now = Instant.parse("2027-01-01T00:00:00Z")
        refresh.value = 2
        assertEquals(SpendingSummary(1, 0, 0, 0), seen.last())

        transactions.insert(expense(bank, 700, date = LocalDate(2027, 1, 1)))
        assertEquals(SpendingSummary(1, 700, 0, 700), seen.last())
    }

    @Test
    fun nextDayStartUsesTheCurrentTimeZone() {
        val next = GetNextDayStartUseCase(clock) { zone }
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), next())

        zone = TimeZone.of("Asia/Seoul")
        assertEquals(Instant.parse("2026-12-31T15:00:00Z"), next())
        // 자정 정각에는 이미 새 날이므로 그다음 자정이다.
        clock.now = Instant.parse("2026-12-31T15:00:00Z")
        assertEquals(Instant.parse("2027-01-01T15:00:00Z"), next())
    }
}
