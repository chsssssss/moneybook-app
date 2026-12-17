package io.github.chsssssss.moneybook.feature.catalog.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.SearchCatalogUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CatalogSearchUiState(
    val query: String = "",
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val products: List<CatalogProduct> = emptyList(),
)

sealed interface CatalogSearchUiEvent {
    data class QueryChanged(val value: String) : CatalogSearchUiEvent
}

/** 카드 상품 검색(PLAN 6.3). 저장된 카탈로그에서만 찾으므로 오프라인에서도 된다. */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogSearchViewModel(search: SearchCatalogUseCase) : ViewModel() {
    private val query = MutableStateFlow("")

    val uiState: StateFlow<CatalogSearchUiState> =
        query
            .flatMapLatest { text ->
                search(text).map { CatalogSearchUiState(query = text, isLoading = false, products = it) }
            }
            .catch { emit(CatalogSearchUiState(query = query.value, isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogSearchUiState())

    fun onEvent(event: CatalogSearchUiEvent) {
        when (event) {
            is CatalogSearchUiEvent.QueryChanged -> query.value = event.value.take(MAX_QUERY_LENGTH)
        }
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 40
    }
}
