package io.github.chsssssss.moneybook.feature.ledger.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.isAmountBelowText
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.ScheduledConfirmDialog
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.LedgerCalendar
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.MonthPickerSheet
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.TransactionRow
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntryLockedSheet
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntrySheet
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntryUiEvent
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntryViewModel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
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
import moneybook.shared.generated.resources.ledger_scheduled_overdue
import moneybook.shared.generated.resources.ledger_scheduled_totals
import moneybook.shared.generated.resources.ledger_today
import moneybook.shared.generated.resources.multi_entry_open
import moneybook.shared.generated.resources.recurring_variable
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
    /** 여러 건 입력이 잠겨 있으면 입력 창 대신 안내를 보인다. */
    isPaidLocked: Boolean = false,
    onOpenUnlock: () -> Unit = {},
    viewModel: LedgerViewModel = koinViewModel(),
    multiEntryViewModel: MultiEntryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val multiEntry by multiEntryViewModel.uiState.collectAsStateWithLifecycle()
    // 잠긴 채 누른 날짜. 안내에서 '한 건씩 적기'를 고르면 그 날짜로 연다.
    var lockedEntry by remember { mutableStateOf<LockedMultiEntry?>(null) }
    LedgerContent(
        state = state,
        onEvent = viewModel::onEvent,
        onAddTransaction = onAddTransaction,
        onAddMultiple = {
            if (isPaidLocked) lockedEntry = LockedMultiEntry(it) else multiEntryViewModel.onEvent(MultiEntryUiEvent.Opened(it))
        },
        onTransactionClick = onTransactionClick,
        modifier = modifier,
    )
    if (multiEntry.isOpen) MultiEntrySheet(multiEntry, multiEntryViewModel::onEvent)
    lockedEntry?.let { entry ->
        MultiEntryLockedSheet(
            onOpenUnlock = {
                lockedEntry = null
                onOpenUnlock()
            },
            onAddSingle = {
                lockedEntry = null
                onAddTransaction(entry.date)
            },
            onDismiss = { lockedEntry = null },
        )
    }
}

private data class LockedMultiEntry(val date: LocalDate?)

@Composable
private fun LedgerContent(
    state: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit,
    onAddTransaction: (LocalDate?) -> Unit,
    onAddMultiple: (LocalDate?) -> Unit,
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
        // 달력에서는 고른 날, 전체 내역에서는 오늘이 기본 날짜다.
        val entryDate = state.selectedDate.takeIf { state.mode == LedgerViewMode.CALENDAR }
        // 기록 버튼은 목록 위에 띄우지 않고 아래에 자리를 따로 둔다(고른 날 합계와 거래 금액을 가리지 않게).
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = spacing.lg),
            ) {
                item(key = "header") {
                    PeriodHeader(
                        period = period,
                        totals = state.totals,
                        scheduledTotals = state.scheduledTotals,
                        mode = state.mode,
                        recorded = state.recordedPeriods,
                        onEvent = onEvent,
                        onAddMultiple = { onAddMultiple(entryDate) },
                    )
                }
                when (state.mode) {
                    LedgerViewMode.CALENDAR -> calendarSection(state, period, onEvent, onTransactionClick)
                    LedgerViewMode.LIST -> historySection(state, onEvent, onTransactionClick)
                }
            }
            AddEntryButton(onClick = { onAddTransaction(entryDate) })
        }
        state.scheduledAction?.let { ScheduledActionDialog(it, onEvent) }
    }
}

