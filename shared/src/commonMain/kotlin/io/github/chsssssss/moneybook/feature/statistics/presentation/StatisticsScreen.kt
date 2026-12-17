package io.github.chsssssss.moneybook.feature.statistics.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.PercentFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.Change
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.model.YearlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.BarGroup
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.DonutChart
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.DonutSlice
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.GroupedBarChart
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.chartPalette
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_chevron_left
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.ledger_expense
import moneybook.shared.generated.resources.ledger_income
import moneybook.shared.generated.resources.ledger_period_range
import moneybook.shared.generated.resources.ledger_period_title
import moneybook.shared.generated.resources.ledger_saving
import moneybook.shared.generated.resources.ledger_unknown
import moneybook.shared.generated.resources.statistics_category_title
import moneybook.shared.generated.resources.statistics_change_title
import moneybook.shared.generated.resources.statistics_change_with_rate
import moneybook.shared.generated.resources.statistics_chart_category
import moneybook.shared.generated.resources.statistics_chart_monthly
import moneybook.shared.generated.resources.statistics_empty
import moneybook.shared.generated.resources.statistics_mode_month
import moneybook.shared.generated.resources.statistics_mode_year
import moneybook.shared.generated.resources.statistics_month_short
import moneybook.shared.generated.resources.statistics_monthly_title
import moneybook.shared.generated.resources.statistics_negative_note
import moneybook.shared.generated.resources.statistics_next_month
import moneybook.shared.generated.resources.statistics_next_year
import moneybook.shared.generated.resources.statistics_origin_irregular
import moneybook.shared.generated.resources.statistics_origin_regular
import moneybook.shared.generated.resources.statistics_origin_subscription
import moneybook.shared.generated.resources.statistics_origin_title
import moneybook.shared.generated.resources.statistics_payment_card
import moneybook.shared.generated.resources.statistics_payment_title
import moneybook.shared.generated.resources.statistics_planned_note
import moneybook.shared.generated.resources.statistics_planned_title
import moneybook.shared.generated.resources.statistics_previous_month
import moneybook.shared.generated.resources.statistics_previous_year
import moneybook.shared.generated.resources.statistics_rates
import moneybook.shared.generated.resources.statistics_rates_none
import moneybook.shared.generated.resources.statistics_saving_withdrawal
import moneybook.shared.generated.resources.statistics_subscription_planned
import moneybook.shared.generated.resources.statistics_subscription_title
import moneybook.shared.generated.resources.statistics_this_month
import moneybook.shared.generated.resources.statistics_this_year
import moneybook.shared.generated.resources.statistics_year_title
import moneybook.shared.generated.resources.statistics_year_total
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 통계 탭: 월간(명세 11.1)·연간(명세 11.2 중 MVP 범위) 통계. */
@Composable
fun StatisticsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> StatisticsContent(state, viewModel::onEvent)
        }
    }
}

@Composable
private fun StatisticsContent(state: StatisticsUiState, onEvent: (StatisticsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "mode") { ModeRow(state, onEvent) }
        val monthly = state.monthly
        val yearly = state.yearly
        when {
            state.mode == StatisticsMode.MONTH && monthly != null -> {
                item(key = "header") { MonthHeader(monthly.period, onEvent) }
                item(key = "summary") { MonthSummary(monthly) }
                if (!monthly.planned.isEmpty) item(key = "planned") { PlannedCard(monthly.planned) }
                item(key = "change") { ChangeCard(monthly) }
                if (state.categories.isNotEmpty()) item(key = "categories") { CategoryCard(state.categories) }
                if (state.payments.isNotEmpty()) item(key = "payments") { PaymentCard(state.payments) }
                item(key = "origins") { OriginCard(monthly) }
            }
            state.mode == StatisticsMode.YEAR && yearly != null -> {
                item(key = "header") { YearHeader(yearly.year, onEvent) }
                item(key = "total") { YearTotal(yearly) }
                item(key = "chart") { MonthlyChartCard(yearly) }
                item(key = "subscription") { SubscriptionCard(yearly) }
                if (state.yearlyCategories.isNotEmpty()) item(key = "categories") { CategoryCard(state.yearlyCategories) }
            }
        }
    }
}

