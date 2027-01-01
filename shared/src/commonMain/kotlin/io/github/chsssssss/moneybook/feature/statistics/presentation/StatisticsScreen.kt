package io.github.chsssssss.moneybook.feature.statistics.presentation

import androidx.compose.foundation.clickable
import io.github.chsssssss.moneybook.core.util.shouldAppendCardKind
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.component.PaidChip
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.PercentFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.Change
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthTotals
import io.github.chsssssss.moneybook.feature.statistics.domain.model.MonthlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.domain.model.YearlyStatistics
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.BarGroup
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.DonutSlice
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.GroupedBarChart
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.HighlightBarChart
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.StackedShareBar
import io.github.chsssssss.moneybook.feature.statistics.presentation.component.chartPalette
import kotlinx.datetime.LocalDate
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
import moneybook.shared.generated.resources.statistics_change_down
import moneybook.shared.generated.resources.statistics_change_same
import moneybook.shared.generated.resources.statistics_change_title
import moneybook.shared.generated.resources.statistics_change_up
import moneybook.shared.generated.resources.statistics_change_with_rate
import moneybook.shared.generated.resources.statistics_chart_category
import moneybook.shared.generated.resources.statistics_chart_month_trend
import moneybook.shared.generated.resources.statistics_chart_monthly
import moneybook.shared.generated.resources.statistics_empty
import moneybook.shared.generated.resources.statistics_mode_month
import moneybook.shared.generated.resources.statistics_mode_year
import moneybook.shared.generated.resources.statistics_month_amount
import moneybook.shared.generated.resources.statistics_month_short
import moneybook.shared.generated.resources.statistics_month_trend_title
import moneybook.shared.generated.resources.statistics_monthly_title
import moneybook.shared.generated.resources.statistics_negative_note
import moneybook.shared.generated.resources.statistics_next_month
import moneybook.shared.generated.resources.statistics_next_year
import moneybook.shared.generated.resources.statistics_origin_irregular
import moneybook.shared.generated.resources.statistics_origin_regular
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
import moneybook.shared.generated.resources.statistics_spent
import moneybook.shared.generated.resources.statistics_subscription_planned
import moneybook.shared.generated.resources.statistics_subscription_title
import moneybook.shared.generated.resources.statistics_this_month
import moneybook.shared.generated.resources.statistics_this_year
import moneybook.shared.generated.resources.statistics_year_title
import moneybook.shared.generated.resources.statistics_year_total
import moneybook.shared.generated.resources.title_year_end_tax
import moneybook.shared.generated.resources.yet_open_body
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 통계 탭: 월간(명세 11.1)·연간(명세 11.2 중 MVP 범위) 통계. */
@Composable
fun StatisticsScreen(
    onOpenYearEndTax: (year: Int) -> Unit,
    onOpenCategory: (categoryId: String, from: LocalDate, to: LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    /** 연말정산이 잠겨 있으면 유료 표시를 붙인다. */
    isPaidLocked: Boolean = false,
    viewModel: StatisticsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> StatisticsContent(state, viewModel::onEvent, isPaidLocked, onOpenYearEndTax, onOpenCategory)
        }
    }
}

@Composable
private fun StatisticsContent(
    state: StatisticsUiState,
    onEvent: (StatisticsUiEvent) -> Unit,
    isPaidLocked: Boolean,
    onOpenYearEndTax: (year: Int) -> Unit,
    onOpenCategory: (categoryId: String, from: LocalDate, to: LocalDate) -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val openCategory: (String) -> Unit = { id ->
        val from = state.rangeStart
        val to = state.rangeEnd
        if (from != null && to != null) onOpenCategory(id, from, to)
    }
    LazyColumn(
        // 회색 바탕 위에 흰 카드로 구역을 나눈다.
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer),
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
                if (state.monthTrend.isNotEmpty()) item(key = "trend") { MonthTrendCard(state.monthTrend, monthly.period) }
                if (!monthly.planned.isEmpty) item(key = "planned") { PlannedCard(monthly.planned) }
                item(key = "change") { ChangeCard(monthly) }
                if (state.categories.isNotEmpty()) item(key = "categories") { CategoryCard(state.categories, openCategory) }
                if (state.payments.isNotEmpty()) item(key = "payments") { PaymentCard(state.payments) }
                item(key = "origins") { OriginCard(monthly) }
            }
            state.mode == StatisticsMode.YEAR && yearly != null -> {
                item(key = "header") { YearHeader(yearly.year, onEvent) }
                item(key = "total") { YearTotal(yearly) }
                item(key = "year-end-tax") { YearEndTaxCard(isPaidLocked) { onOpenYearEndTax(yearly.year) } }
                item(key = "chart") { MonthlyChartCard(yearly) }
                item(key = "subscription") { SubscriptionCard(yearly) }
                if (state.yearlyCategories.isNotEmpty()) item(key = "categories") { CategoryCard(state.yearlyCategories, openCategory) }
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
        Row(
            Modifier
                .background(MaterialTheme.colorScheme.surface, CircleShape)
                .padding(spacing.xs)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            ModeOption(stringResource(Res.string.statistics_mode_month), state.mode == StatisticsMode.MONTH) {
                onEvent(StatisticsUiEvent.ModeSelected(StatisticsMode.MONTH))
            }
            ModeOption(stringResource(Res.string.statistics_mode_year), state.mode == StatisticsMode.YEAR) {
                onEvent(StatisticsUiEvent.ModeSelected(StatisticsMode.YEAR))
            }
        }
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

/** 월간·연간 토글 한 칸. 고른 칸은 진한 바탕에 흰 글자. */
@Composable
private fun ModeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = whiteCardColors()) {
        Column(Modifier.padding(spacing.xl - spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            content()
        }
    }
}

