package io.github.chsssssss.moneybook.feature.asset.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AddFab
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.InitialBadge
import io.github.chsssssss.moneybook.core.designsystem.component.SectionBand
import io.github.chsssssss.moneybook.core.designsystem.component.SectionTitle
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountBalance
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountOverview
import io.github.chsssssss.moneybook.feature.asset.domain.model.MonthlyFlow
import io.github.chsssssss.moneybook.feature.asset.presentation.component.label
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.asset_balance_small
import moneybook.shared.generated.resources.asset_empty_body
import moneybook.shared.generated.resources.asset_empty_title
import moneybook.shared.generated.resources.asset_inactive_section
import moneybook.shared.generated.resources.asset_maturity
import moneybook.shared.generated.resources.asset_month_expense
import moneybook.shared.generated.resources.asset_month_income
import moneybook.shared.generated.resources.asset_month_saving
import moneybook.shared.generated.resources.asset_no_flow
import moneybook.shared.generated.resources.asset_open_savings
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 자산 탭: 이번 달 수입·지출 요약과 유형별 계좌의 이번 달 수입·지출(잔액은 작게). */
@Composable
fun AssetScreen(
    onAccountClick: (accountId: String) -> Unit,
    onAddAccount: () -> Unit,
    onOpenSavings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AssetViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AssetContent(state, onAccountClick, onAddAccount, onOpenSavings, modifier)
}

@Composable
private fun AssetContent(
    state: AssetUiState,
    onAccountClick: (String) -> Unit,
    onAddAccount: () -> Unit,
    onOpenSavings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overview = state.overview
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading || overview == null ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            overview.isEmpty -> AssetEmpty(onAddAccount, Modifier.align(Alignment.Center))
            else -> {
                AccountList(overview, state.monthlyFlow, state.maturities, onAccountClick, onOpenSavings)
                AddFab(
                    label = stringResource(Res.string.asset_add_account),
                    onClick = onAddAccount,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(MoneybookTheme.spacing.lg),
                )
            }
        }
    }
}

@Composable
private fun AssetEmpty(onAddAccount: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier = modifier.padding(spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(stringResource(Res.string.asset_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.asset_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.sm))
        Button(onClick = onAddAccount) { Text(stringResource(Res.string.asset_add_account)) }
    }
}

@Composable
private fun AccountList(
    overview: AccountOverview,
    flow: MonthlyFlow?,
    maturities: Map<String, LocalDate>,
    onAccountClick: (String) -> Unit,
    onOpenSavings: () -> Unit,
) {
    val none = LedgerTotals()
    val spacing = MoneybookTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // FAB에 마지막 항목이 가려지지 않게 아래 여백을 둔다.
        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl + spacing.xxl + spacing.xl),
    ) {
        if (flow != null) item(key = "summary") { SummaryCard(flow) }
        item(key = "savings") {
            TextButton(onClick = onOpenSavings, modifier = Modifier.padding(horizontal = spacing.sm)) {
                Text(stringResource(Res.string.asset_open_savings))
            }
        }
        overview.groups.forEach { group ->
            item(key = "header-${group.type}") {
                SectionHeader(stringResource(group.type.label))
            }
            items(group.accounts, key = { it.account.id }) {
                AccountRow(it, flow?.of(it.account.id) ?: none, maturities[it.account.id], onAccountClick)
            }
        }
        if (overview.inactive.isNotEmpty()) {
            item(key = "header-inactive") {
                SectionHeader(stringResource(Res.string.asset_inactive_section))
            }
            items(overview.inactive, key = { it.account.id }) {
                AccountRow(
                    it,
                    flow?.of(it.account.id) ?: none,
                    maturities[it.account.id],
                    onAccountClick,
                    Modifier.alpha(0.6f),
                )
            }
        }
    }
}

/** 이번 가계부 월의 지출(크게)과 수입·저축. 신용카드 지출도 들어간다. */
@Composable
private fun SummaryCard(flow: MonthlyFlow) {
    val spacing = MoneybookTheme.spacing
    val totals = flow.totals
    Column(
        Modifier.fillMaxWidth().padding(horizontal = spacing.xl, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            stringResource(Res.string.asset_month_expense, flow.period.name.month.number),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountText(totals.expense, AmountKind.NEUTRAL, style = AmountTextStyles.large)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg), modifier = Modifier.padding(top = spacing.xs)) {
            LabeledAmount(stringResource(Res.string.asset_month_income), totals.income, AmountKind.INCOME)
            if (totals.saving != 0L) {
                LabeledAmount(stringResource(Res.string.asset_month_saving), totals.saving, AmountKind.SAVING)
            }
        }
    }
}

@Composable
private fun LabeledAmount(label: String, amount: Long, kind: AmountKind) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AmountText(amount, kind, style = AmountTextStyles.small.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun SectionHeader(title: String) {
    Column {
        SectionBand(Modifier.padding(top = MoneybookTheme.spacing.sm))
        SectionTitle(title)
    }
}

@Composable
private fun AccountRow(
    item: AccountBalance,
    totals: LedgerTotals,
    maturity: LocalDate?,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick(item.account.id) }
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InitialBadge(item.account.name, shape = MaterialTheme.shapes.medium)
        Column(Modifier.weight(1f).padding(start = spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(item.account.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                stringResource(Res.string.asset_balance_small, MoneyFormatter.format(item.balance)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            maturity?.let {
                Text(
                    stringResource(Res.string.asset_maturity, dotDate(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        MonthlyAmounts(totals)
    }
}

/** 계좌의 이번 달 지출(−)과 수입(+). 둘 다 없으면 "내역 없음". */
@Composable
private fun MonthlyAmounts(totals: LedgerTotals) {
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xxs)) {
        if (totals.expense != 0L) {
            AmountText(-totals.expense, AmountKind.EXPENSE, signStyle = MoneyFormatter.SignStyle.ALWAYS)
        }
        if (totals.income != 0L) {
            AmountText(totals.income, AmountKind.INCOME, signStyle = MoneyFormatter.SignStyle.ALWAYS)
        }
        if (totals.expense == 0L && totals.income == 0L) {
            Text(
                stringResource(Res.string.asset_no_flow),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "2027.06.30" */
private fun dotDate(date: LocalDate): String =
    "${date.year}.${date.month.number.toString().padStart(2, '0')}.${date.day.toString().padStart(2, '0')}"
