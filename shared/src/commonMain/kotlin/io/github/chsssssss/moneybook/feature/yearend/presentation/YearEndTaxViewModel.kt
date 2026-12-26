package io.github.chsssssss.moneybook.feature.yearend.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxSavingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.GetYearEndTaxSettingUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveYearEndTaxUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveTaxReceiptUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class YearEndTaxArgs(val year: Int)

/** 지난해 원천징수영수증에서 옮겨 적는 칸. */
enum class ReceiptField { TAXABLE_BASE, DETERMINED_TAX, RENT_CREDIT }

/** @property values 칸 → 입력한 숫자. 비운 칸은 없다. */
data class ReceiptForm(
    val values: Map<ReceiptField, String> = emptyMap(),
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
) {
    val canSave: Boolean get() = isDirty && !isSaving && ReceiptField.TAXABLE_BASE in values
}

/** '줄어드는 세금 보기' 줄. [form]이 있으면 입력 중이다. */
data class TaxSavingUiState(val isExpanded: Boolean = false, val form: ReceiptForm? = null)

data class YearEndTaxUiState(
    val year: Int,
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val summary: YearEndTaxSummary? = null,
    /** 연말정산 종류를 확인할 지출 수. */
    val reviewCount: Int = 0,
    val saving: TaxSavingUiState = TaxSavingUiState(),
) {
    val hasUnsavedChanges: Boolean get() = saving.form?.isDirty == true
}

sealed interface YearEndTaxUiEvent {
    data object PreviousYear : YearEndTaxUiEvent
    data object NextYear : YearEndTaxUiEvent

    /** '줄어드는 세금 보기'를 펼치거나 접는다. 접어도 입력하던 값은 남는다. */
    data object SavingToggled : YearEndTaxUiEvent
    data object ReceiptEditStarted : YearEndTaxUiEvent
    data class ReceiptChanged(val field: ReceiptField, val value: String) : YearEndTaxUiEvent
    data object ReceiptSaved : YearEndTaxUiEvent
}

/** 연말정산 화면: 고른 해의 사용액과 예상 공제액. 계산은 도메인 엔진이 한다. */
@OptIn(ExperimentalCoroutinesApi::class)
class YearEndTaxViewModel(
    args: YearEndTaxArgs,
    private val observeYearEndTax: ObserveYearEndTaxUseCase,
    private val observeTaxReview: ObserveTaxReviewUseCase,
    private val getSetting: GetYearEndTaxSettingUseCase,
    private val saveReceipt: SaveTaxReceiptUseCase,
) : ViewModel() {
    private val year = MutableStateFlow(args.year)
    private val saving = MutableStateFlow(TaxSavingUiState())

    val uiState: StateFlow<YearEndTaxUiState> =
        year.flatMapLatest { selected ->
            combine(observeYearEndTax(selected), observeTaxReview(selected), saving) { summary, review, saving ->
                YearEndTaxUiState(
                    selected,
                    isLoading = false,
                    summary = summary,
                    reviewCount = review.sumOf { it.transactionIds.size },
                    saving = saving.copy(isExpanded = saving.isExpanded && !(needsReceipt(summary) && saving.form == null)),
                )
            }
                .catch { emit(YearEndTaxUiState(selected, isLoading = false, isError = true)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YearEndTaxUiState(args.year))

    fun onEvent(event: YearEndTaxUiEvent) {
        when (event) {
            YearEndTaxUiEvent.PreviousYear -> moveYear(-1)
            YearEndTaxUiEvent.NextYear -> moveYear(1)
            YearEndTaxUiEvent.SavingToggled -> toggleSaving()
            YearEndTaxUiEvent.ReceiptEditStarted -> startReceiptEdit()
            is YearEndTaxUiEvent.ReceiptChanged -> changeReceipt(event.field, event.value)
            YearEndTaxUiEvent.ReceiptSaved -> save()
        }
    }

    private fun moveYear(offset: Int) {
        saving.value = TaxSavingUiState()
        year.update { it + offset }
    }

    private fun toggleSaving() {
        val expand = !uiState.value.saving.isExpanded
        saving.update { it.copy(isExpanded = expand, form = it.form?.takeIf { form -> form.isDirty || form.isSaving }) }
        if (expand && saving.value.form == null && needsReceipt(uiState.value.summary)) startReceiptEdit()
    }

    /** 보여 줄 금액이 아직 없어 펼치면 바로 입력 칸이 나온다. */
    private fun needsReceipt(summary: YearEndTaxSummary?): Boolean = summary?.taxSaving == TaxSavingResult.ReceiptMissing

    private fun startReceiptEdit() {
        val selected = year.value
        viewModelScope.launch {
            val setting = getSetting(selected)
            if (year.value != selected) return@launch
            val values = buildMap {
                setting?.taxableBase?.let { put(ReceiptField.TAXABLE_BASE, it.toString()) }
                setting?.determinedTax?.let { put(ReceiptField.DETERMINED_TAX, it.toString()) }
                setting?.previousRentCredit?.let { put(ReceiptField.RENT_CREDIT, it.toString()) }
            }
            saving.update { if (it.isExpanded && it.form == null) it.copy(form = ReceiptForm(values)) else it }
        }
    }

    private fun changeReceipt(field: ReceiptField, value: String) = saving.update {
        val form = it.form ?: return@update it
        val text = AmountInput.sanitize(value, keepZero = true)
        it.copy(form = form.copy(values = if (text.isEmpty()) form.values - field else form.values + (field to text), isDirty = true))
    }

    private fun save() {
        val form = saving.value.form ?: return
        if (!form.canSave) return
        val selected = year.value
        fun amount(field: ReceiptField): Long? = form.values[field]?.let(AmountInput::parse)
        saving.update { it.copy(form = form.copy(isSaving = true)) }
        viewModelScope.launch {
            saveReceipt(selected, amount(ReceiptField.TAXABLE_BASE), amount(ReceiptField.DETERMINED_TAX), amount(ReceiptField.RENT_CREDIT))
            if (year.value == selected) saving.update { it.copy(form = null) }
        }
    }
}
