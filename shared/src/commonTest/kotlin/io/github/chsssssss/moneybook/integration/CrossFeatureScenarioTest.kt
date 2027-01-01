package io.github.chsssssss.moneybook.integration

import androidx.room3.RoomDatabase
import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.di.appModules
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountDetailUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAssetSummaryUseCase
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardStatus
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardOverviewUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestions
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ConfirmScheduledUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveRecurringOverviewUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.RegisterSavingsResult
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.RegisterSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsInput
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchResult
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveMonthlyStatisticsUseCase
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.inMemoryDatabaseBuilder
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atStartOfDayIn
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * 명세 15장 기능 간 연동 시나리오. 앱과 같은 Koin 모듈로 실제(인메모리) DB 위에서 돌린다.
 * 시계만 고정해서 날짜를 옮긴다(오늘 = 2026-12-17, UTC). 모든 화면이 같은 원본 거래에서 계산되는지 확인한다.
 *
 * 카드 실적 정책·적금 금리는 테스트용 값이다(실제 상품 정보 아님).
 */
class CrossFeatureScenarioTest {
    private val clock = FixedClock(day(2026, 12, 17))
    private lateinit var app: KoinApplication
    private val koin: Koin get() = app.koin

    private fun day(year: Int, month: Int, day: Int) = LocalDate(year, month, day).atStartOfDayIn(TimeZone.UTC)

    private fun moveTo(year: Int, month: Int, day: Int) {
        clock.current = day(year, month, day)
        // 앱이 다시 보일 때처럼 오늘을 새로 읽는다.
        koin.get<CurrentDate>().refresh()
    }

    @BeforeTest
    fun setUp() = runTest {
        val testPlatform = module { single<RoomDatabase.Builder<AppDatabase>> { inMemoryDatabaseBuilder() } }
        val fixedTime = module {
            single<Clock> { clock }
            factory<TimeZone> { TimeZone.UTC }
        }
        app = koinApplication {
            allowOverride(true)
            modules(appModules(testPlatform) + fixedTime)
        }
        koin.get<AccountRepository>().insert(account("salary-bank", AccountType.BANK, initialBalance = 3_000_000))
        val categories = koin.get<CategoryRepository>()
        categories.insert(category("subscription", CategoryType.EXPENSE))
        categories.insert(category("food", CategoryType.EXPENSE))
    }

    @AfterTest
    fun tearDown() {
        koin.get<AppDatabase>().close()
        app.close()
    }

    /** 생활비 신용카드: 이용기간 1일 ~ 말일, 결제일 14일, 실적 정책(테스트용) 30만 원 1개 구간, 제외 항목 없음. */
    private suspend fun registerLivingCard(): String {
        val saved = koin.get<SaveCardUseCase>()(
            CardInput(id = null, name = "생활비 신용카드", kind = CardKind.CREDIT, linkedAccountId = null, billingStartDay = 1, paymentDay = 14),
        )
        val cardId = assertIs<SaveCardResult.Saved>(saved).cardId
        val policy = CardPerformancePolicy(
            effectiveFrom = YearMonth(2026, 1),
            basis = PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
            tiers = listOf(PerformanceTier(300_000, "테스트 구간")),
            excludedTypes = emptySet(),
        )
        assertIs<SaveCardPolicyResult.Saved>(koin.get<SaveCardPolicyUseCase>()(cardId, policy))
        return cardId
    }

    private suspend fun cardStatus(cardId: String): CardStatus =
        koin.get<ObserveCardOverviewUseCase>()().first().single { it.card.id == cardId }

    private suspend fun monthly(year: Int, month: Int) =
        koin.get<ObserveMonthlyStatisticsUseCase>()(LedgerPeriod(YearMonth(year, month), 1)).first()

    private suspend fun ledgerTransactions(): List<Transaction> = koin.get<TransactionRepository>().observeAll().first()

