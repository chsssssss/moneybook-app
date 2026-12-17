package io.github.chsssssss.moneybook.feature.ledger.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.LedgerCalendar
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.MonthPickerSheet
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.TransactionRow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.ic_add
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.label_scheduled
import moneybook.shared.generated.resources.ledger_add
import moneybook.shared.generated.resources.ledger_day_empty
import moneybook.shared.generated.resources.ledger_empty_body
import moneybook.shared.generated.resources.ledger_empty_title
import moneybook.shared.generated.resources.ledger_expense
import moneybook.shared.generated.resources.ledger_income
import moneybook.shared.generated.resources.ledger_load_more
import moneybook.shared.generated.resources.ledger_mode_calendar
import moneybook.shared.generated.resources.ledger_mode_list
import moneybook.shared.generated.resources.ledger_period_range
import moneybook.shared.generated.resources.ledger_period_title
import moneybook.shared.generated.resources.ledger_pick_month
import moneybook.shared.generated.resources.ledger_saving
import moneybook.shared.generated.resources.ledger_scheduled_confirm
import moneybook.shared.generated.resources.ledger_scheduled_confirm_failed
import moneybook.shared.generated.resources.ledger_scheduled_overdue
import moneybook.shared.generated.resources.ledger_scheduled_skip
import moneybook.shared.generated.resources.ledger_scheduled_totals
import moneybook.shared.generated.resources.ledger_scheduled_variable_help
import moneybook.shared.generated.resources.ledger_today
import moneybook.shared.generated.resources.recurring_amount
import moneybook.shared.generated.resources.recurring_variable
import moneybook.shared.generated.resources.tx_missing_amount
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * 가계부 탭: 기간 이동, 기간 합계, 달력(+ 고른 날의 내역) 또는 전체 내역.
 * 입력 버튼은 달력에서 고른 날짜를 기본 날짜로 넘긴다.
 */
@Composable
fun LedgerScreen(
    onAddTransaction: (date: LocalDate?) -> Unit,
    onTransactionClick: (transactionId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LedgerContent(state, viewModel::onEvent, onAddTransaction, onTransactionClick, modifier)
}

@Composable
private fun LedgerContent(
    state: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit,
    onAddTransaction: (LocalDate?) -> Unit,
    onTransactionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    val period = state.period
    Box(modifier.fillMaxSize()) {
        if (state.isError) {
            ErrorContent(Modifier.align(Alignment.Center))
            return@Box
        }
        if (state.isLoading || period == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = spacing.xxl + spacing.xxl + spacing.xl),
        ) {
            item(key = "header") { PeriodHeader(period, state.totals, state.scheduledTotals, state.mode, onEvent) }
            when (state.mode) {
                LedgerViewMode.CALENDAR -> calendarSection(state, period, onEvent, onTransactionClick)
                LedgerViewMode.LIST -> historySection(state, onEvent, onTransactionClick)
            }
        }
        state.scheduledAction?.let { ScheduledActionDialog(it, onEvent) }
        FloatingActionButton(
            onClick = { onAddTransaction(state.selectedDate.takeIf { state.mode == LedgerViewMode.CALENDAR }) },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(spacing.lg),
        ) {
            Icon(painterResource(Res.drawable.ic_add), contentDescription = stringResource(Res.string.ledger_add))
        }
    }
}

private fun LazyListScope.calendarSection(
    state: LedgerUiState,
    period: LedgerPeriod,
    onEvent: (LedgerUiEvent) -> Unit,
    onTransactionClick: (String) -> Unit,
) {
    item(key = "calendar") {
        LedgerCalendar(
            period = period,
            today = state.today,
            selectedDate = state.selectedDate,
            dailyTotals = state.dailyTotals,
            onDateClick = { onEvent(LedgerUiEvent.DateSelected(it)) },
            scheduledTotals = state.scheduledDailyTotals,
        )
    }
    val day = state.selectedDay ?: return
    item(key = "selected-${day.date}") { DayHeader(day.date, day.totals) }
    items(day.scheduled, key = { "scheduled-${it.scheduleId}" }) { scheduled ->
        ScheduledRow(scheduled, onClick = { onEvent(LedgerUiEvent.ScheduledClicked(scheduled.scheduleId)) })
    }
    if (day.items.isEmpty() && day.scheduled.isEmpty()) {
        item(key = "selected-empty") { EmptyText(stringResource(Res.string.ledger_day_empty)) }
    } else {
        items(day.items, key = { "selected-${it.transaction.id}" }) { item ->
            TransactionRow(item, onClick = { onTransactionClick(item.transaction.id) })
        }
    }
}

