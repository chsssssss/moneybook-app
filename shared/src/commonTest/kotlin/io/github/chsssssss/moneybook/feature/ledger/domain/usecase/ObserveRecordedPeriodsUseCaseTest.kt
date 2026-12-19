package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class ObserveRecordedPeriodsUseCaseTest {
    private val repo = FakeTransactionRepository(
        listOf(
            expense(PaymentMethod.Account("bank"), 1_000, date = LocalDate(2026, 12, 24), id = "a"),
            expense(PaymentMethod.Account("bank"), 2_000, date = LocalDate(2026, 12, 25), id = "b"),
            income("bank", 3_000, date = LocalDate(2027, 1, 1), id = "c"),
            income("bank", 4_000, date = LocalDate(2025, 3, 31), id = "d"),
        ),
    )

    @Test
    fun calendarMonthsWhenStartDayIsOne() = runTest {
        val recorded = ObserveRecordedPeriodsUseCase(repo)(1).first()
        assertEquals(setOf(YearMonth(2025, 3), YearMonth(2026, 12), YearMonth(2027, 1)), recorded)
    }

    @Test
    fun datesBeforeStartDayBelongToPreviousPeriod() = runTest {
        // 시작일 25: 12/24 → 11월 기간, 12/25·1/1 → 12월 기간, 3/31 → 3월 기간.
        val recorded = ObserveRecordedPeriodsUseCase(repo)(25).first()
        assertEquals(setOf(YearMonth(2025, 3), YearMonth(2026, 11), YearMonth(2026, 12)), recorded)
    }

    @Test
    fun emptyWithoutTransactions() = runTest {
        assertEquals(emptySet(), ObserveRecordedPeriodsUseCase(FakeTransactionRepository())(1).first())
    }
}
