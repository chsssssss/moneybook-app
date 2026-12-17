package io.github.chsssssss.moneybook.feature.recurring.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.GetRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleError
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleInput
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RuleStatusAction
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SaveRecurringRuleUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SetRuleStatusResult
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.SetRuleStatusUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** 등록(ruleId = null)·수정 화면 인자. */
data class RecurringEditArgs(val ruleId: String?)

/** 확정 시 만드는 거래 유형. 지출은 계좌 또는 카드(체크·신용)로 결제한다. */
enum class RecurringType { EXPENSE, INCOME, TRANSFER }

enum class RecurringField { AMOUNT, ACCOUNT, TO_ACCOUNT, CATEGORY }

data class RecurringEditUiState(
    val isNew: Boolean,
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val type: RecurringType = RecurringType.EXPENSE,
    val kind: RecurringKind = RecurringKind.FIXED_EXPENSE,
    val name: String = "",
    val amountText: String = "",
    val isVariableAmount: Boolean = false,
    val accountId: String? = null,
    /** 지출을 카드로 결제하면 그 카드 ID. 이때 [accountId]는 비운다. */
    val cardId: String? = null,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val intervalText: String = "1",
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val trialEndDate: LocalDate? = null,
    val autoConfirm: Boolean = false,
    val memo: String = "",
    /** 수정 중인 규칙의 상태(새 규칙이면 null). */
    val status: RuleStatus? = null,
    val allAccounts: List<Account> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val allCards: List<PaymentCard> = emptyList(),
    /** 수정 전 일정(주기·간격·시작일). 바뀌면 저장 시 규칙이 나뉜다(C8). */
    val originalSchedule: Triple<RecurrenceFrequency, Int, LocalDate>? = null,
    val missing: Set<RecurringField> = emptySet(),
    val errors: List<RecurringRuleError> = emptyList(),
    val isSaving: Boolean = false,
    val confirmEnd: Boolean = false,
    val isDone: Boolean = false,
) {
    val isReadOnly: Boolean get() = status == RuleStatus.ENDED

    val kinds: List<RecurringKind> get() = kindsOf(type)

    /** 선택할 수 있는 계좌: 활성 계좌 + 이미 고른 비활성 계좌. */
    val accounts: List<Account>
        get() = allAccounts.filter { it.isActive || it.id == accountId || it.id == toAccountId }

    /** 선택할 수 있는 카드: 지출일 때만, 활성 카드 + 이미 고른 비활성 카드. */
    val cards: List<PaymentCard>
        get() = if (type == RecurringType.EXPENSE) allCards.filter { it.isActive || it.id == cardId } else emptyList()

    val categories: List<Category>
        get() {
            val wanted = if (type == RecurringType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
            return allCategories.filter { it.type == wanted && (it.isActive || it.id == categoryId) }
        }

    val needsCategory: Boolean get() = type != RecurringType.TRANSFER

    /** 변동 금액은 자동 확정할 수 없다(명세 6.8). */
    val canAutoConfirm: Boolean get() = !isVariableAmount

    val willSplit: Boolean
        get() {
            val original = originalSchedule ?: return false
            val interval = intervalText.toIntOrNull() ?: return false
            val start = startDate ?: return false
            return original != Triple(frequency, interval, start)
        }

    companion object {
        fun kindsOf(type: RecurringType): List<RecurringKind> = when (type) {
            RecurringType.EXPENSE -> listOf(RecurringKind.FIXED_EXPENSE, RecurringKind.SUBSCRIPTION, RecurringKind.OTHER)
            RecurringType.INCOME -> listOf(RecurringKind.INCOME, RecurringKind.OTHER)
            RecurringType.TRANSFER -> listOf(RecurringKind.TRANSFER, RecurringKind.OTHER)
        }
    }
}

sealed interface RecurringEditUiEvent {
    data class TypeSelected(val type: RecurringType) : RecurringEditUiEvent
    data class KindSelected(val kind: RecurringKind) : RecurringEditUiEvent
    data class NameChanged(val value: String) : RecurringEditUiEvent
    data class AmountChanged(val value: String) : RecurringEditUiEvent
    data class VariableAmountChanged(val value: Boolean) : RecurringEditUiEvent
    data class AccountSelected(val id: String) : RecurringEditUiEvent
    data class CardSelected(val id: String) : RecurringEditUiEvent
    data class ToAccountSelected(val id: String) : RecurringEditUiEvent
    data class CategorySelected(val id: String) : RecurringEditUiEvent
    data class FrequencySelected(val frequency: RecurrenceFrequency) : RecurringEditUiEvent
    data class IntervalChanged(val value: String) : RecurringEditUiEvent
    data class StartDateSelected(val date: LocalDate) : RecurringEditUiEvent
    data class EndDateSelected(val date: LocalDate?) : RecurringEditUiEvent
    data class TrialEndDateSelected(val date: LocalDate?) : RecurringEditUiEvent
    data class AutoConfirmChanged(val value: Boolean) : RecurringEditUiEvent
    data class MemoChanged(val value: String) : RecurringEditUiEvent
    data object Save : RecurringEditUiEvent
    data object Pause : RecurringEditUiEvent
    data object Resume : RecurringEditUiEvent
    data object End : RecurringEditUiEvent
    data object EndConfirmed : RecurringEditUiEvent
    data object EndDismissed : RecurringEditUiEvent
}

/** 정기 거래 등록·수정. 저장·상태 변경은 UseCase가 한 트랜잭션으로 처리한다. */
class RecurringEditViewModel(
    private val args: RecurringEditArgs,
    private val getRule: GetRecurringRuleUseCase,
    private val observeReferenceData: ObserveLedgerReferenceDataUseCase,
    private val saveRule: SaveRecurringRuleUseCase,
    private val setRuleStatus: SetRuleStatusUseCase,
    private val getToday: GetTodayUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecurringEditUiState(isNew = args.ruleId == null))
    val uiState: StateFlow<RecurringEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val reference = observeReferenceData().first()
            val rule = args.ruleId?.let { getRule(it) }
            _uiState.update { state ->
                val withData = state.copy(
                    isLoading = false,
                    allAccounts = reference.accounts,
                    allCategories = reference.categories,
                    allCards = reference.cards,
                )
                when {
                    args.ruleId != null && rule == null -> withData.copy(notFound = true)
                    rule != null -> withData.fill(rule)
                    else -> withData.copy(
                        startDate = getToday(),
                        accountId = reference.accounts.firstOrNull { it.isActive }?.id,
                    )
                }
            }
        }
    }

    fun onEvent(event: RecurringEditUiEvent) {
        if (_uiState.value.isReadOnly && event !is RecurringEditUiEvent.EndDismissed) return
        when (event) {
            is RecurringEditUiEvent.TypeSelected -> _uiState.update {
                if (it.type == event.type) it else it.copy(
                    type = event.type,
                    kind = RecurringEditUiState.kindsOf(event.type).first(),
                    categoryId = null,
                    toAccountId = null,
                    cardId = null,
                    accountId = it.accountId ?: it.accounts.firstOrNull { account -> account.isActive }?.id,
                    missing = emptySet(),
                    errors = emptyList(),
                )
            }
            is RecurringEditUiEvent.KindSelected -> _uiState.update { it.copy(kind = event.kind) }
            is RecurringEditUiEvent.NameChanged -> _uiState.update { it.copy(name = event.value, errors = emptyList()) }
            is RecurringEditUiEvent.AmountChanged -> _uiState.update {
                it.copy(amountText = AmountInput.sanitize(event.value), missing = it.missing - RecurringField.AMOUNT)
            }
            is RecurringEditUiEvent.VariableAmountChanged -> _uiState.update {
                it.copy(isVariableAmount = event.value, autoConfirm = it.autoConfirm && !event.value)
            }
            is RecurringEditUiEvent.AccountSelected -> _uiState.update {
                it.copy(accountId = event.id, cardId = null, missing = it.missing - RecurringField.ACCOUNT, errors = emptyList())
            }
            is RecurringEditUiEvent.CardSelected -> _uiState.update {
                it.copy(cardId = event.id, accountId = null, missing = it.missing - RecurringField.ACCOUNT, errors = emptyList())
            }
            is RecurringEditUiEvent.ToAccountSelected -> _uiState.update {
                it.copy(toAccountId = event.id, missing = it.missing - RecurringField.TO_ACCOUNT, errors = emptyList())
            }
            is RecurringEditUiEvent.CategorySelected -> _uiState.update {
                it.copy(categoryId = event.id, missing = it.missing - RecurringField.CATEGORY, errors = emptyList())
            }
            is RecurringEditUiEvent.FrequencySelected -> _uiState.update { it.copy(frequency = event.frequency) }
            is RecurringEditUiEvent.IntervalChanged -> _uiState.update {
                it.copy(intervalText = event.value.filter(Char::isDigit).take(MAX_INTERVAL_DIGITS), errors = emptyList())
            }
            is RecurringEditUiEvent.StartDateSelected -> _uiState.update { it.copy(startDate = event.date, errors = emptyList()) }
            is RecurringEditUiEvent.EndDateSelected -> _uiState.update { it.copy(endDate = event.date, errors = emptyList()) }
            is RecurringEditUiEvent.TrialEndDateSelected -> _uiState.update { it.copy(trialEndDate = event.date) }
            is RecurringEditUiEvent.AutoConfirmChanged -> _uiState.update { it.copy(autoConfirm = event.value && it.canAutoConfirm) }
            is RecurringEditUiEvent.MemoChanged -> _uiState.update { it.copy(memo = event.value) }
            RecurringEditUiEvent.Save -> save()
            RecurringEditUiEvent.Pause -> changeStatus(RuleStatusAction.PAUSE)
            RecurringEditUiEvent.Resume -> changeStatus(RuleStatusAction.RESUME)
            RecurringEditUiEvent.End -> _uiState.update { it.copy(confirmEnd = true) }
            RecurringEditUiEvent.EndConfirmed -> {
                _uiState.update { it.copy(confirmEnd = false) }
                changeStatus(RuleStatusAction.END)
            }
            RecurringEditUiEvent.EndDismissed -> _uiState.update { it.copy(confirmEnd = false) }
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        val amount = AmountInput.parse(state.amountText)?.takeIf { it > 0 }
        val missing = buildSet {
            if (amount == null) add(RecurringField.AMOUNT)
            val card = state.cardId?.takeIf { state.type == RecurringType.EXPENSE }
            if (state.accountId == null && card == null) add(RecurringField.ACCOUNT)
            if (state.type == RecurringType.TRANSFER && state.toAccountId == null) add(RecurringField.TO_ACCOUNT)
            if (state.needsCategory && state.categoryId == null) add(RecurringField.CATEGORY)
        }
        val start = state.startDate
        if (missing.isNotEmpty() || amount == null || start == null) {
            _uiState.update { it.copy(missing = missing) }
            return
        }
        val target = when (state.type) {
            RecurringType.EXPENSE -> RecurringTarget.Expense(state.payment(), requireNotNull(state.categoryId))
            RecurringType.INCOME -> RecurringTarget.Income(requireNotNull(state.accountId), requireNotNull(state.categoryId))
            RecurringType.TRANSFER -> RecurringTarget.Transfer(requireNotNull(state.accountId), requireNotNull(state.toAccountId))
        }
        val input = RecurringRuleInput(
            name = state.name,
            kind = state.kind,
            target = target,
            amount = amount,
            isVariableAmount = state.isVariableAmount,
            frequency = state.frequency,
            // 숫자가 아니면 0으로 보내 범위 오류로 알린다.
            interval = state.intervalText.toIntOrNull() ?: 0,
            startDate = start,
            endDate = state.endDate,
            autoConfirm = state.autoConfirm && state.canAutoConfirm,
            trialEndDate = state.trialEndDate.takeIf { state.kind == RecurringKind.SUBSCRIPTION },
            memo = state.memo,
        )
        _uiState.update { it.copy(isSaving = true, missing = emptySet(), errors = emptyList()) }
        viewModelScope.launch {
            when (val result = saveRule(args.ruleId, input)) {
                is SaveRecurringRuleResult.Saved -> _uiState.update { it.copy(isSaving = false, isDone = true) }
                is SaveRecurringRuleResult.Invalid -> _uiState.update { it.copy(isSaving = false, errors = result.errors) }
                SaveRecurringRuleResult.NotFound -> _uiState.update { it.copy(isSaving = false, notFound = true) }
            }
        }
    }

    /**
     * 지출 결제수단. 체크카드는 지금 연결된 계좌를 규칙에 함께 저장한다(C6 스냅샷). 연결 계좌가 없는 카드는
     * 빈 계좌 ID로 보내 저장 검증에서 계좌 오류로 알린다.
     */
    private fun RecurringEditUiState.payment(): PaymentMethod {
        val card = cardId?.let { id -> allCards.firstOrNull { it.id == id } }
        return when {
            card == null -> PaymentMethod.Account(requireNotNull(accountId))
            card.kind == CardKind.CREDIT -> PaymentMethod.CreditCard(card.id)
            else -> PaymentMethod.CheckCard(card.id, card.linkedAccountId.orEmpty())
        }
    }

    private fun changeStatus(action: RuleStatusAction) {
        val id = args.ruleId ?: return
        viewModelScope.launch {
            when (val result = setRuleStatus(id, action)) {
                SetRuleStatusResult.Done -> _uiState.update { it.copy(status = getRule(id)?.status ?: it.status) }
                SetRuleStatusResult.NotFound -> _uiState.update { it.copy(notFound = true) }
                is SetRuleStatusResult.NotAllowed -> _uiState.update { it.copy(status = result.status) }
            }
        }
    }

    private fun RecurringEditUiState.fill(rule: RecurringRule): RecurringEditUiState {
        val base = copy(
            kind = rule.kind,
            name = rule.name,
            amountText = AmountInput.sanitize(rule.amount.toString()),
            isVariableAmount = rule.isVariableAmount,
            frequency = rule.pattern.frequency,
            intervalText = rule.pattern.interval.toString(),
            startDate = rule.pattern.startDate,
            endDate = rule.pattern.endDate,
            trialEndDate = rule.trialEndDate,
            autoConfirm = rule.autoConfirm,
            memo = rule.memo,
            status = rule.status,
            originalSchedule = Triple(rule.pattern.frequency, rule.pattern.interval, rule.pattern.startDate),
        )
        return when (val target = rule.target) {
            is RecurringTarget.Expense -> base.copy(
                type = RecurringType.EXPENSE,
                accountId = (target.payment as? PaymentMethod.Account)?.accountId,
                cardId = when (val payment = target.payment) {
                    is PaymentMethod.Account -> null
                    is PaymentMethod.CheckCard -> payment.cardId
                    is PaymentMethod.CreditCard -> payment.cardId
                },
                categoryId = target.categoryId,
            )
            is RecurringTarget.Income -> base.copy(type = RecurringType.INCOME, accountId = target.accountId, categoryId = target.categoryId)
            is RecurringTarget.Transfer -> base.copy(
                type = RecurringType.TRANSFER,
                accountId = target.fromAccountId,
                toAccountId = target.toAccountId,
            )
        }
    }

    private companion object {
        const val MAX_INTERVAL_DIGITS = 2
    }
}
