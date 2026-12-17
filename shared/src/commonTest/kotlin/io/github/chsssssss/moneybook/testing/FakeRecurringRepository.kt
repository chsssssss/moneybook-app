package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.feature.ledger.domain.repository.LinkedScheduleReleaser
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.feature.recurring.domain.repository.RecurringRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** 메모리 저장소. DB와 같게 (규칙, 회차)·확정 거래 ID 중복을 막는다. */
class FakeRecurringRepository : RecurringRepository, LinkedScheduleReleaser {
    val rules = MutableStateFlow<Map<String, RecurringRule>>(emptyMap())
    val schedules = MutableStateFlow<Map<String, ScheduledTransaction>>(emptyMap())

    override fun observeRules(): Flow<List<RecurringRule>> = rules.map { it.values.toList() }
    override suspend fun findRule(id: String): RecurringRule? = rules.value[id]
    override suspend fun findActiveRules(): List<RecurringRule> = rules.value.values.filter { it.status == RuleStatus.ACTIVE }
    override suspend fun insertRule(rule: RecurringRule) {
        check(rule.id !in rules.value) { "duplicate rule ${rule.id}" }
        rules.value += rule.id to rule
    }
    override suspend fun updateRule(rule: RecurringRule) {
        check(rule.id in rules.value)
        rules.value += rule.id to rule
    }

    override fun observeScheduledBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<ScheduledTransaction>> =
        schedules.map { map -> map.values.filter { it.date in start..endInclusive }.sortedBy { it.date } }
    override suspend fun findScheduled(id: String): ScheduledTransaction? = schedules.value[id]
    override fun observeLinkedScheduled(): Flow<List<ScheduledTransaction>> =
        schedules.map { map -> map.values.filter { it.transactionId != null } }
    override suspend fun findScheduledByRule(ruleId: String): List<ScheduledTransaction> =
        schedules.value.values.filter { it.ruleId == ruleId }.sortedBy { it.occurrenceIndex }
    override suspend fun findScheduledByTransaction(transactionId: String): ScheduledTransaction? =
        schedules.value.values.firstOrNull { it.transactionId == transactionId }

    override suspend fun insertMissing(schedules: List<ScheduledTransaction>): Int {
        var inserted = 0
        for (s in schedules) {
            val exists = this.schedules.value.values.any { it.ruleId == s.ruleId && it.occurrenceIndex == s.occurrenceIndex }
            if (exists || s.id in this.schedules.value) continue
            this.schedules.value += s.id to s
            inserted++
        }
        return inserted
    }

    override suspend fun updateScheduled(schedule: ScheduledTransaction) {
        check(schedule.id in schedules.value)
        val txn = schedule.transactionId
        check(txn == null || schedules.value.values.none { it.transactionId == txn && it.id != schedule.id }) { "duplicate link $txn" }
        schedules.value += schedule.id to schedule
    }

    override suspend fun release(transactionId: String) {
        val linked = findScheduledByTransaction(transactionId) ?: return
        updateScheduled(linked.copy(status = ScheduleStatus.PENDING, transactionId = null))
    }

    fun byRule(ruleId: String): List<ScheduledTransaction> =
        schedules.value.values.filter { it.ruleId == ruleId }.sortedBy { it.occurrenceIndex }
}
