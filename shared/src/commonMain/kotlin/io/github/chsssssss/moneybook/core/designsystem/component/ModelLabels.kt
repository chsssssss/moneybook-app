package io.github.chsssssss.moneybook.core.designsystem.component

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.ExclusionType
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.card_kind_check
import moneybook.shared.generated.resources.card_kind_credit
import moneybook.shared.generated.resources.exclusion_annual_fee
import moneybook.shared.generated.resources.exclusion_apartment_fee
import moneybook.shared.generated.resources.exclusion_discounted_transaction
import moneybook.shared.generated.resources.exclusion_gift_card
import moneybook.shared.generated.resources.exclusion_interest_free_installment
import moneybook.shared.generated.resources.exclusion_prepaid_card
import moneybook.shared.generated.resources.exclusion_public_transport
import moneybook.shared.generated.resources.exclusion_tax
import moneybook.shared.generated.resources.exclusion_utility_bill
import moneybook.shared.generated.resources.tx_check_card_from
import moneybook.shared.generated.resources.tx_credit_card_from
import org.jetbrains.compose.resources.StringResource

/** core/model 공통 모델의 화면 이름. 거래 입력(ledger)과 카드 화면이 함께 쓴다. */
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

/** 결제수단 목록에서 카드 이름 아래에 쓰는 출금 안내. 인자는 연결 계좌 이름. */
val CardKind.withdrawalLabel: StringResource
    get() = when (this) {
        CardKind.CREDIT -> Res.string.tx_credit_card_from
        CardKind.CHECK -> Res.string.tx_check_card_from
    }