    /** 15.1 구독 서비스 등록: 넷플릭스 13,500원, 매월 20일, 생활비 신용카드. */
    @Test
    fun subscriptionOnCreditCardFlowsIntoCalendarCardAndStatistics() = runTest {
        val cardId = registerLivingCard()

        // 1·2. 규칙과 미래 예정 거래 생성
        val saved = koin.get<SaveRecurringRuleUseCase>()(
            null,
            RecurringRuleInput(
                name = "넷플릭스",
                kind = RecurringKind.SUBSCRIPTION,
                target = RecurringTarget.Expense(PaymentMethod.CreditCard(cardId), "subscription"),
                amount = 13_500,
                isVariableAmount = false,
                frequency = RecurrenceFrequency.MONTHLY,
                interval = 1,
                startDate = LocalDate(2026, 12, 20),
                endDate = null,
                autoConfirm = false,
            ),
        )
        val ruleId = assertIs<SaveRecurringRuleResult.Saved>(saved).ruleId

        // 3. 가계부 달력: 12월 20일에 예정 지출 13,500원
        val december = koin.get<ObserveScheduledPeriodUseCase>()(LocalDate(2026, 12, 1), LocalDate(2026, 12, 31)).first()
        assertEquals(13_500L, december.dailyTotals[LocalDate(2026, 12, 20)]?.expense)
        val pending = december.entries.single { it.rule.id == ruleId }

        // 4. 정기관리: 다음 결제일
        val overview = koin.get<ObserveRecurringOverviewUseCase>()().first()
        val summary = overview.groups.flatMap { it.items }.single { it.rule.id == ruleId }
        assertEquals(LocalDate(2026, 12, 20), summary.next?.date)

        // 5. 예정 실적·예상 청구에만 반영(확정 전)
        val before = cardStatus(cardId)
        assertEquals(13_500L, before.performance.current.scheduledEligibleAmount)
        assertEquals(0L, before.performance.current.eligibleAmount)
        assertEquals(0L, before.unpaidAmount)
        assertEquals(13_500L, assertNotNull(before.nextStatement).scheduledAmount)
        assertEquals(0L, monthly(2026, 12).actual.expense)
        assertEquals(13_500L, monthly(2026, 12).planned.expense)

        // 6. 결제일에 확정 → 실제 거래 생성
        moveTo(2026, 12, 20)
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(koin.get<ConfirmScheduledUseCase>()(pending.schedule.id))
        val expense = assertIs<Transaction.Expense>(koin.get<TransactionRepository>().findById(confirmed.transactionId))
        assertEquals(PaymentMethod.CreditCard(cardId), expense.payment)

        // 7. 월간 지출 통계(구독으로 분류)
        val stats = monthly(2026, 12)
        assertEquals(13_500L, stats.actual.expense)
        assertEquals(13_500L, stats.origins.subscription)
        assertEquals(0L, stats.planned.expense)

        // 8·9·10. 카드 실적, 미상환 부채, 예상 청구
        val after = cardStatus(cardId)
        assertEquals(13_500L, after.performance.current.eligibleAmount)
        assertEquals(0L, after.performance.current.scheduledEligibleAmount)
        assertEquals(13_500L, after.unpaidAmount)
        val statement = assertNotNull(after.nextStatement)
        assertEquals(13_500L, statement.confirmedAmount)
        assertEquals(LocalDate(2027, 1, 14), statement.period.paymentDate)

        // 같은 거래를 기능별로 따로 저장하지 않는다
        assertEquals(listOf(confirmed.transactionId), ledgerTransactions().map { it.id })
    }

    /** 15.2 적금 등록: 정기적금 월 500,000원, 매월 5일, 출금 계좌 월급 통장. */
    @Test
    fun installmentSavingsDepositMovesMoneyWithoutChangingTotalAssets() = runTest {
        // 1·2. 적금 계좌·상품·정기 이체 규칙 생성
        val registered = koin.get<RegisterSavingsUseCase>()(
            SavingsInput(
                name = "정기적금",
                institution = "테스트 은행",
                terms = SavingsTerms(
                    type = SavingsType.INSTALLMENT_SAVINGS,
                    initialAmount = 0,
                    monthlyAmount = 500_000,
                    paymentDay = 5,
                    startDate = LocalDate(2026, 12, 17),
                    maturityDate = LocalDate(2027, 12, 17),
                    annualRateBp = 300,
                    interestMethod = InterestMethod.SIMPLE,
                    taxType = TaxType.GENERAL,
                ),
                openingBalance = 0,
                withdrawalAccountId = "salary-bank",
                maturityAccountId = "salary-bank",
            ),
        )
        val savingsAccountId = assertIs<RegisterSavingsResult.Saved>(registered).accountId
        val assetsBefore = koin.get<ObserveAssetSummaryUseCase>()().first().totalAssets

        // 3·4. 1월 5일에 저축 예정
        val january = koin.get<ObserveScheduledPeriodUseCase>()(LocalDate(2027, 1, 1), LocalDate(2027, 1, 31)).first()
        assertEquals(500_000L, january.dailyTotals[LocalDate(2027, 1, 5)]?.saving)
        assertEquals(500_000L, monthly(2027, 1).planned.saving)
        val pending = january.entries.single { it.schedule.date == LocalDate(2027, 1, 5) }

        // 5. 납입일에 확정 → 계좌 간 이체
        moveTo(2027, 1, 5)
        val confirmed = assertIs<ConfirmScheduledResult.Confirmed>(koin.get<ConfirmScheduledUseCase>()(pending.schedule.id))
        val transfer = assertIs<Transaction.Transfer>(koin.get<TransactionRepository>().findById(confirmed.transactionId))
        assertEquals("salary-bank", transfer.fromAccountId)
        assertEquals(savingsAccountId, transfer.toAccountId)

        // 6·7. 적금 잔액 증가, 출금 계좌 감소
        assertEquals(500_000L, koin.get<ObserveAccountDetailUseCase>()(savingsAccountId).first()?.balance)
        assertEquals(2_500_000L, koin.get<ObserveAccountDetailUseCase>()("salary-bank").first()?.balance)

        // 8. 월간 저축 통계(지출 아님)
        val stats = monthly(2027, 1)
        assertEquals(500_000L, stats.actual.saving)
        assertEquals(0L, stats.actual.expense)

        // 9. 전체 금융자산 유지
        assertEquals(assetsBefore, koin.get<ObserveAssetSummaryUseCase>()().first().totalAssets)
        assertEquals(1, ledgerTransactions().size)
    }

