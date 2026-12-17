package io.github.chsssssss.moneybook.feature.savings.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.service.AssetAccountingEngine
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestEstimate
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProgress
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsRepository
import io.github.chsssssss.moneybook.feature.savings.domain.service.SavingsEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * 예적금 한 건의 화면용 요약.
 *
 * - [balance]: 계좌의 오늘 잔액(확정 거래 기준). 실제 납입 원금이다.
 * - [progress]: 계획 기준 회차·원금·다음 입금일.
 * - [estimate]: 계획대로 넣었을 때 만기 예상 이자(참고용). 계산할 수 없으면 null.
 */
data class SavingsSummary(
    val product: SavingsProduct,
    val accountName: String,
    val balance: Long,
    val progress: SavingsProgress,
    val estimate: InterestEstimate?,
)

/** 모든 예적금 요약(만기일 순). 상품·계좌·거래가 바뀔 때마다 원본에서 다시 계산한다. */
class ObserveSavingsSummariesUseCase(
    private val savings: SavingsRepository,
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(): Flow<List<SavingsSummary>> =
        combine(savings.observeAll(), accounts.observeAccounts(), transactions.observeAll()) { products, accountList, txs ->
            val today = clock.todayIn(timeZone)
            val balances = AssetAccountingEngine.summarize(accountList, txs, today).accountBalances
            val byId = accountList.associateBy { it.id }
            products.map { product ->
                val account = byId[product.accountId]
                SavingsSummary(
                    product = product,
                    accountName = account?.name.orEmpty(),
                    balance = balances[product.accountId] ?: account?.initialBalance ?: 0L,
                    progress = SavingsEngine.progress(product.terms, today),
                    estimate = SavingsEngine.estimateAtMaturity(product.terms),
                )
            }
        }
}

/** 예적금 한 건의 요약. 없으면 null. */
class ObserveSavingsSummaryUseCase(private val summaries: ObserveSavingsSummariesUseCase) {
    operator fun invoke(productId: String): Flow<SavingsSummary?> =
        summaries().map { list -> list.firstOrNull { it.product.id == productId } }
}

/** 등록 화면의 미리보기: 조건이 올바르면 만기 예상 이자(참고용), 아니면 null. */
class EstimateSavingsUseCase {
    operator fun invoke(terms: SavingsTerms): InterestEstimate? =
        if (SavingsEngine.validate(terms) == null) SavingsEngine.estimateAtMaturity(terms) else null
}

/** 출금·입금 계좌로 고를 수 있는 계좌: 활성이고 저축성이 아닌 계좌(정렬 순서대로). */
class ObserveSavingsAccountOptionsUseCase(private val accounts: AccountRepository) {
    operator fun invoke(): Flow<List<Account>> = accounts.observeAccounts().map { list ->
        list.filter { it.isActive && !it.type.isSavings }.sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.createdAt })
    }
}
