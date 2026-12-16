package io.github.chsssssss.moneybook.feature.asset.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import kotlin.time.Clock

/**
 * 계좌 등록·수정 입력. [id]가 null이면 새 계좌.
 * [initialBalance]는 음수도 허용한다(마이너스 통장).
 */
data class AccountInput(
    val id: String?,
    val name: String,
    val type: AccountType,
    val initialBalance: Long,
)

sealed interface AccountInputError {
    data object NameBlank : AccountInputError
    data object NameTooLong : AccountInputError
}

sealed interface SaveAccountResult {
    data class Saved(val accountId: String) : SaveAccountResult
    data class Invalid(val errors: List<AccountInputError>) : SaveAccountResult
    data object NotFound : SaveAccountResult
}

object AccountInputValidator {
    const val MAX_NAME_LENGTH = 30

    /** 이름은 앞뒤 공백을 뺀 뒤 1~[MAX_NAME_LENGTH]자. */
    fun validate(input: AccountInput): List<AccountInputError> {
        val name = input.name.trim()
        return buildList {
            if (name.isEmpty()) add(AccountInputError.NameBlank)
            if (name.length > MAX_NAME_LENGTH) add(AccountInputError.NameTooLong)
        }
    }
}

/**
 * 계좌를 검증하고 저장한다.
 *
 * - 새 계좌: 새 ID, 활성, 정렬 순서는 기존 최댓값 + 1, createdAt = updatedAt = 지금.
 * - 수정: 이름·유형·초기 잔액만 바꾼다. 활성 여부·정렬 순서·createdAt은 유지하고 updatedAt만 갱신한다.
 */
class SaveAccountUseCase(
    private val accounts: AccountRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(input: AccountInput): SaveAccountResult {
        val errors = AccountInputValidator.validate(input)
        if (errors.isNotEmpty()) return SaveAccountResult.Invalid(errors)
        val now = clock.now()
        val name = input.name.trim()
        if (input.id == null) {
            val account = Account(
                id = idGenerator.newId(),
                name = name,
                type = input.type,
                initialBalance = input.initialBalance,
                isActive = true,
                sortOrder = (accounts.getAccounts().maxOfOrNull { it.sortOrder } ?: -1) + 1,
                createdAt = now,
                updatedAt = now,
            )
            accounts.insert(account)
            return SaveAccountResult.Saved(account.id)
        }
        val existing = accounts.findById(input.id) ?: return SaveAccountResult.NotFound
        accounts.update(
            existing.copy(name = name, type = input.type, initialBalance = input.initialBalance, updatedAt = now),
        )
        return SaveAccountResult.Saved(existing.id)
    }
}
