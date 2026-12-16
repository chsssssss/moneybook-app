package io.github.chsssssss.moneybook.feature.asset.presentation.component

import io.github.chsssssss.moneybook.core.model.AccountType
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.account_type_bank
import moneybook.shared.generated.resources.account_type_cash
import moneybook.shared.generated.resources.account_type_fixed_deposit
import moneybook.shared.generated.resources.account_type_flexible_savings
import moneybook.shared.generated.resources.account_type_installment_savings
import moneybook.shared.generated.resources.account_type_other
import org.jetbrains.compose.resources.StringResource

val AccountType.label: StringResource
    get() = when (this) {
        AccountType.CASH -> Res.string.account_type_cash
        AccountType.BANK -> Res.string.account_type_bank
        AccountType.FIXED_DEPOSIT -> Res.string.account_type_fixed_deposit
        AccountType.INSTALLMENT_SAVINGS -> Res.string.account_type_installment_savings
        AccountType.FLEXIBLE_SAVINGS -> Res.string.account_type_flexible_savings
        AccountType.OTHER -> Res.string.account_type_other
    }
