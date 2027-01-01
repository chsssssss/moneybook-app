package io.github.chsssssss.moneybook.feature.asset.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AddFab
import io.github.chsssssss.moneybook.core.designsystem.component.rememberFabVisible
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.isAmountBelowText
import io.github.chsssssss.moneybook.core.designsystem.component.InitialBadge
import io.github.chsssssss.moneybook.core.designsystem.component.PaidChip
import io.github.chsssssss.moneybook.core.designsystem.component.SectionBand
import io.github.chsssssss.moneybook.core.designsystem.component.SectionTitle
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountBalance
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountOverview
import io.github.chsssssss.moneybook.feature.asset.presentation.component.label
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.asset_empty_body
import moneybook.shared.generated.resources.asset_empty_title
import moneybook.shared.generated.resources.asset_inactive_section
import moneybook.shared.generated.resources.asset_maturity
import moneybook.shared.generated.resources.asset_net_worth
import moneybook.shared.generated.resources.asset_open_savings
import moneybook.shared.generated.resources.asset_set_balance
import moneybook.shared.generated.resources.asset_total_assets
import moneybook.shared.generated.resources.asset_total_liabilities
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 자산 탭: 순자산·자산·카드 대금 합계와 유형별 계좌 잔액(ADR-0014). 수입·지출은 가계부·통계 탭에서 본다. */
@Composable
fun AssetScreen(
    onAccountClick: (accountId: String) -> Unit,
    onAddAccount: () -> Unit,
    onSetBalance: (accountId: String) -> Unit,
    onOpenSavings: () -> Unit,
    modifier: Modifier = Modifier,
    /** 예적금이 잠겨 있으면 유료 표시를 붙인다. */
    isPaidLocked: Boolean = false,
    viewModel: AssetViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AssetContent(state, isPaidLocked, onAccountClick, onAddAccount, onSetBalance, onOpenSavings, modifier)
}

@Composable
private fun AssetContent(
    state: AssetUiState,
    isPaidLocked: Boolean,
    onAccountClick: (String) -> Unit,
    onAddAccount: () -> Unit,
    onSetBalance: (accountId: String) -> Unit,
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
                val listState = rememberLazyListState()
                AccountList(overview, listState, state.maturities, isPaidLocked, onAccountClick, onSetBalance, onOpenSavings)
                AddFab(
                    label = stringResource(Res.string.asset_add_account),
                    onClick = onAddAccount,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(MoneybookTheme.spacing.lg),
                    visible = rememberFabVisible(listState),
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
    listState: LazyListState,
    maturities: Map<String, LocalDate>,
    isPaidLocked: Boolean,
    onAccountClick: (String) -> Unit,
    onSetBalance: (accountId: String) -> Unit,
    onOpenSavings: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        // FAB에 마지막 항목이 가려지지 않게 아래 여백을 둔다.
        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl + spacing.xxl + spacing.xl),
    ) {
        item(key = "summary") { SummaryCard(overview) }
        overview.balanceUnset?.let { account ->
            item(key = "balance-unset") {
                LinkRow(stringResource(Res.string.asset_set_balance, account.name), onClick = { onSetBalance(account.id) })
            }
        }
        item(key = "savings") {
            if (isPaidLocked) {
                LinkRow(stringResource(Res.string.asset_open_savings), onOpenSavings) { PaidChip() }
            } else {
                TextButton(onClick = onOpenSavings, modifier = Modifier.padding(horizontal = spacing.sm)) {
                    Text(stringResource(Res.string.asset_open_savings))
                }
            }
        }
        overview.groups.forEach { group ->
            item(key = "header-${group.type}") {
                SectionHeader(stringResource(group.type.label), group.total)
            }
            items(group.accounts, key = { it.account.id }) { AccountRow(it, maturities[it.account.id], onAccountClick) }
        }
        if (overview.inactive.isNotEmpty()) {
            item(key = "header-inactive") {
                SectionHeader(stringResource(Res.string.asset_inactive_section), total = null)
            }
            items(overview.inactive, key = { it.account.id }) {
                AccountRow(it, maturities[it.account.id], onAccountClick, Modifier.alpha(0.6f))
            }
        }
    }
}

/** 눌러서 다른 화면을 여는 회색 줄. */
@Composable
private fun LinkRow(label: String, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.sm)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** 순자산(크게)과 자산·카드 대금(미상환 신용카드 사용액). 오늘 기준, 확정 거래만. */
@Composable
private fun SummaryCard(overview: AccountOverview) {
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier.fillMaxWidth().padding(horizontal = spacing.xl, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            stringResource(Res.string.asset_net_worth),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountText(overview.netWorth, AmountKind.NEUTRAL, style = AmountTextStyles.large)
        // 한 줄에 안 들어가면(큰 금액·큰 글씨) 카드 대금을 다음 줄로 내린다.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.lg), modifier = Modifier.padding(top = spacing.xs)) {
            LabeledAmount(stringResource(Res.string.asset_total_assets), overview.totalAssets, AmountKind.NEUTRAL)
            LabeledAmount(stringResource(Res.string.asset_total_liabilities), overview.totalLiabilities, AmountKind.EXPENSE)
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
private fun SectionHeader(title: String, total: Long?) {
    Column {
        SectionBand(Modifier.padding(top = MoneybookTheme.spacing.sm))
        SectionTitle(title) {
            if (total != null) AmountText(total, AmountKind.NEUTRAL, style = AmountTextStyles.small)
        }
    }
}

@Composable
private fun AccountRow(
    item: AccountBalance,
    maturity: LocalDate?,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    val balanceKind = if (item.balance < 0) AmountKind.EXPENSE else AmountKind.NEUTRAL
    val amountBelow = isAmountBelowText()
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
            maturity?.let {
                Text(
                    stringResource(Res.string.asset_maturity, dotDate(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (amountBelow) AmountText(item.balance, balanceKind)
        }
        if (!amountBelow) AmountText(item.balance, balanceKind)
    }
}

/** "2027.06.30" */
private fun dotDate(date: LocalDate): String =
    "${date.year}.${date.month.number.toString().padStart(2, '0')}.${date.day.toString().padStart(2, '0')}"
