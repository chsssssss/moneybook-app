package io.github.chsssssss.moneybook.feature.yearend.presentation.component

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.yet_culture
import moneybook.shared.generated.resources.yet_market
import moneybook.shared.generated.resources.yet_rent
import moneybook.shared.generated.resources.yet_transport
import moneybook.shared.generated.resources.yet_treatment_auto
import moneybook.shared.generated.resources.yet_treatment_exclude
import moneybook.shared.generated.resources.yet_treatment_general
import moneybook.shared.generated.resources.yet_treatment_lease_loan
import org.jetbrains.compose.resources.StringResource

/** 연말정산 종류 이름. */
fun TaxTreatment.label(): StringResource = when (this) {
    TaxTreatment.AUTO -> Res.string.yet_treatment_auto
    TaxTreatment.GENERAL -> Res.string.yet_treatment_general
    TaxTreatment.PUBLIC_TRANSPORT -> Res.string.yet_transport
    TaxTreatment.CULTURE -> Res.string.yet_culture
    TaxTreatment.TRADITIONAL_MARKET -> Res.string.yet_market
    TaxTreatment.MONTHLY_RENT -> Res.string.yet_rent
    TaxTreatment.LEASE_LOAN -> Res.string.yet_treatment_lease_loan
    TaxTreatment.EXCLUDE -> Res.string.yet_treatment_exclude
}
