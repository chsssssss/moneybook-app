package io.github.chsssssss.moneybook.feature.settings.presentation

import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvLabels
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CsvLabelProvider
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.csv_header_account
import moneybook.shared.generated.resources.csv_header_amount
import moneybook.shared.generated.resources.csv_header_category
import moneybook.shared.generated.resources.csv_header_date
import moneybook.shared.generated.resources.csv_header_description
import moneybook.shared.generated.resources.csv_header_memo
import moneybook.shared.generated.resources.csv_header_target
import moneybook.shared.generated.resources.csv_header_type
import moneybook.shared.generated.resources.csv_decrease
import moneybook.shared.generated.resources.csv_increase
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_refund
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.ledger_card_payment
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** CSV 머리글·유형 이름을 Compose 리소스(한국어)에서 읽는다. */
class ResourceCsvLabels : CsvLabelProvider {
    override suspend fun labels(): CsvLabels = CsvLabels(
        header = listOf(
            Res.string.csv_header_date,
            Res.string.csv_header_type,
            Res.string.csv_header_amount,
            Res.string.csv_header_category,
            Res.string.csv_header_account,
            Res.string.csv_header_target,
            Res.string.csv_header_description,
            Res.string.csv_header_memo,
        ).map { getString(it) },
        types = TransactionType.entries.associateWith { getString(it.csvLabel) },
        increase = getString(Res.string.csv_increase),
        decrease = getString(Res.string.csv_decrease),
    )

    private val TransactionType.csvLabel: StringResource
        get() = when (this) {
            TransactionType.INCOME -> Res.string.entry_type_income
            TransactionType.EXPENSE -> Res.string.entry_type_expense
            TransactionType.TRANSFER -> Res.string.entry_type_transfer
            TransactionType.REFUND -> Res.string.entry_type_refund
            TransactionType.CARD_PAYMENT -> Res.string.ledger_card_payment
            TransactionType.BALANCE_ADJUSTMENT -> Res.string.ledger_balance_adjustment
        }
}
