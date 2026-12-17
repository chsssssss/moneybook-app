package io.github.chsssssss.moneybook.feature.savings.data.mapper

import io.github.chsssssss.moneybook.feature.savings.data.local.SavingsProductEntity
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType

/** 월 납입이 없으면 납입일은 저장하지 않는다(null). 읽을 때는 0. */
internal fun SavingsProduct.toEntity() = SavingsProductEntity(
    id = id,
    accountId = accountId,
    institution = institution,
    type = terms.type.name,
    initialAmount = terms.initialAmount,
    monthlyAmount = terms.monthlyAmount,
    paymentDay = terms.paymentDay.takeIf { terms.monthlyAmount > 0 },
    startDate = terms.startDate,
    maturityDate = terms.maturityDate,
    annualRateBp = terms.annualRateBp,
    interestMethod = terms.interestMethod.name,
    taxType = terms.taxType.name,
    withdrawalAccountId = withdrawalAccountId,
    maturityAccountId = maturityAccountId,
    recurringRuleId = recurringRuleId,
    status = status.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun SavingsProductEntity.toDomain() = SavingsProduct(
    id = id,
    accountId = accountId,
    institution = institution,
    terms = SavingsTerms(
        type = SavingsType.valueOf(type),
        initialAmount = initialAmount,
        monthlyAmount = monthlyAmount,
        paymentDay = paymentDay ?: 0,
        startDate = startDate,
        maturityDate = maturityDate,
        annualRateBp = annualRateBp,
        interestMethod = InterestMethod.valueOf(interestMethod),
        taxType = TaxType.valueOf(taxType),
    ),
    withdrawalAccountId = withdrawalAccountId,
    maturityAccountId = maturityAccountId,
    recurringRuleId = recurringRuleId,
    status = SavingsStatus.valueOf(status),
    createdAt = createdAt,
    updatedAt = updatedAt,
)
