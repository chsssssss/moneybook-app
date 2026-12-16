package io.github.chsssssss.moneybook.feature.ledger.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerTransactionDao {
    @Query("SELECT * FROM ledger_transaction ORDER BY date, created_at")
    fun observeAll(): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transaction WHERE id = :id")
    suspend fun findById(id: String): LedgerTransactionEntity?

    /** [originalId]에 연결된 환불 금액 합계. [excludeId]인 환불은 뺀다(수정 중인 환불 자신). */
    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM ledger_transaction " +
            "WHERE type = 'REFUND' AND original_transaction_id = :originalId AND id != :excludeId",
    )
    suspend fun refundTotal(originalId: String, excludeId: String): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: LedgerTransactionEntity)

    @Update
    suspend fun update(entity: LedgerTransactionEntity)

    @Query("DELETE FROM ledger_transaction WHERE id = :id")
    suspend fun deleteById(id: String)
}
