package io.github.chsssssss.moneybook.feature.card.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.model.CardAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePolicyError
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * 카드 등록·수정 입력(명세 8.1). [id]가 null이면 새 카드.
 * 이용기간 시작일과 결제일은 신용카드에서 둘 다 넣거나 둘 다 비운다.
 *
 * 상품 검색 등록(PLAN 6.4): [catalogProductId]는 고른 카드 상품, [initialPolicy]는 상품의 실적 조건으로 만든 첫 정책 버전.
 * 둘 다 새 카드에만 쓰고 수정 때는 무시한다(등록 후 사용자 설정을 덮어쓰지 않는다).
 *
 * [autoPayment]는 결제일 자동 상환 기록(ACCOUNTING_RULES 5.6). 이용기간·결제일·출금 계좌가 모두 있을 때만 동작한다.
 */
data class CardInput(
    val id: String?,
    val name: String,
    val kind: CardKind,
    val linkedAccountId: String?,
    val billingStartDay: Int? = null,
    val paymentDay: Int? = null,
    val catalogProductId: String? = null,
    val initialPolicy: CardPerformancePolicy? = null,
    val autoPayment: Boolean = true,
)

sealed interface CardInputError {
    data object NameBlank : CardInputError
    data object NameTooLong : CardInputError

    /** 체크카드는 지출을 연결 계좌에서 빼므로 연결 계좌가 필요하다. */
    data object LinkedAccountRequired : CardInputError
    data class AccountNotFound(val accountId: String) : CardInputError
    data class AccountInactive(val accountId: String) : CardInputError

    /** 이용기간 시작일·결제일 중 하나만 넣었다. */
    data object BillingIncomplete : CardInputError
    data object BillingDayOutOfRange : CardInputError

    /** 체크카드에는 청구가 없다. */
    data object BillingNotForCheckCard : CardInputError

    /** 이미 등록한 카드의 종류는 바꿀 수 없다(과거 거래의 자산 효과가 달라진다). */
    data object KindChangeNotAllowed : CardInputError
}

sealed interface SaveCardResult {
    data class Saved(val cardId: String) : SaveCardResult
    data class Invalid(val errors: List<CardInputError>) : SaveCardResult
    data object NotFound : SaveCardResult
}

/**
 * 카드를 검증하고 저장한다.
 *
 * - 새 카드: 새 ID, 활성, 정렬 순서는 기존 최댓값 + 1. 상품 검색 등록이면 상품 ID와 첫 실적 정책을 같은 트랜잭션에 저장한다
 *   (규칙에 맞지 않는 정책은 저장하지 않는다).
 * - 수정: 이름·연결 계좌·이용기간·자동 상환 여부만 바꾼다. 종류·활성 여부·정렬 순서·createdAt은 유지한다.
 *   지금 연결된 계좌는 비활성이어도 그대로 둘 수 있다. 연결 계좌를 바꿔도 과거 체크카드 거래는 저장된 계좌를 쓴다.
 */