@Composable
private fun AddEntryButton(onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
        shape = MaterialTheme.shapes.medium,
    ) {
        Icon(painterResource(Res.drawable.ic_add), contentDescription = null)
        Text(stringResource(Res.string.ledger_add), modifier = Modifier.padding(start = spacing.sm))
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
            excludedDates = state.excludedDates,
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
    recorded: Set<YearMonth>,
    onEvent: (LedgerUiEvent) -> Unit,
    onAddMultiple: () -> Unit,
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
        if (isAmountBelowText()) {
            // 큰 글씨에서는 세 칸이 좁아 금액이 작아지므로 한 줄에 하나씩 보여 준다.
            Column(
                Modifier.fillMaxWidth().padding(horizontal = spacing.xs, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                TotalLine(stringResource(Res.string.ledger_income), totals.income, colors.income)
                TotalLine(stringResource(Res.string.ledger_expense), totals.expense, colors.expense)
                TotalLine(stringResource(Res.string.ledger_saving), totals.saving, colors.saving)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.xs, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                TotalCell(stringResource(Res.string.ledger_income), totals.income, colors.income, Modifier.weight(1f))
                TotalCell(stringResource(Res.string.ledger_expense), totals.expense, colors.expense, Modifier.weight(1f))
                TotalCell(stringResource(Res.string.ledger_saving), totals.saving, colors.saving, Modifier.weight(1f))
            }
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
            Box(Modifier.weight(1f))
            TextButton(onClick = onAddMultiple) { Text(stringResource(Res.string.multi_entry_open)) }
        }
    }
    if (showMonthPicker) {
        MonthPickerSheet(
            current = period.name,
            recorded = recorded,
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
        TotalLabel(label)
        TotalAmount(amount, color)
    }
}

/** 큰 글씨용 월 합계 한 줄: 이름 왼쪽, 금액 오른쪽. */
@Composable
private fun TotalLine(label: String, amount: Long, color: Color) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm),
    ) {
        TotalLabel(label)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { TotalAmount(amount, color) }
    }
}

@Composable
private fun TotalLabel(label: String) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TotalAmount(amount: Long, color: Color) {
    FitText(
        MoneyFormatter.format(amount),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        color = color,
    )
}

@Composable
private fun DayHeader(date: LocalDate, totals: LedgerTotals) {
    val spacing = MoneybookTheme.spacing
    val colors = MoneybookTheme.moneyColors
    Column {
        // 달력·날짜 묶음 사이를 굵은 연회색 띠로 나눈다.
        Box(Modifier.fillMaxWidth().padding(top = spacing.sm).height(spacing.sm).background(MaterialTheme.colorScheme.surfaceContainer))
        // 날짜 옆에 합계가 다 안 들어가면(큰 금액·큰 글씨) 합계를 다음 줄로 내린다.
        FlowRow(
            Modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, top = spacing.md, bottom = spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                fullDateLabel(date),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(end = spacing.sm),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                if (totals.income != 0L) SmallAmount(totals.income, colors.income)
                if (totals.expense != 0L) SmallAmount(totals.expense, colors.expense)
                if (totals.saving != 0L) SmallAmount(totals.saving, colors.saving)
            }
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
    val (amount, kind) = when (transaction) {
        is Transaction.Income -> transaction.amount to AmountKind.INCOME
        is Transaction.Expense -> -transaction.amount to AmountKind.EXPENSE
        else -> transaction.amount to AmountKind.NEUTRAL
    }
    val amountBelow = isAmountBelowText()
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
            if (amountBelow) AmountText(amount, kind, scheduled = true)
        }
        if (!amountBelow) AmountText(amount, kind, scheduled = true)
    }
}

@Composable
private fun ScheduledActionDialog(action: ScheduledAction, onEvent: (LedgerUiEvent) -> Unit) {
    ScheduledConfirmDialog(
        title = action.ruleName,
        date = action.date,
        amountText = action.amountText,
        isVariableAmount = action.isVariableAmount,
        amountInvalid = action.amountInvalid,
        hasError = action.errors.isNotEmpty(),
        isWorking = action.isWorking,
        onAmountChange = { onEvent(LedgerUiEvent.ScheduledAmountChanged(it)) },
        onConfirm = { onEvent(LedgerUiEvent.ConfirmScheduled) },
        onSkip = { onEvent(LedgerUiEvent.SkipScheduled) },
        onDismiss = { onEvent(LedgerUiEvent.ScheduledDismissed) },
    )
}
