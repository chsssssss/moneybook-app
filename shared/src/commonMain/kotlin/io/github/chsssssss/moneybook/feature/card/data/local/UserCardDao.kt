package io.github.chsssssss.moneybook.feature.card.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserCardDao {
    @Query("SELECT * FROM user_card ORDER BY sort_order, created_at")
    fun observeAll(): Flow<List<UserCardEntity>>

    @Query("SELECT * FROM user_card ORDER BY sort_order, created_at")
    suspend fun findAll(): List<UserCardEntity>

    @Query("SELECT * FROM user_card WHERE id = :id")
    suspend fun findById(id: String): UserCardEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM user_card")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: UserCardEntity)

    @Update
    suspend fun update(entity: UserCardEntity)
}
