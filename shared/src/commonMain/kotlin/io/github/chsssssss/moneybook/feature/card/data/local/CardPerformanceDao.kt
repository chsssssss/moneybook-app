package io.github.chsssssss.moneybook.feature.card.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** 카드 실적 정책·구간·월별 보정. 여러 행을 바꾸는 작업은 호출하는 쪽이 한 트랜잭션으로 묶는다. */
@Dao
interface CardPerformanceDao {
    @Query("SELECT * FROM card_performance_policy ORDER BY card_id, effective_from")
    fun observeAllPolicies(): Flow<List<CardPerformancePolicyEntity>>

    @Query("SELECT * FROM card_performance_tier ORDER BY policy_id, amount")
    fun observeAllTiers(): Flow<List<CardPerformanceTierEntity>>

    @Query("SELECT * FROM card_performance_adjustment ORDER BY card_id, month, created_at")
    fun observeAllAdjustments(): Flow<List<CardPerformanceAdjustmentEntity>>

    @Query("SELECT * FROM card_performance_policy WHERE card_id = :cardId ORDER BY effective_from")
    fun observePolicies(cardId: String): Flow<List<CardPerformancePolicyEntity>>

    @Query("SELECT * FROM card_performance_policy WHERE card_id = :cardId ORDER BY effective_from")
    suspend fun findPolicies(cardId: String): List<CardPerformancePolicyEntity>

    @Query("SELECT * FROM card_performance_policy WHERE card_id = :cardId AND effective_from = :effectiveFrom")
    suspend fun findPolicy(cardId: String, effectiveFrom: String): CardPerformancePolicyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPolicy(entity: CardPerformancePolicyEntity)

    @Update
    suspend fun updatePolicy(entity: CardPerformancePolicyEntity)

    @Query(
        "SELECT t.* FROM card_performance_tier t JOIN card_performance_policy p ON t.policy_id = p.id " +
            "WHERE p.card_id = :cardId ORDER BY t.amount",
    )
    fun observeTiers(cardId: String): Flow<List<CardPerformanceTierEntity>>

    @Query("SELECT * FROM card_performance_tier WHERE policy_id = :policyId ORDER BY amount")
    suspend fun findTiers(policyId: String): List<CardPerformanceTierEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTiers(entities: List<CardPerformanceTierEntity>)

    /** 정책 버전의 구간을 통째로 바꿀 때 먼저 지운다. 구간은 사용자 금융 거래가 아니라 설정값이다. */
    @Query("DELETE FROM card_performance_tier WHERE policy_id = :policyId")
    suspend fun deleteTiers(policyId: String)

    @Query("SELECT * FROM card_performance_adjustment WHERE card_id = :cardId ORDER BY month, created_at")
    fun observeAdjustments(cardId: String): Flow<List<CardPerformanceAdjustmentEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAdjustment(entity: CardPerformanceAdjustmentEntity)

    @Update
    suspend fun updateAdjustment(entity: CardPerformanceAdjustmentEntity)

    @Query("DELETE FROM card_performance_adjustment WHERE id = :id")
    suspend fun deleteAdjustment(id: String)
}
