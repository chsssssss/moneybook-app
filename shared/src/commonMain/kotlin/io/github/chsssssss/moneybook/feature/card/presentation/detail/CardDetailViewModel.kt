package io.github.chsssssss.moneybook.feature.card.presentation.detail

import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePeriod
import io.github.chsssssss.moneybook.feature.card.domain.usecase.AddAdjustmentResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.AddPerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardDetail
import io.github.chsssssss.moneybook.feature.card.domain.usecase.DeletePerformanceAdjustmentUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardDetailUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveCategoriesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth

data class CardDetailArgs(val cardId: String)

/** 수동 보정 입력 창. [amountText]는 숫자만, 부호는 [isNegative]. */
data class AdjustmentDraft(
    val amountText: String = "",
    val isNegative: Boolean = false,
    val memo: String = "",
    val isInvalid: Boolean = false,
)

data class CardDetailUiState(
    val month: YearMonth,
    val isLoading: Boolean = true,
    val isError: Boolean = false,
    val notFound: Boolean = false,
    val detail: CardDetail? = null,
    val adjustmentDraft: AdjustmentDraft? = null,
    /** 거래 행 제목용 카테고리 이름. 카테고리 ID → 이름. */
    val categoryNames: Map<String, String> = emptyMap(),
    /** 카드를 '사용 안 함'으로 바꿔 화면을 닫을 때 true. */
    val isDone: Boolean = false,
)

sealed interface CardDetailUiEvent {
    data object PreviousMonth : CardDetailUiEvent
    data object NextMonth : CardDetailUiEvent
    data object AddAdjustment : CardDetailUiEvent
    data class AdjustmentAmountChanged(val value: String) : CardDetailUiEvent
    data class AdjustmentNegativeChanged(val negative: Boolean) : CardDetailUiEvent
    data class AdjustmentMemoChanged(val value: String) : CardDetailUiEvent
    data object AdjustmentConfirmed : CardDetailUiEvent
    data object AdjustmentDismissed : CardDetailUiEvent
    data class DeleteAdjustment(val adjustmentId: String) : CardDetailUiEvent
    /** 탑바 삭제: 카드는 지우지 않고 '사용 안 함'으로 바꾼다(과거 거래 보존). */
    data object Deactivate : CardDetailUiEvent
}

/** 카드 상세(명세 8.4). 월을 바꿔 실적을 보고, 보던 달에 수동 보정을 넣는다. */
@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailViewModel(
    private val args: CardDetailArgs,
    private val observeDetail: ObserveCardDetailUseCase,
    getToday: GetTodayUseCase,
    private val addAdjustment: AddPerformanceAdjustmentUseCase,
    private val deleteAdjustment: DeletePerformanceAdjustmentUseCase,
    observeCategories: ObserveCategoriesUseCase,
    private val setCardActive: SetCardActiveUseCase,
) : ViewModel() {

    private val month = MutableStateFlow(PerformancePeriod.containing(getToday()).month)
    private val draft = MutableStateFlow<AdjustmentDraft?>(null)
    private val done = MutableStateFlow(false)

    val uiState: StateFlow<CardDetailUiState> =
        combine(
            month.flatMapLatest { m -> observeDetail(args.cardId, m).map { m to it } },
            draft,
            observeCategories(),
            done,
        ) { (m, detail), d, categories, isDone ->
            CardDetailUiState(
                month = m,
                isLoading = false,
                notFound = detail == null,
                detail = detail,
                adjustmentDraft = d,
                categoryNames = categories.associate { it.id to it.name },
                isDone = isDone,
            )
        }
            .catch { emit(CardDetailUiState(month = month.value, isLoading = false, isError = true)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardDetailUiState(month.value))

    fun onEvent(event: CardDetailUiEvent) {
        when (event) {
            CardDetailUiEvent.PreviousMonth -> month.update { PerformancePeriod(it).previous().month }
            CardDetailUiEvent.NextMonth -> month.update { PerformancePeriod(it).next().month }
            CardDetailUiEvent.AddAdjustment -> draft.value = AdjustmentDraft()
            is CardDetailUiEvent.AdjustmentAmountChanged ->
                draft.update { it?.copy(amountText = AmountInput.sanitize(event.value), isInvalid = false) }
            is CardDetailUiEvent.AdjustmentNegativeChanged -> draft.update { it?.copy(isNegative = event.negative) }
            is CardDetailUiEvent.AdjustmentMemoChanged -> draft.update { it?.copy(memo = event.value) }
            CardDetailUiEvent.AdjustmentConfirmed -> confirmAdjustment()
            CardDetailUiEvent.AdjustmentDismissed -> draft.value = null
            is CardDetailUiEvent.DeleteAdjustment -> viewModelScope.launch { deleteAdjustment(event.adjustmentId) }
            CardDetailUiEvent.Deactivate -> viewModelScope.launch {
                setCardActive(args.cardId, active = false)
                done.value = true
            }
        }
    }

    private fun confirmAdjustment() {
        val current = draft.value ?: return
        val magnitude = AmountInput.parse(current.amountText)
        if (magnitude == null || magnitude == 0L) {
            draft.value = current.copy(isInvalid = true)
            return
        }
        val amount = if (current.isNegative) -magnitude else magnitude
        viewModelScope.launch {
            when (addAdjustment(args.cardId, month.value, amount, current.memo)) {
                is AddAdjustmentResult.Saved, AddAdjustmentResult.CardNotFound -> draft.value = null
                AddAdjustmentResult.AmountZero -> draft.value = current.copy(isInvalid = true)
            }
        }
    }
}
