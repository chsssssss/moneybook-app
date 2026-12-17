package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.chsssssss.moneybook.core.designsystem.component.shortLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.service.LedgerTotals
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

/** 일요일부터 시작하는 요일 순서. */
private val WEEK = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
)

/**
 * 가계부 월 달력. 기간 첫날부터 마지막 날까지를 주 단위로 그린다(월 시작일이 1이 아니면 두 달에 걸친다).
 * 날짜 칸에는 수입(파랑)·지출(빨강)·저축(초록) 합계를 표시한다. 예정 거래 합계는 연한 색으로 따로 표시한다.
 */
@Composable
fun LedgerCalendar(
    period: LedgerPeriod,
    today: LocalDate?,
    selectedDate: LocalDate?,
    dailyTotals: Map<LocalDate, LedgerTotals>,
    onDateClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    scheduledTotals: Map<LocalDate, LedgerTotals> = emptyMap(),
) {
    val dates = period.dates()
    val leadingBlanks = dates.first().dayOfWeek.isoDayNumber % 7 // 일요일 = 0
    val cells: List<LocalDate?> = List(leadingBlanks) { null } + dates
    Column(modifier.fillMaxWidth().padding(horizontal = MoneybookTheme.spacing.xs)) {
        Row(Modifier.fillMaxWidth()) {
            WEEK.forEach { day ->
                Text(
                    stringResource(day.shortLabel),
                    modifier = Modifier.weight(1f).padding(vertical = MoneybookTheme.spacing.xs),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = weekdayColor(day),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                for (index in 0 until 7) {
                    val date = week.getOrNull(index)
                    Box(Modifier.weight(1f)) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                totals = dailyTotals[date],
                                scheduled = scheduledTotals[date],
                                isToday = date == today,
                                isSelected = date == selectedDate,
                                onClick = { onDateClick(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    totals: LedgerTotals?,
    scheduled: LedgerTotals?,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MoneybookTheme.moneyColors
    val shape = RoundedCornerShape(spacing.sm)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(CELL_ASPECT_RATIO)
            .padding(spacing.xxs)
            .then(if (isSelected) Modifier.border(spacing.xxs / 2, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = if (isToday) {
                Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = spacing.xs)
            } else {
                Modifier.padding(horizontal = spacing.xs)
            },
        ) {
            Text(
                date.day.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = if (isToday) MaterialTheme.colorScheme.onPrimary else weekdayColor(date.dayOfWeek),
            )
        }
        if (totals != null) {
            if (totals.income != 0L) Amount(totals.income, colors.income)
            if (totals.expense != 0L) Amount(totals.expense, colors.expense)
            if (totals.saving != 0L) Amount(totals.saving, colors.saving)
        }
        if (scheduled != null) {
            if (scheduled.income != 0L) Amount(scheduled.income, colors.incomeScheduled)
            if (scheduled.expense != 0L) Amount(scheduled.expense, colors.expenseScheduled)
            if (scheduled.saving != 0L) Amount(scheduled.saving, colors.savingScheduled)
        }
    }
}

@Composable
private fun Amount(amount: Long, color: Color) {
    Text(
        MoneyFormatter.formatNumber(amount),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}

@Composable
private fun weekdayColor(day: DayOfWeek): Color = when (day) {
    DayOfWeek.SUNDAY -> MoneybookTheme.moneyColors.expense
    DayOfWeek.SATURDAY -> MoneybookTheme.moneyColors.income
    else -> MaterialTheme.colorScheme.onSurface
}

/** 가로:세로. 금액 세 줄이 들어가도록 세로를 조금 길게 둔다. */
private const val CELL_ASPECT_RATIO = 0.62f