    /** 15.3 신용카드 거래 등록: 저녁 식사 45,000원, 생활비 신용카드. */
    @Test
    fun creditCardExpenseUpdatesDebtPerformanceStatisticsAndSearch() = runTest {
        val cardId = registerLivingCard()
        val assetsBefore = koin.get<ObserveAssetSummaryUseCase>()().first().totalAssets

        // 1. 지출 거래 생성
        val now = clock.now()
        val dinner = Transaction.Expense(
            id = "dinner",
            amount = 45_000,
            date = LocalDate(2026, 12, 17),
            payment = PaymentMethod.CreditCard(cardId),
            categoryId = "food",
            description = "저녁 식사",
            createdAt = now,
            updatedAt = now,
        )
        assertEquals(SaveTransactionResult.Saved, koin.get<SaveTransactionUseCase>()(dinner))

        // 2. 카드 부채(자산 요약) — 계좌 자산은 그대로
        val summary = koin.get<ObserveAssetSummaryUseCase>()().first()
        assertEquals(45_000L, summary.cardDebts[cardId])
        assertEquals(assetsBefore, summary.totalAssets)

        // 3. 가계부·월간 지출 통계(카드별 결제수단)
        val stats = monthly(2026, 12)
        assertEquals(45_000L, stats.actual.expense)
        assertEquals(45_000L, stats.origins.irregular)
        assertEquals(45_000L, stats.expenseByPayment.single().amount)

        // 4·5. 실적 규칙 검사 → 인정 실적, 6. 예상 청구
        val status = cardStatus(cardId)
        assertEquals(45_000L, status.performance.current.eligibleAmount)
        assertEquals(255_000L, status.performance.current.remainingAmount)
        assertEquals(45_000L, status.unpaidAmount)
        assertEquals(45_000L, assertNotNull(status.nextStatement).confirmedAmount)

        // 검색도 같은 원본 거래를 찾는다
        val found = assertIs<SearchResult.Found>(koin.get<SearchTransactionsUseCase>()(TransactionFilter(query = "저녁")).first())
        assertEquals(listOf("dinner"), found.transactions.map { it.id })
        assertEquals(listOf("dinner"), ledgerTransactions().map { it.id })
    }

    /** 카드 대금 상환 등록·수정·삭제: 계좌 잔액과 카드 부채만 바뀌고 지출·실적은 그대로다(ADR-0019). */
    @Test
    fun cardPaymentMovesBalanceAndDebtWithoutTouchingSpending() = runTest {
        val cardId = registerLivingCard()
        val now = clock.now()
        val spend = Transaction.Expense(
            "nov", 200_000, LocalDate(2026, 11, 20), PaymentMethod.CreditCard(cardId), "food", createdAt = now, updatedAt = now,
        )
        assertEquals(SaveTransactionResult.Saved, koin.get<SaveTransactionUseCase>()(spend))
        val submit = koin.get<SubmitTransactionUseCase>()
        suspend fun check(balance: Long, debt: Long) {
            val summary = koin.get<ObserveAssetSummaryUseCase>()().first()
            assertEquals(balance, summary.accountBalances["salary-bank"])
            assertEquals(debt, summary.totalLiabilities)
            assertEquals(debt, cardStatus(cardId).unpaidAmount)
            assertEquals(2_800_000L, balance - debt) // 순자산은 상환과 무관
            assertEquals(200_000L, monthly(2026, 11).actual.expense)
            assertEquals(0L, monthly(2026, 12).actual.expense)
            assertEquals(200_000L, cardStatus(cardId).performance.previous.eligibleAmount)
        }
        check(balance = 3_000_000, debt = 200_000)

        val suggestion = assertNotNull(koin.get<CardPaymentSuggestions>().suggest(cardId))
        assertEquals(200_000L, suggestion.amount)
        assertEquals(LocalDate(2026, 12, 14), suggestion.date)

        fun form(amount: Long) = TransactionForm.CardPayment(amount, suggestion.date, "salary-bank", cardId)
        val paymentId = assertIs<SubmitTransactionResult.Saved>(submit(null, form(200_000))).transactionId
        check(balance = 2_800_000, debt = 0)

        submit(paymentId, form(150_000))
        check(balance = 2_850_000, debt = 50_000)
        assertEquals(50_000L, koin.get<CardPaymentSuggestions>().suggest(cardId)?.amount)

        koin.get<DeleteTransactionUseCase>()(paymentId)
        check(balance = 3_000_000, debt = 200_000)
    }
}
