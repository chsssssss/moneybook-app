package io.github.chsssssss.moneybook.feature.savings.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationContext
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.model.TransactionValidationResult
import io.github.chsssssss.moneybook.core.model.TransactionValidator
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTermsError
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsPaymentPlan
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsPaymentRules
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsRepository
import io.github.chsssssss.moneybook.feature.savings.domain.service.SavingsEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * 예적금 등록 입력(명세 5.4).
 *
 * - [openingBalance]: 등록 전에 이미 넣은 원금("현재 납입 원금"). 거래가 아니라 계좌의 초기 잔액이 된다.
 * - [recordInitialTransfer]: 가입 금액을 출금 계좌에서 옮긴 이체 거래로 남길지. 가입일이 오늘 이전이어야 한다.
 *   이 이체는 [openingBalance]와 별도다(같은 돈을 두 번 넣지 않도록 화면에서 안내한다).
 */
data class SavingsInput(
    val name: String,
    val institution: String,
    val terms: SavingsTerms,
    val openingBalance: Long,
    val withdrawalAccountId: String?,
    val maturityAccountId: String?,
    val recordInitialTransfer: Boolean = false,
)

sealed interface SavingsInputError {
    data object NameBlank : SavingsInputError
    data object NameTooLong : SavingsInputError
    data object InstitutionTooLong : SavingsInputError
    data class Terms(val error: SavingsTermsError) : SavingsInputError
    data object OpeningBalanceNegative : SavingsInputError

    /** 월 납입이나 가입 금액 이체가 있으면 출금 계좌가 필요하다. */
    data object WithdrawalAccountRequired : SavingsInputError
    data class AccountNotFound(val accountId: String) : SavingsInputError
    data class AccountInactive(val accountId: String) : SavingsInputError
    data object InitialTransferInFuture : SavingsInputError
    data object InitialTransferWithoutAmount : SavingsInputError
}

sealed interface RegisterSavingsResult {
    data class Saved(val productId: String, val accountId: String) : RegisterSavingsResult
    data class Invalid(val errors: List<SavingsInputError>) : RegisterSavingsResult
}

class ObserveSavingsProductsUseCase(private val savings: SavingsRepository) {
    operator fun invoke(): Flow<List<SavingsProduct>> = savings.observeAll()
}

class GetSavingsProductUseCase(private val savings: SavingsRepository) {
    suspend operator fun invoke(id: String): SavingsProduct? = savings.findById(id)
}

/**
 * 예적금 등록(명세 15.2). 하나의 DB 트랜잭션에서:
 * 1. 저축성 계좌 생성(유형은 상품 유형, 초기 잔액 = [SavingsInput.openingBalance])
 * 2. 원하면 가입 금액 이체 거래(가입일, 출금 계좌 → 새 계좌)
 * 3. 월 납입이 있고 출금 계좌가 있으면 반복 이체 규칙 + 예정 거래. 오늘 이후(당일 포함) 첫 납입부터 만기 전날까지.
 *    오늘 이전 납입은 [SavingsInput.openingBalance]에 들어 있다고 본다.
 * 4. 예적금 상세 행 저장
 */
