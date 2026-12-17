package io.github.chsssssss.moneybook.feature.recurring.data.repository

import io.github.chsssssss.moneybook.feature.ledger.domain.repository.LinkedScheduleReleaser
import io.github.chsssssss.moneybook.feature.recurring.data.local.RecurringRuleDao
import io.github.chsssssss.moneybook.feature.recurring.data.local.ScheduledTransactionDao
import io.github.chsssssss.moneybook.feature.recurring.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.recurring.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Clock

class RoomRecurringRepository(
    private val rules: RecurringRuleDao,
    private val schedules: ScheduledTransactionDao,
    private val clock: Clock,
) : RecurringRepository, LinkedScheduleReleaser {
    override fun observeRules(): Flow<List<RecurringRule>> = rules.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun findRule(id: String): RecurringRule? = rules.findById(id)?.toDomain()

    override suspend fun findActiveRules(): List<RecurringRule> = rules.findActive().map { it.toDomain() }

    override suspend fun insertRule(rule: RecurringRule) = rules.insert(rule.toEntity())

    override suspend fun updateRule(rule: RecurringRule) = rules.update(rule.toEntity())

    override fun observeScheduledBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<ScheduledTransaction>> =
        schedules.observeBetween(start, endInclusive).map { list -> list.map { it.toDomain() } }

    override suspend fun findScheduled(id: String): ScheduledTransaction? = schedules.findById(id)?.toDomain()

    override fun observeLinkedScheduled(): Flow<List<ScheduledTransaction>> =
        schedules.observeLinked().map { list -> list.map { it.toDomain() } }

    override suspend fun findScheduledByRule(ruleId: String): List<ScheduledTransaction> =
        schedules.findByRule(ruleId).map { it.toDomain() }

    override suspend fun findScheduledByTransaction(transactionId: String): ScheduledTransaction? =
        schedules.findByTransaction(transactionId)?.toDomain()

    override suspend fun insertMissing(schedules: List<ScheduledTransaction>): Int =
        this.schedules.insertMissing(schedules.map { it.toEntity() }).count { it != -1L }

    override suspend fun updateScheduled(schedule: ScheduledTransaction) = schedules.update(schedule.toEntity())

    override suspend fun release(transactionId: String) {
        val linked = findScheduledByTransaction(transactionId) ?: return
        updateScheduled(linked.copy(status = ScheduleStatus.PENDING, transactionId = null, updatedAt = clock.now()))
    }
}
