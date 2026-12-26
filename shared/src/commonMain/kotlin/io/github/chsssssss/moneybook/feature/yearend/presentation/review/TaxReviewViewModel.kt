package io.github.chsssssss.moneybook.feature.yearend.presentation.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxReviewGroup
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveTaxReviewUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TaxReviewArgs(val year: Int)

/**
 * 확인할 지출 한 묶음.
 *
 * @property options 고를 수 있는 종류
 * @property selected 저장할 종류. null이면 '나중에'라서 저장하지 않는다
 */
data class TaxReviewRow(
    val group: TaxReviewGroup,
    val category: Category?,
    val options: List<TaxTreatment>,
    val selected: TaxTreatment?,
)

data class TaxReviewUiState(
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val rows: List<TaxReviewRow> = emptyList(),
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    /** 저장 버튼을 누르면 바뀌는 지출 수. */
    val savableCount: Int get() = rows.filter { it.selected != null }.sumOf { it.group.transactionIds.size }
}

sealed interface TaxReviewUiEvent {
    /** [treatment]가 null이면 이번에는 저장하지 않는다. */
    data class Selected(val index: Int, val treatment: TaxTreatment?) : TaxReviewUiEvent
    data object Save : TaxReviewUiEvent
}

/** 확인할 지출: 미리 골라 둔 종류를 보고 틀린 것만 바꿔 한 번에 저장한다. */
class TaxReviewViewModel(
    args: TaxReviewArgs,
    observeReview: ObserveTaxReviewUseCase,
    categories: CategoryRepository,
    private val saveReview: SaveTaxReviewUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TaxReviewUiState())
    val uiState: StateFlow<TaxReviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(observeReview(args.year), categories.observeCategories()) { groups, all -> groups to all.associateBy { it.id } }
                .catch { _uiState.update { it.copy(isLoading = false, isError = true) } }
                .collect { (groups, byId) ->
                    _uiState.update { state ->
                        // 저장하는 동안 목록이 비는 모습을 보여 주지 않고 바로 화면을 닫는다.
                        if (state.isSaving || state.isDone) return@update state
                        state.copy(isLoading = false, rows = groups.map { it.toRow(byId, state.rows) })
                    }
                }
        }
    }

    /** 목록이 다시 만들어져도 이미 고른 값은 남긴다. */
    private fun TaxReviewGroup.toRow(categories: Map<String, Category>, previous: List<TaxReviewRow>): TaxReviewRow {
        val old = previous.firstOrNull { it.group.description == description && it.group.guess == guess }
        return TaxReviewRow(
            group = this,
            category = categories[categoryId],
            options = (OPTIONS + guess.treatment).distinct(),
            selected = if (old != null) old.selected else guess.treatment,
        )
    }

    fun onEvent(event: TaxReviewUiEvent) {
        when (event) {
            is TaxReviewUiEvent.Selected -> _uiState.update { state ->
                if (state.isSaving) return@update state
                state.copy(rows = state.rows.mapIndexed { i, row -> if (i == event.index) row.copy(selected = event.treatment) else row })
            }
            TaxReviewUiEvent.Save -> save()
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.savableCount == 0) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            saveReview(
                state.rows.flatMap { row -> row.selected?.let { chosen -> row.group.transactionIds.map { it to chosen } }.orEmpty() }.toMap(),
            )
            _uiState.update { it.copy(isSaving = false, isDone = true) }
        }
    }

    private companion object {
        val OPTIONS =
            listOf(TaxTreatment.GENERAL, TaxTreatment.CULTURE, TaxTreatment.PUBLIC_TRANSPORT, TaxTreatment.TRADITIONAL_MARKET)
    }
}
