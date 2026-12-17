package io.github.chsssssss.moneybook.feature.card.data.repository

import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 사용자 카드를 거래 입력의 결제 카드로 제공한다. */
class CardPaymentSource(private val cards: CardRepository) : PaymentCardSource {
    override fun observeCards(): Flow<List<PaymentCard>> = cards.observeCards().map { list -> list.map { it.toPaymentCard() } }

    override suspend fun findCard(id: String): PaymentCard? = cards.findById(id)?.toPaymentCard()

    private fun UserCard.toPaymentCard() = PaymentCard(id, name, kind, linkedAccountId, isActive)
}
