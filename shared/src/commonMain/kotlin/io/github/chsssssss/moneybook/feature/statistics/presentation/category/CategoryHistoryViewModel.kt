package io.github.chsssssss.moneybook.feature.statistics.presentation.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.LedgerItem
import io.github.chsssssss.moneybook.feature.ledger.presentation.LedgerItemFactory
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchResult
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate

data class CategoryHistoryArgs(val categoryId: String, val from: LocalDate, val to: LocalDate)

data class CategoryHistoryUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    /** null이면 지워졌거나 알 수 없는 카테고리. */
    val categoryName: String? = null,
    val from: LocalDate,
    val to: LocalDate,
    /** 통계의 카테고리 금액과 같다(지출 − 환불). */
    val total: Long = 0L,
    /** 날짜 내림차순. */
    val days: List<Pair<LocalDate, List<LedgerItem>>> = emptyList(),
)

/** 통계에서 고른 카테고리의 내역. 통계 금액과 맞도록 '합계 제외' 거래는 뺀다. */
class CategoryHistoryViewModel(
    args: CategoryHistoryArgs,
    searchTransactions: SearchTransactionsUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
) : ViewModel() {
    private val initial = CategoryHistoryUiState(from = args.from, to = args.to)

    val uiState: StateFlow<CategoryHistoryUiState> =
        combine(
            searchTransactions(TransactionFilter(categoryId = args.categoryId, from = args.from, to = args.to)),
            observeReferenceData(),
        ) { result, reference ->
            val counted = (result as? SearchResult.Found)?.transactions.orEmpty().filterNot { it.excludedFromStats }
            initial.copy(
                isLoading = false,
                categoryName = reference.categories.firstOrNull { it.id == args.categoryId }?.name,
                total = LedgerTotals.of(counted, emptyMap()).expense,
                days = counted.map(LedgerItemFactory(reference)::create).groupBy { it.transaction.date }.toList(),
            )
        }
            .catch { emit(initial.copy(isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
