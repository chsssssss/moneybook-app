package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetRefundableAmountUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * 입력 화면의 유형. 탭으로 고르는 것은 지출·수입·이체뿐이다.
 * 환불은 지출에서 시작하고, 잔액 보정은 자산 상세에서 만들며 이 화면에서는 보기·삭제만 한다.
 */
enum class EntryType { EXPENSE, INCOME, TRANSFER, REFUND, ADJUSTMENT }

/**
 * 거래 입력 화면 인자. 셋 중 하나만 쓴다(모두 null이면 새 거래).
 *
 * @property transactionId 수정할 거래
 * @property copyFromId 복사할 거래(새 거래로 저장, 날짜는 [date] 또는 오늘)
 * @property refundOfId 환불할 지출
 * @property date 새 거래의 기본 날짜(달력에서 날짜를 골라 들어온 경우)
 * @property presetType 새 거래의 처음 유형(지출·수입·이체만). 예: 자산 상세의 "이체"
 * @property presetAccountId 새 거래의 처음 계좌(이체면 출금 계좌)
 */
data class TransactionEditArgs(
    val transactionId: String? = null,
    val copyFromId: String? = null,
    val refundOfId: String? = null,
    val date: LocalDate? = null,
    val presetType: EntryType? = null,
    val presetAccountId: String? = null,
)

data class TransactionEditUiState(
    val isEdit: Boolean,
    val isLoading: Boolean = true,
    val type: EntryType = EntryType.EXPENSE,
    val amountText: String = "",
    val date: LocalDate? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val description: String = "",
    val memo: String = "",
    val keypadVisible: Boolean = !isEdit,
    /** 고를 수 있는 계좌: 활성 계좌 + 이 거래에 이미 연결된 비활성 계좌. 최근 사용 순서가 앞. */
    val accounts: List<Account> = emptyList(),
    /** 현재 유형의 카테고리: 활성 + 이미 연결된 비활성. 최근 사용 순서가 앞. */
    val categories: List<Category> = emptyList(),
    val recentCategoryIds: List<String> = emptyList(),
    /** 환불: 원거래 정보와 아직 환불할 수 있는 금액. */
    val refundOriginal: Transaction.Expense? = null,
    val refundableAmount: Long? = null,
    /** 카드로 결제한 지출(Phase 5 전에는 생기지 않음). 결제수단을 바꿀 수 없다. */
    val paidByCard: Boolean = false,
    /** 잔액 보정 거래의 방향(보기 전용). */
    val adjustmentDirection: AdjustmentDirection? = null,
    val missing: Set<TransactionFormField> = emptySet(),
    val errors: List<TransactionValidationError> = emptyList(),
    val deleteBlockedByRefunds: Long? = null,
    val notFound: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    val amount: Long get() = AmountInput.parse(amountText) ?: 0L
    val canChangeType: Boolean get() = type in TAB_TYPES && !isEdit
    val isReadOnly: Boolean get() = type == EntryType.ADJUSTMENT

    companion object {
        /** 유형 탭에 보이는 유형. */
        val TAB_TYPES = listOf(EntryType.EXPENSE, EntryType.INCOME, EntryType.TRANSFER)
    }
}

sealed interface TransactionEditUiEvent {
    data class TypeSelected(val type: EntryType) : TransactionEditUiEvent
    data class Digits(val digits: String) : TransactionEditUiEvent
    data object Backspace : TransactionEditUiEvent
    data object AmountClicked : TransactionEditUiEvent
    data object KeypadDone : TransactionEditUiEvent
    data class DateSelected(val date: LocalDate) : TransactionEditUiEvent
    data class AccountSelected(val accountId: String) : TransactionEditUiEvent
    data class ToAccountSelected(val accountId: String) : TransactionEditUiEvent
    data class CategorySelected(val categoryId: String) : TransactionEditUiEvent
    data class DescriptionChanged(val value: String) : TransactionEditUiEvent
    data class MemoChanged(val value: String) : TransactionEditUiEvent
    data object Save : TransactionEditUiEvent
    data object Delete : TransactionEditUiEvent
    data object DeleteBlockedDismissed : TransactionEditUiEvent
}

