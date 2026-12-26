package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.DeleteTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetPerformanceTagUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetRefundableAmountUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestion
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestions
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.CategoryInput
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveCategoryUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.category.CategoryEditor
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.TaxPurposeReaderSource
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeReader
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeSuggester
import io.github.chsssssss.moneybook.feature.yearend.domain.service.autoTreatment
import io.github.chsssssss.moneybook.feature.yearend.domain.service.decided
import io.github.chsssssss.moneybook.feature.yearend.domain.service.storable
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetCategoryTaxRuleUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * 입력 화면의 유형. 탭으로 고르는 것은 지출·수입·이체뿐이다.
 * 환불은 지출에서, 카드 대금 상환은 카드 상세에서 시작하고, 잔액 보정은 자산 상세에서 만들며 이 화면에서는 보기·삭제만 한다.
 */
enum class EntryType { EXPENSE, INCOME, TRANSFER, REFUND, CARD_PAYMENT, ADJUSTMENT }

/**
 * 입력 화면의 단계(ADR-0024). 지출·수입만 나눈다.
 *
 * 새 기록: [AMOUNT] → [DETAIL] → 지출이면 [PAYMENT] → 저장(수입은 [DETAIL]에서 저장).
 * 수정·복사: [SUMMARY]에서 고칠 항목의 단계로 들어갔다가 돌아온다.
 */
enum class EntryStep {
    /** 금액, 날짜, 지출·수입 고르기. */
    AMOUNT,

    /** 카테고리, 내용, 기타 설정. 수입이면 입금 계좌도. */
    DETAIL,

    /** 지출의 결제수단. */
    PAYMENT,

    /** 적은 내용을 모두 보여 주는 목록. */
    SUMMARY,

    /** 이체·환불·카드 대금 상환·잔액 보정: 한 화면에 모두. */
    FORM,
}

/**
 * 거래 입력 화면 인자. 수정·복사·환불·대금 상환 중 하나만 쓴다(모두 null이면 새 거래).
 *
 * @property transactionId 수정할 거래
 * @property copyFromId 복사할 거래(새 거래로 저장, 날짜는 [date] 또는 오늘)
 * @property refundOfId 환불할 지출
 * @property payCardId 대금을 갚을 신용카드
 * @property date 새 거래의 기본 날짜(달력에서 날짜를 골라 들어온 경우)
 * @property presetType 새 거래의 처음 유형(지출·수입·이체만). 예: 자산 상세의 "이체"
 * @property presetAccountId 새 거래의 처음 계좌(이체면 출금 계좌)
 */
data class TransactionEditArgs(
    val transactionId: String? = null,
    val copyFromId: String? = null,
    val refundOfId: String? = null,
    val payCardId: String? = null,
    val date: LocalDate? = null,
    val presetType: EntryType? = null,
    val presetAccountId: String? = null,
)

