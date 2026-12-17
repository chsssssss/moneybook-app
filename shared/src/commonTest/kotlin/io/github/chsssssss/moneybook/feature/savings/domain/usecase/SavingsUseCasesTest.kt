package io.github.chsssssss.moneybook.feature.savings.domain.usecase

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringSavingsPaymentRules
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTermsError
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeRecurringRepository
import io.github.chsssssss.moneybook.testing.FakeSavingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

/** 예적금 등록·만기·중도 해지. 금리는 계산 확인용 임의 값이다. */
class SavingsUseCasesTest {
    private val zone = TimeZone.UTC
    private val clock = FixedClock(LocalDate(2026, 1, 5).atStartOfDayIn(zone))
    private var seq = 0
    private val ids = IdGenerator { "id-${++seq}" }

    private val accounts = FakeAccountRepository(
        listOf(account("bank"), account("old", isActive = false)),
    )
    private val categories = FakeCategoryRepository(listOf(category("interest", CategoryType.INCOME)))
    private val transactions = FakeTransactionRepository()
    private val recurring = FakeRecurringRepository()
    private val savings = FakeSavingsRepository()
    private val runner = FakeTransactionRunner()
    private val rules = RecurringSavingsPaymentRules(recurring, ids, clock, zone)

    private val register = RegisterSavingsUseCase(savings, accounts, transactions, rules, runner, ids, clock, zone)
    private val close = CloseSavingsUseCase(savings, accounts, categories, transactions, rules, runner, ids, clock)

    private val installmentTerms = SavingsTerms(
        type = SavingsType.INSTALLMENT_SAVINGS,
        initialAmount = 500_000,
        monthlyAmount = 500_000,
        paymentDay = 5,
        startDate = LocalDate(2026, 1, 5),
        maturityDate = LocalDate(2027, 1, 5),
        annualRateBp = 300,
        interestMethod = InterestMethod.SIMPLE,
        taxType = TaxType.GENERAL,
    )

    private val installment = SavingsInput(
        name = "가상 적금",
        institution = "가상은행",
        terms = installmentTerms,
        openingBalance = 0,
        withdrawalAccountId = "bank",
        maturityAccountId = "bank",
        recordInitialTransfer = true,
    )

    private fun setToday(date: LocalDate) {
        clock.current = date.atStartOfDayIn(zone)
    }

    private suspend fun registered(input: SavingsInput = installment): RegisterSavingsResult.Saved =
        assertIs<RegisterSavingsResult.Saved>(register(input))

    @Test
    fun registerCreatesAccountTransferRuleAndProduct() = runTest {
        val saved = registered()

        val account = assertNotNull(accounts.findById(saved.accountId))
        assertEquals(AccountType.INSTALLMENT_SAVINGS, account.type)
        assertEquals("가상 적금", account.name)
        assertEquals(0, account.initialBalance)

        val transfer = assertIs<Transaction.Transfer>(transactions.observeAll().first().single())
        assertEquals(500_000, transfer.amount)
        assertEquals(LocalDate(2026, 1, 5), transfer.date)
        assertEquals("bank", transfer.fromAccountId)
        assertEquals(saved.accountId, transfer.toAccountId)

        val product = assertNotNull(savings.findById(saved.productId))
        val rule = assertNotNull(recurring.findRule(assertNotNull(product.recurringRuleId)))
        assertEquals(RecurringTarget.Transfer("bank", saved.accountId), rule.target)
        assertEquals(RecurrenceFrequency.MONTHLY, rule.pattern.frequency)
        assertEquals(LocalDate(2026, 2, 5), rule.pattern.startDate)
        assertEquals(LocalDate(2027, 1, 4), rule.pattern.endDate)
        assertEquals(500_000, rule.amount)

        // 2/5 ~ 12/5 = 11회. 계획 입금(가입 + 월 납입)과 같다.
        val schedules = recurring.findScheduledByRule(rule.id)
        assertEquals(11, schedules.size)
        assertEquals(LocalDate(2026, 12, 5), schedules.last().date)
        assertTrue(schedules.all { it.status == ScheduleStatus.PENDING })
    }

    @Test
    fun registeringMidTermStartsPaymentsFromToday() = runTest {
        setToday(LocalDate(2026, 6, 10))
        val saved = registered(installment.copy(openingBalance = 3_000_000, recordInitialTransfer = false))

        assertEquals(3_000_000, accounts.findById(saved.accountId)?.initialBalance)
        assertTrue(transactions.observeAll().first().isEmpty())
        val ruleId = assertNotNull(savings.findById(saved.productId)?.recurringRuleId)
        assertEquals(LocalDate(2026, 7, 5), recurring.findRule(ruleId)?.pattern?.startDate)
    }

    @Test
    fun paymentDueTodayIsScheduled() = runTest {
        setToday(LocalDate(2026, 3, 5))
        val saved = registered(installment.copy(recordInitialTransfer = false))
        val ruleId = assertNotNull(savings.findById(saved.productId)?.recurringRuleId)
        assertEquals(LocalDate(2026, 3, 5), recurring.findRule(ruleId)?.pattern?.startDate)
    }

    @Test
    fun fixedDepositHasNoRule() = runTest {
        val saved = registered(
            installment.copy(
                terms = installmentTerms.copy(type = SavingsType.FIXED_DEPOSIT, initialAmount = 10_000_000, monthlyAmount = 0),
            ),
        )
        assertEquals(AccountType.FIXED_DEPOSIT, accounts.findById(saved.accountId)?.type)
        assertNull(savings.findById(saved.productId)?.recurringRuleId)
        assertTrue(recurring.rules.value.isEmpty())
        assertEquals(10_000_000, transactions.observeAll().first().single().amount)
    }

