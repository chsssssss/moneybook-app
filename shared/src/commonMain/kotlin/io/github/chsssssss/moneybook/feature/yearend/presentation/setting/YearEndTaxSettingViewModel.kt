package io.github.chsssssss.moneybook.feature.yearend.presentation.setting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.core.util.RateInput
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.GetYearEndTaxSettingUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveYearEndTaxSettingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveYearEndTaxSettingUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class YearEndTaxSettingArgs(val year: Int)

/** 기준 입력 칸. [isRate]면 퍼센트, 아니면 원. */
enum class TaxField(val isRate: Boolean) {
    TOTAL_SALARY(false),
    MINIMUM_RATE(true),
    CREDIT_RATE(true),
    DEBIT_RATE(true),
    TRANSPORT_RATE(true),
    CULTURE_RATE(true),
    MARKET_RATE(true),
    BASE_LIMIT(false),
    EXTRA_LIMIT(false),
    SUBSCRIPTION_RATE(true),
    SUBSCRIPTION_LIMIT(false),
    RENT_RATE(true),
    RENT_LIMIT(false),
    LEASE_LOAN_RATE(true),
    HOUSING_LIMIT(false),
}

/** @property values 칸 → 입력 문자열. 비운 칸은 없다. */
data class YearEndTaxSettingUiState(
    val year: Int,
    val isLoading: Boolean = true,
    val values: Map<TaxField, String> = emptyMap(),
    val errors: Set<TaxField> = emptySet(),
    /** 지난해 기준이 있으면 불러오기 버튼을 보인다. */
    val canCopyPrevious: Boolean = false,
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    val hasUnsavedChanges: Boolean get() = isDirty && !isDone
}

sealed interface YearEndTaxSettingUiEvent {
    data class ValueChanged(val field: TaxField, val value: String) : YearEndTaxSettingUiEvent

    /** 지난해 값으로 모든 칸을 채운다. 저장하기 전에는 바뀌지 않는다. */
    data object CopyPrevious : YearEndTaxSettingUiEvent
    data object Save : YearEndTaxSettingUiEvent
}

class YearEndTaxSettingViewModel(
    private val args: YearEndTaxSettingArgs,
    private val getSetting: GetYearEndTaxSettingUseCase,
    private val saveSetting: SaveYearEndTaxSettingUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(YearEndTaxSettingUiState(args.year))
    val uiState: StateFlow<YearEndTaxSettingUiState> = _uiState.asStateFlow()

    private var previous: YearEndTaxSetting? = null

    /** 이 화면에 없는 값(원천징수영수증 숫자)을 저장할 때 지키기 위해 둔다. */
    private var saved: YearEndTaxSetting? = null

    init {
        viewModelScope.launch {
            val current = getSetting(args.year)
            saved = current
            previous = getSetting(args.year - 1)
            _uiState.update {
                it.copy(isLoading = false, values = current?.toValues().orEmpty(), canCopyPrevious = previous != null)
            }
        }
    }

    fun onEvent(event: YearEndTaxSettingUiEvent) {
        when (event) {
            is YearEndTaxSettingUiEvent.ValueChanged -> _uiState.update {
                val text = if (event.field.isRate) RateInput.sanitize(event.value) else AmountInput.sanitize(event.value, keepZero = true)
                it.copy(
                    values = if (text.isEmpty()) it.values - event.field else it.values + (event.field to text),
                    errors = it.errors - event.field,
                    isDirty = true,
                )
            }
            YearEndTaxSettingUiEvent.CopyPrevious -> previous?.let { setting ->
                _uiState.update { it.copy(values = setting.toValues(), errors = emptySet(), isDirty = true) }
            }
            YearEndTaxSettingUiEvent.Save -> save()
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        val errors = state.values.filter { (field, text) ->
            if (field.isRate) (RateInput.parseBp(text) ?: -1) !in 0..MAX_RATE_BP else AmountInput.parse(text) == null
        }.keys
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = saveSetting(state.values.toSetting(saved ?: YearEndTaxSetting(args.year)))
            _uiState.update { it.copy(isSaving = false, isDone = result == SaveYearEndTaxSettingResult.Saved) }
        }
    }

    private companion object {
        const val MAX_RATE_BP = 10_000
    }
}

private fun Map<TaxField, String>.toSetting(base: YearEndTaxSetting): YearEndTaxSetting {
    fun rate(field: TaxField): Int? = this[field]?.let(RateInput::parseBp)
    fun amount(field: TaxField): Long? = this[field]?.let(AmountInput::parse)
    return base.copy(
        totalSalary = amount(TaxField.TOTAL_SALARY),
        minimumRateBp = rate(TaxField.MINIMUM_RATE),
        creditRateBp = rate(TaxField.CREDIT_RATE),
        debitRateBp = rate(TaxField.DEBIT_RATE),
        transportRateBp = rate(TaxField.TRANSPORT_RATE),
        cultureRateBp = rate(TaxField.CULTURE_RATE),
        marketRateBp = rate(TaxField.MARKET_RATE),
        baseLimit = amount(TaxField.BASE_LIMIT),
        extraLimit = amount(TaxField.EXTRA_LIMIT),
        subscriptionRateBp = rate(TaxField.SUBSCRIPTION_RATE),
        subscriptionPaymentLimit = amount(TaxField.SUBSCRIPTION_LIMIT),
        rentRateBp = rate(TaxField.RENT_RATE),
        rentPaymentLimit = amount(TaxField.RENT_LIMIT),
        leaseLoanRateBp = rate(TaxField.LEASE_LOAN_RATE),
        housingLimit = amount(TaxField.HOUSING_LIMIT),
    )
}

private fun YearEndTaxSetting.toValues(): Map<TaxField, String> = buildMap {
    fun rate(field: TaxField, bp: Int?) { bp?.let { put(field, RateInput.format(it)) } }
    fun amount(field: TaxField, value: Long?) { value?.let { put(field, it.toString()) } }
    amount(TaxField.TOTAL_SALARY, totalSalary)
    rate(TaxField.MINIMUM_RATE, minimumRateBp)
    rate(TaxField.CREDIT_RATE, creditRateBp)
    rate(TaxField.DEBIT_RATE, debitRateBp)
    rate(TaxField.TRANSPORT_RATE, transportRateBp)
    rate(TaxField.CULTURE_RATE, cultureRateBp)
    rate(TaxField.MARKET_RATE, marketRateBp)
    amount(TaxField.BASE_LIMIT, baseLimit)
    amount(TaxField.EXTRA_LIMIT, extraLimit)
    rate(TaxField.SUBSCRIPTION_RATE, subscriptionRateBp)
    amount(TaxField.SUBSCRIPTION_LIMIT, subscriptionPaymentLimit)
    rate(TaxField.RENT_RATE, rentRateBp)
    amount(TaxField.RENT_LIMIT, rentPaymentLimit)
    rate(TaxField.LEASE_LOAN_RATE, leaseLoanRateBp)
    amount(TaxField.HOUSING_LIMIT, housingLimit)
}
