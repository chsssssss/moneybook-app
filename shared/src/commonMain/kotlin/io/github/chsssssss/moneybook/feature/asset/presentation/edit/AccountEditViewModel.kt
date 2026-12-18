package io.github.chsssssss.moneybook.feature.asset.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountInput
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountInputError
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.GetAccountUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountOverviewUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SaveAccountResult
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SaveAccountUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.SetAccountActiveUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 계좌 등록·수정 화면 상태.
 *
 * @property balanceText 초기 잔액의 절댓값(숫자만). 부호는 [isNegative].
 * @property currentBalance 수정 중인 계좌의 오늘 잔액(새 계좌면 null).
 */
data class AccountEditUiState(
    val isNew: Boolean,
    val isLoading: Boolean = !isNew,
    val name: String = "",
    val type: AccountType = AccountType.BANK,
    val balanceText: String = "",
    val isNegative: Boolean = false,
    val isActive: Boolean = true,
    val currentBalance: Long? = null,
    val errors: List<AccountInputError> = emptyList(),
    val balanceInvalid: Boolean = false,
    val notFound: Boolean = false,
    val isSaving: Boolean = false,
    val confirmDeactivate: Boolean = false,
    val isDone: Boolean = false,
    /** 불러온 계좌에 초기 잔액이 있었는지. 새 계좌는 초기 잔액을 묻지 않는다. */
    val hadInitialBalance: Boolean = false,
) {
    val showsInitialBalance: Boolean get() = hadInitialBalance
}

sealed interface AccountEditUiEvent {
    data class NameChanged(val value: String) : AccountEditUiEvent
    data class TypeSelected(val type: AccountType) : AccountEditUiEvent
    data class BalanceChanged(val value: String) : AccountEditUiEvent
    data class NegativeChanged(val negative: Boolean) : AccountEditUiEvent
    data object Save : AccountEditUiEvent
    data object Deactivate : AccountEditUiEvent
    data object DeactivateConfirmed : AccountEditUiEvent
    data object DeactivateDismissed : AccountEditUiEvent
    data object Activate : AccountEditUiEvent
}

/** [accountId]가 null이면 새 계좌를 만든다. */
class AccountEditViewModel(
    private val accountId: String?,
    private val getAccount: GetAccountUseCase,
    private val observeAccountOverview: ObserveAccountOverviewUseCase,
    private val saveAccount: SaveAccountUseCase,
    private val setAccountActive: SetAccountActiveUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountEditUiState(isNew = accountId == null))
    val uiState: StateFlow<AccountEditUiState> = _uiState.asStateFlow()

    init {
        if (accountId != null) {
            viewModelScope.launch {
                val account = getAccount(accountId)
                _uiState.update {
                    if (account == null) {
                        it.copy(isLoading = false, notFound = true)
                    } else {
                        it.copy(
                            isLoading = false,
                            name = account.name,
                            type = account.type,
                            balanceText = AmountInput.sanitize(account.initialBalance.toString()),
                            isNegative = account.initialBalance < 0,
                            hadInitialBalance = account.initialBalance != 0L,
                            isActive = account.isActive,
                        )
                    }
                }
            }
            viewModelScope.launch {
                observeAccountOverview().collect { overview ->
                    _uiState.update { it.copy(currentBalance = overview.balanceOf(accountId)) }
                }
            }
        }
    }

    fun onEvent(event: AccountEditUiEvent) {
        when (event) {
            is AccountEditUiEvent.NameChanged -> _uiState.update { it.copy(name = event.value, errors = emptyList()) }
            is AccountEditUiEvent.TypeSelected -> _uiState.update { it.copy(type = event.type) }
            is AccountEditUiEvent.BalanceChanged ->
                _uiState.update { it.copy(balanceText = AmountInput.sanitize(event.value), balanceInvalid = false) }
            is AccountEditUiEvent.NegativeChanged -> _uiState.update { it.copy(isNegative = event.negative) }
            AccountEditUiEvent.Save -> save()
            AccountEditUiEvent.Deactivate -> {
                // 잔액이 남은 계좌는 확인을 받는다(ACCOUNTING_RULES Q6).
                if ((_uiState.value.currentBalance ?: 0L) != 0L) {
                    _uiState.update { it.copy(confirmDeactivate = true) }
                } else {
                    setActive(false)
                }
            }
            AccountEditUiEvent.DeactivateConfirmed -> {
                _uiState.update { it.copy(confirmDeactivate = false) }
                setActive(false)
            }
            AccountEditUiEvent.DeactivateDismissed -> _uiState.update { it.copy(confirmDeactivate = false) }
            AccountEditUiEvent.Activate -> setActive(true)
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        // 빈 칸은 0원으로 본다.
        val magnitude = if (state.balanceText.isEmpty()) 0L else AmountInput.parse(state.balanceText)
        if (magnitude == null) {
            _uiState.update { it.copy(balanceInvalid = true) }
            return
        }
        val input = AccountInput(
            id = accountId,
            name = state.name,
            type = state.type,
            initialBalance = if (state.isNegative) -magnitude else magnitude,
        )
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = saveAccount(input)) {
                is SaveAccountResult.Saved -> _uiState.update { it.copy(isSaving = false, isDone = true) }
                is SaveAccountResult.Invalid -> _uiState.update { it.copy(isSaving = false, errors = result.errors) }
                SaveAccountResult.NotFound -> _uiState.update { it.copy(isSaving = false, notFound = true) }
            }
        }
    }

    private fun setActive(active: Boolean) {
        val id = accountId ?: return
        viewModelScope.launch {
            if (setAccountActive(id, active)) {
                _uiState.update { it.copy(isActive = active) }
            } else {
                _uiState.update { it.copy(notFound = true) }
            }
        }
    }
}
