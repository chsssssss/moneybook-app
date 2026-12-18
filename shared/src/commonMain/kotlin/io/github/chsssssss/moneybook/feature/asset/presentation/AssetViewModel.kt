package io.github.chsssssss.moneybook.feature.asset.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountOverview
import io.github.chsssssss.moneybook.feature.asset.domain.model.MonthlyFlow
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountOverviewUseCase
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveMonthlyFlowUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsProductsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate

data class AssetUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val overview: AccountOverview? = null,
    /** 이번 가계부 월의 수입·지출. 위쪽 요약과 계좌별 금액에 쓴다. */
    val monthlyFlow: MonthlyFlow? = null,
    /** 예적금 상품이 연결된 계좌의 만기일(진행 중인 상품만). 계좌 ID → 만기일. */
    val maturities: Map<String, LocalDate> = emptyMap(),
)

class AssetViewModel(
    observeAccountOverview: ObserveAccountOverviewUseCase,
    observeMonthlyFlow: ObserveMonthlyFlowUseCase,
    observeSavingsProducts: ObserveSavingsProductsUseCase,
) : ViewModel() {
    val uiState: StateFlow<AssetUiState> =
        combine(observeAccountOverview(), observeMonthlyFlow(), observeSavingsProducts()) { overview, flow, products ->
            AssetUiState(
                isLoading = false,
                overview = overview,
                monthlyFlow = flow,
                maturities = products
                    .filter { it.status == SavingsStatus.ACTIVE }
                    .associate { it.accountId to it.terms.maturityDate },
            )
        }
            .catch { emit(AssetUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssetUiState())
}
