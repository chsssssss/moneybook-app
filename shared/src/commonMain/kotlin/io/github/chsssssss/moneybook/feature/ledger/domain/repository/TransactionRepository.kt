package io.github.chsssssss.moneybook.feature.ledger.domain.repository

import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** 확정 거래 저장소. 여러 행을 바꾸는 작업은 UseCase가 `TransactionRunner`로 묶는다. */
interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>

    /** 날짜가 [start] ~ [endInclusive]인 거래(양 끝 포함). */
    fun observeBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<Transaction>>

    /** 가장 이른 거래 날짜. 거래가 없으면 null. */
    fun observeEarliestDate(): Flow<LocalDate?>

    /** 확정 거래가 하나라도 있는 날짜. */
    fun observeTransactionDates(): Flow<Set<LocalDate>>

    suspend fun findById(id: String): Transaction?

    /** [cardId]로 결제·환불·상환한 모든 거래, 날짜 오름차순. */
    suspend fun getByCard(cardId: String): List<Transaction>

    /** [originalId]에 연결된 환불 금액 합계. [excludeRefundId]인 환불은 뺀다. */
    suspend fun refundTotal(originalId: String, excludeRefundId: String = ""): Long

    suspend fun insert(transaction: Transaction)

    /** 거래 내용을 바꾼다. 카드 실적 태그는 그대로 둔다(태그는 [setPerformanceTag]로만 바꾼다). */
    suspend fun update(transaction: Transaction)

    /** 거래의 카드 실적 태그. 거래가 없거나 태그가 없으면 [PerformanceTag.None]. */
    suspend fun findPerformanceTag(id: String): PerformanceTag

    suspend fun setPerformanceTag(id: String, tag: PerformanceTag)

    /** 태그가 있는 거래만(ID → 태그). */
    fun observePerformanceTags(): Flow<Map<String, PerformanceTag>>

    /** [originalId]에 연결된 환불의 '수입·지출에서 제외' 표시를 [excluded]로 맞춘다. */
    suspend fun setRefundsExcluded(originalId: String, excluded: Boolean)

    /** [originalId]에 연결된 환불의 연말정산 종류를 [treatment]로 맞춘다. */
    suspend fun setRefundsTaxTreatment(originalId: String, treatment: TaxTreatment)

    suspend fun delete(id: String)
}
