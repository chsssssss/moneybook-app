package io.github.chsssssss.moneybook.feature.search.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.LedgerReferenceData
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.LedgerItem
import io.github.chsssssss.moneybook.feature.search.domain.model.FilterError
import io.github.chsssssss.moneybook.feature.search.domain.model.SearchPeriod
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchResult
import io.github.chsssssss.moneybook.feature.search.domain.usecase.SearchTransactionsUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveMonthStartDayUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** 필터에서 고를 수 있는 항목. */
data class SearchOption(val id: String, val name: String)

/** 화면에서 입력 중인 조건(문자열 그대로). 도메인 [TransactionFilter]로 바꿔서 찾는다. */
data class SearchInput(
    val query: String = "",
    val period: SearchPeriod = SearchPeriod.ALL,
    val types: Set<TransactionType> = emptySet(),
    val categoryId: String? = null,
    val accountId: String? = null,
    val cardId: String? = null,
    val minText: String = "",
    val maxText: String = "",
) {
    val hasFilters: Boolean
        get() = period != SearchPeriod.ALL || types.isNotEmpty() || categoryId != null || accountId != null ||
            cardId != null || minText.isNotEmpty() || maxText.isNotEmpty()
}

data class SearchUiState(
    val input: SearchInput = SearchInput(),
    val filtersExpanded: Boolean = false,
    val categories: List<SearchOption> = emptyList(),
    val accounts: List<SearchOption> = emptyList(),
    val cards: List<SearchOption> = emptyList(),
    /** 조건이 없어 검색하지 않은 상태. */
    val isIdle: Boolean = true,
    val error: FilterError? = null,
    val results: List<LedgerItem> = emptyList(),
    val totals: LedgerTotals = LedgerTotals(),
    val isError: Boolean = false,
)

sealed interface SearchUiEvent {
    data class QueryChanged(val value: String) : SearchUiEvent
    data class PeriodSelected(val period: SearchPeriod) : SearchUiEvent
    data class TypeToggled(val type: TransactionType) : SearchUiEvent
    data class CategorySelected(val id: String?) : SearchUiEvent
    data class AccountSelected(val id: String?) : SearchUiEvent
    data class CardSelected(val id: String?) : SearchUiEvent
    data class MinAmountChanged(val value: String) : SearchUiEvent
    data class MaxAmountChanged(val value: String) : SearchUiEvent
    data object ToggleFilters : SearchUiEvent
    data object ClearFilters : SearchUiEvent
}

