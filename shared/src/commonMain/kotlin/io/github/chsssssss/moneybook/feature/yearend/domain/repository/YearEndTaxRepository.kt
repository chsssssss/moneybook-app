package io.github.chsssssss.moneybook.feature.yearend.domain.repository

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import kotlinx.coroutines.flow.Flow

/** 연말정산 기준과 분류 저장소. */
interface YearEndTaxRepository {
    fun observeSetting(year: Int): Flow<YearEndTaxSetting?>

    suspend fun findSetting(year: Int): YearEndTaxSetting?

    /** 그 해의 기준을 넣거나 바꾼다. */
    suspend fun saveSetting(setting: YearEndTaxSetting)

    /** 카테고리 ID → 연결한 종류. 연결하지 않은 카테고리는 없다. */
    fun observeCategoryRules(): Flow<Map<String, TaxTreatment>>

    /** [treatment]가 null이면 연결을 지운다. */
    suspend fun setCategoryRule(categoryId: String, treatment: TaxTreatment?)

    /** 청약통장으로 고른 계좌 ID. */
    fun observeSubscriptionAccounts(): Flow<Set<String>>

    suspend fun setSubscriptionAccount(accountId: String, selected: Boolean)
}
