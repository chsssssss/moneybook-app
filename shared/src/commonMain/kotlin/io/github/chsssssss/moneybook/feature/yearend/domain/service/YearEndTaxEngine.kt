package io.github.chsssssss.moneybook.feature.yearend.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.resolveTaxTreatment
import io.github.chsssssss.moneybook.core.util.LongMath
import io.github.chsssssss.moneybook.feature.yearend.domain.model.CardDeduction
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxClassification
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxUsage
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary

/**
 * 연말정산 사용액과 예상 공제액(ACCOUNTING_RULES 6.5, ADR-0017). UI·DB 없는 순수 함수다.
 * 공제율과 한도는 입력값([YearEndTaxSetting])만 쓰고, 원 단위 아래는 버린다.
 */
object YearEndTaxEngine {

    /**
     * [setting] 연도의 요약.
     *
     * @param transactions 확정 거래. 다른 해가 섞여 있어도 된다(1월 1일 ~ 12월 31일만 쓴다).
     */
    fun summarize(
        setting: YearEndTaxSetting,
        transactions: Iterable<Transaction>,
        classification: TaxClassification,
    ): YearEndTaxSummary {
        val usage = usageOf(setting, transactions, classification)
        val minimum = minimumUsage(setting)
        val subscription = limitedShare(usage.subscription, setting.subscriptionPaymentLimit, setting.subscriptionRateBp)
        val leaseLoan = setting.leaseLoanRateBp?.takeIf { setting.housingLimit != null }?.let { share(usage.leaseLoan, it) }
        val housing = if (subscription == null && leaseLoan == null) {
            null
        } else {
            val sum = (subscription ?: 0L) + (leaseLoan ?: 0L)
            setting.housingLimit?.let { minOf(sum, it) } ?: sum
        }
        val card = minimum?.let { cardDeduction(setting, usage, it) }
        val rent = limitedShare(usage.rent, setting.rentPaymentLimit, setting.rentRateBp)
        return YearEndTaxSummary(
            year = setting.year,
            usage = usage,
            minimumUsage = minimum,
            card = card,
            subscriptionDeduction = subscription,
            leaseLoanDeduction = leaseLoan,
            housingDeduction = housing,
            rentCredit = rent,
            taxSaving = TaxSavingEngine.calculate(setting, card?.amount, housing, rent),
        )
    }

    /**
     * 종류별 사용액. 환불은 환불일이 속한 해에서 뺀다. '수입·지출에서 제외' 거래도 실제 결제이므로 넣는다.
     * 청약 납입액은 청약통장이 아닌 계좌에서 청약통장으로 옮긴 이체의 합이다.
     */
    fun usageOf(
        setting: YearEndTaxSetting,
        transactions: Iterable<Transaction>,
        classification: TaxClassification,
    ): TaxUsage {
        val sums = LongArray(Bucket.entries.size)
        for (transaction in transactions) {
            if (transaction.date.year != setting.year) continue
            when (transaction) {
                is Transaction.Expense -> {
                    val bucket = bucketOf(setting, transaction.payment, transaction.taxTreatment, transaction.categoryId, classification)
                    sums[bucket.ordinal] += transaction.amount
                }
                is Transaction.Refund -> {
                    val bucket = bucketOf(setting, transaction.payment, transaction.taxTreatment, transaction.categoryId, classification)
                    sums[bucket.ordinal] -= transaction.amount
                }
                is Transaction.Transfer -> {
                    val accounts = classification.subscriptionAccountIds
                    if (transaction.toAccountId in accounts && transaction.fromAccountId !in accounts) {
                        sums[Bucket.SUBSCRIPTION.ordinal] += transaction.amount
                    }
                }
                is Transaction.Income, is Transaction.CardPayment, is Transaction.BalanceAdjustment -> Unit
            }
        }
        fun of(bucket: Bucket) = sums[bucket.ordinal].coerceAtLeast(0)
        return TaxUsage(
            credit = of(Bucket.CREDIT),
            debit = of(Bucket.DEBIT),
            cashReceipt = of(Bucket.CASH_RECEIPT),
            culture = of(Bucket.CULTURE),
            transport = of(Bucket.TRANSPORT),
            market = of(Bucket.MARKET),
            rent = of(Bucket.RENT),
            leaseLoan = of(Bucket.LEASE_LOAN),
            subscription = of(Bucket.SUBSCRIPTION),
            excluded = of(Bucket.EXCLUDED),
            uncounted = of(Bucket.UNCOUNTED),
        )
    }

