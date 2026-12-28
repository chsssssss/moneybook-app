package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountOverview
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.service.AssetAccountingEngine
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 오늘 기준 계좌별 잔액과 합계. 계좌·거래가 바뀔 때마다 원본에서 다시 계산한다. */
class ObserveAccountOverviewUseCase(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(): Flow<AccountOverview> =
        combine(accountRepository.observeAccounts(), transactionRepository.observeAll()) { accounts, transactions ->
            AccountOverview.of(
                accounts = accounts,
                summary = AssetAccountingEngine.summarize(accounts, transactions, clock.todayIn(timeZone)),
                adjustedAccountIds = transactions.filterIsInstance<Transaction.BalanceAdjustment>().mapTo(mutableSetOf()) { it.accountId },
            )
        }
}
