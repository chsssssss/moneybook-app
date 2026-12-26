package io.github.chsssssss.moneybook.feature.yearend.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ConfirmDialog
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.PeriodNavigator
import io.github.chsssssss.moneybook.core.designsystem.component.RowChevron
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.navigation.BackGuard
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxUsage
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSummary
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.statistics_next_year
import moneybook.shared.generated.resources.statistics_previous_year
import moneybook.shared.generated.resources.statistics_year_title
import moneybook.shared.generated.resources.tax_review_open
import moneybook.shared.generated.resources.tax_review_open_body
import moneybook.shared.generated.resources.title_year_end_tax_classify
import moneybook.shared.generated.resources.tx_discard_body
import moneybook.shared.generated.resources.tx_discard_confirm
import moneybook.shared.generated.resources.tx_discard_edit_title
import moneybook.shared.generated.resources.tx_discard_keep
import moneybook.shared.generated.resources.yet_card_capped
import moneybook.shared.generated.resources.yet_card_deduction
import moneybook.shared.generated.resources.yet_cash_receipt
import moneybook.shared.generated.resources.yet_credit
import moneybook.shared.generated.resources.yet_culture
import moneybook.shared.generated.resources.yet_debit
import moneybook.shared.generated.resources.yet_excluded
import moneybook.shared.generated.resources.yet_housing_capped
import moneybook.shared.generated.resources.yet_income_deduction
import moneybook.shared.generated.resources.yet_lease_loan
import moneybook.shared.generated.resources.yet_left_out_title
import moneybook.shared.generated.resources.yet_market
import moneybook.shared.generated.resources.yet_minimum
import moneybook.shared.generated.resources.yet_not_entered
import moneybook.shared.generated.resources.yet_not_ready
import moneybook.shared.generated.resources.yet_note
import moneybook.shared.generated.resources.yet_open_setting
import moneybook.shared.generated.resources.yet_other_title
import moneybook.shared.generated.resources.yet_over_minimum
import moneybook.shared.generated.resources.yet_rent
import moneybook.shared.generated.resources.yet_subscription
import moneybook.shared.generated.resources.yet_tax_credit
import moneybook.shared.generated.resources.yet_transport
import moneybook.shared.generated.resources.yet_uncounted
import moneybook.shared.generated.resources.yet_until_minimum
import moneybook.shared.generated.resources.yet_usage_title
import moneybook.shared.generated.resources.yet_usage_total
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 연말정산: 1월 1일 ~ 12월 31일 사용액과 예상 공제액(ACCOUNTING_RULES 6.5). */
@Composable
fun YearEndTaxScreen(
    year: Int,
    onOpenSetting: (year: Int) -> Unit,
    onOpenClassify: () -> Unit,
    onOpenReview: (year: Int) -> Unit,
    onDiscard: () -> Unit,
    topBarKey: Any,
    modifier: Modifier = Modifier,
    viewModel: YearEndTaxViewModel = koinViewModel { parametersOf(YearEndTaxArgs(year)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = MoneybookTheme.spacing
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    BackGuard(owner = topBarKey, enabled = state.hasUnsavedChanges) { confirmDiscard = true }
    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .clearFocusOnTap()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        PeriodNavigator(
            title = stringResource(Res.string.statistics_year_title, state.year),
            previousLabel = stringResource(Res.string.statistics_previous_year),
            nextLabel = stringResource(Res.string.statistics_next_year),
            onPrevious = { viewModel.onEvent(YearEndTaxUiEvent.PreviousYear) },
            onNext = { viewModel.onEvent(YearEndTaxUiEvent.NextYear) },
        )
        val summary = state.summary
        when {
            state.isError -> Box(Modifier.fillMaxWidth()) { ErrorContent(Modifier.align(Alignment.Center)) }
            summary == null -> Box(Modifier.fillMaxWidth()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            else -> {
                if (state.reviewCount > 0) ReviewCard(state.reviewCount, onClick = { onOpenReview(state.year) })
                TaxSavingCard(summary, state.saving, viewModel::onEvent)
                IncomeDeductionCard(summary)
                if (summary.usage.rent > 0 || summary.rentCredit != null) RentCreditCard(summary)
                UsageCard(summary)
                HousingUsageCard(summary.usage)
                LeftOutCard(summary.usage)
                NoteText(stringResource(Res.string.yet_note))
            }
        }
        // 바탕이 회색이라 회색 버튼은 흰 카드 안에 둔다.
        WhiteCard {
            SecondaryActionButton(
                stringResource(Res.string.yet_open_setting),
                onClick = { onOpenSetting(state.year) },
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryActionButton(
                stringResource(Res.string.title_year_end_tax_classify),
                onClick = onOpenClassify,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(Res.string.tx_discard_edit_title),
            body = stringResource(Res.string.tx_discard_body),
            confirmLabel = stringResource(Res.string.tx_discard_confirm),
            dismissLabel = stringResource(Res.string.tx_discard_keep),
            destructive = true,
            onConfirm = {
                confirmDiscard = false
                onDiscard()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}

/** 종류를 확인할 지출이 있을 때만 맨 위에 보인다. */
@Composable
private fun ReviewCard(count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
        border = BorderStroke(1.dp, colors.primary),
    ) {
        Row(Modifier.fillMaxWidth().padding(MoneybookTheme.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CardTitle(stringResource(Res.string.tax_review_open, count))
                Text(stringResource(Res.string.tax_review_open_body), style = MaterialTheme.typography.bodySmall)
            }
            RowChevron()
        }
    }
}

@Composable
private fun IncomeDeductionCard(summary: YearEndTaxSummary) {
    WhiteCard {
        BigAmount(stringResource(Res.string.yet_income_deduction), summary.incomeDeduction)
        val card = summary.card
        AmountRow(stringResource(Res.string.yet_card_deduction), card?.amount)
        if (card != null && card.beforeLimit > card.amount) {
            NoteText(stringResource(Res.string.yet_card_capped, MoneyFormatter.format(card.beforeLimit)))
        }
        val usage = summary.usage
        if (usage.subscription > 0 || summary.subscriptionDeduction != null) {
            AmountRow(stringResource(Res.string.yet_subscription), summary.subscriptionDeduction)
        }
        if (usage.leaseLoan > 0 || summary.leaseLoanDeduction != null) {
            AmountRow(stringResource(Res.string.yet_lease_loan), summary.leaseLoanDeduction)
        }
        val housing = summary.housingDeduction
        if (housing != null && housing < (summary.subscriptionDeduction ?: 0L) + (summary.leaseLoanDeduction ?: 0L)) {
            NoteText(stringResource(Res.string.yet_housing_capped, MoneyFormatter.format(housing)))
        }
    }
}

@Composable
private fun RentCreditCard(summary: YearEndTaxSummary) {
    WhiteCard {
        BigAmount(stringResource(Res.string.yet_tax_credit), summary.rentCredit)
        AmountRow(stringResource(Res.string.yet_rent), summary.rentCredit)
    }
}

@Composable
private fun UsageCard(summary: YearEndTaxSummary) {
    val usage = summary.usage
    WhiteCard {
        CardTitle(stringResource(Res.string.yet_usage_title))
        AmountRow(stringResource(Res.string.yet_credit), usage.credit)
        AmountRow(stringResource(Res.string.yet_debit), usage.debit)
        AmountRow(stringResource(Res.string.yet_cash_receipt), usage.cashReceipt)
        if (usage.culture > 0) AmountRow(stringResource(Res.string.yet_culture), usage.culture)
        if (usage.transport > 0) AmountRow(stringResource(Res.string.yet_transport), usage.transport)
        if (usage.market > 0) AmountRow(stringResource(Res.string.yet_market), usage.market)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AmountRow(stringResource(Res.string.yet_usage_total), usage.cardTotal)
        summary.minimumUsage?.let { minimum ->
            AmountRow(stringResource(Res.string.yet_minimum), minimum)
            LinearProgressIndicator(
                // 화면에 그리는 비율이라 Float를 쓴다(금액 계산 아님).
                progress = { if (minimum <= 0L) 1f else (usage.cardTotal.toFloat() / minimum).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
            if (usage.cardTotal >= minimum) {
                AmountRow(stringResource(Res.string.yet_over_minimum), usage.cardTotal - minimum, MaterialTheme.colorScheme.primary)
            } else {
                AmountRow(stringResource(Res.string.yet_until_minimum), minimum - usage.cardTotal, MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun HousingUsageCard(usage: TaxUsage) {
    if (usage.rent == 0L && usage.leaseLoan == 0L && usage.subscription == 0L) return
    WhiteCard {
        CardTitle(stringResource(Res.string.yet_other_title))
        if (usage.rent > 0) AmountRow(stringResource(Res.string.yet_rent), usage.rent)
        if (usage.leaseLoan > 0) AmountRow(stringResource(Res.string.yet_lease_loan), usage.leaseLoan)
        if (usage.subscription > 0) AmountRow(stringResource(Res.string.yet_subscription), usage.subscription)
    }
}

@Composable
private fun LeftOutCard(usage: TaxUsage) {
    if (usage.excluded == 0L && usage.uncounted == 0L) return
    WhiteCard {
        CardTitle(stringResource(Res.string.yet_left_out_title))
        if (usage.excluded > 0) AmountRow(stringResource(Res.string.yet_excluded), usage.excluded)
        if (usage.uncounted > 0) AmountRow(stringResource(Res.string.yet_uncounted), usage.uncounted)
    }
}

@Composable
internal fun WhiteCard(border: BorderStroke? = null, content: @Composable ColumnScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = border,
    ) {
        Column(Modifier.fillMaxWidth().padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.md), content = content)
    }
}

@Composable
internal fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
}

/** [amount]가 null이면 아직 계산할 수 없다는 안내. */
@Composable
private fun BigAmount(label: String, amount: Long?) {
    NoteText(label)
    if (amount == null) {
        Text(stringResource(Res.string.yet_not_ready), style = MaterialTheme.typography.titleMedium)
    } else {
        FitText(MoneyFormatter.format(amount), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun AmountRow(label: String, amount: Long?, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.md),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (amount == null) {
            NoteText(stringResource(Res.string.yet_not_entered))
        } else {
            Text(
                MoneyFormatter.format(amount),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                color = color,
            )
        }
    }
}

@Composable
internal fun NoteText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
