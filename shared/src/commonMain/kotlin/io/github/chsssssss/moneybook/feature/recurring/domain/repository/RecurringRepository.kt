package io.github.chsssssss.moneybook.feature.recurring.domain.repository

import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** 반복 규칙·예정 거래 저장소. 여러 행을 바꾸는 작업은 UseCase가 `TransactionRunner`로 묶는다. */
interface RecurringRepository {
    fun observeRules(): Flow<List<RecurringRule>>

    suspend fun findRule(id: String): RecurringRule?

    suspend fun findActiveRules(): List<RecurringRule>

    suspend fun insertRule(rule: RecurringRule)

    suspend fun updateRule(rule: RecurringRule)

    /** 날짜가 [start] ~ [endInclusive]인 예정 거래(모든 상태). */
    fun observeScheduledBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<ScheduledTransaction>>

    suspend fun findScheduled(id: String): ScheduledTransaction?

    /** 확정 거래와 연결된 회차 전부(통계의 정기·구독 구분용). */
    fun observeLinkedScheduled(): Flow<List<ScheduledTransaction>>

    /** 규칙의 모든 회차(회차 번호 순). */
    suspend fun findScheduledByRule(ruleId: String): List<ScheduledTransaction>

    suspend fun findScheduledByTransaction(transactionId: String): ScheduledTransaction?

    /** 없는 (규칙, 회차)만 넣는다. 이미 있으면 그대로 둔다. @return 새로 넣은 개수 */
    suspend fun insertMissing(schedules: List<ScheduledTransaction>): Int

    suspend fun updateScheduled(schedule: ScheduledTransaction)
}
