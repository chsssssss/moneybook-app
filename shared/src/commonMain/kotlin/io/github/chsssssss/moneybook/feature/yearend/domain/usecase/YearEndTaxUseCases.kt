package io.github.chsssssss.moneybook.feature.yearend.domain.usecase

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxClassification
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.TaxPurposeReaderSource
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.YearEndTaxRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeHistory
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeReader
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxReview
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxReviewGroup
import io.github.chsssssss.moneybook.feature.yearend.domain.service.YearEndTaxEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlin.time.Clock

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

/** 카테고리 연결과 지난 기록으로 지출의 연말정산 종류를 정하는 자료. */
class ObserveTaxPurposeReaderUseCase(
    private val transactions: TransactionRepository,
    private val repository: YearEndTaxRepository,
) : TaxPurposeReaderSource {
    override fun observe(excludeTransactionId: String?): Flow<TaxPurposeReader> =
        combine(transactions.observeAll(), repository.observeCategoryRules()) { all, rules ->
            TaxPurposeReader(rules, TaxPurposeHistory.from(all.filter { it.id != excludeTransactionId }))
        }
}

/** 한 해의 확인할 지출([TaxReview]). 지난 선택은 다른 해의 기록에서도 찾는다. */
class ObserveTaxReviewUseCase(
    private val transactions: TransactionRepository,
    private val readers: TaxPurposeReaderSource,
) {
    operator fun invoke(year: Int): Flow<List<TaxReviewGroup>> =
        combine(transactions.observeBetween(LocalDate(year, 1, 1), LocalDate(year, 12, 31)), readers.observe(null)) { list, reader ->
            TaxReview.find(list, reader)
        }
}

/**
 * 확인한 종류를 하나의 DB 트랜잭션으로 저장하고, 연결된 환불도 같은 종류로 맞춘다.
 * 화면을 연 뒤 지워졌거나 종류를 이미 고른 지출은 건너뛴다.
 */
class SaveTaxReviewUseCase(
    private val transactions: TransactionRepository,
    private val runner: TransactionRunner,
    private val clock: Clock,
) {
    /** @param choices 거래 ID → 고른 종류([TaxTreatment.AUTO] 아님) */
    suspend operator fun invoke(choices: Map<String, TaxTreatment>) = runner.inTransaction {
        val now = clock.now()
        for ((id, treatment) in choices) {
            val expense = transactions.findById(id) as? Transaction.Expense ?: continue
            if (expense.taxTreatment != TaxTreatment.AUTO || treatment == TaxTreatment.AUTO) continue
            transactions.update(expense.copy(taxTreatment = treatment, updatedAt = now))
            transactions.setRefundsTaxTreatment(id, treatment)
        }
    }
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
            listOf(
                totalSalary, baseLimit, extraLimit, subscriptionPaymentLimit, rentPaymentLimit, housingLimit,
                taxableBase, determinedTax, previousRentCredit,
            )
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

/** 지난해 원천징수영수증의 숫자만 바꾼다. 그 해의 총급여·공제율·한도는 그대로 둔다. 비운 칸은 null. */
class SaveTaxReceiptUseCase(
    private val repository: YearEndTaxRepository,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(year: Int, taxableBase: Long?, determinedTax: Long?, previousRentCredit: Long?) {
        require(listOf(taxableBase, determinedTax, previousRentCredit).all { it == null || it >= 0 }) { "금액은 0 이상" }
        runner.inTransaction {
            val setting = repository.findSetting(year) ?: YearEndTaxSetting(year)
            repository.saveSetting(
                setting.copy(taxableBase = taxableBase, determinedTax = determinedTax, previousRentCredit = previousRentCredit),
            )
        }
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
