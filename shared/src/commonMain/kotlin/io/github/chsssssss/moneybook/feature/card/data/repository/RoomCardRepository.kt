package io.github.chsssssss.moneybook.feature.card.data.repository

import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceDao
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformancePolicyEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceTierEntity
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardDao
import io.github.chsssssss.moneybook.feature.card.data.mapper.toColumn
import io.github.chsssssss.moneybook.feature.card.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.card.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.card.domain.model.CardAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformanceSettings
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

class RoomCardRepository(
    private val cards: UserCardDao,
    private val performance: CardPerformanceDao,
    private val ids: IdGenerator,
    private val clock: Clock,
) : CardRepository {
    override fun observeCards(): Flow<List<UserCard>> = cards.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getCards(): List<UserCard> = cards.findAll().map { it.toDomain() }

    override suspend fun findById(id: String): UserCard? = cards.findById(id)?.toDomain()

    override suspend fun nextSortOrder(): Int = cards.maxSortOrder() + 1

    override suspend fun insert(card: UserCard) = cards.insert(card.toEntity())

    override suspend fun update(card: UserCard) = cards.update(card.toEntity())

    override fun observePerformanceSettings(): Flow<Map<String, CardPerformanceSettings>> = combine(
        performance.observeAllPolicies(),
        performance.observeAllTiers(),
        performance.observeAllAdjustments(),
    ) { policies, tiers, adjustments ->
        val tiersByPolicy = tiers.groupBy { it.policyId }
        val policiesByCard = policies.groupBy({ it.cardId }) { it.toDomain(tiersByPolicy[it.id].orEmpty()) }
        val adjustmentsByCard = adjustments.groupBy({ it.cardId }) { it.toDomain() }
        (policiesByCard.keys + adjustmentsByCard.keys).associateWith { cardId ->
            CardPerformanceSettings(policiesByCard[cardId].orEmpty(), adjustmentsByCard[cardId].orEmpty())
        }
    }

    override suspend fun savePolicy(cardId: String, policy: CardPerformancePolicy) {
        val now = clock.now()
        val month = policy.effectiveFrom.toString()
        val existing = performance.findPolicy(cardId, month)
        val policyId = if (existing == null) {
            val id = ids.newId()
            performance.insertPolicy(
                CardPerformancePolicyEntity(
                    id = id,
                    cardId = cardId,
                    effectiveFrom = month,
                    basis = policy.basis.name,
                    refundMonthRule = policy.refundMonthRule.name,
                    excludedTypes = policy.excludedTypes.toColumn(),
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            id
        } else {
            performance.updatePolicy(
                existing.copy(
                    basis = policy.basis.name,
                    refundMonthRule = policy.refundMonthRule.name,
                    excludedTypes = policy.excludedTypes.toColumn(),
                    updatedAt = now,
                ),
            )
            performance.deleteTiers(existing.id)
            existing.id
        }
        performance.insertTiers(policy.tiers.map { CardPerformanceTierEntity(ids.newId(), policyId, it.amount, it.name) })
    }

    override suspend fun insertAdjustment(adjustment: CardAdjustment) = performance.insertAdjustment(adjustment.toEntity())

    override suspend fun deleteAdjustment(id: String) = performance.deleteAdjustment(id)
}
