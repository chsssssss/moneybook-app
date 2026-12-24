package io.github.chsssssss.moneybook.feature.card.presentation.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.card.domain.service.CatalogPolicyMapper
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInputError
import io.github.chsssssss.moneybook.feature.card.domain.usecase.GetCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.ObserveCardAccountsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.GetCatalogCardUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Koin 파라미터로 null을 넘기지 않으려고 감싼다.
 *
 * @property catalogProductId 상품 검색에서 고른 카드 상품(새 카드만). 이름·종류·실적 정책을 미리 채운다.
 */
data class CardEditArgs(val cardId: String?, val catalogProductId: String? = null)

/**
 * 카드 등록·수정 화면 상태.
 *
 * @property accounts 고를 수 있는 계좌: 활성 계좌 + 지금 연결된 계좌(비활성이어도).
 * @property billingStartText·paymentDayText 숫자만 담은 입력값. 빈 칸이면 입력하지 않은 것.
 */
data class CardEditUiState(
    val isNew: Boolean,
    val isLoading: Boolean = !isNew,
    /** 상품 검색 등록일 때 고른 상품. 종류는 상품을 따르고 바꿀 수 없다. */
    val catalogCard: CatalogCard? = null,
    val name: String = "",
    val kind: CardKind = CardKind.CREDIT,
    val linkedAccountId: String? = null,
    val billingStartText: String = "",
    val paymentDayText: String = "",
    val autoPayment: Boolean = true,
    val isActive: Boolean = true,
    val accounts: List<Account> = emptyList(),
    val errors: List<CardInputError> = emptyList(),
    val notFound: Boolean = false,
    val isSaving: Boolean = false,
    val isDone: Boolean = false,
) {
    val showsBilling: Boolean get() = kind == CardKind.CREDIT
    /** 출금 계좌·이용기간 시작일·결제일을 모두 넣어 자동 상환을 쓸 수 있는지. */
    val canAutoPay: Boolean
        get() = showsBilling && linkedAccountId != null && billingStartText.isNotEmpty() && paymentDayText.isNotEmpty()
    val canChangeKind: Boolean get() = isNew && catalogCard == null
}

sealed interface CardEditUiEvent {
    data class NameChanged(val value: String) : CardEditUiEvent
    data class KindSelected(val kind: CardKind) : CardEditUiEvent
    data class AccountSelected(val accountId: String?) : CardEditUiEvent
    data class BillingStartChanged(val value: String) : CardEditUiEvent
    data class PaymentDayChanged(val value: String) : CardEditUiEvent
    data class AutoPaymentToggled(val enabled: Boolean) : CardEditUiEvent
    /** [defaultTierName]은 상품 실적 구간에 붙일 이름("구간 N", 1부터)을 만든다. */
    data class Save(val defaultTierName: (Int) -> String) : CardEditUiEvent
    data object Deactivate : CardEditUiEvent
    data object Activate : CardEditUiEvent
}

