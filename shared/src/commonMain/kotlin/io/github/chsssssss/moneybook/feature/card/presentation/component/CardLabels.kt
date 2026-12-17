package io.github.chsssssss.moneybook.feature.card.presentation.component

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.card.domain.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.card_basis_approval
import moneybook.shared.generated.resources.card_basis_other
import moneybook.shared.generated.resources.card_basis_purchase
import moneybook.shared.generated.resources.card_kind_check
import moneybook.shared.generated.resources.card_kind_credit
import moneybook.shared.generated.resources.card_refund_original
import moneybook.shared.generated.resources.card_refund_refund_month
import moneybook.shared.generated.resources.exclusion_annual_fee
import moneybook.shared.generated.resources.exclusion_apartment_fee
import moneybook.shared.generated.resources.exclusion_discounted_transaction
import moneybook.shared.generated.resources.exclusion_gift_card
import moneybook.shared.generated.resources.exclusion_interest_free_installment
import moneybook.shared.generated.resources.exclusion_prepaid_card
import moneybook.shared.generated.resources.exclusion_public_transport
import moneybook.shared.generated.resources.exclusion_tax
import moneybook.shared.generated.resources.exclusion_utility_bill
import org.jetbrains.compose.resources.StringResource

val CardKind.label: StringResource
    get() = when (this) {
        CardKind.CHECK -> Res.string.card_kind_check
        CardKind.CREDIT -> Res.string.card_kind_credit
    }

val ExclusionType.label: StringResource
    get() = when (this) {
        ExclusionType.GIFT_CARD -> Res.string.exclusion_gift_card
        ExclusionType.PREPAID_CARD -> Res.string.exclusion_prepaid_card
        ExclusionType.TAX -> Res.string.exclusion_tax
        ExclusionType.UTILITY_BILL -> Res.string.exclusion_utility_bill
        ExclusionType.APARTMENT_FEE -> Res.string.exclusion_apartment_fee
        ExclusionType.ANNUAL_FEE -> Res.string.exclusion_annual_fee
        ExclusionType.INTEREST_FREE_INSTALLMENT -> Res.string.exclusion_interest_free_installment
        ExclusionType.DISCOUNTED_TRANSACTION -> Res.string.exclusion_discounted_transaction
        ExclusionType.PUBLIC_TRANSPORT -> Res.string.exclusion_public_transport
    }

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
