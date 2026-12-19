package io.github.chsssssss.moneybook.feature.savings.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.core.util.RateInput
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestEstimate
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.feature.savings.domain.service.SavingsEngine
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.EstimateSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsAccountOptionsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.RegisterSavingsResult
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.RegisterSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsInput
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsInputError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** 숫자로 읽지 못한 입력 칸. */
enum class SavingsField { INITIAL_AMOUNT, MONTHLY_AMOUNT, PAYMENT_DAY, RATE, OPENING_BALANCE }

/**
 * 예적금 등록 화면 상태. 금액·납입일·금리는 입력 중 문자열로 들고 있다가 저장·미리보기 때 읽는다.
 * - 정기예금: 가입 금액만 쓴다(월 납입 0원).
 * - 정기적금: 가입 금액 칸이 없다. 첫 회는 가입일에 월 납입액만큼 넣은 것으로 본다(가입 금액 = 월 납입액).
 * 만기 입금 계좌는 만기·해지 화면에서 고른다(등록 때는 비워 둔다).
 */
data class SavingsEditUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val institution: String = "",
    val type: SavingsType = SavingsType.INSTALLMENT_SAVINGS,
    val initialAmountText: String = "",
    val monthlyAmountText: String = "",
    val paymentDayText: String = "",
    val startDate: LocalDate? = null,
    val maturityDate: LocalDate? = null,
    val rateText: String = "",
    val interestMethod: InterestMethod = InterestMethod.SIMPLE,
    val taxType: TaxType = TaxType.GENERAL,
    val openingBalanceText: String = "",
    val withdrawalAccountId: String? = null,
    val recordInitialTransfer: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val estimate: InterestEstimate? = null,
    val invalidFields: Set<SavingsField> = emptySet(),
    val errors: List<SavingsInputError> = emptyList(),
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    val hasMonthlyPayment: Boolean get() = type != SavingsType.FIXED_DEPOSIT

    /** 가입 금액 칸은 정기예금에만 보인다. */
    val hasInitialAmountField: Boolean get() = !hasMonthlyPayment

    /** 납입 계좌는 월 납입이 있거나 가입일 이체를 기록할 때만 쓴다. */
    val needsPaymentAccount: Boolean get() = hasMonthlyPayment || recordInitialTransfer
}

sealed interface SavingsEditUiEvent {
    data class NameChanged(val value: String) : SavingsEditUiEvent
    data class InstitutionChanged(val value: String) : SavingsEditUiEvent
    data class TypeSelected(val type: SavingsType) : SavingsEditUiEvent
    data class InitialAmountChanged(val value: String) : SavingsEditUiEvent
    data class MonthlyAmountChanged(val value: String) : SavingsEditUiEvent
    data class PaymentDayChanged(val value: String) : SavingsEditUiEvent
    data class StartDateSelected(val date: LocalDate) : SavingsEditUiEvent
    data class MaturityDateSelected(val date: LocalDate) : SavingsEditUiEvent
    data class TermSelected(val months: Int) : SavingsEditUiEvent
    data class RateChanged(val value: String) : SavingsEditUiEvent
    data class InterestMethodSelected(val method: InterestMethod) : SavingsEditUiEvent
    data class TaxTypeSelected(val taxType: TaxType) : SavingsEditUiEvent
    data class OpeningBalanceChanged(val value: String) : SavingsEditUiEvent
    data class WithdrawalAccountSelected(val accountId: String) : SavingsEditUiEvent
    data class RecordInitialTransferChanged(val value: Boolean) : SavingsEditUiEvent
    data object Save : SavingsEditUiEvent
}

