package io.github.chsssssss.moneybook.feature.card.presentation.component

import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.card_basis_approval
import moneybook.shared.generated.resources.card_basis_other
import moneybook.shared.generated.resources.card_basis_purchase
import moneybook.shared.generated.resources.card_refund_original
import moneybook.shared.generated.resources.card_refund_refund_month
import org.jetbrains.compose.resources.StringResource

// CardKind·ExclusionType 이름은 core/designsystem/component/ModelLabels.kt.

val PerformanceBasis.label: StringResource
    get() = when (this) {
        PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH -> Res.string.card_basis_approval
        PerformanceBasis.PURCHASE_DATE -> Res.string.card_basis_purchase
        PerformanceBasis.OTHER -> Res.string.card_basis_other
    }

val RefundMonthRule.label: StringResource
    get() = when (this) {
        RefundMonthRule.ORIGINAL_MONTH -> Res.string.card_refund_original
        RefundMonthRule.REFUND_MONTH -> Res.string.card_refund_refund_month
    }
