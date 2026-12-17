package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.feature.card.domain.model.CardAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformanceSettings
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FakeCardRepository(initial: List<UserCard> = emptyList()) : CardRepository {
    private val cards = MutableStateFlow(initial.associateBy { it.id })
    private val policies = MutableStateFlow<Map<String, List<CardPerformancePolicy>>>(emptyMap())
    private val adjustments = MutableStateFlow<Map<String, CardAdjustment>>(emptyMap())

    override fun observeCards(): Flow<List<UserCard>> = cards.map { it.values.sortedBy { card -> card.sortOrder } }
    override suspend fun getCards(): List<UserCard> = cards.value.values.sortedBy { it.sortOrder }
    override suspend fun findById(id: String): UserCard? = cards.value[id]
    override suspend fun nextSortOrder(): Int = (cards.value.values.maxOfOrNull { it.sortOrder } ?: -1) + 1
    override suspend fun insert(card: UserCard) { cards.value += card.id to card }
    override suspend fun update(card: UserCard) { cards.value += card.id to card }

    override fun observePerformanceSettings(): Flow<Map<String, CardPerformanceSettings>> =
        combine(policies, adjustments) { p, a ->
            val byCard = a.values.groupBy { it.cardId }
            (p.keys + byCard.keys).associateWith { CardPerformanceSettings(p[it].orEmpty(), byCard[it].orEmpty()) }
        }

    override suspend fun savePolicy(cardId: String, policy: CardPerformancePolicy) {
        val others = policies.value[cardId].orEmpty().filter { it.effectiveFrom != policy.effectiveFrom }
        policies.value += cardId to (others + policy).sortedBy { it.effectiveFrom }
    }

    fun policiesOf(cardId: String): List<CardPerformancePolicy> = policies.value[cardId].orEmpty()

    override suspend fun insertAdjustment(adjustment: CardAdjustment) { adjustments.value += adjustment.id to adjustment }
    override suspend fun deleteAdjustment(id: String) { adjustments.value -= id }
}
