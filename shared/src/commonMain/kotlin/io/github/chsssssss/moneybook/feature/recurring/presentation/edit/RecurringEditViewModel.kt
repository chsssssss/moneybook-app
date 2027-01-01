package io.github.chsssssss.moneybook.feature.recurring.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInput
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.category.CategoryEditor
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.service.RecurrenceEngine
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.CatchUpSchedulesUseCase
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

/**
 * 입력 단계. 새로 만들 때 지출은 금액 → 이름·카테고리 → 일정 → 결제수단, 수입·이체는 금액 → 이름·계좌 → 일정 순서다.
 * 수정은 [SUMMARY]에서 시작해 고칠 단계만 연다.
 */
enum class RecurringStep { AMOUNT, DETAIL, SCHEDULE, PAYMENT, SUMMARY }

enum class RecurringField { AMOUNT, ACCOUNT, TO_ACCOUNT, CATEGORY }

data class RecurringEditUiState(
    val isNew: Boolean,
    val step: RecurringStep = if (isNew) RecurringStep.AMOUNT else RecurringStep.SUMMARY,
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val type: RecurringType = RecurringType.EXPENSE,
    val kind: RecurringKind = RecurringKind.FIXED_EXPENSE,
    val name: String = "",
    val amountText: String = "",
    /** 이미 적힌 금액을 고치러 왔는지. 첫 숫자를 누르면 지우고 새로 쓴다. */
    val replacesAmount: Boolean = false,
    val isVariableAmount: Boolean = false,
    val accountId: String? = null,
    /** 지출을 카드로 결제하면 그 카드 ID. 이때 [accountId]는 비운다. */
    val cardId: String? = null,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val intervalText: String = "1",
    /** "직접 정하기"를 골라 몇 번에 한 번인지 적는 중인지. 아니면 간격은 1이다. */
    val isCustomInterval: Boolean = false,
    /** 다음 예정일 미리 보기의 기준일(오늘). */
    val today: LocalDate? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val trialEndDate: LocalDate? = null,
    /** 자동 기록을 원하는지. 새로 만들 때는 켜 둔다(ADR-0025). 실제로 쓰이는 값은 [confirmsAutomatically]다. */
    val autoConfirm: Boolean = isNew,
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
    /** '+ 추가'로 만들고 있는 카테고리. null이면 창을 닫은 상태. */
    val newCategory: CategoryEditor? = null,
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val confirmEnd: Boolean = false,
    val isDone: Boolean = false,
) {
    val isReadOnly: Boolean get() = status == RuleStatus.ENDED

    val startsFromSummary: Boolean get() = !isNew

    val canStepBack: Boolean get() = step != if (isNew) RecurringStep.AMOUNT else RecurringStep.SUMMARY

    /** 이 단계의 버튼이 저장인지. */
    val isLastStep: Boolean
        get() = step == RecurringStep.SUMMARY ||
            isNew && step == if (type == RecurringType.EXPENSE) RecurringStep.PAYMENT else RecurringStep.SCHEDULE

    val hasUnsavedChanges: Boolean get() = isDirty && !isDone && !isReadOnly && !notFound

    /** 키패드로 적은 금액. 비어 있으면 0. */
    val amount: Long get() = AmountInput.parse(amountText) ?: 0L

    /** 지금 고른 일정. 간격·종료일이 잘못됐으면 null. */
    val pattern: RecurrencePattern?
        get() {
            val interval = intervalText.toIntOrNull() ?: return null
            val start = startDate ?: return null
            if (RecurrencePattern.validate(interval, start, endDate) != null) return null
            return RecurrencePattern(frequency, interval, start, endDate)
        }

    /** 오늘부터 가까운 예정일 [PREVIEW_COUNT]개. */
    val nextDates: List<LocalDate>
        get() {
            val from = today ?: return emptyList()
            return pattern?.let { RecurrenceEngine.nextDates(it, from, PREVIEW_COUNT) }.orEmpty()
        }

    val kinds: List<RecurringKind> get() = kindsOf(type)

    /** 선택할 수 있는 계좌: 활성 계좌 + 이미 고른 비활성 계좌. */
    val accounts: List<Account>
        get() = allAccounts.filter { it.isActive || it.id == accountId || it.id == toAccountId }

    /** 선택할 수 있는 카드: 지출일 때만, 활성 카드 + 이미 고른 비활성 카드. */
    val cards: List<PaymentCard>
        get() = if (type == RecurringType.EXPENSE) allCards.filter { it.isActive || it.id == cardId } else emptyList()

    val categories: List<Category>
        get() {
            return allCategories.filter { it.type == categoryType && (it.isActive || it.id == categoryId) }
        }

    val categoryType: CategoryType
        get() = if (type == RecurringType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE

    val needsCategory: Boolean get() = type != RecurringType.TRANSFER

    /** 변동 금액은 자동 확정할 수 없다(명세 6.8). */
    val canAutoConfirm: Boolean get() = !isVariableAmount

    /** 저장할 자동 확정 값. 변동 금액으로 바꿨다가 되돌리면 고른 값이 살아난다. */
    val confirmsAutomatically: Boolean get() = autoConfirm && canAutoConfirm

    val willSplit: Boolean
        get() {
            val original = originalSchedule ?: return false
            val interval = intervalText.toIntOrNull() ?: return false
            val start = startDate ?: return false
            return original != Triple(frequency, interval, start)
        }

    companion object {
        private const val PREVIEW_COUNT = 3

        fun kindsOf(type: RecurringType): List<RecurringKind> = when (type) {
            RecurringType.EXPENSE -> listOf(RecurringKind.FIXED_EXPENSE, RecurringKind.SUBSCRIPTION, RecurringKind.OTHER)
            RecurringType.INCOME -> listOf(RecurringKind.INCOME, RecurringKind.OTHER)
            RecurringType.TRANSFER -> listOf(RecurringKind.TRANSFER, RecurringKind.OTHER)
        }
    }
}

sealed interface RecurringEditUiEvent {
    /** 금액 단계의 지출·수입·이체 버튼. 유형을 정하고 다음 단계로 간다. */
    data class TypeConfirmed(val type: RecurringType) : RecurringEditUiEvent
    data object StepConfirmed : RecurringEditUiEvent
    data class StepOpened(val step: RecurringStep) : RecurringEditUiEvent
    data object StepBack : RecurringEditUiEvent
    data object AddCategoryClicked : RecurringEditUiEvent
    data class NewCategoryNameChanged(val name: String) : RecurringEditUiEvent
    data class NewCategoryIconChanged(val icon: CategoryIcon) : RecurringEditUiEvent
    data object NewCategorySave : RecurringEditUiEvent
    data object NewCategoryDismissed : RecurringEditUiEvent
    data class KindSelected(val kind: RecurringKind) : RecurringEditUiEvent
    data class NameChanged(val value: String) : RecurringEditUiEvent
    data class Digits(val digits: String) : RecurringEditUiEvent
    data object Backspace : RecurringEditUiEvent
    data class QuickAdd(val amount: Long) : RecurringEditUiEvent
    data class VariableAmountChanged(val value: Boolean) : RecurringEditUiEvent
    data class AccountSelected(val id: String) : RecurringEditUiEvent
    data class CardSelected(val id: String) : RecurringEditUiEvent
    data class ToAccountSelected(val id: String) : RecurringEditUiEvent
    data class CategorySelected(val id: String) : RecurringEditUiEvent
    data class FrequencySelected(val frequency: RecurrenceFrequency) : RecurringEditUiEvent
    data object CustomIntervalSelected : RecurringEditUiEvent
    data class UnitSelected(val frequency: RecurrenceFrequency) : RecurringEditUiEvent
    data class IntervalChanged(val value: String) : RecurringEditUiEvent
    data class IntervalStepped(val delta: Int) : RecurringEditUiEvent
    data class StartDateSelected(val date: LocalDate) : RecurringEditUiEvent
    data class EndDateSelected(val date: LocalDate?) : RecurringEditUiEvent
    data class TrialEndDateSelected(val date: LocalDate?) : RecurringEditUiEvent
    data class AutoConfirmChanged(val value: Boolean) : RecurringEditUiEvent
    data class MemoChanged(val value: String) : RecurringEditUiEvent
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
    private val saveCategory: SaveCategoryUseCase,
    private val catchUpSchedules: CatchUpSchedulesUseCase,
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
                    today = getToday(),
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
        if (event.changesForm) _uiState.update { it.copy(isDirty = true) }
        when (event) {
            is RecurringEditUiEvent.TypeConfirmed -> confirmType(event.type)
            RecurringEditUiEvent.StepConfirmed -> confirmStep()
            is RecurringEditUiEvent.StepOpened -> _uiState.update { it.movedTo(event.step) }
            RecurringEditUiEvent.StepBack -> _uiState.update { if (it.canStepBack) it.movedTo(it.previousStep()) else it }
            is RecurringEditUiEvent.KindSelected -> _uiState.update { it.copy(kind = event.kind) }
            is RecurringEditUiEvent.NameChanged -> _uiState.update { it.copy(name = event.value, errors = emptyList()) }
            is RecurringEditUiEvent.Digits -> _uiState.update { it.withAmount(AmountInput.append(it.amountText, event.digits, it.replacesAmount)) }
            RecurringEditUiEvent.Backspace -> _uiState.update { it.withAmount(AmountInput.backspace(it.amountText)) }
            is RecurringEditUiEvent.QuickAdd -> _uiState.update { it.withAmount(AmountInput.add(it.amountText, event.amount)) }
            is RecurringEditUiEvent.VariableAmountChanged -> _uiState.update {
                it.copy(isVariableAmount = event.value)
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
            is RecurringEditUiEvent.FrequencySelected -> _uiState.update {
                it.copy(frequency = event.frequency, intervalText = "1", isCustomInterval = false, errors = emptyList())
            }
            // 매월·매주 등과 같은 1은 직접 정할 까닭이 없어 2부터 보여 준다.
            RecurringEditUiEvent.CustomIntervalSelected -> _uiState.update {
                if (it.isCustomInterval) it else it.copy(isCustomInterval = true, intervalText = DEFAULT_CUSTOM_INTERVAL)
            }
            is RecurringEditUiEvent.UnitSelected -> _uiState.update { it.copy(frequency = event.frequency) }
            is RecurringEditUiEvent.IntervalStepped -> _uiState.update {
                val next = ((it.intervalText.toIntOrNull() ?: 0) + event.delta)
                    .coerceIn(RecurrencePattern.MIN_INTERVAL, RecurrencePattern.MAX_INTERVAL)
                it.copy(intervalText = next.toString(), errors = emptyList())
            }
            is RecurringEditUiEvent.IntervalChanged -> _uiState.update {
                it.copy(intervalText = event.value.filter(Char::isDigit).take(MAX_INTERVAL_DIGITS), errors = emptyList())
            }
            is RecurringEditUiEvent.StartDateSelected -> _uiState.update { it.copy(startDate = event.date, errors = emptyList()) }
            is RecurringEditUiEvent.EndDateSelected -> _uiState.update { it.copy(endDate = event.date, errors = emptyList()) }
            is RecurringEditUiEvent.TrialEndDateSelected -> _uiState.update { it.copy(trialEndDate = event.date) }
            is RecurringEditUiEvent.AutoConfirmChanged -> _uiState.update { it.copy(autoConfirm = event.value && it.canAutoConfirm) }
            is RecurringEditUiEvent.MemoChanged -> _uiState.update { it.copy(memo = event.value) }
            RecurringEditUiEvent.AddCategoryClicked ->
                _uiState.update { it.copy(newCategory = CategoryEditor(categoryId = null, name = "")) }
            is RecurringEditUiEvent.NewCategoryNameChanged ->
                _uiState.update { it.copy(newCategory = it.newCategory?.copy(name = event.name, error = null)) }
            is RecurringEditUiEvent.NewCategoryIconChanged ->
                _uiState.update { it.copy(newCategory = it.newCategory?.copy(icon = event.icon)) }
            RecurringEditUiEvent.NewCategorySave -> saveNewCategory()
            RecurringEditUiEvent.NewCategoryDismissed -> _uiState.update { it.copy(newCategory = null) }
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

    /** 유형을 바꾸면 그 유형에 맞지 않는 선택(분류·카테고리·카드·입금 계좌)을 비운다. */
    private fun confirmType(type: RecurringType) {
        _uiState.update {
            if (it.step != RecurringStep.AMOUNT || it.startsFromSummary) return@update it
            if (it.amount <= 0) return@update it.copy(missing = setOf(RecurringField.AMOUNT))
            val typed = if (it.type == type) it else it.copy(
                type = type,
                kind = RecurringEditUiState.kindsOf(type).first(),
                categoryId = null,
                toAccountId = null,
                cardId = null,
                accountId = it.accountId ?: it.accounts.firstOrNull { account -> account.isActive }?.id,
                missing = emptySet(),
                errors = emptyList(),
            )
            typed.copy(step = RecurringStep.DETAIL)
        }
    }

    /** 이 단계에서 적은 것만 확인하고 다음 단계로 간다. 마지막 단계면 저장한다. */
    private fun confirmStep() {
        val state = _uiState.value
        val missing = state.missingFields().filterTo(mutableSetOf()) { state.stepOf(it) == state.step }
        val errors = when (state.step) {
            RecurringStep.DETAIL -> state.detailErrors()
            RecurringStep.SCHEDULE -> state.scheduleErrors()
            RecurringStep.AMOUNT, RecurringStep.PAYMENT, RecurringStep.SUMMARY -> emptyList()
        }
        when {
            state.step != RecurringStep.SUMMARY && (missing.isNotEmpty() || errors.isNotEmpty()) ->
                _uiState.update { it.copy(missing = missing, errors = errors) }
            state.isLastStep -> save()
            else -> _uiState.update { it.copy(step = it.nextStep(), missing = emptySet(), errors = emptyList()) }
        }
    }

    private fun saveNewCategory() {
        val state = _uiState.value
        val editor = state.newCategory ?: return
        if (editor.isSaving) return
        _uiState.update { it.copy(newCategory = editor.copy(isSaving = true)) }
        viewModelScope.launch {
            val result = saveCategory(CategoryInput(id = null, name = editor.name, type = state.categoryType, icon = editor.icon))
            val categories = observeReferenceData().first().categories
            _uiState.update {
                when (result) {
                    is SaveCategoryResult.Saved -> it.copy(
                        allCategories = categories,
                        newCategory = null,
                        isDirty = true,
                        categoryId = result.categoryId,
                        missing = it.missing - RecurringField.CATEGORY,
                    )
                    is SaveCategoryResult.Invalid -> it.copy(newCategory = editor.copy(error = result.error, isSaving = false))
                    SaveCategoryResult.NotFound -> it.copy(newCategory = null)
                }
            }
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        val missing = state.missingFields()
        val start = state.startDate
        if (missing.isNotEmpty() || start == null) {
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
            amount = state.amount,
            isVariableAmount = state.isVariableAmount,
            frequency = state.frequency,
            // 숫자가 아니면 0으로 보내 범위 오류로 알린다.
            interval = state.intervalText.toIntOrNull() ?: 0,
            startDate = start,
            endDate = state.endDate,
            autoConfirm = state.confirmsAutomatically,
            trialEndDate = state.trialEndDate.takeIf { state.kind == RecurringKind.SUBSCRIPTION },
            memo = state.memo,
        )
        _uiState.update { it.copy(isSaving = true, missing = emptySet(), errors = emptyList()) }
        viewModelScope.launch {
            when (val result = saveRule(args.ruleId, input)) {
                is SaveRecurringRuleResult.Saved -> {
                    // 오늘이나 지난 날짜로 등록한 일정도 앱을 다시 열 때까지 기다리지 않고 바로 자동 기록한다.
                    catchUpSchedules()
                    _uiState.update { it.copy(isSaving = false, isDone = true) }
                }
                is SaveRecurringRuleResult.Invalid -> _uiState.update {
                    // 새로 만들 때는 고칠 수 있는 단계로 데려간다. 수정은 요약에서 바로 알린다.
                    val target = result.errors.firstNotNullOfOrNull { error -> error.step }?.takeIf { _ -> it.isNew }
                    it.copy(isSaving = false, errors = result.errors, step = target ?: it.step)
                }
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
            isCustomInterval = rule.pattern.interval != 1,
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
        const val DEFAULT_CUSTOM_INTERVAL = "2"
    }
}

/** 금액 단계를 다시 열면 다음 숫자부터 새로 쓴다. */
private fun RecurringEditUiState.movedTo(step: RecurringStep) = copy(step = step, replacesAmount = step == RecurringStep.AMOUNT)

private fun RecurringEditUiState.withAmount(text: String) = copy(amountText = text, replacesAmount = false, missing = missing - RecurringField.AMOUNT)

private fun RecurringEditUiState.previousStep(): RecurringStep = when {
    startsFromSummary -> RecurringStep.SUMMARY
    step == RecurringStep.PAYMENT -> RecurringStep.SCHEDULE
    step == RecurringStep.SCHEDULE -> RecurringStep.DETAIL
    else -> RecurringStep.AMOUNT
}

private fun RecurringEditUiState.nextStep(): RecurringStep = when {
    startsFromSummary -> RecurringStep.SUMMARY
    step == RecurringStep.AMOUNT -> RecurringStep.DETAIL
    step == RecurringStep.DETAIL -> RecurringStep.SCHEDULE
    else -> RecurringStep.PAYMENT
}

private fun RecurringEditUiState.missingFields(): Set<RecurringField> = buildSet {
    if (amount <= 0) add(RecurringField.AMOUNT)
    val card = cardId?.takeIf { type == RecurringType.EXPENSE }
    if (accountId == null && card == null) add(RecurringField.ACCOUNT)
    if (type == RecurringType.TRANSFER && toAccountId == null) add(RecurringField.TO_ACCOUNT)
    if (needsCategory && categoryId == null) add(RecurringField.CATEGORY)
}

/** [field]를 채우는 단계. 지출의 결제수단만 따로 고르고, 나머지 계좌는 이름과 함께 고른다. */
private fun RecurringEditUiState.stepOf(field: RecurringField): RecurringStep = when (field) {
    RecurringField.AMOUNT -> RecurringStep.AMOUNT
    RecurringField.ACCOUNT -> if (type == RecurringType.EXPENSE) RecurringStep.PAYMENT else RecurringStep.DETAIL
    RecurringField.TO_ACCOUNT, RecurringField.CATEGORY -> RecurringStep.DETAIL
}

private fun RecurringEditUiState.detailErrors(): List<RecurringRuleError> = buildList {
    if (name.isBlank()) add(RecurringRuleError.NameBlank)
    if (name.trim().length > SaveRecurringRuleUseCase.MAX_NAME_LENGTH) add(RecurringRuleError.NameTooLong)
    if (type == RecurringType.TRANSFER && accountId != null && accountId == toAccountId) {
        add(RecurringRuleError.Target(TransactionValidationError.SameTransferAccounts))
    }
}

private fun RecurringEditUiState.scheduleErrors(): List<RecurringRuleError> {
    val start = startDate ?: return emptyList()
    val error = RecurrencePattern.validate(intervalText.toIntOrNull() ?: 0, start, endDate) ?: return emptyList()
    return listOf(RecurringRuleError.Pattern(error))
}

/** 저장할 때 걸린 문제를 고칠 수 있는 단계. 결제수단·계좌 문제는 마지막 단계에 그대로 보여 준다. */
private val RecurringRuleError.step: RecurringStep?
    get() = when (this) {
        RecurringRuleError.NameBlank, RecurringRuleError.NameTooLong -> RecurringStep.DETAIL
        is RecurringRuleError.Pattern, is RecurringRuleError.ChangeBeforeSettled -> RecurringStep.SCHEDULE
        is RecurringRuleError.Target, RecurringRuleError.RuleEnded -> null
    }

/** 입력 값을 바꾸는 이벤트인지. 단계 이동·상태 변경·창 열고 닫기는 입력이 아니다. */
private val RecurringEditUiEvent.changesForm: Boolean
    get() = when (this) {
        is RecurringEditUiEvent.TypeConfirmed,
        RecurringEditUiEvent.StepConfirmed,
        is RecurringEditUiEvent.StepOpened,
        RecurringEditUiEvent.StepBack,
        RecurringEditUiEvent.AddCategoryClicked,
        is RecurringEditUiEvent.NewCategoryNameChanged,
        is RecurringEditUiEvent.NewCategoryIconChanged,
        RecurringEditUiEvent.NewCategorySave,
        RecurringEditUiEvent.NewCategoryDismissed,
        RecurringEditUiEvent.Pause,
        RecurringEditUiEvent.Resume,
        RecurringEditUiEvent.End,
        RecurringEditUiEvent.EndConfirmed,
        RecurringEditUiEvent.EndDismissed,
        -> false
        is RecurringEditUiEvent.KindSelected,
        is RecurringEditUiEvent.NameChanged,
        is RecurringEditUiEvent.Digits,
        RecurringEditUiEvent.Backspace,
        is RecurringEditUiEvent.QuickAdd,
        is RecurringEditUiEvent.VariableAmountChanged,
        is RecurringEditUiEvent.AccountSelected,
        is RecurringEditUiEvent.CardSelected,
        is RecurringEditUiEvent.ToAccountSelected,
        is RecurringEditUiEvent.CategorySelected,
        is RecurringEditUiEvent.FrequencySelected,
        RecurringEditUiEvent.CustomIntervalSelected,
        is RecurringEditUiEvent.UnitSelected,
        is RecurringEditUiEvent.IntervalChanged,
        is RecurringEditUiEvent.IntervalStepped,
        is RecurringEditUiEvent.StartDateSelected,
        is RecurringEditUiEvent.EndDateSelected,
        is RecurringEditUiEvent.TrialEndDateSelected,
        is RecurringEditUiEvent.AutoConfirmChanged,
        is RecurringEditUiEvent.MemoChanged,
        -> true
    }