data class TransactionEditUiState(
    val isEdit: Boolean,
    val isLoading: Boolean = true,
    val type: EntryType = EntryType.EXPENSE,
    /** 지출·수입의 지금 단계. 화면은 다른 유형까지 고려한 [step]을 쓴다. */
    val entryStep: EntryStep = EntryStep.AMOUNT,
    /** 수정·복사처럼 [EntryStep.SUMMARY]에서 시작했는지. 단계를 마치면 다음 단계 대신 목록으로 돌아간다. */
    val startsFromSummary: Boolean = false,
    val amountText: String = "",
    val date: LocalDate? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val description: String = "",
    val memo: String = "",
    /** '수입·지출에서 제외'. 지출·수입에서만 고를 수 있다(환불은 원거래를 따른다). */
    val excludedFromStats: Boolean = false,
    val keypadVisible: Boolean = !isEdit,
    /** 고를 수 있는 계좌: 활성 계좌 + 이 거래에 이미 연결된 비활성 계좌. 최근 사용 순서가 앞. */
    val accounts: List<Account> = emptyList(),
    /** 현재 유형의 카테고리: 활성 + 이미 연결된 비활성(정렬 순서). */
    val categories: List<Category> = emptyList(),
    /** 환불: 원거래 정보와 아직 환불할 수 있는 금액. */
    val refundOriginal: Transaction.Expense? = null,
    val refundableAmount: Long? = null,
    /** 새 카드 대금 상환의 제안 값. 수정·복사할 때는 null. */
    val cardPaymentSuggestion: CardPaymentSuggestion? = null,
    /** 지출의 결제 카드(null이면 [accountId]의 현금·계좌 결제) 또는 대금을 갚는 카드. */
    val cardId: String? = null,
    /** 고를 수 있는 카드: 활성 카드 + 이 거래에 이미 연결된 비활성 카드(카드 정렬 순서). */
    val cards: List<PaymentCard> = emptyList(),
    /** 결제수단이 지난번 지출을 따라 미리 골라진 상태인지(사용자가 고르면 false). */
    val isPaymentSuggested: Boolean = false,
    /** 카드 지출의 실적 인정 설정(명세 9.4). 카드를 고른 경우에만 저장한다. */
    val performanceOverride: PerformanceOverride = PerformanceOverride.AUTO,
    val exclusions: Set<ExclusionType> = emptySet(),
    /** 이 화면에서 직접 고른 연말정산 종류. 내용이나 카테고리를 바꿔도 남는다. 고르지 않았으면 null. */
    val taxPick: TaxTreatment? = null,
    /** 내용으로 짐작한 연말정산 종류. */
    val taxGuess: TaxPurposeGuess? = null,
    /** 고치는 중인 기록에 저장된 값을 짐작보다 앞세울 때 그 값([TaxTreatment.AUTO]일 수 있다). 짐작을 따르면 null. */
    val storedTax: TaxTreatment? = null,
    /** [taxPick]을 저장하면 다음에 같은 내용을 적을 때 따라가는지. */
    val remembersTaxPick: Boolean = false,
    /** 현금·계좌로 내고 현금영수증을 받았는지. 받은 것만 연말정산 사용액에 넣는다. */
    val cashReceipt: Boolean = false,
    /** 저장하면서 고른 연말정산 종류를 이 카테고리에 연결할지. 다음부터 '자동'이 이 종류가 된다. */
    val linksTaxToCategory: Boolean = false,
    /** 카테고리 ID → 연결한 연말정산 종류. */
    val categoryTaxRules: Map<String, TaxTreatment> = emptyMap(),
    /** 잔액 보정 거래의 방향(보기 전용). */
    val adjustmentDirection: AdjustmentDirection? = null,
    val missing: Set<TransactionFormField> = emptySet(),
    val errors: List<TransactionValidationError> = emptyList(),
    val deleteBlockedByRefunds: Long? = null,
    val notFound: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
    /** 입력 화면에서 바로 여는 카테고리 추가 창. null이면 닫힘. */
    val newCategory: CategoryEditor? = null,
    /** 화면을 연 뒤 사용자가 입력 값을 하나라도 바꿨는지. 뒤로 갈 때 '버릴까요?'를 물을지 정한다. */
    val isDirty: Boolean = false,
) {
    val step: EntryStep get() = if (type in STEP_TYPES) entryStep else EntryStep.FORM
    /** 뒤로 가기가 화면을 닫지 않고 앞 단계로 가는지. */
    val canStepBack: Boolean get() = when (step) {
        EntryStep.AMOUNT -> startsFromSummary
        EntryStep.DETAIL, EntryStep.PAYMENT -> true
        EntryStep.SUMMARY, EntryStep.FORM -> false
    }
    /** 이 단계의 버튼이 저장인지(아니면 다음 단계나 목록으로 간다). */
    val isLastStep: Boolean get() = when (step) {
        EntryStep.AMOUNT -> false
        EntryStep.DETAIL -> !startsFromSummary && type == EntryType.INCOME
        EntryStep.PAYMENT -> !startsFromSummary
        EntryStep.SUMMARY, EntryStep.FORM -> true
    }
    /** 결제수단이 정해졌는지. 새 지출은 마지막 단계에서 고르므로 그 전에는 카드인지 현금인지 모른다. */
    val isPaymentDecided: Boolean get() = startsFromSummary || step == EntryStep.PAYMENT
    val amount: Long get() = AmountInput.parse(amountText) ?: 0L
    val canChangeType: Boolean get() = type in TAB_TYPES && !isEdit
    val isReadOnly: Boolean get() = type == EntryType.ADJUSTMENT
    val paidByCard: Boolean get() = type == EntryType.EXPENSE && cardId != null
    /** 직접 고르지 않았을 때의 연말정산 종류: 카테고리 연결, 없으면 일반. */
    val defaultTaxPurpose: TaxTreatment
        get() = categoryTaxRules[categoryId]?.takeIf { it != TaxTreatment.AUTO } ?: TaxTreatment.GENERAL
    /** 직접 고르지 않으면 적용되는 종류: 저장돼 있던 값, 내용으로 정한 값, 카테고리 연결 순서. */
    val autoTaxPurpose: TaxTreatment
        get() = when (storedTax) {
            null -> taxGuess.decided ?: defaultTaxPurpose
            TaxTreatment.AUTO -> defaultTaxPurpose
            else -> storedTax
        }
    /** 무엇에 쓴 돈으로 볼지. 결제수단·현금영수증과 관계없는 값이다([TaxTreatment.AUTO] 아님). */
    val taxPurpose: TaxTreatment get() = taxPick ?: autoTaxPurpose
    /** 사용자가 고른 값이 아니라 앱이 정한 값인지. */
    val isTaxAuto: Boolean get() = taxPick == null && (storedTax == null || storedTax == TaxTreatment.AUTO)
    /** 내용만으로 정할 수 없어 '확인할 지출'에 모을 카드 지출인지. */
    val isTaxUnsure: Boolean
        get() = isTaxAuto && taxGuess is TaxPurposeGuess.Unsure && (paidByCard || !isPaymentDecided)
    /** 고른 종류를 이 카테고리의 기본으로 삼을 수 있는지. */
    val canLinkTaxToCategory: Boolean get() = categoryId != null && taxPick != null && taxPick != defaultTaxPurpose
    /**
     * 거래에 저장할 연말정산 종류(ADR-0024, ADR-0026).
     *
     * 앱이 정한 값과 같은 것을 고르면 고르지 않은 것과 같게 저장한다. 앱이 정하지 못했거나 저장돼 있던 값과 짐작이 다르면
     * 고른 값을 그대로 저장해 다시 묻지 않는다.
     */
    val savedTaxTreatment: TaxTreatment
        get() {
            val guessDiffers = taxGuess != null && taxPick != taxGuess.decided
            val chosen = taxPick?.takeIf { it != autoTaxPurpose || guessDiffers } ?: storedTax
            return when {
                chosen == TaxTreatment.AUTO -> TaxTreatment.AUTO
                chosen != null -> chosen.storable(defaultTaxPurpose, paidByCard, cashReceipt)
                else -> autoTreatment(taxPurpose, defaultTaxPurpose, paidByCard, cashReceipt)
            }
        }
    val performanceTag: PerformanceTag get() = PerformanceTag(performanceOverride, exclusions)
    val canExcludeFromStats: Boolean get() = type == EntryType.EXPENSE || type == EntryType.INCOME
    /** 지출·수입이면 입력 화면에서 카테고리를 바로 추가할 수 있다. */
    val canAddCategory: Boolean get() = type.categoryType != null && !isReadOnly && type != EntryType.REFUND
    /** 저장하지 않은 입력이 있어 그냥 닫으면 잃는 상태. */
    val hasUnsavedChanges: Boolean get() = isDirty && !isDone && !isReadOnly && !notFound

    companion object {
        /** 새 거래에서 고를 수 있는 유형. */
        val TAB_TYPES = listOf(EntryType.EXPENSE, EntryType.INCOME, EntryType.TRANSFER)

        /** 단계로 나눠 입력하는 유형. */
        val STEP_TYPES = listOf(EntryType.EXPENSE, EntryType.INCOME)
    }
}