    /** 최저 사용 기준 금액. 총급여나 비율을 넣지 않았으면 null. */
    fun minimumUsage(setting: YearEndTaxSetting): Long? {
        val salary = setting.totalSalary ?: return null
        return setting.minimumRateBp?.let { share(salary, it) }
    }

    /**
     * 카드·현금영수증 공제.
     *
     * 최저 사용 기준은 신용카드 → 체크카드·현금영수증·문화비 → 대중교통·전통시장 순으로 채운다.
     * 기본 한도를 넘은 공제액은 대중교통·문화비·전통시장 공제액과 추가 한도 안에서 더 인정한다.
     *
     * @return 신용·체크 공제율이나 기본 한도를 넣지 않았으면 null.
     */
    private fun cardDeduction(setting: YearEndTaxSetting, usage: TaxUsage, minimum: Long): CardDeduction? {
        val credit = setting.creditRateBp ?: return null
        val debit = setting.debitRateBp ?: return null
        val baseLimit = setting.baseLimit ?: return null
        val special = listOf(
            usage.culture to (setting.cultureRateBp ?: 0),
            usage.transport to (setting.transportRateBp ?: 0),
            usage.market to (setting.marketRateBp ?: 0),
        )
        var left = minimum
        val beforeLimit = (listOf(usage.credit to credit, usage.debit + usage.cashReceipt to debit) + special)
            .sumOf { (amount, rate) ->
                val used = minOf(left, amount)
                left -= used
                share(amount - used, rate)
            }
        val base = minOf(beforeLimit, baseLimit)
        val extra = minOf(beforeLimit - base, special.sumOf { (amount, rate) -> share(amount, rate) }, setting.extraLimit ?: 0L)
        return CardDeduction(
            minimumUsage = minimum,
            overMinimum = (usage.cardTotal - minimum).coerceAtLeast(0),
            beforeLimit = beforeLimit,
            amount = base + extra,
        )
    }

    private fun limitedShare(amount: Long, limit: Long?, rateBp: Int?): Long? =
        if (limit == null || rateBp == null) null else share(minOf(amount, limit), rateBp)

    private fun share(amount: Long, rateBp: Int): Long = LongMath.mulDiv(amount, rateBp.toLong(), BP)

    private fun bucketOf(
        setting: YearEndTaxSetting,
        payment: PaymentMethod,
        own: TaxTreatment,
        categoryId: String,
        classification: TaxClassification,
    ): Bucket {
        val general = when (payment) {
            is PaymentMethod.CreditCard -> Bucket.CREDIT
            is PaymentMethod.CheckCard -> Bucket.DEBIT
            is PaymentMethod.Account -> Bucket.CASH_RECEIPT
        }
        val paidByCard = payment !is PaymentMethod.Account
        return when (resolveTaxTreatment(own, classification.categoryRules[categoryId], paidByCard)) {
            null -> Bucket.UNCOUNTED
            TaxTreatment.AUTO, TaxTreatment.GENERAL -> general
            TaxTreatment.PUBLIC_TRANSPORT -> if (setting.transportRateBp == null) general else Bucket.TRANSPORT
            TaxTreatment.CULTURE -> if (setting.cultureRateBp == null) general else Bucket.CULTURE
            TaxTreatment.TRADITIONAL_MARKET -> if (setting.marketRateBp == null) general else Bucket.MARKET
            TaxTreatment.MONTHLY_RENT -> Bucket.RENT
            TaxTreatment.LEASE_LOAN -> Bucket.LEASE_LOAN
            TaxTreatment.EXCLUDE -> Bucket.EXCLUDED
        }
    }

    private enum class Bucket {
        CREDIT, DEBIT, CASH_RECEIPT, CULTURE, TRANSPORT, MARKET, RENT, LEASE_LOAN, SUBSCRIPTION, EXCLUDED, UNCOUNTED,
    }

    private const val BP = 10_000L
}
