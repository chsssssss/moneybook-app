package io.github.chsssssss.moneybook.integration

import androidx.room3.RoomDatabase
import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.di.appModules
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAssetSummaryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerMonthUseCase
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchResult
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.model.RestoreResult
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CreateBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.RestoreBackupUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveMonthlyStatisticsUseCase
import io.github.chsssssss.moneybook.feature.statistics.domain.usecase.ObserveYearlyStatisticsUseCase
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.inMemoryDatabaseBuilder
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * PLAN 9.2 성능 점검: 확정 거래 1만 건(2년치)에서 달력·자산·통계·검색·백업이 얼마나 걸리는지 잰다.
 * 인메모리 DB + JVM 호스트(CI)·iOS 시뮬레이터 기준이라 실기기 수치는 아니다. 결과는 표준 출력에 남기고,
 * 크게 느려진 경우만 잡도록 한 번에 [LIMIT]을 넘으면 실패시킨다.
 */
class LargeLedgerPerformanceTest {
    private lateinit var app: KoinApplication
    private val koin: Koin get() = app.koin
    private val start = LocalDate(2025, 1, 1)

    @BeforeTest
    fun setUp() {
        val testPlatform = module { single<RoomDatabase.Builder<AppDatabase>> { inMemoryDatabaseBuilder() } }
        val fixedTime = module {
            single<Clock> { FixedClock(Instant.parse("2026-12-31T00:00:00Z")) }
            factory<TimeZone> { TimeZone.UTC }
        }
        app = koinApplication {
            allowOverride(true)
            modules(appModules(testPlatform) + fixedTime)
        }
    }

    @AfterTest
    fun tearDown() {
        koin.get<AppDatabase>().close()
        app.close()
    }

    /** 2025-01-01부터 730일 동안 하루 약 13~14건: 지출(계좌·여러 카테고리), 매달 급여, 매주 이체. 합계 [COUNT]건. */
    private suspend fun seed() {
        val accounts = koin.get<AccountRepository>()
        accounts.insert(account("bank", AccountType.BANK, initialBalance = 10_000_000))
        accounts.insert(account("savings", AccountType.INSTALLMENT_SAVINGS))
        val categories = koin.get<CategoryRepository>()
        categories.insert(category("salary", CategoryType.INCOME))
        EXPENSE_CATEGORIES.forEach { categories.insert(category(it, CategoryType.EXPENSE)) }
        val created = Instant.parse("2026-01-01T00:00:00Z")
        val all = (0 until COUNT).map { i ->
            val date = start.plus(DatePeriod(days = i * 730 / COUNT))
            val id = "tx-$i"
            when {
                i % 400 == 0 -> Transaction.Income(id, 3_000_000, date, "bank", "salary", createdAt = created, updatedAt = created)
                i % 97 == 0 -> Transaction.Transfer(id, 100_000, date, "bank", "savings", createdAt = created, updatedAt = created)
                else -> Transaction.Expense(
                    id,
                    amount = 1_000L + (i % 50) * 700,
                    date = date,
                    payment = PaymentMethod.Account("bank"),
                    categoryId = EXPENSE_CATEGORIES[i % EXPENSE_CATEGORIES.size],
                    description = if (i % 10 == 0) "점심 $i" else "지출 $i",
                    createdAt = created,
                    updatedAt = created,
                )
            }
        }
        val repository = koin.get<TransactionRepository>()
        koin.get<TransactionRunner>().inTransaction { all.forEach { repository.insert(it) } }
    }

    private suspend fun <T> measure(label: String, results: MutableList<Pair<String, Duration>>, block: suspend () -> T): T {
        val mark = TimeSource.Monotonic.markNow()
        val value = block()
        results += label to mark.elapsedNow()
        return value
    }

    @Test
    fun tenThousandTransactionsStayResponsive() = runTest(timeout = 5.minutes) {
        val results = mutableListOf<Pair<String, Duration>>()
        measure("seed 10000", results) { seed() }
        assertEquals(COUNT, koin.get<TransactionRepository>().observeAll().first().size)

        val period = LedgerPeriod(YearMonth(2026, 6), 1)
        val month = measure("calendar month", results) { koin.get<ObserveLedgerMonthUseCase>()(period).first() }
        assertTrue(month.transactions.isNotEmpty())
        measure("asset summary", results) { koin.get<ObserveAssetSummaryUseCase>()().first() }
        measure("monthly statistics", results) { koin.get<ObserveMonthlyStatisticsUseCase>()(period).first() }
        measure("yearly statistics", results) { koin.get<ObserveYearlyStatisticsUseCase>()(2026, 1).first() }
        val found = measure("search '점심'", results) {
            koin.get<SearchTransactionsUseCase>()(TransactionFilter(query = "점심")).first()
        }
        // 10의 배수 1,000건 중 급여(400의 배수) 25건과 이체(970의 배수, 0 제외) 10건을 뺀 지출
        assertEquals(965, assertIs<SearchResult.Found>(found).transactions.size)
        val backup = measure("create backup", results) { koin.get<CreateBackupUseCase>()() }
        val restored = measure("restore backup", results) { koin.get<RestoreBackupUseCase>()(backup) }
        assertIs<RestoreResult.Restored>(restored)

        results.forEach { (label, duration) -> println("[perf] $label: ${duration.inWholeMilliseconds} ms") }
        results.filter { !it.first.startsWith("seed") }.forEach { (label, duration) ->
            assertTrue(duration < LIMIT, "$label took $duration")
        }
    }

    private companion object {
        const val COUNT = 10_000
        val LIMIT = 3.seconds
        val EXPENSE_CATEGORIES = listOf("food", "cafe", "transport", "shopping", "living")
    }
}