@Composable
private fun ModeRow(state: StatisticsUiState, onEvent: (StatisticsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(top = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = state.mode == StatisticsMode.MONTH,
            onClick = { onEvent(StatisticsUiEvent.ModeSelected(StatisticsMode.MONTH)) },
            label = { Text(stringResource(Res.string.statistics_mode_month)) },
        )
        FilterChip(
            selected = state.mode == StatisticsMode.YEAR,
            onClick = { onEvent(StatisticsUiEvent.ModeSelected(StatisticsMode.YEAR)) },
            label = { Text(stringResource(Res.string.statistics_mode_year)) },
        )
        Box(Modifier.weight(1f))
        if (!state.isCurrent) {
            TextButton(onClick = { onEvent(StatisticsUiEvent.Current) }) {
                Text(
                    stringResource(
                        if (state.mode == StatisticsMode.MONTH) Res.string.statistics_this_month else Res.string.statistics_this_year,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Navigator(
    previousLabel: String,
    nextLabel: String,
    onEvent: (StatisticsUiEvent) -> Unit,
    content: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onEvent(StatisticsUiEvent.Previous) }) {
            Icon(painterResource(Res.drawable.ic_chevron_left), previousLabel)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { content() }
        IconButton(onClick = { onEvent(StatisticsUiEvent.Next) }) {
            Icon(painterResource(Res.drawable.ic_chevron_right), nextLabel)
        }
    }
}

@Composable
private fun MonthHeader(period: LedgerPeriod, onEvent: (StatisticsUiEvent) -> Unit) {
    Navigator(
        stringResource(Res.string.statistics_previous_month),
        stringResource(Res.string.statistics_next_month),
        onEvent,
    ) {
        Text(
            stringResource(Res.string.ledger_period_title, period.name.year, period.name.month.number),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(
                Res.string.ledger_period_range,
                period.start.month.number, period.start.day,
                period.endInclusive.month.number, period.endInclusive.day,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun YearHeader(year: Int, onEvent: (StatisticsUiEvent) -> Unit) {
    Navigator(
        stringResource(Res.string.statistics_previous_year),
        stringResource(Res.string.statistics_next_year),
        onEvent,
    ) {
        Text(stringResource(Res.string.statistics_year_title, year), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun TotalsRow(totals: LedgerTotals) {
    val colors = MoneybookTheme.moneyColors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TotalCell(stringResource(Res.string.ledger_income), totals.income, colors.income)
        TotalCell(stringResource(Res.string.ledger_expense), totals.expense, colors.expense)
        TotalCell(stringResource(Res.string.ledger_saving), totals.saving, colors.saving)
    }
}

@Composable
private fun TotalCell(label: String, amount: Long, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(MoneyFormatter.format(amount), style = MaterialTheme.typography.titleSmall, color = color)
    }
}

@Composable
private fun NoteText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MonthSummary(statistics: MonthlyStatistics) {
    val spacing = MoneybookTheme.spacing
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            TotalsRow(statistics.actual)
            val expenseRate = statistics.expenseRateBp
            val savingRate = statistics.savingRateBp
            val rates = if (expenseRate != null && savingRate != null) {
                stringResource(Res.string.statistics_rates, PercentFormatter.format(expenseRate), PercentFormatter.format(savingRate))
            } else {
                stringResource(Res.string.statistics_rates_none)
            }
            Text(rates, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (statistics.actual.savingWithdrawal != 0L) {
                NoteText(stringResource(Res.string.statistics_saving_withdrawal, MoneyFormatter.format(statistics.actual.savingWithdrawal)))
            }
            if (statistics.actual.isEmpty) NoteText(stringResource(Res.string.statistics_empty))
        }
    }
}

@Composable
private fun PlannedCard(planned: LedgerTotals) {
    val colors = MoneybookTheme.moneyColors
    SectionCard(stringResource(Res.string.statistics_planned_title)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TotalCell(stringResource(Res.string.ledger_income), planned.income, colors.incomeScheduled)
            TotalCell(stringResource(Res.string.ledger_expense), planned.expense, colors.expenseScheduled)
            TotalCell(stringResource(Res.string.ledger_saving), planned.saving, colors.savingScheduled)
        }
        NoteText(stringResource(Res.string.statistics_planned_note))
    }
}

@Composable
private fun ChangeCard(statistics: MonthlyStatistics) {
    SectionCard(stringResource(Res.string.statistics_change_title)) {
        LabeledValue(stringResource(Res.string.ledger_income), changeText(statistics.incomeChange))
        LabeledValue(stringResource(Res.string.ledger_expense), changeText(statistics.expenseChange))
    }
}

@Composable
private fun changeText(change: Change): String {
    val amount = MoneyFormatter.format(change.difference, MoneyFormatter.SignStyle.ALWAYS)
    val rate = change.rateBp ?: return amount
    return stringResource(Res.string.statistics_change_with_rate, amount, PercentFormatter.format(rate, MoneyFormatter.SignStyle.ALWAYS))
}

@Composable
private fun LabeledValue(label: String, value: String, color: Color = Color.Unspecified, indent: Boolean = false) {
    val spacing = MoneybookTheme.spacing
    Row(Modifier.fillMaxWidth().padding(start = if (indent) spacing.lg else 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun CategoryCard(rows: List<ShareRow>) {
    val spacing = MoneybookTheme.spacing
    val palette = chartPalette()
    val unknown = stringResource(Res.string.ledger_unknown)
    // 양수 항목만 차트·색을 가진다(음수는 지난 기간 결제의 환불).
    val colored = rows.filter { it.shareBp != null }
    SectionCard(stringResource(Res.string.statistics_category_title)) {
        if (colored.isNotEmpty()) {
            DonutChart(
                slices = colored.mapIndexed { index, row -> DonutSlice(row.shareBp ?: 0, palette[index % palette.size]) },
                description = stringResource(Res.string.statistics_chart_category),
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = spacing.sm),
            )
        }
        ShareList(rows, palette, unknown)
        if (rows.any { it.amount < 0 }) NoteText(stringResource(Res.string.statistics_negative_note))
    }
}

@Composable
private fun ShareList(rows: List<ShareRow>, palette: List<Color>, unknown: String, cardFormat: Boolean = false) {
    val spacing = MoneybookTheme.spacing
    var colorIndex = 0
    rows.forEach { row ->
        val color = if (row.shareBp != null) palette[colorIndex++ % palette.size] else MaterialTheme.colorScheme.outlineVariant
        val name = row.name ?: unknown
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Text(
                if (cardFormat && row.isCard) stringResource(Res.string.statistics_payment_card, name) else name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            row.shareBp?.let {
                Text(PercentFormatter.format(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(MoneyFormatter.format(row.amount), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PaymentCard(rows: List<ShareRow>) {
    SectionCard(stringResource(Res.string.statistics_payment_title)) {
        ShareList(rows, chartPalette(), stringResource(Res.string.ledger_unknown), cardFormat = true)
        if (rows.any { it.amount < 0 }) NoteText(stringResource(Res.string.statistics_negative_note))
    }
}

@Composable
private fun OriginCard(statistics: MonthlyStatistics) {
    val origins = statistics.origins
    SectionCard(stringResource(Res.string.statistics_origin_title)) {
        LabeledValue(stringResource(Res.string.statistics_origin_regular), MoneyFormatter.format(origins.regular))
        LabeledValue(stringResource(Res.string.statistics_origin_subscription), MoneyFormatter.format(origins.subscription), indent = true)
        LabeledValue(stringResource(Res.string.statistics_origin_irregular), MoneyFormatter.format(origins.irregular))
    }
}

@Composable
private fun YearTotal(statistics: YearlyStatistics) {
    SectionCard(stringResource(Res.string.statistics_year_total)) {
        TotalsRow(statistics.total)
        if (statistics.total.savingWithdrawal != 0L) {
            NoteText(stringResource(Res.string.statistics_saving_withdrawal, MoneyFormatter.format(statistics.total.savingWithdrawal)))
        }
    }
}

@Composable
private fun MonthlyChartCard(statistics: YearlyStatistics) {
    val spacing = MoneybookTheme.spacing
    val colors = MoneybookTheme.moneyColors
    SectionCard(stringResource(Res.string.statistics_monthly_title)) {
        GroupedBarChart(
            groups = statistics.months.map { BarGroup(listOf(it.totals.income, it.totals.expense, it.totals.saving)) },
            colors = listOf(colors.income, colors.expense, colors.saving),
            description = stringResource(Res.string.statistics_chart_monthly),
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(vertical = spacing.sm),
        )
        statistics.months.forEach { month ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    stringResource(Res.string.statistics_month_short, month.period.name.month.number),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(0.6f),
                )
                MonthAmount(month.totals.income, colors.income)
                MonthAmount(month.totals.expense, colors.expense)
                MonthAmount(month.totals.saving, colors.saving)
            }
        }
    }
}

@Composable
private fun RowScope.MonthAmount(amount: Long, color: Color) {
    Text(
        MoneyFormatter.format(amount),
        style = MaterialTheme.typography.bodySmall,
        color = color,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun SubscriptionCard(statistics: YearlyStatistics) {
    SectionCard(stringResource(Res.string.statistics_subscription_title)) {
        Text(MoneyFormatter.format(statistics.subscription), style = MaterialTheme.typography.titleMedium)
        if (statistics.plannedSubscription != 0L) {
            NoteText(stringResource(Res.string.statistics_subscription_planned, MoneyFormatter.format(statistics.plannedSubscription)))
        }
    }
}
