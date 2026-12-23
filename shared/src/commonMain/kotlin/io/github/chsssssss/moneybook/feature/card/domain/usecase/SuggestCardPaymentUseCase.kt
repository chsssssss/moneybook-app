package io.github.chsssssss.moneybook.feature.card.domain.usecase

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPaymentSuggester
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestion
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CardPaymentSuggestions
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** 카드 대금 상환 입력의 처음 값을 구한다. 계산은 [CardPaymentSuggester]가 한다. */
class SuggestCardPaymentUseCase(
    private val cards: CardRepository,
    private val transactions: TransactionRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) : CardPaymentSuggestions {
    override suspend fun suggest(cardId: String): CardPaymentSuggestion? {
        val card = cards.findById(cardId)?.takeIf { it.kind == CardKind.CREDIT } ?: return null
        return CardPaymentSuggester.suggest(card, transactions.observeAll().first(), clock.todayIn(timeZone))
    }
}