sealed interface TransactionEditUiEvent {
    /** 금액 단계의 지출·수입 버튼. 금액이 있으면 유형을 정하고 다음 단계로 간다. */
    data class TypeConfirmed(val type: EntryType) : TransactionEditUiEvent
    /** 다음·확인·저장 버튼. 이 단계의 필수 값이 있으면 다음 단계, 목록, 저장 중 하나로 이어진다. */
    data object StepConfirmed : TransactionEditUiEvent
    /** 고칠 단계를 바로 연다(위쪽 금액 줄, 목록의 각 줄). */
    data class StepOpened(val step: EntryStep) : TransactionEditUiEvent
    data object StepBack : TransactionEditUiEvent
    /** 기타 설정의 '기본값으로'. 연말정산은 따로 되돌린다([TaxAutoSelected]). */
    data object ExtrasReset : TransactionEditUiEvent
    data class TypeSelected(val type: EntryType) : TransactionEditUiEvent
    data class Digits(val digits: String) : TransactionEditUiEvent
    data object Backspace : TransactionEditUiEvent
    /** 빠른 입력 버튼(+1만 등): 지금 금액에 [amount]원을 더한다. */
    data class QuickAdd(val amount: Long) : TransactionEditUiEvent
    /** 카드 대금 상환의 '미상환 전액' 버튼. */
    data object FillUnpaidAmount : TransactionEditUiEvent
    data object AmountClicked : TransactionEditUiEvent
    data object KeypadDone : TransactionEditUiEvent
    data class DateSelected(val date: LocalDate) : TransactionEditUiEvent
    /** 지출에서 계좌를 고르면 카드 결제가 풀린다. */
    data class AccountSelected(val accountId: String) : TransactionEditUiEvent
    data class CardSelected(val cardId: String) : TransactionEditUiEvent
    data class OverrideSelected(val override: PerformanceOverride) : TransactionEditUiEvent
    data class ExclusionToggled(val type: ExclusionType) : TransactionEditUiEvent
    data class TaxTreatmentSelected(val treatment: TaxTreatment) : TransactionEditUiEvent
    /** 고른 연말정산 종류를 버리고 내용과 카테고리로 다시 정한다. */
    data object TaxAutoSelected : TransactionEditUiEvent
    data class CashReceiptChanged(val received: Boolean) : TransactionEditUiEvent
    data class LinkTaxToCategoryChanged(val linked: Boolean) : TransactionEditUiEvent
    data class ToAccountSelected(val accountId: String) : TransactionEditUiEvent
    data class CategorySelected(val categoryId: String) : TransactionEditUiEvent
    data class DescriptionChanged(val value: String) : TransactionEditUiEvent
    data class MemoChanged(val value: String) : TransactionEditUiEvent
    data class ExcludedFromStatsChanged(val excluded: Boolean) : TransactionEditUiEvent
    /** 카테고리 목록 끝 '+ 추가' 칸. 저장하면 새 카테고리를 바로 고른다. */
    data object AddCategoryClicked : TransactionEditUiEvent
    data class NewCategoryNameChanged(val name: String) : TransactionEditUiEvent
    data class NewCategoryIconChanged(val icon: CategoryIcon) : TransactionEditUiEvent
    data object NewCategorySave : TransactionEditUiEvent
    data object NewCategoryDismissed : TransactionEditUiEvent
    data object Save : TransactionEditUiEvent
    data object Delete : TransactionEditUiEvent
    data object DeleteBlockedDismissed : TransactionEditUiEvent
}