private fun LazyListScope.historySection(
    state: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit,
    onTransactionClick: (String) -> Unit,
) {
    if (state.history.isEmpty() && !state.historyHasMore) {
        item(key = "history-empty") {
            Column(
                Modifier.fillMaxWidth().padding(MoneybookTheme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
            ) {
                Text(stringResource(Res.string.ledger_empty_title), style = MaterialTheme.typography.titleMedium)
                EmptyText(stringResource(Res.string.ledger_empty_body))
            }
        }
        return
    }
    state.history.forEach { day ->
        item(key = "day-${day.date}") { DayHeader(day.date, day.totals) }
        items(day.items, key = { it.transaction.id }) { item ->
            TransactionRow(item, onClick = { onTransactionClick(item.transaction.id) })
        }
    }
    if (state.historyHasMore) {
        item(key = "load-more") {
            TextButton(
                onClick = { onEvent(LedgerUiEvent.LoadMoreHistory) },
                modifier = Modifier.fillMaxWidth().padding(MoneybookTheme.spacing.sm),
            ) { Text(stringResource(Res.string.ledger_load_more)) }
        }
    }
}

@Composable
private fun PeriodHeader(
    period: LedgerPeriod,
    totals: LedgerTotals,
    scheduledTotals: LedgerTotals,
    mode: LedgerViewMode,
    onEvent: (LedgerUiEvent) -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MoneybookTheme.moneyColors
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = stringResource(Res.string.ledger_pick_month)) { showMonthPicker = true }
                    .padding(vertical = spacing.sm, horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    stringResource(Res.string.ledger_period_title, period.name.year, period.name.month.number),
                    style = MaterialTheme.typography.titleLarge,
                )
                Icon(
                    painterResource(Res.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(90f),
                )
            }
            Box(Modifier.weight(1f))
            TextButton(onClick = { onEvent(LedgerUiEvent.GoToToday) }) { Text(stringResource(Res.string.ledger_today)) }
        }
        if (period.startDay != 1) {
            // 월 시작일이 1이 아니면 두 달에 걸치므로 날짜 범위를 보여 준다(ACCOUNTING_RULES Q1).
            Text(
                stringResource(
                    Res.string.ledger_period_range,
                    period.start.month.number, period.start.day,
                    period.endInclusive.month.number, period.endInclusive.day,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.xs),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = spacing.xs, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            TotalCell(stringResource(Res.string.ledger_income), totals.income, colors.income, Modifier.weight(1f))
            TotalCell(stringResource(Res.string.ledger_expense), totals.expense, colors.expense, Modifier.weight(1f))
            TotalCell(stringResource(Res.string.ledger_saving), totals.saving, colors.saving, Modifier.weight(1f))
        }
        if (!scheduledTotals.isEmpty) {
            // 예정 거래는 확정 합계에 넣지 않고 따로 보여 준다.
            Text(
                stringResource(
                    Res.string.ledger_scheduled_totals,
                    MoneyFormatter.format(scheduledTotals.income),
                    MoneyFormatter.format(scheduledTotals.expense),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.neutralScheduled,
                modifier = Modifier.padding(horizontal = spacing.xs),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = mode == LedgerViewMode.CALENDAR,
                onClick = { onEvent(LedgerUiEvent.ModeSelected(LedgerViewMode.CALENDAR)) },
                label = { Text(stringResource(Res.string.ledger_mode_calendar)) },
                shape = MaterialTheme.shapes.small,
            )
            FilterChip(
                selected = mode == LedgerViewMode.LIST,
                onClick = { onEvent(LedgerUiEvent.ModeSelected(LedgerViewMode.LIST)) },
                label = { Text(stringResource(Res.string.ledger_mode_list)) },
                shape = MaterialTheme.shapes.small,
            )
        }
    }
    if (showMonthPicker) {
        MonthPickerSheet(
            current = period.name,
            onSelect = {
                showMonthPicker = false
                onEvent(LedgerUiEvent.PeriodSelected(it))
            },
            onThisMonth = {
                showMonthPicker = false
                onEvent(LedgerUiEvent.GoToToday)
            },
            onDismiss = { showMonthPicker = false },
        )
    }
}