/** [args]의 cardId가 null이면 새 카드를 만든다. */
class CardEditViewModel(
    private val args: CardEditArgs,
    private val getCard: GetCardUseCase,
    private val observeAccounts: ObserveCardAccountsUseCase,
    private val saveCard: SaveCardUseCase,
    private val setCardActive: SetCardActiveUseCase,
    private val getCatalogCard: GetCatalogCardUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CardEditUiState(isNew = args.cardId == null, isLoading = args.cardId != null || args.catalogProductId != null),
    )
    val uiState: StateFlow<CardEditUiState> = _uiState.asStateFlow()

    private var allAccounts: List<Account> = emptyList()
    private var originalAccountId: String? = null

    init {
        args.cardId?.let { id ->
            viewModelScope.launch {
                val card = getCard(id)
                originalAccountId = card?.linkedAccountId
                _uiState.update {
                    if (card == null) {
                        it.copy(isLoading = false, notFound = true)
                    } else {
                        it.copy(
                            isLoading = false,
                            name = card.name,
                            kind = card.kind,
                            linkedAccountId = card.linkedAccountId,
                            billingStartText = card.billingCycle?.startDay?.toString().orEmpty(),
                            paymentDayText = card.billingCycle?.paymentDay?.toString().orEmpty(),
                            autoPayment = card.autoPayment,
                            isActive = card.isActive,
                        ).withAccounts()
                    }
                }
            }
        }
        if (args.cardId == null && args.catalogProductId != null) {
            viewModelScope.launch {
                val product = getCatalogCard(args.catalogProductId)
                _uiState.update {
                    if (product == null) {
                        it.copy(isLoading = false, notFound = true)
                    } else {
                        it.copy(isLoading = false, catalogCard = product, name = product.name.take(SaveCardUseCase.MAX_NAME_LENGTH), kind = product.kind)
                    }
                }
            }
        }
        viewModelScope.launch {
            observeAccounts().collect { list ->
                allAccounts = list
                _uiState.update { it.withAccounts() }
            }
        }
    }

    fun onEvent(event: CardEditUiEvent) {
        when (event) {
            is CardEditUiEvent.NameChanged -> _uiState.update { it.copy(name = event.value, errors = emptyList()) }
            is CardEditUiEvent.KindSelected -> _uiState.update {
                if (!it.canChangeKind) it else it.copy(kind = event.kind, errors = emptyList())
            }
            is CardEditUiEvent.AccountSelected -> _uiState.update { it.copy(linkedAccountId = event.accountId, errors = emptyList()) }
            is CardEditUiEvent.BillingStartChanged -> _uiState.update { it.copy(billingStartText = event.value.dayDigits(), errors = emptyList()) }
            is CardEditUiEvent.PaymentDayChanged -> _uiState.update { it.copy(paymentDayText = event.value.dayDigits(), errors = emptyList()) }
            is CardEditUiEvent.AutoPaymentToggled -> _uiState.update { it.copy(autoPayment = event.enabled) }
            is CardEditUiEvent.Save -> save(event.defaultTierName)
            CardEditUiEvent.Deactivate -> setActive(false)
            CardEditUiEvent.Activate -> setActive(true)
        }
    }

    private fun CardEditUiState.withAccounts(): CardEditUiState =
        copy(accounts = allAccounts.filter { it.isActive || it.id == originalAccountId })

    private fun save(defaultTierName: (Int) -> String) {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        val credit = state.kind == CardKind.CREDIT
        val input = CardInput(
            id = args.cardId,
            name = state.name,
            kind = state.kind,
            linkedAccountId = state.linkedAccountId,
            // 체크카드는 이용기간 칸이 없으므로 남은 입력을 보내지 않는다.
            billingStartDay = state.billingStartText.toIntOrNull()?.takeIf { credit },
            paymentDay = state.paymentDayText.toIntOrNull()?.takeIf { credit },
            catalogProductId = state.catalogCard?.id,
            initialPolicy = state.catalogCard?.let { CatalogPolicyMapper.policyOf(it, defaultTierName) },
            autoPayment = state.autoPayment,
        )
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = saveCard(input)) {
                is SaveCardResult.Saved -> _uiState.update { it.copy(isSaving = false, isDone = true) }
                is SaveCardResult.Invalid -> _uiState.update { it.copy(isSaving = false, errors = result.errors) }
                SaveCardResult.NotFound -> _uiState.update { it.copy(isSaving = false, notFound = true) }
            }
        }
    }

    private fun setActive(active: Boolean) {
        val id = args.cardId ?: return
        viewModelScope.launch {
            if (setCardActive(id, active)) {
                _uiState.update { it.copy(isActive = active) }
            } else {
                _uiState.update { it.copy(notFound = true) }
            }
        }
    }

    private companion object {
        const val MAX_DAY_DIGITS = 2

        fun String.dayDigits(): String = filter { it.isDigit() }.take(MAX_DAY_DIGITS)
    }
}
