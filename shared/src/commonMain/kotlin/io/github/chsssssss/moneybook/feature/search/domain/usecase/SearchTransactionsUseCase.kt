package io.github.chsssssss.moneybook.feature.search.domain.usecase

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.search.domain.model.FilterError
import io.github.chsssssss.moneybook.feature.search.domain.model.TransactionFilter
import io.github.chsssssss.moneybook.feature.search.domain.service.TransactionSearch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate

/** 검색 결과. 확정 거래만 찾는다(예정 거래는 가계부·정기관리 탭에서 본다). */
sealed interface SearchResult {
    /** 조건이 없어서 검색하지 않았다. */
    data object Idle : SearchResult

    data class Invalid(val error: FilterError) : SearchResult

    /** @property totals 찾은 거래의 수입·지출·저축 합계(ACCOUNTING_RULES 6장 정의 그대로). */
    data class Found(val transactions: List<Transaction>, val totals: LedgerTotals) : SearchResult
}

/** [filter]로 확정 거래를 찾는다. 거래·계좌가 바뀌면 다시 찾는다. */
class SearchTransactionsUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
) {
    operator fun invoke(filter: TransactionFilter): Flow<SearchResult> {
        if (filter.isEmpty) return flowOf(SearchResult.Idle)
        TransactionSearch.validate(filter)?.let { return flowOf(SearchResult.Invalid(it)) }
        return combine(
            transactions.observeBetween(filter.from ?: FIRST_DATE, filter.to ?: LAST_DATE),
            accounts.observeAccounts(),
            categories.observeCategories(),
        ) { list, accountList, categoryList ->
            val found = TransactionSearch.search(list, filter, categoryList.associate { it.id to it.name })
            SearchResult.Found(found, LedgerTotals.of(found, accountList.associateBy { it.id }))
        }
    }

    private companion object {
        val FIRST_DATE = LocalDate(1, 1, 1)
        val LAST_DATE = LocalDate(9999, 12, 31)
    }
}