class TransactionEditViewModel(
    private val args: TransactionEditArgs,
    private val getToday: GetTodayUseCase,
    private val getTransaction: GetTransactionUseCase,
    private val getRefundableAmount: GetRefundableAmountUseCase,
    private val getPerformanceTag: GetPerformanceTagUseCase,
    private val observeReferenceData: ObserveLedgerReferenceDataUseCase,
    private val submitTransaction: SubmitTransactionUseCase,
    private val deleteTransaction: DeleteTransactionUseCase,
    private val saveCategory: SaveCategoryUseCase,
    private val taxPurposes: TaxPurposeReaderSource,
    private val setCategoryTaxRule: SetCategoryTaxRuleUseCase,
    private val cardPaymentSuggestions: CardPaymentSuggestions,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionEditUiState(isEdit = args.transactionId != null))
    val uiState: StateFlow<TransactionEditUiState> = _uiState.asStateFlow()

    private var reference: LedgerReferenceData? = null

    /** 수정·복사 대상에 원래 연결된 계좌·카테고리(비활성이어도 목록에 남긴다). */
    private var linkedAccountIds: Set<String> = emptySet()
    private var linkedCategoryId: String? = null
    private var linkedCardId: String? = null

    private var taxReader: TaxPurposeReader = TaxPurposeReader.Empty

    /** 수정·복사할 지출의 처음 값. '자동으로 다시 고르기'를 누르면 비운다. */
    private var taxOrigin: TaxOrigin? = null

    /** 새 지출에 지난번 결제수단을 미리 고를지. 사용자가 직접 고르면 더는 바꾸지 않는다. */
    private var suggestsPayment = args == TransactionEditArgs(date = args.date)

    init {
        viewModelScope.launch {
            loadInitial()
            launch {
                taxPurposes.observe(args.transactionId).collect { reader ->
                    taxReader = reader
                    _uiState.update(::withTax)
                }
            }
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
                if (state.cardId != null) {
                    val tag = getPerformanceTag(source.id)
                    state = state.copy(performanceOverride = tag.override, exclusions = tag.exclusions)
                }
                if (isCopy) state = state.copy(date = args.date ?: today)
                state = state.copy(entryStep = EntryStep.SUMMARY, startsFromSummary = true)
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
            args.payCardId != null -> {
                val suggestion = cardPaymentSuggestions.suggest(args.payCardId)
                if (suggestion == null) {
                    _uiState.update { it.copy(isLoading = false, notFound = true) }
                    return
                }
                linkedCardId = args.payCardId
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        type = EntryType.CARD_PAYMENT,
                        date = suggestion.date,
                        amountText = suggestion.amount?.let { amount -> AmountInput.sanitize(amount.toString()) }.orEmpty(),
                        accountId = suggestion.accountId,
                        cardId = args.payCardId,
                        cardPaymentSuggestion = suggestion,
                        // 금액이 채워져 있으면 확인하고 바로 저장할 수 있게 키패드를 접어 둔다.
                        keypadVisible = suggestion.amount == null,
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
            excludedFromStats = source.excludedFromStats,
        )
        return when (source) {
            is Transaction.Expense -> {
                val payment = source.payment
                val accountId = (payment as? PaymentMethod.Account)?.accountId
                val cardId = when (payment) {
                    is PaymentMethod.Account -> null
                    is PaymentMethod.CheckCard -> payment.cardId
                    is PaymentMethod.CreditCard -> payment.cardId
                }
                linkedAccountIds = setOfNotNull(accountId)
                linkedCategoryId = source.categoryId
                linkedCardId = cardId
                base.copy(
                    type = EntryType.EXPENSE,
                    accountId = accountId,
                    cardId = cardId,
                    categoryId = source.categoryId,
                    storedTax = source.taxTreatment,
                    cashReceipt = cardId == null && source.taxTreatment.isCardUsage,
                ).also { taxOrigin = TaxOrigin(it, source.taxTreatment) }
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
            is Transaction.CardPayment -> {
                linkedAccountIds = setOf(source.accountId)
                linkedCardId = source.cardId
                base.copy(type = EntryType.CARD_PAYMENT, accountId = source.accountId, cardId = source.cardId)
            }
        }
    }

    private fun applyReference(state: TransactionEditUiState, data: LedgerReferenceData): TransactionEditUiState {
        val recent = data.recent
        val accounts = data.accounts
            .filter { it.isActive || it.id in linkedAccountIds }
            .sortedBy { recent.accountIds.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        val categoryType = state.type.categoryType
        val categories = data.categories
            .filter { it.type == categoryType && (it.isActive || it.id == linkedCategoryId) }
        val cards = data.cards.filter { it.isActive || it.id == linkedCardId }
        // 새 지출은 지난번에 쓴 카드나 계좌를 미리 고른다. 그 결제수단을 더는 쓰지 않으면 아래 기본 계좌로 둔다.
        val lastPayment = recent.expensePayment.takeIf { suggestsPayment && state.type == EntryType.EXPENSE }
        val lastCardId = when (lastPayment) {
            is PaymentMethod.CheckCard -> lastPayment.cardId
            is PaymentMethod.CreditCard -> lastPayment.cardId
            is PaymentMethod.Account, null -> null
        }?.takeIf { id -> cards.any { it.id == id } }
        val lastAccountId = (lastPayment as? PaymentMethod.Account)?.accountId?.takeIf { id -> accounts.any { it.id == id } }
        // 새 거래는 최근 쓴 계좌(없으면 첫 계좌)를 미리 고른다.
        val accountId = lastAccountId ?: state.accountId ?: if (!state.isEdit && state.type in TransactionEditUiState.TAB_TYPES) {
            accounts.firstOrNull()?.id
        } else {
            null
        }
        // 카드에 등록한 출금 계좌가 비활성이면 새 상환에 쓸 수 없으니 직접 고르게 한다.
        val selectable = state.cardPaymentSuggestion == null || accounts.any { it.id == accountId }
        return state.copy(
            accounts = accounts,
            cards = cards,
            categories = categories,
            accountId = accountId.takeIf { selectable },
            cardId = if (suggestsPayment) lastCardId else state.cardId,
            isPaymentSuggested = lastCardId != null || lastAccountId != null,
        )
    }

    /** 지금 내용·카테고리·결제수단으로 연말정산 짐작을 다시 맞춘다. 직접 고른 값은 건드리지 않는다. */
    private fun withTax(state: TransactionEditUiState): TransactionEditUiState {
        if (state.type != EntryType.EXPENSE) return state
        val next = state.copy(
            categoryTaxRules = taxReader.categoryRules,
            taxGuess = taxReader.guess(state.description, state.categoryId),
            storedTax = taxOrigin?.let { it.treatment.takeIf { _ -> keepsStoredTax(it, state) } },
        )
        val saved = next.savedTaxTreatment
        return next.copy(
            // 현금 지출의 '빼기'는 현금영수증이 없다는 뜻일 수 있어 기억하지 않는다(TaxPurposeHistory).
            remembersTaxPick = next.taxPick != null && (next.paidByCard || saved != TaxTreatment.EXCLUDE) &&
                TaxPurposeSuggester.remembers(next.description, saved),
        )
    }

    /**
     * 저장된 값을 짐작보다 앞세울지. 고치는 기록이 열기만 해도 바뀌는 일이 없어야 한다.
     *
     * - 고르지 않은 기록은 연말정산과 관계있는 값이 그대로인 동안. 복사는 새 기록이라 바로 짐작한다.
     * - 고른 기록은 저장된 값이 짐작과 다르면(사용자가 고른 것이다) 계속.
     */
    private fun keepsStoredTax(origin: TaxOrigin, state: TransactionEditUiState): Boolean =
        if (origin.treatment == TaxTreatment.AUTO) {
            args.transactionId != null && origin == TaxOrigin(state, origin.treatment)
        } else {
            with(origin) { taxReader.treatmentFor(description, categoryId, paidByCard, cashReceipt) } != origin.treatment
        }

    private data class TaxOrigin(
        val treatment: TaxTreatment,
        val description: String,
        val categoryId: String?,
        val paidByCard: Boolean,
        val cashReceipt: Boolean,
    ) {
        constructor(state: TransactionEditUiState, treatment: TaxTreatment) :
            this(treatment, state.description, state.categoryId, state.paidByCard, state.cashReceipt)
    }

    fun onEvent(event: TransactionEditUiEvent) {
        handle(event)
        if (event.changesForm) _uiState.update { withTax(it).copy(isDirty = true) }
    }

    private fun handle(event: TransactionEditUiEvent) {
        when (event) {
            is TransactionEditUiEvent.TypeConfirmed -> confirmType(event.type)
            TransactionEditUiEvent.StepConfirmed -> confirmStep()
            is TransactionEditUiEvent.StepOpened -> _uiState.update { it.copy(entryStep = event.step) }
            TransactionEditUiEvent.StepBack -> _uiState.update { if (it.canStepBack) it.copy(entryStep = it.previousStep()) else it }
            TransactionEditUiEvent.ExtrasReset -> _uiState.update { it.withDefaultExtras() }
            is TransactionEditUiEvent.TypeSelected -> changeType(event.type)
            is TransactionEditUiEvent.Digits -> _uiState.update {
                it.copy(amountText = AmountInput.append(it.amountText, event.digits), missing = it.missing - TransactionFormField.AMOUNT)
            }
            TransactionEditUiEvent.Backspace -> _uiState.update { it.copy(amountText = AmountInput.backspace(it.amountText)) }
            is TransactionEditUiEvent.QuickAdd -> _uiState.update {
                it.copy(amountText = AmountInput.add(it.amountText, event.amount), missing = it.missing - TransactionFormField.AMOUNT)
            }
            TransactionEditUiEvent.FillUnpaidAmount -> _uiState.update {
                val unpaid = it.cardPaymentSuggestion?.unpaidAmount?.takeIf { amount -> amount > 0 } ?: return@update it
                it.copy(
                    amountText = AmountInput.sanitize(unpaid.toString()),
                    keypadVisible = false,
                    missing = it.missing - TransactionFormField.AMOUNT,
                )
            }
            TransactionEditUiEvent.AmountClicked -> _uiState.update { it.copy(keypadVisible = true) }
            TransactionEditUiEvent.KeypadDone -> _uiState.update { it.copy(keypadVisible = false) }
            is TransactionEditUiEvent.DateSelected -> _uiState.update { it.copy(date = event.date, errors = emptyList()) }
            is TransactionEditUiEvent.AccountSelected -> {
                if (_uiState.value.type == EntryType.EXPENSE) suggestsPayment = false
                _uiState.update {
                    it.copy(
                        accountId = event.accountId,
                        cardId = it.cardId.takeIf { _ -> it.type == EntryType.CARD_PAYMENT },
                        isPaymentSuggested = false,
                        missing = it.missing - TransactionFormField.ACCOUNT,
                        errors = emptyList(),
                    )
                }
            }
            is TransactionEditUiEvent.CardSelected -> {
                if (_uiState.value.type != EntryType.EXPENSE) return
                suggestsPayment = false
                _uiState.update {
                    it.copy(
                        cardId = event.cardId,
                        isPaymentSuggested = false,
                        missing = it.missing - TransactionFormField.ACCOUNT,
                        errors = emptyList(),
                    )
                }
            }
            is TransactionEditUiEvent.OverrideSelected -> _uiState.update { it.copy(performanceOverride = event.override) }
            is TransactionEditUiEvent.ExclusionToggled -> _uiState.update {
                val exclusions = if (event.type in it.exclusions) it.exclusions - event.type else it.exclusions + event.type
                it.copy(exclusions = exclusions)
            }
            is TransactionEditUiEvent.CashReceiptChanged -> _uiState.update { it.copy(cashReceipt = event.received) }
            is TransactionEditUiEvent.LinkTaxToCategoryChanged -> _uiState.update { it.copy(linksTaxToCategory = event.linked) }
            is TransactionEditUiEvent.TaxTreatmentSelected -> _uiState.update {
                it.copy(
                    taxPick = event.treatment,
                    linksTaxToCategory = it.linksTaxToCategory && event.treatment != it.defaultTaxPurpose,
                )
            }
            TransactionEditUiEvent.TaxAutoSelected -> {
                taxOrigin = null
                _uiState.update { it.copy(taxPick = null, linksTaxToCategory = false) }
            }
            is TransactionEditUiEvent.ToAccountSelected -> _uiState.update {
                it.copy(toAccountId = event.accountId, missing = it.missing - TransactionFormField.TO_ACCOUNT, errors = emptyList())
            }
            is TransactionEditUiEvent.CategorySelected -> _uiState.update {
                it.copy(
                    categoryId = event.categoryId,
                    keypadVisible = false,
                    // '이 카테고리는 항상'은 보고 고른 카테고리에만 적용한다.
                    linksTaxToCategory = it.linksTaxToCategory && it.categoryId == event.categoryId,
                    missing = it.missing - TransactionFormField.CATEGORY,
                    errors = emptyList(),
                )
            }
            is TransactionEditUiEvent.DescriptionChanged -> _uiState.update { it.copy(description = event.value) }
            is TransactionEditUiEvent.MemoChanged -> _uiState.update { it.copy(memo = event.value) }
            is TransactionEditUiEvent.ExcludedFromStatsChanged -> _uiState.update { it.copy(excludedFromStats = event.excluded) }
            TransactionEditUiEvent.AddCategoryClicked -> _uiState.update {
                if (it.canAddCategory) it.copy(newCategory = CategoryEditor(categoryId = null, name = "")) else it
            }
            is TransactionEditUiEvent.NewCategoryNameChanged ->
                _uiState.update { it.copy(newCategory = it.newCategory?.copy(name = event.name, error = null)) }
            is TransactionEditUiEvent.NewCategoryIconChanged ->
                _uiState.update { it.copy(newCategory = it.newCategory?.copy(icon = event.icon)) }
            TransactionEditUiEvent.NewCategorySave -> saveNewCategory()
            TransactionEditUiEvent.NewCategoryDismissed -> _uiState.update { it.copy(newCategory = null) }
            TransactionEditUiEvent.Save -> save()
            TransactionEditUiEvent.Delete -> delete()
            TransactionEditUiEvent.DeleteBlockedDismissed -> _uiState.update { it.copy(deleteBlockedByRefunds = null) }
        }
    }

    private fun changeType(type: EntryType) {
        val state = _uiState.value
        if (!state.canChangeType || type !in TransactionEditUiState.TAB_TYPES || type == state.type) return
        val next = state.copy(
            type = type,
            categoryId = null,
            toAccountId = null,
            cardId = null,
            performanceOverride = PerformanceOverride.AUTO,
            exclusions = emptySet(),
            taxPick = null,
            cashReceipt = false,
            linksTaxToCategory = false,
            missing = emptySet(),
            errors = emptyList(),
        )
        _uiState.value = withTax(reference?.let { applyReference(next, it) } ?: next)
    }

    private fun confirmType(type: EntryType) {
        if (type !in TransactionEditUiState.STEP_TYPES || _uiState.value.step != EntryStep.AMOUNT) return
        if (_uiState.value.amount <= 0) {
            _uiState.update { it.copy(missing = it.missing + TransactionFormField.AMOUNT) }
            return
        }
        changeType(type)
        _uiState.update { it.copy(entryStep = EntryStep.DETAIL) }
    }

    private fun confirmStep() {
        val state = _uiState.value
        val missing = when (state.step) {
            EntryStep.AMOUNT -> TransactionFormField.AMOUNT.takeIf { state.amount <= 0 }
            EntryStep.DETAIL -> TransactionFormField.CATEGORY.takeIf { state.categoryId == null }
            EntryStep.PAYMENT, EntryStep.SUMMARY, EntryStep.FORM -> null
        }
        when {
            missing != null -> _uiState.update { it.copy(missing = it.missing + missing) }
            state.isLastStep -> save()
            state.startsFromSummary -> _uiState.update { it.copy(entryStep = EntryStep.SUMMARY) }
            state.step == EntryStep.DETAIL -> _uiState.update { it.copy(entryStep = EntryStep.PAYMENT) }
        }
    }

    private fun saveNewCategory() {
        val state = _uiState.value
        val editor = state.newCategory ?: return
        val type = state.type.categoryType ?: return
        if (editor.isSaving) return
        _uiState.update { it.copy(newCategory = editor.copy(isSaving = true)) }
        viewModelScope.launch {
            val result = saveCategory(CategoryInput(id = null, name = editor.name, type = type, icon = editor.icon))
            _uiState.update {
                when (result) {
                    // 목록은 참조 데이터가 바뀌면 다시 채워진다. 새 카테고리를 바로 고른다.
                    is SaveCategoryResult.Saved -> withTax(
                        it.copy(
                            newCategory = null,
                            isDirty = true,
                            categoryId = result.categoryId,
                            linksTaxToCategory = false,
                            keypadVisible = false,
                            missing = it.missing - TransactionFormField.CATEGORY,
                        ),
                    )
                    is SaveCategoryResult.Invalid -> it.copy(newCategory = editor.copy(error = result.error, isSaving = false))
                    SaveCategoryResult.NotFound -> it.copy(newCategory = null)
                }
            }
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.isReadOnly) return
        val date = state.date ?: return
        val form = when (state.type) {
            EntryType.EXPENSE -> TransactionForm.Expense(
                amount = state.amount,
                date = date,
                accountId = state.accountId,
                categoryId = state.categoryId,
                description = state.description,
                memo = state.memo,
                cardId = state.cardId,
                tag = if (state.cardId != null) state.performanceTag else PerformanceTag.None,
                excludedFromStats = state.excludedFromStats,
                taxTreatment = state.savedTaxTreatment,
            )
            EntryType.INCOME -> TransactionForm.Income(
                state.amount, date, state.accountId, state.categoryId, state.description, state.memo, state.excludedFromStats,
            )
            EntryType.TRANSFER -> TransactionForm.Transfer(state.amount, date, state.accountId, state.toAccountId, state.description, state.memo)
            EntryType.REFUND -> {
                val originalId = state.refundOriginal?.id ?: return
                TransactionForm.Refund(state.amount, date, originalId, state.description, state.memo)
            }
            EntryType.CARD_PAYMENT -> {
                val cardId = state.cardId ?: return
                TransactionForm.CardPayment(state.amount, date, state.accountId, cardId, state.description, state.memo)
            }
            EntryType.ADJUSTMENT -> return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = submitTransaction(args.transactionId, form)
            if (result is SubmitTransactionResult.Saved && state.type == EntryType.EXPENSE && state.linksTaxToCategory) {
                state.categoryId?.takeIf { state.canLinkTaxToCategory }?.let { setCategoryTaxRule(it, state.taxPurpose) }
            }
            _uiState.update {
                when (result) {
                    is SubmitTransactionResult.Saved -> it.copy(isSaving = false, isDone = true)
                    is SubmitTransactionResult.Missing -> it.copy(
                        isSaving = false,
                        missing = result.fields,
                        entryStep = it.stepOf(result.fields) ?: it.entryStep,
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

private fun TransactionEditUiState.withDefaultExtras(): TransactionEditUiState = copy(
    performanceOverride = PerformanceOverride.AUTO,
    exclusions = emptySet(),
    excludedFromStats = false,
    memo = "",
)

private fun TransactionEditUiState.previousStep(): EntryStep = when {
    startsFromSummary -> EntryStep.SUMMARY
    step == EntryStep.PAYMENT -> EntryStep.DETAIL
    else -> EntryStep.AMOUNT
}

/** 빠진 값을 채울 수 있는 첫 단계. */
private fun TransactionEditUiState.stepOf(missing: Set<TransactionFormField>): EntryStep? = when {
    TransactionFormField.AMOUNT in missing -> EntryStep.AMOUNT
    TransactionFormField.CATEGORY in missing -> EntryStep.DETAIL
    TransactionFormField.ACCOUNT in missing -> if (type == EntryType.INCOME) EntryStep.DETAIL else EntryStep.PAYMENT
    else -> null
}

/** 유형별 카테고리 종류. 이체는 카테고리가 없고, 환불은 원거래 카테고리를 쓴다. */
val EntryType.categoryType: CategoryType?
    get() = when (this) {
        EntryType.EXPENSE -> CategoryType.EXPENSE
        EntryType.INCOME -> CategoryType.INCOME
        EntryType.TRANSFER, EntryType.REFUND, EntryType.CARD_PAYMENT, EntryType.ADJUSTMENT -> null
    }

/** 입력 값을 바꾸는 이벤트인지. 단계 이동·키패드 열고 닫기·저장·삭제·안내 닫기는 입력이 아니다. */
private val TransactionEditUiEvent.changesForm: Boolean
    get() = when (this) {
        is TransactionEditUiEvent.TypeConfirmed,
        TransactionEditUiEvent.StepConfirmed,
        is TransactionEditUiEvent.StepOpened,
        TransactionEditUiEvent.StepBack,
        TransactionEditUiEvent.AmountClicked,
        TransactionEditUiEvent.KeypadDone,
        TransactionEditUiEvent.Save,
        TransactionEditUiEvent.Delete,
        TransactionEditUiEvent.DeleteBlockedDismissed,
        TransactionEditUiEvent.AddCategoryClicked,
        is TransactionEditUiEvent.NewCategoryNameChanged,
        is TransactionEditUiEvent.NewCategoryIconChanged,
        TransactionEditUiEvent.NewCategorySave,
        TransactionEditUiEvent.NewCategoryDismissed,
        -> false
        TransactionEditUiEvent.ExtrasReset,
        is TransactionEditUiEvent.TypeSelected,
        is TransactionEditUiEvent.Digits,
        TransactionEditUiEvent.Backspace,
        is TransactionEditUiEvent.QuickAdd,
        TransactionEditUiEvent.FillUnpaidAmount,
        is TransactionEditUiEvent.DateSelected,
        is TransactionEditUiEvent.AccountSelected,
        is TransactionEditUiEvent.CardSelected,
        is TransactionEditUiEvent.OverrideSelected,
        is TransactionEditUiEvent.ExclusionToggled,
        is TransactionEditUiEvent.TaxTreatmentSelected,
        TransactionEditUiEvent.TaxAutoSelected,
        is TransactionEditUiEvent.CashReceiptChanged,
        is TransactionEditUiEvent.LinkTaxToCategoryChanged,
        is TransactionEditUiEvent.ToAccountSelected,
        is TransactionEditUiEvent.CategorySelected,
        is TransactionEditUiEvent.DescriptionChanged,
        is TransactionEditUiEvent.MemoChanged,
        is TransactionEditUiEvent.ExcludedFromStatsChanged,
        -> true
    }
