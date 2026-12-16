package io.github.chsssssss.moneybook.feature.settings.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSettingsDao {
    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    fun observeValue(key: String): Flow<String?>

    @Query("SELECT * FROM app_settings WHERE `key` = :key")
    suspend fun find(key: String): AppSettingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: AppSettingEntity)

    /** 처음 저장하면 createdAt을 [now]로, 이미 있으면 createdAt을 유지하고 value·updatedAt만 바꾼다. */
    @Transaction
    suspend fun put(key: String, value: String, now: Instant) {
        val existing = find(key)
        insertOrReplace(
            AppSettingEntity(
                key = key,
                value = value,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
    }
}
