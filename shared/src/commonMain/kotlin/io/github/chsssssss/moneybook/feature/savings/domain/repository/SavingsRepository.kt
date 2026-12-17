package io.github.chsssssss.moneybook.feature.savings.domain.repository

import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import kotlinx.coroutines.flow.Flow

/** 예적금 상품 저장소. 여러 행을 함께 바꾸는 작업은 UseCase가 트랜잭션으로 묶는다. */
interface SavingsRepository {
    /** 만기일 순. */
    fun observeAll(): Flow<List<SavingsProduct>>

    suspend fun findById(id: String): SavingsProduct?

    suspend fun findByAccountId(accountId: String): SavingsProduct?

    /** 같은 계좌에 이미 상품이 있으면 실패한다(account_id UNIQUE). */
    suspend fun insert(product: SavingsProduct)

    suspend fun update(product: SavingsProduct)
}
