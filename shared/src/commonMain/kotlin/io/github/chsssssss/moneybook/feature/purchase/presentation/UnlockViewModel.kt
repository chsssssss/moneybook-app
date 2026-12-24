package io.github.chsssssss.moneybook.feature.purchase.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseAttempt
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseQuery
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.GetPurchaseOfferUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.ObserveUnlockStatusUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.PurchaseUnlockUseCase
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.RestorePurchaseUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UnlockUiState(
    val status: UnlockStatus,
    val market: PurchaseMarket? = null,
    val price: String? = null,
    val isLoadingPrice: Boolean = false,
    val isWorking: Boolean = false,
    val message: UnlockMessage? = null,
)

enum class UnlockMessage { RESTORED, NOTHING_TO_RESTORE, RESTORE_FAILED, PURCHASE_FAILED }

sealed interface UnlockUiEvent {
    /** 결제 안내가 화면에 보였다. */
    data object OfferShown : UnlockUiEvent

    data object Purchase : UnlockUiEvent

    data object Restore : UnlockUiEvent
}

/** 결제 안내 화면과 설정의 '유료 기능'. */
class UnlockViewModel(
    observeUnlockStatus: ObserveUnlockStatusUseCase,
    private val getOffer: GetPurchaseOfferUseCase,
    private val purchaseUnlock: PurchaseUnlockUseCase,
    private val restorePurchase: RestorePurchaseUseCase,
) : ViewModel() {
    private val status = observeUnlockStatus()
    private val state = MutableStateFlow(UnlockUiState(status.value, getOffer.market))
    val uiState: StateFlow<UnlockUiState> = state.asStateFlow()

    init {
        viewModelScope.launch { status.collect { status -> state.update { it.copy(status = status) } } }
    }

    fun onEvent(event: UnlockUiEvent) {
        when (event) {
            UnlockUiEvent.OfferShown -> loadPrice()
            UnlockUiEvent.Purchase -> launchTask {
                when (purchaseUnlock()) {
                    PurchaseAttempt.FAILED -> UnlockMessage.PURCHASE_FAILED
                    PurchaseAttempt.COMPLETED, PurchaseAttempt.PENDING, PurchaseAttempt.CANCELLED -> null
                }
            }
            UnlockUiEvent.Restore -> launchTask {
                when (restorePurchase()) {
                    PurchaseQuery.OWNED -> UnlockMessage.RESTORED
                    PurchaseQuery.PENDING -> null
                    PurchaseQuery.NONE -> UnlockMessage.NOTHING_TO_RESTORE
                    PurchaseQuery.UNAVAILABLE -> UnlockMessage.RESTORE_FAILED
                }
            }
        }
    }

    private fun loadPrice() {
        if (state.value.price != null || state.value.isLoadingPrice) return
        state.update { it.copy(isLoadingPrice = true) }
        viewModelScope.launch {
            val price = getOffer.price()
            state.update { it.copy(price = price, isLoadingPrice = false) }
        }
    }

    /** 한 번에 하나만 실행한다. [block]이 null을 돌려주면 메시지를 띄우지 않는다. */
    private fun launchTask(block: suspend () -> UnlockMessage?) {
        if (state.value.isWorking) return
        state.update { it.copy(isWorking = true, message = null) }
        viewModelScope.launch {
            val message = block()
            state.update { it.copy(isWorking = false, message = message) }
        }
    }
}
