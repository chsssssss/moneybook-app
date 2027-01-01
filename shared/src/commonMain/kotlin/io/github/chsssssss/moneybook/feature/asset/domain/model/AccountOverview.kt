package io.github.chsssssss.moneybook.feature.asset.domain.model

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.feature.asset.domain.service.AssetSummary

/** 계좌와 기준일 잔액. */
data class AccountBalance(val account: Account, val balance: Long)

/** 같은 유형의 활성 계좌 묶음. */
data class AccountGroup(val type: AccountType, val accounts: List<AccountBalance>) {
    val total: Long get() = accounts.sumOf { it.balance }
}

/**
 * 자산 탭 화면용 요약.
 *
 * - [groups]: 활성 계좌를 [AccountType] 선언 순서로 묶는다. 계좌가 없는 유형은 뺀다.
 * - [inactive]: 비활성 계좌. 잔액은 [totalAssets]에 계속 포함한다(ACCOUNTING_RULES Q6).
 * - [balanceUnset]: 잔액을 한 번도 넣지 않은 첫 계좌. 자산 탭이 잔액을 넣도록 안내한다. 활성·비저축성 계좌 중
 *   초기 잔액 0원, 잔액 맞추기 기록 없음, 계산 잔액 0원 이하인 것.
 * - 각 목록 안은 `sortOrder`, 같으면 `createdAt` 순.
 */
data class AccountOverview(
    val totalAssets: Long,
    val totalLiabilities: Long,
    val netWorth: Long,
    val groups: List<AccountGroup>,
    val inactive: List<AccountBalance>,
    val balanceUnset: Account? = null,
) {
    val isEmpty: Boolean get() = groups.isEmpty() && inactive.isEmpty()

    fun balanceOf(accountId: String): Long? =
        (groups.flatMap { it.accounts } + inactive).firstOrNull { it.account.id == accountId }?.balance

    companion object {
        /**
         * [summary]는 [accounts]와 같은 원본에서 계산한 것이어야 한다. 요약에 없는 계좌의 잔액은 초기 잔액으로 본다.
         * [adjustedAccountIds]는 잔액 맞추기 기록이 있는 계좌.
         */
        fun of(accounts: List<Account>, summary: AssetSummary, adjustedAccountIds: Set<String> = emptySet()): AccountOverview {
            val ordered = accounts
                .sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.createdAt })
                .map { AccountBalance(it, summary.accountBalances[it.id] ?: it.initialBalance) }
            val (active, inactive) = ordered.partition { it.account.isActive }
            val groups = AccountType.entries.mapNotNull { type ->
                active.filter { it.account.type == type }.takeIf { it.isNotEmpty() }?.let { AccountGroup(type, it) }
            }
            return AccountOverview(
                totalAssets = summary.totalAssets,
                totalLiabilities = summary.totalLiabilities,
                netWorth = summary.netWorth,
                groups = groups,
                inactive = inactive,
                balanceUnset = active.firstOrNull { (account, balance) ->
                    !account.type.isSavings && account.initialBalance == 0L && balance <= 0 && account.id !in adjustedAccountIds
                }?.account,
            )
        }
    }
}
