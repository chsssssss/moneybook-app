package io.github.chsssssss.moneybook.feature.yearend.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface YearEndTaxDao {
    @Query("SELECT * FROM year_end_tax_setting WHERE year = :year")
    fun observeSetting(year: Int): Flow<YearEndTaxSettingEntity?>

    @Query("SELECT * FROM year_end_tax_setting WHERE year = :year")
    suspend fun findSetting(year: Int): YearEndTaxSettingEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSetting(entity: YearEndTaxSettingEntity)

    @Update
    suspend fun updateSetting(entity: YearEndTaxSettingEntity)

    @Query("SELECT * FROM year_end_tax_category_rule")
    fun observeCategoryRules(): Flow<List<YearEndTaxCategoryRuleEntity>>

    @Query("SELECT * FROM year_end_tax_category_rule WHERE category_id = :categoryId")
    suspend fun findCategoryRule(categoryId: String): YearEndTaxCategoryRuleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategoryRule(entity: YearEndTaxCategoryRuleEntity)

    @Update
    suspend fun updateCategoryRule(entity: YearEndTaxCategoryRuleEntity)

    @Query("DELETE FROM year_end_tax_category_rule WHERE category_id = :categoryId")
    suspend fun deleteCategoryRule(categoryId: String)

    @Query("SELECT * FROM year_end_tax_subscription_account")
    fun observeSubscriptionAccounts(): Flow<List<YearEndTaxSubscriptionAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubscriptionAccount(entity: YearEndTaxSubscriptionAccountEntity)

    @Query("DELETE FROM year_end_tax_subscription_account WHERE account_id = :accountId")
    suspend fun deleteSubscriptionAccount(accountId: String)
}