@Composable
private fun TotalsRow(totals: LedgerTotals) {
    val colors = MoneybookTheme.moneyColors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.lg)) {
        TotalCell(stringResource(Res.string.ledger_income), totals.income, colors.income, Modifier.weight(1f))
        TotalCell(stringResource(Res.string.ledger_expense), totals.expense, colors.expense, Modifier.weight(1f))
        TotalCell(stringResource(Res.string.ledger_saving), totals.saving, colors.saving, Modifier.weight(1f))
    }
}

@Composable
private fun TotalCell(label: String, amount: Long, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xxs)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FitText(
            MoneyFormatter.format(amount),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = color,
        )
    }
}

@Composable
private fun NoteText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MonthSummary(statistics: MonthlyStatistics) {
    val spacing = MoneybookTheme.spacing
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = whiteCardColors()) {
        Column(Modifier.padding(spacing.xl - spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            Text(
                stringResource(Res.string.statistics_spent, MoneyFormatter.format(statistics.actual.expense)),
                style = MaterialTheme.typography.headlineSmall,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            TotalsRow(statistics.actual)
            val expenseRate = statistics.expenseRateBp
            val savingRate = statistics.savingRateBp
            val rates = if (expenseRate != null && savingRate != null) {
                stringResource(Res.string.statistics_rates, PercentFormatter.format(expenseRate), PercentFormatter.format(savingRate))
            } else {
                stringResource(Res.string.statistics_rates_none)
            }
            Text(rates, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
            TotalCell(stringResource(Res.string.ledger_income), planned.income, colors.incomeScheduled, Modifier.weight(1f))
            TotalCell(stringResource(Res.string.ledger_expense), planned.expense, colors.expenseScheduled, Modifier.weight(1f))
            TotalCell(stringResource(Res.string.ledger_saving), planned.saving, colors.savingScheduled, Modifier.weight(1f))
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
    // 지출에 "+"가 붙으면 수입처럼 읽히므로 부호 대신 "늘었어요/줄었어요"로 쓴다.
    if (change.difference == 0L) return stringResource(Res.string.statistics_change_same)
    val amount = MoneyFormatter.format(if (change.difference < 0) -change.difference else change.difference)
    val text = stringResource(if (change.difference > 0) Res.string.statistics_change_up else Res.string.statistics_change_down, amount)
    val rate = change.rateBp ?: return text
    return stringResource(Res.string.statistics_change_with_rate, text, PercentFormatter.format(if (rate < 0) -rate else rate))
}

@Composable
private fun LabeledValue(label: String, value: String, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun CategoryCard(rows: List<ShareRow>, onClick: (categoryId: String) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val palette = chartPalette()
    val unknown = stringResource(Res.string.ledger_unknown)
    // 양수 항목만 차트·색을 가진다(음수는 지난 기간 결제의 환불).
    val colored = rows.filter { it.shareBp != null }
    SectionCard(stringResource(Res.string.statistics_category_title)) {
        if (colored.isNotEmpty()) {
            StackedShareBar(
                slices = colored.mapIndexed { index, row -> DonutSlice(row.shareBp ?: 0, palette[index % palette.size]) },
                description = stringResource(Res.string.statistics_chart_category),
                modifier = Modifier.padding(vertical = spacing.xs),
            )
        }
        ShareList(rows, palette, unknown, onClick = onClick)
        if (rows.any { it.amount < 0 }) NoteText(stringResource(Res.string.statistics_negative_note))
    }
}

@Composable
private fun ShareList(
    rows: List<ShareRow>,
    palette: List<Color>,
    unknown: String,
    cardFormat: Boolean = false,
    onClick: ((id: String) -> Unit)? = null,
) {
    val spacing = MoneybookTheme.spacing
    var colorIndex = 0
    rows.forEach { row ->
        val color = if (row.shareBp != null) palette[colorIndex++ % palette.size] else MaterialTheme.colorScheme.outlineVariant
        val name = row.name ?: unknown
        val open = if (onClick != null && row.id != null) Modifier.clickable { onClick(row.id) }.padding(vertical = spacing.xs) else Modifier
        Row(
            open,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            val kind = row.cardKind?.let { stringResource(it.label) }
            Text(
                if (cardFormat && kind != null && shouldAppendCardKind(name, kind)) stringResource(Res.string.statistics_payment_card, name, kind) else name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            Text(
                MoneyFormatter.format(row.amount),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            )
            // 비율은 맨 오른쪽 고정 폭 칸에 둬서 금액 길이와 상관없이 줄을 맞춘다.
            Text(
                row.shareBp?.let { PercentFormatter.format(it) }.orEmpty(),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(PERCENT_WIDTH),
            )
            if (onClick != null && row.id != null) {
                Icon(painterResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = spacing.sm),
        )
        MonthLabels(statistics.months.map { it.period.name.month.number }, selectedIndex = -1)
        Row(Modifier.fillMaxWidth().padding(top = spacing.sm), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Spacer(Modifier.weight(0.6f))
            ColumnHeader(stringResource(Res.string.ledger_income))
            ColumnHeader(stringResource(Res.string.ledger_expense))
            ColumnHeader(stringResource(Res.string.ledger_saving))
        }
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

/** 월간 화면: 같은 해 12개월 지출 막대, 고른 달만 지출색으로 강조. */
@Composable
private fun MonthTrendCard(months: List<MonthTotals>, selected: LedgerPeriod) {
    val spacing = MoneybookTheme.spacing
    val selectedIndex = months.indexOfFirst { it.period.name == selected.name }
    SectionCard(stringResource(Res.string.statistics_month_trend_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            // 축 대신 고른 달의 금액을 위에 적는다.
            months.getOrNull(selectedIndex)?.let { month ->
                Text(
                    stringResource(
                        Res.string.statistics_month_amount,
                        month.period.name.month.number,
                        MoneyFormatter.format(month.totals.expense),
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MoneybookTheme.moneyColors.expense,
                )
            }
            HighlightBarChart(
                values = months.map { it.totals.expense },
                highlightIndex = selectedIndex,
                highlightColor = MoneybookTheme.moneyColors.expense,
                baseColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                description = stringResource(Res.string.statistics_chart_month_trend, selected.name.year),
                modifier = Modifier.fillMaxWidth().height(TREND_CHART_HEIGHT),
            )
            MonthLabels(months.map { it.period.name.month.number }, selectedIndex)
        }
    }
}

/** 막대 차트 아래 월 숫자. [selectedIndex] 달은 굵게. 막대와 같은 폭으로 나눈다. */
@Composable
private fun MonthLabels(months: List<Int>, selectedIndex: Int) {
    Row(Modifier.fillMaxWidth()) {
        months.forEachIndexed { index, month ->
            val isSelected = index == selectedIndex
            Text(
                month.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RowScope.ColumnHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f),
    )
}

private val PERCENT_WIDTH = 48.dp

private val TREND_CHART_HEIGHT = 120.dp

@Composable
private fun RowScope.MonthAmount(amount: Long, color: Color) {
    FitText(
        MoneyFormatter.format(amount),
        style = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.End),
        color = color,
        modifier = Modifier.weight(1f),
    )
}

/** 연말정산 화면으로 가는 카드. */
@Composable
private fun YearEndTaxCard(isPaidLocked: Boolean, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = whiteCardColors()) {
        Row(Modifier.padding(spacing.xl - spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    stringResource(Res.string.title_year_end_tax),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                NoteText(stringResource(Res.string.yet_open_body))
            }
            if (isPaidLocked) PaidChip() else Icon(painterResource(Res.drawable.ic_chevron_right), contentDescription = null)
        }
    }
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

/** 회색 바탕 위에 올리는 흰 카드(그림자 없음). */
@Composable
private fun whiteCardColors() = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
)