@Composable
private fun TotalCell(label: String, amount: Long, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xxs)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            MoneyFormatter.format(amount),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun DayHeader(date: LocalDate, totals: LedgerTotals) {
    val spacing = MoneybookTheme.spacing
    val colors = MoneybookTheme.moneyColors
    Column {
        // 달력·날짜 묶음 사이를 굵은 연회색 띠로 나눈다.
        Box(Modifier.fillMaxWidth().padding(top = spacing.sm).height(spacing.sm).background(MaterialTheme.colorScheme.surfaceContainer))
        Row(
            Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, top = spacing.md, bottom = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                fullDateLabel(date),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            if (totals.income != 0L) SmallAmount(totals.income, colors.income)
            if (totals.expense != 0L) SmallAmount(totals.expense, colors.expense)
            if (totals.saving != 0L) SmallAmount(totals.saving, colors.saving)
        }
    }
}

@Composable
private fun SmallAmount(amount: Long, color: Color) {
    Text(MoneyFormatter.format(amount), style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MoneybookTheme.spacing.lg, vertical = MoneybookTheme.spacing.md),
    )
}

@Composable
private fun ScheduledRow(scheduled: ScheduledLedgerItem, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val transaction = scheduled.item.transaction
    val subtitle = listOfNotNull(
        stringResource(Res.string.label_scheduled),
        stringResource(Res.string.ledger_scheduled_overdue).takeIf { scheduled.isOverdue },
        stringResource(Res.string.recurring_variable).takeIf { scheduled.isVariableAmount },
        scheduled.item.categoryName,
    ).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(scheduled.ruleName, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (scheduled.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val (amount, kind) = when (transaction) {
            is Transaction.Income -> transaction.amount to AmountKind.INCOME
            is Transaction.Expense -> -transaction.amount to AmountKind.EXPENSE
            else -> transaction.amount to AmountKind.NEUTRAL
        }
        AmountText(amount, kind, scheduled = true)
    }
}

@Composable
private fun ScheduledActionDialog(action: ScheduledAction, onEvent: (LedgerUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    AlertDialog(
        onDismissRequest = { onEvent(LedgerUiEvent.ScheduledDismissed) },
        title = { Text(action.ruleName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(fullDateLabel(action.date), style = MaterialTheme.typography.bodyMedium)
                if (action.isVariableAmount) {
                    Text(
                        stringResource(Res.string.ledger_scheduled_variable_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = action.amountText,
                    onValueChange = { onEvent(LedgerUiEvent.ScheduledAmountChanged(it)) },
                    label = { Text(stringResource(Res.string.recurring_amount)) },
                    singleLine = true,
                    isError = action.amountInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (action.amountInvalid) {
                    Text(
                        stringResource(Res.string.tx_missing_amount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (action.errors.isNotEmpty()) {
                    Text(
                        stringResource(Res.string.ledger_scheduled_confirm_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(LedgerUiEvent.ConfirmScheduled) }, enabled = !action.isWorking) {
                Text(stringResource(Res.string.ledger_scheduled_confirm))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onEvent(LedgerUiEvent.SkipScheduled) }, enabled = !action.isWorking) {
                    Text(stringResource(Res.string.ledger_scheduled_skip))
                }
                TextButton(onClick = { onEvent(LedgerUiEvent.ScheduledDismissed) }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        },
    )
}
