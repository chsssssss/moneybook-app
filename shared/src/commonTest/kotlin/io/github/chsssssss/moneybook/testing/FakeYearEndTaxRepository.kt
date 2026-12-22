package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.YearEndTaxRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeYearEndTaxRepository(
    settings: List<YearEndTaxSetting> = emptyList(),
    rules: Map<String, TaxTreatment> = emptyMap(),
) : YearEndTaxRepository {
    val settings = MutableStateFlow(settings.associateBy { it.year })
    val rules = MutableStateFlow(rules)
    val accounts = MutableStateFlow<Set<String>>(emptySet())

    override fun observeSetting(year: Int): Flow<YearEndTaxSetting?> = settings.map { it[year] }
    override suspend fun findSetting(year: Int): YearEndTaxSetting? = settings.value[year]
    override suspend fun saveSetting(setting: YearEndTaxSetting) { settings.value += setting.year to setting }
    override fun observeCategoryRules(): Flow<Map<String, TaxTreatment>> = rules
    override suspend fun setCategoryRule(categoryId: String, treatment: TaxTreatment?) {
        rules.value = if (treatment == null) rules.value - categoryId else rules.value + (categoryId to treatment)
    }
    override fun observeSubscriptionAccounts(): Flow<Set<String>> = accounts
    override suspend fun setSubscriptionAccount(accountId: String, selected: Boolean) {
        accounts.value = if (selected) accounts.value + accountId else accounts.value - accountId
    }
}
