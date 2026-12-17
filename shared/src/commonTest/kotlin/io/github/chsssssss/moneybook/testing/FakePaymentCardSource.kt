package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CardRef
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakePaymentCardSource(initial: List<PaymentCard> = emptyList()) : PaymentCardSource {
    val state = MutableStateFlow(initial)

    override fun observeCards(): Flow<List<PaymentCard>> = state
    override suspend fun findCard(id: String): PaymentCard? = state.value.firstOrNull { it.id == id }

    /** SaveTransactionUseCase의 카드 검증용 목록. */
    fun refs(): List<CardRef> = state.value.map { CardRef(it.id, it.kind, it.isActive) }

    companion object {
        fun credit(id: String, isActive: Boolean = true) = PaymentCard(id, id, CardKind.CREDIT, linkedAccountId = null, isActive = isActive)
        fun check(id: String, linkedAccountId: String, isActive: Boolean = true) =
            PaymentCard(id, id, CardKind.CHECK, linkedAccountId, isActive)
    }
}
