package io.github.chsssssss.moneybook.feature.asset.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.asset.domain.service.AssetAccountingEngine
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AccountDetail
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AdjustBalanceResult
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.AdjustBalanceUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountDetailUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveMonthlyFlowUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsProductsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.number

/**
 * 잔액 보정 대화상자. 실제 잔액을 입력하면 차액(실제 − 계산)을 미리 보여 준다.
 *
 * @property actualText 실제 잔액의 절댓값(숫자만). 부호는 [isNegative].
 */
data class AdjustmentEditor(
    val actualText: String = "",
    val isNegative: Boolean = false,
    val delta: Long? = null,
    val errors: List<TransactionValidationError> = emptyList(),
    val isSaving: Boolean = false,
)

data class AccountDetailUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val detail: AccountDetail? = null,
    val notFound: Boolean = false,
    /** 거래 제목 표시용 이름. */
    val categoryNames: Map<String, String> = emptyMap(),
    val accountNames: Map<String, String> = emptyMap(),
    val editor: AdjustmentEditor? = null,
    /** 실제 잔액이 계산 잔액과 같아 보정하지 않았음을 알린다. */
    val showNoChange: Boolean = false,
    /** 이 계좌에 연결된 예적금 상품 ID. 있으면 상품 상세로 가는 버튼을 보여 준다. */
    val savingsProductId: String? = null,
    /** 이번 가계부 월의 이름 달(1~12)과 이 계좌의 수입·지출. 불러오기 전에는 null. */
    val month: Int? = null,
    val monthly: LedgerTotals = LedgerTotals(),
)

sealed interface AccountDetailUiEvent {
    data object AdjustClicked : AccountDetailUiEvent
    data class ActualChanged(val text: String) : AccountDetailUiEvent
    data class NegativeChanged(val negative: Boolean) : AccountDetailUiEvent
    data object AdjustConfirmed : AccountDetailUiEvent
    data object AdjustDismissed : AccountDetailUiEvent
    data object NoChangeDismissed : AccountDetailUiEvent
}

private data class LocalState(val editor: AdjustmentEditor? = null, val showNoChange: Boolean = false)

class AccountDetailViewModel(
    args: AccountDetailArgs,
    observeAccountDetail: ObserveAccountDetailUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
    private val adjustBalance: AdjustBalanceUseCase,
    observeSavingsProducts: ObserveSavingsProductsUseCase,
    observeMonthlyFlow: ObserveMonthlyFlowUseCase,
) : ViewModel() {

    private val accountId = args.accountId
    private val local = MutableStateFlow(LocalState(editor = AdjustmentEditor().takeIf { args.openAdjust }))

    val uiState: StateFlow<AccountDetailUiState> =
        combine(
            observeAccountDetail(accountId),
            observeReferenceData(),
            local,
            observeSavingsProducts(),
            observeMonthlyFlow(),
        ) { detail, reference, local, products, flow ->
            build(detail, reference, local).copy(
                savingsProductId = products.firstOrNull { it.accountId == accountId }?.id,
                month = flow.period.name.month.number,
                monthly = flow.of(accountId),
            )
        }
            .catch { emit(AccountDetailUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountDetailUiState())

    private fun build(detail: AccountDetail?, reference: LedgerReferenceData, local: LocalState) = AccountDetailUiState(
        isLoading = false,
        detail = detail,
        notFound = detail == null,
        categoryNames = reference.categories.associate { it.id to it.name },
        accountNames = reference.accounts.associate { it.id to it.name },
        editor = local.editor?.let { editor ->
            // 미리보기 차액도 엔진 함수로 계산한다.
            val actual = actualBalance(editor)
            editor.copy(delta = if (actual != null && detail != null) AssetAccountingEngine.adjustmentDelta(actual, detail.balance) else null)
        },
        showNoChange = local.showNoChange,
    )

    fun onEvent(event: AccountDetailUiEvent) {
        when (event) {
            AccountDetailUiEvent.AdjustClicked -> local.update { it.copy(editor = AdjustmentEditor()) }
            is AccountDetailUiEvent.ActualChanged ->
                local.update { it.copy(editor = it.editor?.copy(actualText = AmountInput.sanitize(event.text, keepZero = true), errors = emptyList())) }
            is AccountDetailUiEvent.NegativeChanged -> local.update { it.copy(editor = it.editor?.copy(isNegative = event.negative)) }
            AccountDetailUiEvent.AdjustDismissed -> local.update { it.copy(editor = null) }
            AccountDetailUiEvent.NoChangeDismissed -> local.update { it.copy(showNoChange = false) }
            AccountDetailUiEvent.AdjustConfirmed -> confirm()
        }
    }

    private fun confirm() {
        val editor = local.value.editor ?: return
        val asOf = uiState.value.detail?.asOf ?: return
        val actual = actualBalance(editor) ?: return
        if (editor.isSaving) return
        local.update { it.copy(editor = editor.copy(isSaving = true)) }
        viewModelScope.launch {
            val result = adjustBalance(accountId, actual, asOf)
            local.update {
                when (result) {
                    is AdjustBalanceResult.Adjusted -> it.copy(editor = null)
                    AdjustBalanceResult.NoChange -> it.copy(editor = null, showNoChange = true)
                    AdjustBalanceResult.AccountNotFound -> it.copy(editor = null)
                    is AdjustBalanceResult.Invalid -> it.copy(editor = editor.copy(isSaving = false, errors = result.errors))
                }
            }
        }
    }

    /** 빈 칸은 아직 입력 전(null). */
    private fun actualBalance(editor: AdjustmentEditor): Long? {
        if (editor.actualText.isEmpty()) return null
        val magnitude = AmountInput.parse(editor.actualText) ?: return null
        return if (editor.isNegative) -magnitude else magnitude
    }
}

