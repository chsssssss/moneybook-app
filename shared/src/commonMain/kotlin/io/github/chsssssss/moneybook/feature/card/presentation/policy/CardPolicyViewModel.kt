package io.github.chsssssss.moneybook.feature.card.presentation.policy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePolicyError
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.card.domain.usecase.GetCardPoliciesUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardPolicyUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth

data class CardPolicyArgs(val cardId: String)

/** 구간 입력 한 줄. [amountText]는 숫자만. 이름이 비면 저장할 때 "구간 N"으로 채운다(화면이 정한 기본 이름). */
data class TierDraft(val amountText: String = "", val name: String = "")

/**
 * 실적 정책 입력 화면. 지금 적용 중인 버전을 불러와 고치고, [effectiveFrom] 달부터 적용하는 버전으로 저장한다.
 * 같은 달 버전이 있으면 바뀐다.
 */
data class CardPolicyUiState(
    val isLoading: Boolean = true,
    val effectiveFrom: YearMonth,
    val basis: PerformanceBasis = PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
    val tiers: List<TierDraft> = listOf(TierDraft()),
    val excluded: Set<ExclusionType> = emptySet(),
    val refundMonthRule: RefundMonthRule = RefundMonthRule.ORIGINAL_MONTH,
    val error: PerformancePolicyError? = null,
    val notFound: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
)

sealed interface CardPolicyUiEvent {
    data object PreviousMonth : CardPolicyUiEvent
    data object NextMonth : CardPolicyUiEvent
    data class BasisSelected(val basis: PerformanceBasis) : CardPolicyUiEvent
    data class TierAmountChanged(val index: Int, val value: String) : CardPolicyUiEvent
    data class TierNameChanged(val index: Int, val value: String) : CardPolicyUiEvent
    data object AddTier : CardPolicyUiEvent
    data class RemoveTier(val index: Int) : CardPolicyUiEvent
    data class ExclusionToggled(val type: ExclusionType) : CardPolicyUiEvent
    data class RefundRuleSelected(val rule: RefundMonthRule) : CardPolicyUiEvent

    /** [defaultName]은 이름을 비운 구간에 붙일 이름("구간 N")을 만든다. */
    data class Save(val defaultName: (Int) -> String) : CardPolicyUiEvent
}

class CardPolicyViewModel(
    private val args: CardPolicyArgs,
    private val getPolicies: GetCardPoliciesUseCase,
    getToday: GetTodayUseCase,
    private val savePolicy: SaveCardPolicyUseCase,
) : ViewModel() {

    private val thisMonth = PerformancePeriod.containing(getToday()).month
    private val _uiState = MutableStateFlow(CardPolicyUiState(effectiveFrom = thisMonth))
    val uiState: StateFlow<CardPolicyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val current = CardPerformancePolicy.effectiveAt(getPolicies(args.cardId), thisMonth)
            _uiState.update { state ->
                if (current == null) {
                    state.copy(isLoading = false)
                } else {
                    state.copy(
                        isLoading = false,
                        basis = current.basis,
                        tiers = current.tiers.map { TierDraft(AmountInput.sanitize(it.amount.toString()), it.name) }
                            .ifEmpty { listOf(TierDraft()) },
                        excluded = current.excludedTypes,
                        refundMonthRule = current.refundMonthRule,
                    )
                }
            }
        }
    }

    fun onEvent(event: CardPolicyUiEvent) {
        when (event) {
            CardPolicyUiEvent.PreviousMonth ->
                _uiState.update { it.copy(effectiveFrom = PerformancePeriod(it.effectiveFrom).previous().month) }
            CardPolicyUiEvent.NextMonth ->
                _uiState.update { it.copy(effectiveFrom = PerformancePeriod(it.effectiveFrom).next().month) }
            is CardPolicyUiEvent.BasisSelected -> _uiState.update { it.copy(basis = event.basis) }
            is CardPolicyUiEvent.TierAmountChanged -> updateTier(event.index) { it.copy(amountText = AmountInput.sanitize(event.value)) }
            is CardPolicyUiEvent.TierNameChanged -> updateTier(event.index) { it.copy(name = event.value) }
            CardPolicyUiEvent.AddTier -> _uiState.update { it.copy(tiers = it.tiers + TierDraft(), error = null) }
            is CardPolicyUiEvent.RemoveTier -> _uiState.update { state ->
                if (state.tiers.size <= 1) state else state.copy(tiers = state.tiers.filterIndexed { i, _ -> i != event.index }, error = null)
            }
            is CardPolicyUiEvent.ExclusionToggled -> _uiState.update {
                it.copy(excluded = if (event.type in it.excluded) it.excluded - event.type else it.excluded + event.type)
            }
            is CardPolicyUiEvent.RefundRuleSelected -> _uiState.update { it.copy(refundMonthRule = event.rule) }
            is CardPolicyUiEvent.Save -> save(event.defaultName)
        }
    }

    private fun updateTier(index: Int, transform: (TierDraft) -> TierDraft) {
        _uiState.update { state ->
            state.copy(tiers = state.tiers.mapIndexed { i, tier -> if (i == index) transform(tier) else tier }, error = null)
        }
    }

    private fun save(defaultName: (Int) -> String) {
        val state = _uiState.value
        if (state.isSaving) return
        // 빈 금액 칸은 입력하지 않은 구간으로 보고 뺀다.
        val tiers = state.tiers.filter { it.amountText.isNotEmpty() }.mapIndexed { i, draft ->
            PerformanceTier(AmountInput.parse(draft.amountText) ?: 0L, draft.name.trim().ifEmpty { defaultName(i + 1) })
        }
        val policy = CardPerformancePolicy(state.effectiveFrom, state.basis, tiers, state.excluded, state.refundMonthRule)
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = savePolicy(args.cardId, policy)) {
                SaveCardPolicyResult.Saved -> _uiState.update { it.copy(isSaving = false, isDone = true) }
                is SaveCardPolicyResult.Invalid -> _uiState.update { it.copy(isSaving = false, error = result.error) }
                SaveCardPolicyResult.CardNotFound -> _uiState.update { it.copy(isSaving = false, notFound = true) }
            }
        }
    }
}
