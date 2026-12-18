package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeSettingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth

class ObserveMonthlyFlowUseCaseTest {
    private val accounts = FakeAccountRepository(listOf(account("bank"), account("sav", AccountType.INSTALLMENT_SAVINGS)))

    @Test
    fun countsOnlyTheLedgerMonthContainingToday() = runTest {
        // 오늘(T0) = 2026-12-17, 월 시작일 25 → 2026-11-25 ~ 2026-12-24.
        val settings = FakeSettingsRepository().apply { monthStartDay.value = 25 }
        val transactions = FakeTransactionRepository(
            listOf(
                income("bank", 100, date = LocalDate(2026, 11, 24)),
                income("bank", 3_000, date = LocalDate(2026, 11, 25)),
                expense(PaymentMethod.Account("bank"), 500, date = LocalDate(2026, 12, 24)),
                expense(PaymentMethod.CreditCard("credit"), 700, date = LocalDate(2026, 12, 10)),
                expense(PaymentMethod.Account("bank"), 9_000, date = LocalDate(2026, 12, 25)),
                transfer("bank", "sav", 1_000, date = LocalDate(2026, 12, 1)),
            ),
        )
        val flow = ObserveMonthlyFlowUseCase(accounts, transactions, settings, FixedClock(T0), TimeZone.UTC)().first()

        assertEquals(LedgerPeriod(YearMonth(2026, 11), 25), flow.period)
        assertEquals(LedgerTotals(income = 3_000, expense = 1_200, saving = 1_000), flow.totals)
        assertEquals(LedgerTotals(income = 3_000, expense = 500), flow.of("bank"))
        assertEquals(LedgerTotals(), flow.of("sav"))
    }
}
