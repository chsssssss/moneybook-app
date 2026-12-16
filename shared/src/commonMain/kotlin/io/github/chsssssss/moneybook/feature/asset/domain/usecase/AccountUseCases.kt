package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import kotlin.time.Clock

class GetAccountUseCase(private val accounts: AccountRepository) {
    suspend operator fun invoke(id: String): Account? = accounts.findById(id)
}

/**
 * 계좌를 비활성화하거나 다시 활성화한다. 계좌는 삭제하지 않는다.
 * 비활성 계좌의 과거 거래와 잔액은 그대로 남는다(ACCOUNTING_RULES 1장 5).
 *
 * @return 바꿀 계좌가 없으면 false
 */
class SetAccountActiveUseCase(
    private val accounts: AccountRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: String, active: Boolean): Boolean {
        val existing = accounts.findById(id) ?: return false
        if (existing.isActive != active) accounts.update(existing.copy(isActive = active, updatedAt = clock.now()))
        return true
    }
}
