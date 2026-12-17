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
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountBalance
import io.github.chsssssss.moneybook.feature.asset.domain.model.AccountOverview
import io.github.chsssssss.moneybook.feature.asset.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.asset_empty_body
import moneybook.shared.generated.resources.asset_empty_title
import moneybook.shared.generated.resources.asset_inactive_section
import moneybook.shared.generated.resources.asset_net_worth
import moneybook.shared.generated.resources.asset_open_savings
import moneybook.shared.generated.resources.asset_total_assets
import moneybook.shared.generated.resources.asset_total_liabilities
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 자산 탭: 순자산·자산·부채 합계와 유형별 계좌 잔액. */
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
                AccountList(overview, onAccountClick, onOpenSavings)
                ExtendedFloatingActionButton(
                    onClick = onAddAccount,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(MoneybookTheme.spacing.lg),
                ) { Text(stringResource(Res.string.asset_add_account)) }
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
        )
        Spacer(Modifier.height(spacing.sm))
        Button(onClick = onAddAccount) { Text(stringResource(Res.string.asset_add_account)) }
    }
}

@Composable
private fun AccountList(overview: AccountOverview, onAccountClick: (String) -> Unit, onOpenSavings: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // FAB에 마지막 항목이 가려지지 않게 아래 여백을 둔다.
        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl + spacing.xxl + spacing.xl),
    ) {
        item { SummaryCard(overview) }
        item(key = "savings") {
            TextButton(onClick = onOpenSavings, modifier = Modifier.padding(horizontal = spacing.sm)) {
                Text(stringResource(Res.string.asset_open_savings))
            }
        }
        overview.groups.forEach { group ->
            item(key = "header-${group.type}") {
                SectionHeader(stringResource(group.type.label), group.total)
            }
            items(group.accounts, key = { it.account.id }) { AccountRow(it, onAccountClick) }
        }
        if (overview.inactive.isNotEmpty()) {
            item(key = "header-inactive") {
                SectionHeader(stringResource(Res.string.asset_inactive_section), total = null)
            }
            items(overview.inactive, key = { it.account.id }) {
                AccountRow(it, onAccountClick, Modifier.alpha(0.6f))
            }
        }
    }
}

@Composable
private fun SummaryCard(overview: AccountOverview) {
    val spacing = MoneybookTheme.spacing
    Card(Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm)) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(stringResource(Res.string.asset_net_worth), style = MaterialTheme.typography.labelLarge)
            AmountText(overview.netWorth, AmountKind.NEUTRAL, style = AmountTextStyles.large)
            HorizontalDivider(Modifier.padding(vertical = spacing.sm))
            LabeledAmount(stringResource(Res.string.asset_total_assets), overview.totalAssets)
            LabeledAmount(stringResource(Res.string.asset_total_liabilities), overview.totalLiabilities)
        }
    }
}

@Composable
private fun LabeledAmount(label: String, amount: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        AmountText(amount, AmountKind.NEUTRAL, style = AmountTextStyles.small)
    }
}

@Composable
private fun SectionHeader(title: String, total: Long?) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (total != null) AmountText(total, AmountKind.NEUTRAL, style = AmountTextStyles.small)
    }
}

@Composable
private fun AccountRow(item: AccountBalance, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick(item.account.id) }
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.account.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        AmountText(item.balance, AmountKind.NEUTRAL)
    }
}
