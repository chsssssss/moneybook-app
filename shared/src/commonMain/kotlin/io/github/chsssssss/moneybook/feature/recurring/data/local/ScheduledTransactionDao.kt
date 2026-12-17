package io.github.chsssssss.moneybook.feature.recurring.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

@Dao
interface ScheduledTransactionDao {
    /** 날짜가 [start] ~ [endInclusive]인 예정 거래(모든 상태). */
    @Query("SELECT * FROM scheduled_transaction WHERE date BETWEEN :start AND :endInclusive ORDER BY date, rule_id, occurrence_index")
    fun observeBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<ScheduledTransactionEntity>>

    @Query("SELECT * FROM scheduled_transaction WHERE rule_id = :ruleId ORDER BY occurrence_index")
    suspend fun findByRule(ruleId: String): List<ScheduledTransactionEntity>

    @Query("SELECT * FROM scheduled_transaction WHERE id = :id")
    suspend fun findById(id: String): ScheduledTransactionEntity?

    @Query("SELECT * FROM scheduled_transaction WHERE transaction_id IS NOT NULL")
    fun observeLinked(): Flow<List<ScheduledTransactionEntity>>

    @Query("SELECT * FROM scheduled_transaction WHERE transaction_id = :transactionId")
    suspend fun findByTransaction(transactionId: String): ScheduledTransactionEntity?

    /**
     * 없는 회차만 넣는다. 이미 있는 (rule_id, occurrence_index)는 건드리지 않는다(멱등 실체화).
     * @return 행마다 새 rowid, 무시된 행은 -1
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(entities: List<ScheduledTransactionEntity>): List<Long>

    @Update
    suspend fun update(entity: ScheduledTransactionEntity)
}
