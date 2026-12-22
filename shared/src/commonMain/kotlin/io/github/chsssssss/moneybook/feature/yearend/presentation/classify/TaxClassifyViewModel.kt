package io.github.chsssssss.moneybook.feature.yearend.presentation.classify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxClassificationUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetCategoryTaxRuleUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetSubscriptionAccountUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property treatment 연결한 종류. null이면 일반(자동). */
data class CategoryRuleRow(val id: String, val name: String, val treatment: TaxTreatment?)

data class SubscriptionAccountRow(val id: String, val name: String, val selected: Boolean)

data class TaxClassifyUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val categories: List<CategoryRuleRow> = emptyList(),
    val accounts: List<SubscriptionAccountRow> = emptyList(),
)

sealed interface TaxClassifyUiEvent {
    /** [treatment]가 null이면 연결을 지운다. */
    data class CategoryRuleSelected(val categoryId: String, val treatment: TaxTreatment?) : TaxClassifyUiEvent
    data class SubscriptionAccountChanged(val accountId: String, val selected: Boolean) : TaxClassifyUiEvent
}

/** 카테고리와 연말정산 종류를 연결하고 청약통장을 고른다. 고르면 바로 저장한다. */
class TaxClassifyViewModel(
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
    observeClassification: ObserveTaxClassificationUseCase,
    private val setCategoryRule: SetCategoryTaxRuleUseCase,
    private val setSubscriptionAccount: SetSubscriptionAccountUseCase,
) : ViewModel() {
    val uiState: StateFlow<TaxClassifyUiState> =
        combine(observeReferenceData(), observeClassification()) { reference, classification ->
            TaxClassifyUiState(
                isLoading = false,
                // 이미 연결한 비활성 항목은 지난 거래 계산에 쓰이므로 남긴다.
                categories = reference.categories
                    .filter { it.type == CategoryType.EXPENSE && (it.isActive || it.id in classification.categoryRules) }
                    .map { CategoryRuleRow(it.id, it.name, classification.categoryRules[it.id]) },
                accounts = reference.accounts
                    .filter { it.isActive || it.id in classification.subscriptionAccountIds }
                    .map { SubscriptionAccountRow(it.id, it.name, it.id in classification.subscriptionAccountIds) },
            )
        }
            .catch { emit(TaxClassifyUiState(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaxClassifyUiState())

    fun onEvent(event: TaxClassifyUiEvent) {
        viewModelScope.launch {
            when (event) {
                is TaxClassifyUiEvent.CategoryRuleSelected -> setCategoryRule(event.categoryId, event.treatment)
                is TaxClassifyUiEvent.SubscriptionAccountChanged -> setSubscriptionAccount(event.accountId, event.selected)
            }
        }
    }
}
