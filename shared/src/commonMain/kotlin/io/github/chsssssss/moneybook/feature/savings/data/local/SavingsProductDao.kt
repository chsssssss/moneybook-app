package io.github.chsssssss.moneybook.feature.savings.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsProductDao {
    @Query("SELECT * FROM savings_product ORDER BY maturity_date, created_at")
    fun observeAll(): Flow<List<SavingsProductEntity>>

    @Query("SELECT * FROM savings_product WHERE id = :id")
    suspend fun findById(id: String): SavingsProductEntity?

    @Query("SELECT * FROM savings_product WHERE account_id = :accountId")
    suspend fun findByAccountId(accountId: String): SavingsProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SavingsProductEntity)

    @Update
    suspend fun update(entity: SavingsProductEntity)
}