    @Test
    fun flexibleWithoutPlanNeedsNoWithdrawalAccount() = runTest {
        val saved = registered(
            installment.copy(
                terms = installmentTerms.copy(type = SavingsType.FLEXIBLE_SAVINGS, monthlyAmount = 0, paymentDay = 0),
                withdrawalAccountId = null,
                maturityAccountId = null,
                recordInitialTransfer = false,
            ),
        )
        assertNull(savings.findById(saved.productId)?.recurringRuleId)
    }

    @Test
    fun invalidInputWritesNothing() = runTest {
        val result = register(
            installment.copy(
                name = " ",
                terms = installmentTerms.copy(paymentDay = 29, startDate = LocalDate(2026, 1, 6)),
                withdrawalAccountId = null,
                maturityAccountId = "old",
            ),
        )

        val errors = assertIs<RegisterSavingsResult.Invalid>(result).errors
        assertEquals(
            listOf(
                SavingsInputError.NameBlank,
                SavingsInputError.Terms(SavingsTermsError.PaymentDayOutOfRange),
                SavingsInputError.InitialTransferInFuture,
                SavingsInputError.WithdrawalAccountRequired,
                SavingsInputError.AccountInactive("old"),
            ),
            errors,
        )
        assertEquals(2, accounts.getAccounts().size)
        assertTrue(savings.products.value.isEmpty())
        assertTrue(recurring.rules.value.isEmpty())
    }

    @Test
    fun maturityMovesPrincipalAndRecordsActualInterest() = runTest {
        val saved = registered()
        setToday(LocalDate(2027, 1, 5))

        val result = close(
            SavingsCloseInput(saved.productId, SavingsCloseKind.MATURITY, LocalDate(2027, 1, 5), 6_000_000, 82_490, "bank", "interest"),
        )

        assertIs<CloseSavingsResult.Closed>(result)
        val created = transactions.observeAll().first().filter { it.date == LocalDate(2027, 1, 5) }
        val transfer = assertIs<Transaction.Transfer>(created.single { it is Transaction.Transfer })
        assertEquals(6_000_000, transfer.amount)
        assertEquals(saved.accountId, transfer.fromAccountId)
        val income = assertIs<Transaction.Income>(created.single { it is Transaction.Income })
        assertEquals(82_490, income.amount)
        assertEquals("interest", income.categoryId)
        assertEquals("bank", income.accountId)

        val product = assertNotNull(savings.findById(saved.productId))
        assertEquals(SavingsStatus.MATURED, product.status)
        assertEquals(RuleStatus.ENDED, recurring.findRule(assertNotNull(product.recurringRuleId))?.status)
        assertEquals(true, accounts.findById(saved.accountId)?.isActive)
    }

    @Test
    fun earlyTerminationCancelsLaterPaymentsOnly() = runTest {
        val saved = registered()
        setToday(LocalDate(2026, 6, 20))

        val result = close(
            SavingsCloseInput(saved.productId, SavingsCloseKind.EARLY_TERMINATION, LocalDate(2026, 6, 20), 3_000_000, 0, "bank", "interest"),
        )

        val closed = assertIs<CloseSavingsResult.Closed>(result)
        assertEquals(1, closed.transactionIds.size)
        val product = assertNotNull(savings.findById(saved.productId))
        assertEquals(SavingsStatus.TERMINATED, product.status)
        val schedules = recurring.findScheduledByRule(assertNotNull(product.recurringRuleId))
        assertTrue(schedules.filter { it.date < LocalDate(2026, 6, 20) }.all { it.status == ScheduleStatus.PENDING })
        assertTrue(schedules.filter { it.date >= LocalDate(2026, 6, 20) }.all { it.status == ScheduleStatus.CANCELED })
    }

    @Test
    fun closeChecksDatesAmountsAndAccounts() = runTest {
        val saved = registered()
        fun input(kind: SavingsCloseKind, date: LocalDate, principal: Long = 1, to: String = "bank") =
            SavingsCloseInput(saved.productId, kind, date, principal, 0, to, "interest")

        assertEquals(
            listOf(SavingsCloseError.BeforeMaturity),
            assertIs<CloseSavingsResult.Invalid>(close(input(SavingsCloseKind.MATURITY, LocalDate(2027, 1, 4)))).errors,
        )
        assertEquals(
            listOf(SavingsCloseError.TerminationOutOfTerm),
            assertIs<CloseSavingsResult.Invalid>(close(input(SavingsCloseKind.EARLY_TERMINATION, LocalDate(2027, 1, 5)))).errors,
        )
        assertEquals(
            listOf(SavingsCloseError.PrincipalNotPositive),
            assertIs<CloseSavingsResult.Invalid>(close(input(SavingsCloseKind.MATURITY, LocalDate(2027, 1, 5), principal = 0))).errors,
        )
        assertEquals(
            listOf(SavingsCloseError.TransactionInvalid(TransactionValidationError.SameTransferAccounts)),
            assertIs<CloseSavingsResult.Invalid>(
                close(input(SavingsCloseKind.MATURITY, LocalDate(2027, 1, 5), to = saved.accountId)),
            ).errors,
        )
        assertEquals(SavingsStatus.ACTIVE, savings.findById(saved.productId)?.status)
    }

    @Test
    fun closingTwiceIsRejected() = runTest {
        val saved = registered()
        val input = SavingsCloseInput(saved.productId, SavingsCloseKind.MATURITY, LocalDate(2027, 1, 5), 6_000_000, 0, "bank", "interest")
        assertIs<CloseSavingsResult.Closed>(close(input))
        assertEquals(CloseSavingsResult.NotActive(SavingsStatus.MATURED), close(input))
        assertEquals(CloseSavingsResult.NotFound, close(input.copy(productId = "ghost")))
    }
}