class SavingsEditViewModel(
    observeAccountOptions: ObserveSavingsAccountOptionsUseCase,
    private val estimateSavings: EstimateSavingsUseCase,
    private val registerSavings: RegisterSavingsUseCase,
    getToday: GetTodayUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        getToday().let { today ->
            SavingsEditUiState(
                startDate = today,
                maturityDate = today.plus(DatePeriod(months = DEFAULT_TERM_MONTHS)),
                paymentDayText = defaultPaymentDay(today),
            )
        },
    )
    val uiState: StateFlow<SavingsEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeAccountOptions().collect { accounts ->
                _uiState.update { state ->
                    val firstId = accounts.firstOrNull()?.id
                    state.copy(
                        isLoading = false,
                        accounts = accounts,
                        withdrawalAccountId = state.withdrawalAccountId?.takeIf { id -> accounts.any { it.id == id } } ?: firstId,
                    )
                }
            }
        }
    }

    fun onEvent(event: SavingsEditUiEvent) {
        when (event) {
            is SavingsEditUiEvent.NameChanged -> edit { copy(name = event.value) }
            is SavingsEditUiEvent.InstitutionChanged -> edit { copy(institution = event.value) }
            is SavingsEditUiEvent.TypeSelected -> edit { copy(type = event.type) }
            is SavingsEditUiEvent.InitialAmountChanged -> edit { copy(initialAmountText = AmountInput.sanitize(event.value, keepZero = true)) }
            is SavingsEditUiEvent.MonthlyAmountChanged -> edit { copy(monthlyAmountText = AmountInput.sanitize(event.value, keepZero = true)) }
            is SavingsEditUiEvent.PaymentDayChanged -> edit { copy(paymentDayText = event.value.filter { it in '0'..'9' }.take(2)) }
            is SavingsEditUiEvent.StartDateSelected -> edit { copy(startDate = event.date, paymentDayText = defaultPaymentDay(event.date)) }
            is SavingsEditUiEvent.MaturityDateSelected -> edit { copy(maturityDate = event.date) }
            is SavingsEditUiEvent.TermSelected -> edit { copy(maturityDate = startDate?.plus(DatePeriod(months = event.months))) }
            is SavingsEditUiEvent.RateChanged -> edit { copy(rateText = RateInput.sanitize(event.value)) }
            is SavingsEditUiEvent.InterestMethodSelected -> edit { copy(interestMethod = event.method) }
            is SavingsEditUiEvent.TaxTypeSelected -> edit { copy(taxType = event.taxType) }
            is SavingsEditUiEvent.OpeningBalanceChanged -> edit { copy(openingBalanceText = AmountInput.sanitize(event.value, keepZero = true)) }
            is SavingsEditUiEvent.WithdrawalAccountSelected -> edit { copy(withdrawalAccountId = event.accountId) }
            is SavingsEditUiEvent.RecordInitialTransferChanged -> edit { copy(recordInitialTransfer = event.value) }
            SavingsEditUiEvent.Save -> save()
        }
    }

    /** 입력을 바꾸면 오류 표시를 지우고 미리보기를 다시 계산한다. */
    private fun edit(change: SavingsEditUiState.() -> SavingsEditUiState) {
        _uiState.update { state ->
            val next = state.change().copy(errors = emptyList(), invalidFields = emptySet())
            next.copy(estimate = parse(next).terms?.let { estimateSavings(it) })
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        val parsed = parse(state)
        val terms = parsed.terms
        if (terms == null) {
            _uiState.update { it.copy(invalidFields = parsed.invalid) }
            return
        }
        val input = SavingsInput(
            name = state.name,
            institution = state.institution,
            terms = terms,
            openingBalance = parsed.openingBalance,
            withdrawalAccountId = state.withdrawalAccountId?.takeIf { state.needsPaymentAccount },
            maturityAccountId = null,
            recordInitialTransfer = state.recordInitialTransfer,
        )
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = registerSavings(input)) {
                is RegisterSavingsResult.Saved -> _uiState.update { it.copy(isSaving = false, isDone = true) }
                is RegisterSavingsResult.Invalid -> _uiState.update { it.copy(isSaving = false, errors = result.errors) }
            }
        }
    }

    private class Parsed(val terms: SavingsTerms?, val openingBalance: Long, val invalid: Set<SavingsField>)

    /** 빈 금액 칸은 0원. 숫자로 읽지 못한 칸이 있거나 날짜가 비면 [Parsed.terms]는 null. */
    private fun parse(state: SavingsEditUiState): Parsed {
        val invalid = mutableSetOf<SavingsField>()
        fun amount(text: String, field: SavingsField): Long =
            if (text.isEmpty()) 0L else AmountInput.parse(text) ?: 0L.also { invalid += field }

        val monthly = if (state.hasMonthlyPayment) amount(state.monthlyAmountText, SavingsField.MONTHLY_AMOUNT) else 0L
        val initial = if (state.hasInitialAmountField) amount(state.initialAmountText, SavingsField.INITIAL_AMOUNT) else monthly
        val opening = amount(state.openingBalanceText, SavingsField.OPENING_BALANCE)
        val paymentDay = if (monthly > 0) {
            state.paymentDayText.toIntOrNull() ?: 0.also { invalid += SavingsField.PAYMENT_DAY }
        } else {
            0
        }
        val rate = RateInput.parseBp(state.rateText) ?: 0.also { invalid += SavingsField.RATE }
        val start = state.startDate
        val maturity = state.maturityDate
        val terms = if (invalid.isEmpty() && start != null && maturity != null) {
            SavingsTerms(
                type = state.type,
                initialAmount = initial,
                monthlyAmount = monthly,
                paymentDay = paymentDay,
                startDate = start,
                maturityDate = maturity,
                annualRateBp = rate,
                interestMethod = state.interestMethod,
                taxType = state.taxType,
            )
        } else {
            null
        }
        return Parsed(terms, opening, invalid)
    }

    companion object {
        const val DEFAULT_TERM_MONTHS = 12

        /** 납입일 기본값 = 가입일의 날짜. 29~31일이면 28일(납입일은 1~28). */
        fun defaultPaymentDay(startDate: LocalDate): String = minOf(startDate.day, SavingsEngine.MAX_PAYMENT_DAY).toString()
        val TERM_CHOICES = listOf(6, 12, 24, 36)
    }
}