/**
 * 상단 검색: 확정 거래를 내용·메모와 필터로 찾는다. 찾는 규칙은 도메인([SearchTransactionsUseCase])에 있고,
 * 여기서는 입력 문자열을 조건으로 바꾸고 ID를 이름으로 바꾼다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    getToday: GetTodayUseCase,
    observeMonthStartDay: ObserveMonthStartDayUseCase,
    private val searchTransactions: SearchTransactionsUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
) : ViewModel() {

    private val today = getToday()
    private val input = MutableStateFlow(SearchInput())
    private val filtersExpanded = MutableStateFlow(false)

    private val result = combine(input, observeMonthStartDay()) { input, startDay -> input.toFilter(startDay) }
        .flatMapLatest { searchTransactions(it) }

    val uiState: StateFlow<SearchUiState> =
        combine(input, filtersExpanded, result, observeReferenceData()) { input, expanded, result, reference ->
            buildState(input, expanded, result, reference)
        }
            .catch { emit(SearchUiState(input = input.value, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun onEvent(event: SearchUiEvent) {
        when (event) {
            is SearchUiEvent.QueryChanged -> input.update { it.copy(query = event.value.take(MAX_QUERY_LENGTH)) }
            is SearchUiEvent.PeriodSelected -> input.update { it.copy(period = event.period) }
            is SearchUiEvent.TypeToggled -> input.update {
                it.copy(types = if (event.type in it.types) it.types - event.type else it.types + event.type)
            }
            is SearchUiEvent.CategorySelected -> input.update { it.copy(categoryId = event.id) }
            is SearchUiEvent.AccountSelected -> input.update { it.copy(accountId = event.id) }
            is SearchUiEvent.CardSelected -> input.update { it.copy(cardId = event.id) }
            is SearchUiEvent.MinAmountChanged -> input.update { it.copy(minText = AmountInput.sanitize(event.value, keepZero = true)) }
            is SearchUiEvent.MaxAmountChanged -> input.update { it.copy(maxText = AmountInput.sanitize(event.value, keepZero = true)) }
            SearchUiEvent.ToggleFilters -> filtersExpanded.update { !it }
            SearchUiEvent.ClearFilters -> input.update { SearchInput(query = it.query) }
        }
    }

    private fun SearchInput.toFilter(startDay: Int): TransactionFilter {
        val range = period.range(today, startDay)
        return TransactionFilter(
            query = query,
            from = range?.start,
            to = range?.endInclusive,
            types = types,
            categoryId = categoryId,
            accountId = accountId,
            cardId = cardId,
            minAmount = AmountInput.parse(minText),
            maxAmount = AmountInput.parse(maxText),
        )
    }

    private fun buildState(
        input: SearchInput,
        expanded: Boolean,
        result: SearchResult,
        reference: LedgerReferenceData,
    ): SearchUiState {
        val categoryNames = reference.categories.associate { it.id to it.name }
        val accountNames = reference.accounts.associate { it.id to it.name }
        val categoryIcons = reference.categories.associate { it.id to it.icon }
        val base = SearchUiState(
            input = input,
            filtersExpanded = expanded,
            // 지출 카테고리 먼저, 그다음 수입. 비활성 항목도 과거 거래를 찾을 수 있게 둔다.
            categories = reference.categories.sortedBy { if (it.type == CategoryType.EXPENSE) 0 else 1 }
                .map { SearchOption(it.id, it.name) },
            accounts = reference.accounts.map { SearchOption(it.id, it.name) },
            cards = reference.cards.map { SearchOption(it.id, it.name) },
        )
        return when (result) {
            SearchResult.Idle -> base
            is SearchResult.Invalid -> base.copy(isIdle = false, error = result.error)
            is SearchResult.Found -> base.copy(
                isIdle = false,
                results = result.transactions.map { transaction ->
                    itemOf(transaction, categoryNames, accountNames)
                        .copy(categoryIcon = categoryIdOf(transaction)?.let { categoryIcons[it] })
                },
                totals = result.totals,
            )
        }
    }

    private fun itemOf(transaction: Transaction, categories: Map<String, String>, accounts: Map<String, String>): LedgerItem {
        fun account(payment: PaymentMethod): String? = when (payment) {
            is PaymentMethod.Account -> accounts[payment.accountId]
            is PaymentMethod.CheckCard -> accounts[payment.accountId]
            is PaymentMethod.CreditCard -> null
        }
        return when (transaction) {
            is Transaction.Expense -> LedgerItem(transaction, categories[transaction.categoryId], account(transaction.payment), null)
            is Transaction.Income -> LedgerItem(transaction, categories[transaction.categoryId], accounts[transaction.accountId], null)
            is Transaction.Transfer ->
                LedgerItem(transaction, null, accounts[transaction.fromAccountId], accounts[transaction.toAccountId])
            is Transaction.Refund -> LedgerItem(transaction, categories[transaction.categoryId], account(transaction.payment), null)
            is Transaction.CardPayment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
            is Transaction.BalanceAdjustment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
        }
    }

    private fun categoryIdOf(transaction: Transaction): String? = when (transaction) {
        is Transaction.Expense -> transaction.categoryId
        is Transaction.Income -> transaction.categoryId
        is Transaction.Refund -> transaction.categoryId
        is Transaction.Transfer, is Transaction.CardPayment, is Transaction.BalanceAdjustment -> null
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 50
    }
}