class RegisterSavingsUseCase(
    private val savings: SavingsRepository,
    private val accounts: AccountRepository,
    private val transactions: TransactionRepository,
    private val paymentRules: SavingsPaymentRules,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(input: SavingsInput): RegisterSavingsResult = runner.inTransaction {
        val today = clock.todayIn(timeZone)
        val errors = validate(input, today)
        if (errors.isNotEmpty()) return@inTransaction RegisterSavingsResult.Invalid(errors)

        val now = clock.now()
        val name = input.name.trim()
        val terms = input.terms
        val account = Account(
            id = ids.newId(),
            name = name,
            type = terms.type.accountType,
            initialBalance = input.openingBalance,
            isActive = true,
            sortOrder = (accounts.getAccounts().maxOfOrNull { it.sortOrder } ?: -1) + 1,
            createdAt = now,
            updatedAt = now,
        )
        accounts.insert(account)

        val withdrawal = input.withdrawalAccountId
        if (input.recordInitialTransfer && withdrawal != null) {
            transactions.insert(
                Transaction.Transfer(
                    id = ids.newId(), amount = terms.initialAmount, date = terms.startDate,
                    fromAccountId = withdrawal, toAccountId = account.id, description = name,
                    createdAt = now, updatedAt = now,
                ),
            )
        }

        val firstPayment = SavingsEngine.plannedDeposits(terms)
            .firstOrNull { it.date > terms.startDate && it.date >= today }
        val ruleId = if (terms.monthlyAmount > 0 && withdrawal != null && firstPayment != null) {
            paymentRules.create(
                SavingsPaymentPlan(
                    name = name,
                    fromAccountId = withdrawal,
                    toAccountId = account.id,
                    amount = terms.monthlyAmount,
                    firstDate = firstPayment.date,
                    lastDate = terms.maturityDate.minus(DatePeriod(days = 1)),
                ),
            )
        } else {
            null
        }

        val product = SavingsProduct(
            id = ids.newId(),
            accountId = account.id,
            institution = input.institution.trim(),
            terms = terms,
            withdrawalAccountId = withdrawal,
            maturityAccountId = input.maturityAccountId,
            recurringRuleId = ruleId,
            status = SavingsStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
        )
        savings.insert(product)
        RegisterSavingsResult.Saved(product.id, account.id)
    }

    private suspend fun validate(input: SavingsInput, today: LocalDate): List<SavingsInputError> = buildList {
        val name = input.name.trim()
        if (name.isEmpty()) add(SavingsInputError.NameBlank)
        if (name.length > MAX_NAME_LENGTH) add(SavingsInputError.NameTooLong)
        if (input.institution.trim().length > MAX_NAME_LENGTH) add(SavingsInputError.InstitutionTooLong)
        SavingsEngine.validate(input.terms)?.let { add(SavingsInputError.Terms(it)) }
        if (input.openingBalance < 0) add(SavingsInputError.OpeningBalanceNegative)
        if (input.recordInitialTransfer) {
            if (input.terms.initialAmount <= 0) add(SavingsInputError.InitialTransferWithoutAmount)
            if (input.terms.startDate > today) add(SavingsInputError.InitialTransferInFuture)
        }
        val needsWithdrawal = input.terms.monthlyAmount > 0 || input.recordInitialTransfer
        if (needsWithdrawal && input.withdrawalAccountId == null) add(SavingsInputError.WithdrawalAccountRequired)
        listOfNotNull(input.withdrawalAccountId, input.maturityAccountId).distinct().forEach { id ->
            val account = accounts.findById(id)
            when {
                account == null -> add(SavingsInputError.AccountNotFound(id))
                !account.isActive -> add(SavingsInputError.AccountInactive(id))
            }
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 30
    }
}

/** 만기 수령 또는 중도 해지. */
enum class SavingsCloseKind { MATURITY, EARLY_TERMINATION }

/**
 * 만기·해지 입력. 금액은 금융기관에서 실제로 받은 금액이다(예상 이자와 다를 수 있음).
 *
 * - [principal]: 예적금 계좌에서 [toAccountId]로 옮기는 원금(이체).
 * - [interest]: 실제 받은 이자(세후). 0이면 수입 거래를 만들지 않는다.
 * - [interestCategoryId]: 이자 수입 카테고리(기본 "이자").
 */
data class SavingsCloseInput(
    val productId: String,
    val kind: SavingsCloseKind,
    val date: LocalDate,
    val principal: Long,
    val interest: Long,
    val toAccountId: String,
    val interestCategoryId: String,
)

sealed interface SavingsCloseError {
    data object PrincipalNotPositive : SavingsCloseError
    data object InterestNegative : SavingsCloseError

    /** 만기 수령은 만기일 이후(당일 포함)만. */
    data object BeforeMaturity : SavingsCloseError

    /** 중도 해지는 가입일 ~ 만기 전날만. */
    data object TerminationOutOfTerm : SavingsCloseError
    data class TransactionInvalid(val error: TransactionValidationError) : SavingsCloseError
}

sealed interface CloseSavingsResult {
    data class Closed(val transactionIds: List<String>) : CloseSavingsResult
    data object NotFound : CloseSavingsResult
    data class NotActive(val status: SavingsStatus) : CloseSavingsResult
    data class Invalid(val errors: List<SavingsCloseError>) : CloseSavingsResult
}

/**
 * 만기 수령·중도 해지(명세 5.4). 하나의 DB 트랜잭션에서:
 * 1. 원금 이체(예적금 계좌 → 받는 계좌) — 소비·수입 아님
 * 2. 이자 수입(받는 계좌) — 실제 받은 금액
 * 3. 월 납입 규칙 종료, 처리일 이후 대기 회차 취소(그 전 회차는 "확인 필요"로 남는다)
 * 4. 상태를 MATURED/TERMINATED로. 계좌는 비활성화하지 않는다(남은 잔액을 확인할 수 있게).
 */
class CloseSavingsUseCase(
    private val savings: SavingsRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val transactions: TransactionRepository,
    private val paymentRules: SavingsPaymentRules,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(input: SavingsCloseInput): CloseSavingsResult = runner.inTransaction {
        val product = savings.findById(input.productId) ?: return@inTransaction CloseSavingsResult.NotFound
        if (product.status != SavingsStatus.ACTIVE) return@inTransaction CloseSavingsResult.NotActive(product.status)

        val now = clock.now()
        val description = accounts.findById(product.accountId)?.name.orEmpty()
        val created = buildList {
            add(
                Transaction.Transfer(
                    id = ids.newId(), amount = input.principal, date = input.date,
                    fromAccountId = product.accountId, toAccountId = input.toAccountId, description = description,
                    createdAt = now, updatedAt = now,
                ),
            )
            if (input.interest > 0) {
                add(
                    Transaction.Income(
                        id = ids.newId(), amount = input.interest, date = input.date, accountId = input.toAccountId,
                        categoryId = input.interestCategoryId, description = description, createdAt = now, updatedAt = now,
                    ),
                )
            }
        }

        val errors = validate(input, product) + validateTransactions(created)
        if (errors.isNotEmpty()) return@inTransaction CloseSavingsResult.Invalid(errors)

        created.forEach { transactions.insert(it) }
        product.recurringRuleId?.let { paymentRules.end(it, cancelFrom = input.date) }
        val status = when (input.kind) {
            SavingsCloseKind.MATURITY -> SavingsStatus.MATURED
            SavingsCloseKind.EARLY_TERMINATION -> SavingsStatus.TERMINATED
        }
        savings.update(product.copy(status = status, updatedAt = now))
        CloseSavingsResult.Closed(created.map { it.id })
    }

    private fun validate(input: SavingsCloseInput, product: SavingsProduct): List<SavingsCloseError> = buildList {
        if (input.principal <= 0) add(SavingsCloseError.PrincipalNotPositive)
        if (input.interest < 0) add(SavingsCloseError.InterestNegative)
        val terms = product.terms
        when (input.kind) {
            SavingsCloseKind.MATURITY ->
                if (input.date < terms.maturityDate) add(SavingsCloseError.BeforeMaturity)
            SavingsCloseKind.EARLY_TERMINATION ->
                if (input.date < terms.startDate || input.date >= terms.maturityDate) {
                    add(SavingsCloseError.TerminationOutOfTerm)
                }
        }
    }

    private suspend fun validateTransactions(created: List<Transaction>): List<SavingsCloseError> {
        val context = TransactionValidationContext(
            accounts = accounts.getAccounts().associateBy { it.id },
            categories = categories.getCategories().associateBy { it.id },
        )
        return created
            .filter { it.amount > 0 }
            .flatMap { transaction ->
                when (val result = TransactionValidator.validate(transaction, context)) {
                    TransactionValidationResult.Valid -> emptyList()
                    is TransactionValidationResult.Invalid -> result.errors
                }
            }
            .distinct()
            .map { SavingsCloseError.TransactionInvalid(it) }
    }
}
