package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.AssetEffect
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.model.assetEffectsOf
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.asset.domain.service.AssetAccountingEngine
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import kotlin.math.absoluteValue
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 계좌 내역 한 줄. [delta]는 이 거래가 이 계좌 잔액에 준 변화(음수면 감소). */
data class AccountEntry(val transaction: Transaction, val delta: Long)

/**
 * 계좌 상세.
 *
 * @property balance 오늘 기준 잔액(오늘 이후 날짜의 거래는 반영하지 않음).
 * @property entries 이 계좌에 효과가 있는 거래. 날짜 내림차순, 같은 날은 입력 시각 내림차순. 미래 날짜 포함.
 */
data class AccountDetail(
    val account: Account,
    val balance: Long,
    val asOf: LocalDate,
    val entries: List<AccountEntry>,
)

/** 계좌 하나의 잔액과 내역. 계좌가 없으면 null을 낸다. */
class ObserveAccountDetailUseCase(
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    operator fun invoke(accountId: String): Flow<AccountDetail?> =
        combine(accounts.observeAccounts(), transactions.observeAll()) { accountList, all ->
            val account = accountList.firstOrNull { it.id == accountId } ?: return@combine null
            val today = clock.todayIn(timeZone)
            val entries = all.mapNotNull { transaction ->
                val effects = assetEffectsOf(transaction)
                    .filterIsInstance<AssetEffect.AccountDelta>()
                    .filter { it.accountId == accountId }
                if (effects.isEmpty()) null else AccountEntry(transaction, effects.sumOf { it.delta })
            }.sortedWith(compareByDescending<AccountEntry> { it.transaction.date }.thenByDescending { it.transaction.createdAt })
            AccountDetail(
                account = account,
                balance = AssetAccountingEngine.accountBalance(account, all, today),
                asOf = today,
                entries = entries,
            )
        }
}

sealed interface AdjustBalanceResult {
    /** 보정 거래를 만들었다. [delta] = 실제 잔액 − 계산 잔액. */
    data class Adjusted(val transactionId: String, val delta: Long) : AdjustBalanceResult

    /** 계산 잔액과 같아서 만들지 않았다. */
    data object NoChange : AdjustBalanceResult
    data object AccountNotFound : AdjustBalanceResult
    data class Invalid(val errors: List<TransactionValidationError>) : AdjustBalanceResult
}

/**
 * 잔액 보정(C7): 사용자가 [date] 기준 실제 잔액을 입력하면 차액만큼 BALANCE_ADJUSTMENT 거래를 만든다.
 *
 * - 차액 = 실제 잔액 − [date]까지의 계산 잔액(`AssetAccountingEngine.adjustmentDelta`).
 * - 차액이 양수면 INCREASE, 음수면 DECREASE, 금액은 절댓값. 0이면 거래를 만들지 않는다.
 * - 보정은 통계(수입·지출)에 들어가지 않는다(ACCOUNTING_RULES 6장).
 */
class AdjustBalanceUseCase(
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
    private val save: SaveTransactionUseCase,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(accountId: String, actualBalance: Long, date: LocalDate, memo: String = ""): AdjustBalanceResult {
        val account = accounts.findById(accountId) ?: return AdjustBalanceResult.AccountNotFound
        val computed = AssetAccountingEngine.accountBalance(account, transactions.observeAll().first(), date)
        val delta = AssetAccountingEngine.adjustmentDelta(actualBalance, computed)
        if (delta == 0L) return AdjustBalanceResult.NoChange
        val now = clock.now()
        val adjustment = Transaction.BalanceAdjustment(
            id = idGenerator.newId(),
            amount = delta.absoluteValue,
            date = date,
            accountId = accountId,
            direction = if (delta > 0) AdjustmentDirection.INCREASE else AdjustmentDirection.DECREASE,
            memo = memo.trim(),
            createdAt = now,
            updatedAt = now,
        )
        return when (val result = save(adjustment)) {
            SaveTransactionResult.Saved -> AdjustBalanceResult.Adjusted(adjustment.id, delta)
            is SaveTransactionResult.Invalid -> AdjustBalanceResult.Invalid(result.errors)
        }
    }
}