class TransactionEditViewModel(
    private val args: TransactionEditArgs,
    private val getToday: GetTodayUseCase,
    private val getTransaction: GetTransactionUseCase,
    private val getRefundableAmount: GetRefundableAmountUseCase,
    private val observeReferenceData: ObserveLedgerReferenceDataUseCase,
    private val submitTransaction: SubmitTransactionUseCase,
    private val deleteTransaction: DeleteTransactionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionEditUiState(isEdit = args.transactionId != null))
    val uiState: StateFlow<TransactionEditUiState> = _uiState.asStateFlow()

    private var reference: LedgerReferenceData? = null

    /** 수정·복사 대상에 원래 연결된 계좌·카테고리(비활성이어도 목록에 남긴다). */
    private var linkedAccountIds: Set<String> = emptySet()
    private var linkedCategoryId: String? = null

    init {
        viewModelScope.launch {
            loadInitial()
            observeReferenceData().collect { data ->
                reference = data
                _uiState.update { applyReference(it, data) }
            }
        }
    }

    private suspend fun loadInitial() {
        val today = getToday()
        val sourceId = args.transactionId ?: args.copyFromId
        when {
            sourceId != null -> {
                val source = getTransaction(sourceId)
                if (source == null) {
                    _uiState.update { it.copy(isLoading = false, notFound = true) }
                    return
                }
                val isCopy = args.transactionId == null
                var state = fill(_uiState.value, source)
                if (isCopy) state = state.copy(date = args.date ?: today)
                if (source is Transaction.Refund) {
                    state = state.copy(
                        refundOriginal = getTransaction(source.originalTransactionId) as? Transaction.Expense,
                        refundableAmount = getRefundableAmount(
                            source.originalTransactionId,
                            excludeRefundId = if (isCopy) "" else source.id,
                        ),
                    )
                }
                _uiState.value = state.copy(isLoading = false)
            }
            args.refundOfId != null -> {
                val original = getTransaction(args.refundOfId) as? Transaction.Expense
                val refundable = original?.let { getRefundableAmount(it.id) }
                if (original == null || refundable == null) {
                    _uiState.update { it.copy(isLoading = false, notFound = true) }
                    return
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        type = EntryType.REFUND,
                        date = maxOf(today, original.date),
                        amountText = AmountInput.sanitize(refundable.toString()),
                        refundOriginal = original,
                        refundableAmount = refundable,
                        categoryId = original.categoryId,
                    )
                }
            }
            else -> _uiState.update {
                it.copy(
                    isLoading = false,
                    date = args.date ?: today,
                    type = args.presetType?.takeIf { type -> type in TransactionEditUiState.TAB_TYPES } ?: EntryType.EXPENSE,
                    accountId = args.presetAccountId,
                )
            }
        }
    }

    private fun fill(state: TransactionEditUiState, source: Transaction): TransactionEditUiState {
        val base = state.copy(
            amountText = AmountInput.sanitize(source.amount.toString()),
            date = source.date,
            description = source.description,
            memo = source.memo,
        )
        return when (source) {
            is Transaction.Expense -> {
                val accountId = when (val payment = source.payment) {
                    is PaymentMethod.Account -> payment.accountId
                    is PaymentMethod.CheckCard -> payment.accountId
                    is PaymentMethod.CreditCard -> null
                }
                linkedAccountIds = setOfNotNull(accountId)
                linkedCategoryId = source.categoryId
                base.copy(
                    type = EntryType.EXPENSE,
                    accountId = accountId,
                    categoryId = source.categoryId,
                    paidByCard = source.payment !is PaymentMethod.Account,
                )
            }
            is Transaction.Income -> {
                linkedAccountIds = setOf(source.accountId)
                linkedCategoryId = source.categoryId
                base.copy(type = EntryType.INCOME, accountId = source.accountId, categoryId = source.categoryId)
            }
            is Transaction.Transfer -> {
                linkedAccountIds = setOf(source.fromAccountId, source.toAccountId)
                base.copy(type = EntryType.TRANSFER, accountId = source.fromAccountId, toAccountId = source.toAccountId)
            }
            is Transaction.Refund -> base.copy(type = EntryType.REFUND, categoryId = source.categoryId)
            is Transaction.BalanceAdjustment -> {
                linkedAccountIds = setOf(source.accountId)
                base.copy(type = EntryType.ADJUSTMENT, accountId = source.accountId, adjustmentDirection = source.direction)
            }
            // 카드 대금 상환은 Phase 5에서 다룬다.
            is Transaction.CardPayment -> base.copy(notFound = true)
        }
    }

    private fun applyReference(state: TransactionEditUiState, data: LedgerReferenceData): TransactionEditUiState {
        val recent = data.recent
        val accounts = data.accounts
            .filter { it.isActive || it.id in linkedAccountIds }
            .sortedBy { recent.accountIds.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        val categoryType = state.type.categoryType
        val recentCategories = when (categoryType) {
            CategoryType.EXPENSE -> recent.expenseCategoryIds
            CategoryType.INCOME -> recent.incomeCategoryIds
            null -> emptyList()
        }
        val categories = data.categories
            .filter { it.type == categoryType && (it.isActive || it.id == linkedCategoryId) }
        // 새 거래는 최근 쓴 계좌(없으면 첫 계좌)를 미리 고른다. 금액 → 카테고리 → 저장 3단계로 끝나게.
        val accountId = state.accountId ?: if (!state.isEdit && state.type in TransactionEditUiState.TAB_TYPES) {
            accounts.firstOrNull()?.id
        } else {
            null
        }
        return state.copy(
            accounts = accounts,
            categories = categories,
            recentCategoryIds = recentCategories.filter { id -> categories.any { it.id == id } },
            accountId = accountId,
        )
    }

    fun onEvent(event: TransactionEditUiEvent) {
        when (event) {
            is TransactionEditUiEvent.TypeSelected -> changeType(event.type)
            is TransactionEditUiEvent.Digits -> _uiState.update {
                it.copy(amountText = AmountInput.append(it.amountText, event.digits), missing = it.missing - TransactionFormField.AMOUNT)
            }
            TransactionEditUiEvent.Backspace -> _uiState.update { it.copy(amountText = AmountInput.backspace(it.amountText)) }
            TransactionEditUiEvent.AmountClicked -> _uiState.update { it.copy(keypadVisible = true) }
            TransactionEditUiEvent.KeypadDone -> _uiState.update { it.copy(keypadVisible = false) }
            is TransactionEditUiEvent.DateSelected -> _uiState.update { it.copy(date = event.date, errors = emptyList()) }
            is TransactionEditUiEvent.AccountSelected -> _uiState.update {
                it.copy(accountId = event.accountId, missing = it.missing - TransactionFormField.ACCOUNT, errors = emptyList())
            }
            is TransactionEditUiEvent.ToAccountSelected -> _uiState.update {
                it.copy(toAccountId = event.accountId, missing = it.missing - TransactionFormField.TO_ACCOUNT, errors = emptyList())
            }
            is TransactionEditUiEvent.CategorySelected -> _uiState.update {
                it.copy(
                    categoryId = event.categoryId,
                    keypadVisible = false,
                    missing = it.missing - TransactionFormField.CATEGORY,
                    errors = emptyList(),
                )
            }
            is TransactionEditUiEvent.DescriptionChanged -> _uiState.update { it.copy(description = event.value) }
            is TransactionEditUiEvent.MemoChanged -> _uiState.update { it.copy(memo = event.value) }
            TransactionEditUiEvent.Save -> save()
            TransactionEditUiEvent.Delete -> delete()
            TransactionEditUiEvent.DeleteBlockedDismissed -> _uiState.update { it.copy(deleteBlockedByRefunds = null) }
        }
    }

    private fun changeType(type: EntryType) {
        val state = _uiState.value
        if (!state.canChangeType || type !in TransactionEditUiState.TAB_TYPES || type == state.type) return
        val next = state.copy(type = type, categoryId = null, toAccountId = null, missing = emptySet(), errors = emptyList())
        _uiState.value = reference?.let { applyReference(next, it) } ?: next
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.isReadOnly) return
        val date = state.date ?: return
        val form = when (state.type) {
            EntryType.EXPENSE -> TransactionForm.Expense(state.amount, date, state.accountId, state.categoryId, state.description, state.memo)
            EntryType.INCOME -> TransactionForm.Income(state.amount, date, state.accountId, state.categoryId, state.description, state.memo)
            EntryType.TRANSFER -> TransactionForm.Transfer(state.amount, date, state.accountId, state.toAccountId, state.description, state.memo)
            EntryType.REFUND -> {
                val originalId = state.refundOriginal?.id ?: return
                TransactionForm.Refund(state.amount, date, originalId, state.description, state.memo)
            }
            EntryType.ADJUSTMENT -> return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = submitTransaction(args.transactionId, form)
            _uiState.update {
                when (result) {
                    is SubmitTransactionResult.Saved -> it.copy(isSaving = false, isDone = true)
                    is SubmitTransactionResult.Missing -> it.copy(
                        isSaving = false,
                        missing = result.fields,
                        keypadVisible = it.keypadVisible || TransactionFormField.AMOUNT in result.fields,
                    )
                    is SubmitTransactionResult.Invalid -> it.copy(isSaving = false, errors = result.errors)
                    SubmitTransactionResult.NotFound -> it.copy(isSaving = false, notFound = true)
                }
            }
        }
    }

    private fun delete() {
        val id = args.transactionId ?: return
        viewModelScope.launch {
            when (val result = deleteTransaction(id)) {
                DeleteTransactionResult.Deleted -> _uiState.update { it.copy(isDone = true) }
                DeleteTransactionResult.NotFound -> _uiState.update { it.copy(notFound = true) }
                is DeleteTransactionResult.HasRefunds -> _uiState.update { it.copy(deleteBlockedByRefunds = result.refundedAmount) }
            }
        }
    }
}

/** 유형별 카테고리 종류. 이체는 카테고리가 없고, 환불은 원거래 카테고리를 쓴다. */
val EntryType.categoryType: CategoryType?
    get() = when (this) {
        EntryType.EXPENSE -> CategoryType.EXPENSE
        EntryType.INCOME -> CategoryType.INCOME
        EntryType.TRANSFER, EntryType.REFUND, EntryType.ADJUSTMENT -> null
    }
