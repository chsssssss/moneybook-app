package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.RecentSelections
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 오늘 날짜(주입받은 Clock·TimeZone 기준). */
class GetTodayUseCase(private val clock: Clock, private val timeZone: TimeZone) {
    operator fun invoke(): LocalDate = clock.todayIn(timeZone)
}

class GetTransactionUseCase(private val transactions: TransactionRepository) {
    suspend operator fun invoke(id: String): Transaction? = transactions.findById(id)
}

/** [originalId] 지출에서 아직 환불할 수 있는 금액 = 원거래 금액 − 다른 환불 합계([excludeRefundId] 제외). */
class GetRefundableAmountUseCase(private val transactions: TransactionRepository) {
    suspend operator fun invoke(originalId: String, excludeRefundId: String = ""): Long? {
        val original = transactions.findById(originalId) as? Transaction.Expense ?: return null
        return (original.amount - transactions.refundTotal(originalId, excludeRefundId)).coerceAtLeast(0)
    }
}

/**
 * 거래 입력·목록 화면에 필요한 계좌·카테고리(비활성 포함, 정렬 순서)와 최근 사용 항목.
 * 비활성 항목을 새 거래에 보여 줄지는 화면이 정한다(기존 거래에 연결된 항목은 남겨야 한다).
 */
data class LedgerReferenceData(
    val accounts: List<Account>,
    val categories: List<Category>,
    val recent: RecentSelections,
)

class ObserveLedgerReferenceDataUseCase(
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val transactions: TransactionRepository,
) {
    operator fun invoke(): Flow<LedgerReferenceData> =
        combine(accounts.observeAccounts(), categories.observeCategories(), transactions.observeAll()) { a, c, t ->
            LedgerReferenceData(
                accounts = a.sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.createdAt }),
                categories = c.sortedWith(compareBy<Category> { it.type }.thenBy { it.sortOrder }.thenBy { it.createdAt }),
                recent = RecentSelections.from(t),
            )
        }
}

/** 모든 확정 거래. 날짜 내림차순, 같은 날은 입력 시각 내림차순. 달력·기간 조회는 Phase 3 달력 PR에서 바꾼다. */
class ObserveTransactionsUseCase(private val transactions: TransactionRepository) {
    operator fun invoke(): Flow<List<Transaction>> =
        transactions.observeAll().map { list ->
            list.sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
        }
}
