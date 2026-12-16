package io.github.chsssssss.moneybook.feature.ledger.domain.repository

import io.github.chsssssss.moneybook.core.model.Transaction
import kotlinx.coroutines.flow.Flow

/** 확정 거래 저장소. 여러 행을 바꾸는 작업은 UseCase가 `TransactionRunner`로 묶는다. */
interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>

    suspend fun findById(id: String): Transaction?

    /** [originalId]에 연결된 환불 금액 합계. [excludeRefundId]인 환불은 뺀다. */
    suspend fun refundTotal(originalId: String, excludeRefundId: String = ""): Long

    suspend fun insert(transaction: Transaction)

    suspend fun update(transaction: Transaction)

    suspend fun delete(id: String)
}