class SaveCardUseCase(
    private val cards: CardRepository,
    private val accounts: AccountRepository,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(input: CardInput): SaveCardResult = runner.inTransaction {
        val previous = input.id?.let { cards.findById(it) ?: return@inTransaction SaveCardResult.NotFound }
        val errors = validate(input, previous)
        if (errors.isNotEmpty()) return@inTransaction SaveCardResult.Invalid(errors)

        val now = clock.now()
        val today = clock.todayIn(timeZone)
        val cycle = input.billingStartDay?.let { start -> BillingCycle(start, requireNotNull(input.paymentDay)) }
        val name = input.name.trim()
        if (previous == null) {
            val card = UserCard(
                id = ids.newId(),
                name = name,
                kind = input.kind,
                linkedAccountId = input.linkedAccountId,
                billingCycle = cycle,
                catalogCardId = input.catalogProductId,
                isActive = true,
                sortOrder = cards.nextSortOrder(),
                createdAt = now,
                updatedAt = now,
                autoPayment = input.autoPayment,
            ).withAutoPaymentStart(previous = null, today)
            cards.insert(card)
            input.initialPolicy?.takeIf { it.validate() == null }?.let { cards.savePolicy(card.id, it) }
            SaveCardResult.Saved(card.id)
        } else {
            cards.update(
                previous.copy(
                    name = name,
                    linkedAccountId = input.linkedAccountId,
                    billingCycle = cycle,
                    updatedAt = now,
                    autoPayment = input.autoPayment,
                ).withAutoPaymentStart(previous, today),
            )
            SaveCardResult.Saved(previous.id)
        }
    }

    private suspend fun validate(input: CardInput, previous: UserCard?): List<CardInputError> = buildList {
        val name = input.name.trim()
        if (name.isEmpty()) add(CardInputError.NameBlank)
        if (name.length > MAX_NAME_LENGTH) add(CardInputError.NameTooLong)
        if (previous != null && previous.kind != input.kind) add(CardInputError.KindChangeNotAllowed)

        val accountId = input.linkedAccountId
        if (accountId == null) {
            if (input.kind == CardKind.CHECK) add(CardInputError.LinkedAccountRequired)
        } else {
            val account = accounts.findById(accountId)
            when {
                account == null -> add(CardInputError.AccountNotFound(accountId))
                !account.isActive && accountId != previous?.linkedAccountId -> add(CardInputError.AccountInactive(accountId))
            }
        }

        val start = input.billingStartDay
        val payment = input.paymentDay
        when {
            start == null && payment == null -> Unit
            input.kind == CardKind.CHECK -> add(CardInputError.BillingNotForCheckCard)
            start == null || payment == null -> add(CardInputError.BillingIncomplete)
            start !in BillingCycle.MIN_DAY..BillingCycle.MAX_START_DAY ||
                payment !in BillingCycle.MIN_DAY..BillingCycle.MAX_PAYMENT_DAY -> add(CardInputError.BillingDayOutOfRange)
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 30
    }
}

class GetCardUseCase(private val cards: CardRepository) {
    suspend operator fun invoke(id: String): UserCard? = cards.findById(id)
}

/** 카드의 실적 정책 버전(적용 시작 달 오름차순). 없으면 빈 목록. */
class GetCardPoliciesUseCase(private val cards: CardRepository) {
    suspend operator fun invoke(cardId: String): List<CardPerformancePolicy> =
        cards.observePerformanceSettings().first()[cardId]?.policies.orEmpty()
}

/** 카드 등록 화면의 계좌 목록(비활성 포함, 정렬 순서). 비활성 계좌를 보여 줄지는 화면이 정한다. */
class ObserveCardAccountsUseCase(private val accounts: AccountRepository) {
    operator fun invoke(): Flow<List<Account>> =
        accounts.observeAccounts().map { list -> list.sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.createdAt }) }
}

/** 카드를 비활성화하거나 다시 활성화한다. 카드는 삭제하지 않는다. 카드가 없으면 false. */
class SetCardActiveUseCase(
    private val cards: CardRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(cardId: String, active: Boolean): Boolean {
        val card = cards.findById(cardId) ?: return false
        if (card.isActive != active) {
            // 다시 사용하면 자동 상환은 오늘부터 시작한다. 쓰지 않던 동안의 결제일은 채우지 않는다.
            cards.update(
                card.copy(isActive = active, updatedAt = clock.now()).withAutoPaymentStart(card, clock.todayIn(timeZone)),
            )
        }
        return true
    }
}

sealed interface SaveCardPolicyResult {
    data object Saved : SaveCardPolicyResult
    data class Invalid(val error: PerformancePolicyError) : SaveCardPolicyResult
    data object CardNotFound : SaveCardPolicyResult
}

/**
 * 사용자가 입력한 실적 정책 버전을 저장한다(ACCOUNTING_RULES 5.4). 같은 적용 시작 달의 버전이 있으면 바꾼다.
 * 정책과 구간은 한 DB 트랜잭션으로 바꾼다.
 */
class SaveCardPolicyUseCase(
    private val cards: CardRepository,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(cardId: String, policy: CardPerformancePolicy): SaveCardPolicyResult {
        policy.validate()?.let { return SaveCardPolicyResult.Invalid(it) }
        return runner.inTransaction {
            if (cards.findById(cardId) == null) return@inTransaction SaveCardPolicyResult.CardNotFound
            cards.savePolicy(cardId, policy)
            SaveCardPolicyResult.Saved
        }
    }
}

sealed interface AddAdjustmentResult {
    data class Saved(val adjustmentId: String) : AddAdjustmentResult
    data object AmountZero : AddAdjustmentResult
    data object CardNotFound : AddAdjustmentResult
}

/** 월별 수동 실적 보정을 추가한다(명세 9.8). [amount]는 부호가 있고 0은 받지 않는다. */
class AddPerformanceAdjustmentUseCase(
    private val cards: CardRepository,
    private val ids: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(cardId: String, month: YearMonth, amount: Long, memo: String): AddAdjustmentResult {
        if (amount == 0L) return AddAdjustmentResult.AmountZero
        if (cards.findById(cardId) == null) return AddAdjustmentResult.CardNotFound
        val now = clock.now()
        val adjustment = CardAdjustment(ids.newId(), cardId, month, amount, memo.trim(), now, now)
        cards.insertAdjustment(adjustment)
        return AddAdjustmentResult.Saved(adjustment.id)
    }
}

/** 수동 실적 보정을 지운다. 보정은 사용자가 입력한 설정값이라 삭제할 수 있다. */
class DeletePerformanceAdjustmentUseCase(private val cards: CardRepository) {
    suspend operator fun invoke(adjustmentId: String) = cards.deleteAdjustment(adjustmentId)
}
