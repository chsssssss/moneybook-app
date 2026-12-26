package io.github.chsssssss.moneybook.feature.yearend.data.repository

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxCategoryRuleEntity
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxDao
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxSettingEntity
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxSubscriptionAccountEntity
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.YearEndTaxRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomYearEndTaxRepository(private val dao: YearEndTaxDao, private val clock: Clock) : YearEndTaxRepository {
    override fun observeSetting(year: Int): Flow<YearEndTaxSetting?> = dao.observeSetting(year).map { it?.toDomain() }

    override suspend fun findSetting(year: Int): YearEndTaxSetting? = dao.findSetting(year)?.toDomain()

    override suspend fun saveSetting(setting: YearEndTaxSetting) {
        val now = clock.now()
        val existing = dao.findSetting(setting.year)
        if (existing == null) {
            dao.insertSetting(setting.toEntity(createdAt = now, updatedAt = now))
        } else {
            dao.updateSetting(setting.toEntity(createdAt = existing.createdAt, updatedAt = now))
        }
    }

    /** 이 버전이 모르는 종류(이후 버전에서 추가)는 연결하지 않은 것으로 본다. */
    override fun observeCategoryRules(): Flow<Map<String, TaxTreatment>> = dao.observeCategoryRules().map { rows ->
        buildMap {
            rows.forEach { row ->
                TaxTreatment.entries.firstOrNull { it.name == row.treatment }?.let { put(row.categoryId, it) }
            }
        }
    }

    override suspend fun setCategoryRule(categoryId: String, treatment: TaxTreatment?) {
        if (treatment == null) {
            dao.deleteCategoryRule(categoryId)
            return
        }
        val now = clock.now()
        val existing = dao.findCategoryRule(categoryId)
        if (existing == null) {
            dao.insertCategoryRule(YearEndTaxCategoryRuleEntity(categoryId, treatment.name, createdAt = now, updatedAt = now))
        } else {
            dao.updateCategoryRule(existing.copy(treatment = treatment.name, updatedAt = now))
        }
    }

    override fun observeSubscriptionAccounts(): Flow<Set<String>> =
        dao.observeSubscriptionAccounts().map { rows -> rows.mapTo(mutableSetOf()) { it.accountId } }

    override suspend fun setSubscriptionAccount(accountId: String, selected: Boolean) {
        if (selected) {
            dao.insertSubscriptionAccount(YearEndTaxSubscriptionAccountEntity(accountId, clock.now()))
        } else {
            dao.deleteSubscriptionAccount(accountId)
        }
    }
}

private fun YearEndTaxSetting.toEntity(createdAt: Instant, updatedAt: Instant) = YearEndTaxSettingEntity(
    year = year,
    totalSalary = totalSalary,
    minimumRateBp = minimumRateBp,
    creditRateBp = creditRateBp,
    debitRateBp = debitRateBp,
    transportRateBp = transportRateBp,
    cultureRateBp = cultureRateBp,
    marketRateBp = marketRateBp,
    baseLimit = baseLimit,
    extraLimit = extraLimit,
    subscriptionRateBp = subscriptionRateBp,
    subscriptionPaymentLimit = subscriptionPaymentLimit,
    rentRateBp = rentRateBp,
    rentPaymentLimit = rentPaymentLimit,
    leaseLoanRateBp = leaseLoanRateBp,
    housingLimit = housingLimit,
    taxableBase = taxableBase,
    determinedTax = determinedTax,
    previousRentCredit = previousRentCredit,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun YearEndTaxSettingEntity.toDomain() = YearEndTaxSetting(
    year = year,
    totalSalary = totalSalary,
    minimumRateBp = minimumRateBp,
    creditRateBp = creditRateBp,
    debitRateBp = debitRateBp,
    transportRateBp = transportRateBp,
    cultureRateBp = cultureRateBp,
    marketRateBp = marketRateBp,
    baseLimit = baseLimit,
    extraLimit = extraLimit,
    subscriptionRateBp = subscriptionRateBp,
    subscriptionPaymentLimit = subscriptionPaymentLimit,
    rentRateBp = rentRateBp,
    rentPaymentLimit = rentPaymentLimit,
    leaseLoanRateBp = leaseLoanRateBp,
    housingLimit = housingLimit,
    taxableBase = taxableBase,
    determinedTax = determinedTax,
    previousRentCredit = previousRentCredit,
)
