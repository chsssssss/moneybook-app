package io.github.chsssssss.moneybook.feature.yearend.domain.usecase

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxClassification
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.YearEndTaxRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.service.YearEndTaxEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

/** 한 해(1월 1일 ~ 12월 31일)의 연말정산 요약. 월 시작일 설정은 쓰지 않는다. */
class ObserveYearEndTaxUseCase(
    private val transactions: TransactionRepository,
    private val repository: YearEndTaxRepository,
    private val classification: ObserveTaxClassificationUseCase,
) {
    operator fun invoke(year: Int): Flow<YearEndTaxSummary> =
        combine(
            transactions.observeBetween(LocalDate(year, 1, 1), LocalDate(year, 12, 31)),
            repository.observeSetting(year),
            classification(),
        ) { list, setting, classification ->
            YearEndTaxEngine.summarize(setting ?: YearEndTaxSetting(year), list, classification)
        }
}

/** 카테고리 연결과 청약통장. */
class ObserveTaxClassificationUseCase(private val repository: YearEndTaxRepository) {
    operator fun invoke(): Flow<TaxClassification> =
        combine(repository.observeCategoryRules(), repository.observeSubscriptionAccounts()) { rules, accounts ->
            TaxClassification(rules, accounts)
        }
}

/** 카테고리 ID → 연말정산 종류(거래 입력 화면의 '자동' 안내용). */
class ObserveCategoryTaxRulesUseCase(private val repository: YearEndTaxRepository) {
    operator fun invoke(): Flow<Map<String, TaxTreatment>> = repository.observeCategoryRules()
}

class GetYearEndTaxSettingUseCase(private val repository: YearEndTaxRepository) {
    suspend operator fun invoke(year: Int): YearEndTaxSetting? = repository.findSetting(year)
}

sealed interface SaveYearEndTaxSettingResult {
    data object Saved : SaveYearEndTaxSettingResult

    /** 비율이 0~100%를 벗어났거나 금액이 음수다. */
    data object Invalid : SaveYearEndTaxSettingResult
}

class SaveYearEndTaxSettingUseCase(
    private val repository: YearEndTaxRepository,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(setting: YearEndTaxSetting): SaveYearEndTaxSettingResult {
        val rates = with(setting) {
            listOf(
                minimumRateBp, creditRateBp, debitRateBp, transportRateBp, cultureRateBp, marketRateBp,
                subscriptionRateBp, rentRateBp, leaseLoanRateBp,
            )
        }
        val amounts = with(setting) {
            listOf(totalSalary, baseLimit, extraLimit, subscriptionPaymentLimit, rentPaymentLimit, housingLimit)
        }
        if (rates.any { it != null && it !in 0..MAX_RATE_BP } || amounts.any { it != null && it < 0 }) {
            return SaveYearEndTaxSettingResult.Invalid
        }
        runner.inTransaction { repository.saveSetting(setting) }
        return SaveYearEndTaxSettingResult.Saved
    }

    private companion object {
        const val MAX_RATE_BP = 10_000
    }
}

/** 카테고리를 연말정산 종류에 연결한다. null이나 [TaxTreatment.AUTO]·[TaxTreatment.GENERAL]이면 연결을 지운다. */
class SetCategoryTaxRuleUseCase(
    private val repository: YearEndTaxRepository,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(categoryId: String, treatment: TaxTreatment?) = runner.inTransaction {
        repository.setCategoryRule(categoryId, treatment?.takeIf { it in TaxTreatment.CATEGORY_OPTIONS })
    }
}

class SetSubscriptionAccountUseCase(
    private val repository: YearEndTaxRepository,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(accountId: String, selected: Boolean) = runner.inTransaction {
        repository.setSubscriptionAccount(accountId, selected)
    }
}
