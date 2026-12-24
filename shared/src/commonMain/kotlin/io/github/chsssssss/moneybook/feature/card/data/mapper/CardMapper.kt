package io.github.chsssssss.moneybook.feature.card.data.mapper

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceAdjustmentEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformancePolicyEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceTierEntity
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardEntity
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.model.CardAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import kotlinx.datetime.YearMonth

fun UserCardEntity.toDomain(): UserCard = UserCard(
    id = id,
    name = name,
    kind = CardKind.valueOf(kind),
    linkedAccountId = linkedAccountId,
    billingCycle = if (billingStartDay != null && paymentDay != null) BillingCycle(billingStartDay, paymentDay) else null,
    catalogCardId = catalogCardId,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
    autoPayment = autoPayment,
    autoPaidThrough = autoPaidThrough,
)

fun UserCard.toEntity(): UserCardEntity = UserCardEntity(
    id = id,
    name = name,
    kind = kind.name,
    linkedAccountId = linkedAccountId,
    billingStartDay = billingCycle?.startDay,
    paymentDay = billingCycle?.paymentDay,
    autoPayment = autoPayment,
    autoPaidThrough = autoPaidThrough,
    catalogCardId = catalogCardId,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/** 정책 행과 그 구간으로 도메인 정책을 만든다. 모르는 제외 항목 이름은 건너뛴다(이후 버전에서 추가된 값). */
fun CardPerformancePolicyEntity.toDomain(tiers: List<CardPerformanceTierEntity>): CardPerformancePolicy =
    CardPerformancePolicy(
        effectiveFrom = YearMonth.parse(effectiveFrom),
        basis = PerformanceBasis.valueOf(basis),
        tiers = tiers.sortedBy { it.amount }.map { PerformanceTier(it.amount, it.name) },
        excludedTypes = excludedTypes.split(SEPARATOR)
            .mapNotNull { name -> ExclusionType.entries.firstOrNull { it.name == name } }
            .toSet(),
        refundMonthRule = RefundMonthRule.valueOf(refundMonthRule),
    )

fun Set<ExclusionType>.toColumn(): String = sortedBy { it.ordinal }.joinToString(SEPARATOR) { it.name }

fun CardPerformanceAdjustmentEntity.toDomain(): CardAdjustment =
    CardAdjustment(id, cardId, YearMonth.parse(month), amount, memo, createdAt, updatedAt)

fun CardAdjustment.toEntity(): CardPerformanceAdjustmentEntity =
    CardPerformanceAdjustmentEntity(id, cardId, month.toString(), amount, memo, createdAt, updatedAt)

private const val SEPARATOR = ","
