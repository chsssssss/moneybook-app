package io.github.chsssssss.moneybook.feature.yearend.presentation.component

import io.github.chsssssss.moneybook.core.model.TaxTreatment
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.tx_tax_culture
import moneybook.shared.generated.resources.tx_tax_culture_help
import moneybook.shared.generated.resources.tx_tax_exclude_help
import moneybook.shared.generated.resources.tx_tax_general
import moneybook.shared.generated.resources.tx_tax_general_help
import moneybook.shared.generated.resources.tx_tax_lease_loan_help
import moneybook.shared.generated.resources.tx_tax_market_help
import moneybook.shared.generated.resources.tx_tax_rent_help
import moneybook.shared.generated.resources.tx_tax_transport
import moneybook.shared.generated.resources.tx_tax_transport_help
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

/** 무엇에 쓴 돈인지 고를 때의 이름. 계산 화면의 이름([label])보다 풀어 쓴다. */
val TaxTreatment.purposeLabel: StringResource
    get() = when (this) {
        TaxTreatment.AUTO, TaxTreatment.GENERAL -> Res.string.tx_tax_general
        TaxTreatment.PUBLIC_TRANSPORT -> Res.string.tx_tax_transport
        TaxTreatment.CULTURE -> Res.string.tx_tax_culture
        TaxTreatment.TRADITIONAL_MARKET, TaxTreatment.MONTHLY_RENT, TaxTreatment.LEASE_LOAN, TaxTreatment.EXCLUDE -> label()
    }

val TaxTreatment.purposeHelp: StringResource
    get() = when (this) {
        TaxTreatment.AUTO, TaxTreatment.GENERAL -> Res.string.tx_tax_general_help
        TaxTreatment.PUBLIC_TRANSPORT -> Res.string.tx_tax_transport_help
        TaxTreatment.CULTURE -> Res.string.tx_tax_culture_help
        TaxTreatment.TRADITIONAL_MARKET -> Res.string.tx_tax_market_help
        TaxTreatment.MONTHLY_RENT -> Res.string.tx_tax_rent_help
        TaxTreatment.LEASE_LOAN -> Res.string.tx_tax_lease_loan_help
        TaxTreatment.EXCLUDE -> Res.string.tx_tax_exclude_help
    }
