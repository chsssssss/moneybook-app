package io.github.chsssssss.moneybook.feature.savings.presentation.close

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.CloseSavingsResult
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.CloseSavingsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsAccountOptionsUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsSummaryUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseError
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseInput
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseKind
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

data class SavingsCloseArgs(val productId: String, val kind: SavingsCloseKind)

/**
 * 만기 수령·중도 해지 화면 상태.
 * 처음 값: 원금 = 계좌 잔액, 이자 = 만기면 예상 세후 이자(참고용)·해지면 빈 칸, 날짜 = 만기면 만기일·해지면 오늘,
 * 받는 계좌 = 등록한 만기 입금 계좌.
 */
data class SavingsCloseUiState(
    val kind: SavingsCloseKind,
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val summary: SavingsSummary? = null,
    val date: LocalDate? = null,
    val principalText: String = "",
    val interestText: String = "",
    val toAccountId: String? = null,
    val accounts: List<Account> = emptyList(),
    val amountInvalid: Boolean = false,
    val accountMissing: Boolean = false,
    val errors: List<SavingsCloseError> = emptyList(),
    val notActive: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
)

sealed interface SavingsCloseUiEvent {
    data class DateSelected(val date: LocalDate) : SavingsCloseUiEvent
    data class PrincipalChanged(val value: String) : SavingsCloseUiEvent
    data class InterestChanged(val value: String) : SavingsCloseUiEvent
    data class AccountSelected(val accountId: String) : SavingsCloseUiEvent
    data object Confirm : SavingsCloseUiEvent
}

class SavingsCloseViewModel(
    private val args: SavingsCloseArgs,
    observeSummary: ObserveSavingsSummaryUseCase,
    observeAccountOptions: ObserveSavingsAccountOptionsUseCase,
    private val closeSavings: CloseSavingsUseCase,
    getToday: GetTodayUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SavingsCloseUiState(kind = args.kind))
    val uiState: StateFlow<SavingsCloseUiState> = _uiState.asStateFlow()

    init {
        val today = getToday()
        viewModelScope.launch {
            val summary = observeSummary(args.productId).first()
            val accounts = observeAccountOptions().first()
            if (summary == null) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return@launch
            }
            val product = summary.product
            val interest = when (args.kind) {
                SavingsCloseKind.MATURITY -> summary.estimate?.netInterest?.toString().orEmpty()
                SavingsCloseKind.EARLY_TERMINATION -> ""
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    summary = summary,
                    accounts = accounts,
                    date = when (args.kind) {
                        SavingsCloseKind.MATURITY -> product.terms.maturityDate
                        SavingsCloseKind.EARLY_TERMINATION -> today
                    },
                    principalText = summary.balance.takeIf { balance -> balance > 0 }?.toString().orEmpty(),
                    interestText = interest,
                    // 만기 입금 계좌를 정해 두지 않았으면(12-19 이후 등록분) 납입 계좌를 먼저 고른다.
                    toAccountId = listOfNotNull(product.maturityAccountId, product.withdrawalAccountId)
                        .firstOrNull { id -> accounts.any { a -> a.id == id } }
                        ?: accounts.firstOrNull()?.id,
                )
            }
        }
    }

    fun onEvent(event: SavingsCloseUiEvent) {
        when (event) {
            is SavingsCloseUiEvent.DateSelected -> edit { copy(date = event.date) }
            is SavingsCloseUiEvent.PrincipalChanged -> edit { copy(principalText = AmountInput.sanitize(event.value)) }
            is SavingsCloseUiEvent.InterestChanged -> edit { copy(interestText = AmountInput.sanitize(event.value, keepZero = true)) }
            is SavingsCloseUiEvent.AccountSelected -> edit { copy(toAccountId = event.accountId) }
            SavingsCloseUiEvent.Confirm -> confirm()
        }
    }

    private fun edit(change: SavingsCloseUiState.() -> SavingsCloseUiState) {
        _uiState.update { it.change().copy(errors = emptyList(), amountInvalid = false, accountMissing = false) }
    }

    private fun confirm() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.notFound) return
        val principal = AmountInput.parse(state.principalText)
        val interest = if (state.interestText.isEmpty()) 0L else AmountInput.parse(state.interestText)
        val toAccountId = state.toAccountId
        val date = state.date
        if (principal == null || interest == null || date == null) {
            _uiState.update { it.copy(amountInvalid = true) }
            return
        }
        if (toAccountId == null) {
            _uiState.update { it.copy(accountMissing = true) }
            return
        }
        val input = SavingsCloseInput(
            productId = args.productId,
            kind = args.kind,
            date = date,
            principal = principal,
            interest = interest,
            toAccountId = toAccountId,
            interestCategoryId = DefaultCategory.INCOME_INTEREST.id,
        )
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = closeSavings(input)) {
                is CloseSavingsResult.Closed -> _uiState.update { it.copy(isSaving = false, isDone = true) }
                is CloseSavingsResult.Invalid -> _uiState.update { it.copy(isSaving = false, errors = result.errors) }
                is CloseSavingsResult.NotActive -> _uiState.update { it.copy(isSaving = false, notActive = true) }
                CloseSavingsResult.NotFound -> _uiState.update { it.copy(isSaving = false, notFound = true) }
            }
        }
    }
}
