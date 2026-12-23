package io.github.chsssssss.moneybook.feature.yearend.presentation.component

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.yet_cash_receipt
import moneybook.shared.generated.resources.yet_culture
import moneybook.shared.generated.resources.yet_market
import moneybook.shared.generated.resources.yet_rent
import moneybook.shared.generated.resources.yet_transport
import moneybook.shared.generated.resources.yet_treatment_auto
import moneybook.shared.generated.resources.yet_treatment_exclude
import moneybook.shared.generated.resources.yet_treatment_general
import moneybook.shared.generated.resources.yet_treatment_general_card
import moneybook.shared.generated.resources.yet_treatment_lease_loan
import org.jetbrains.compose.resources.StringResource

/** 연말정산 종류 이름. 일반은 결제수단에 따라 '일반 카드' 또는 '현금영수증'이다. [paidByCard]를 모르면 '일반'. */
fun TaxTreatment.label(paidByCard: Boolean? = null): StringResource = when (this) {
    TaxTreatment.AUTO -> Res.string.yet_treatment_auto
    TaxTreatment.GENERAL -> when (paidByCard) {
        null -> Res.string.yet_treatment_general
        true -> Res.string.yet_treatment_general_card
        false -> Res.string.yet_cash_receipt
    }
    TaxTreatment.PUBLIC_TRANSPORT -> Res.string.yet_transport
    TaxTreatment.CULTURE -> Res.string.yet_culture
    TaxTreatment.TRADITIONAL_MARKET -> Res.string.yet_market
    TaxTreatment.MONTHLY_RENT -> Res.string.yet_rent
    TaxTreatment.LEASE_LOAN -> Res.string.yet_treatment_lease_loan
    TaxTreatment.EXCLUDE -> Res.string.yet_treatment_exclude
}
