package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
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
 * 날짜 칸에는 수입(파랑, +)·지출(빨강, −)·저축(기본색) 합계를 표시한다. 예정 거래 합계는 연한 색으로 따로 표시한다.
 * 100만 원 이상은 칸에 들어가도록 만 단위로 줄인다. [excludedDates]의 날에는 회색 점을 찍어 통계 제외 거래가 있음을 알린다.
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
    excludedDates: Set<LocalDate> = emptySet(),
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
            // 주마다 그 주에서 가장 긴 칸에 맞춘다. 금액이 없는 주는 낮게, 금액이 여러 줄인 주만 높아진다.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                for (index in 0 until 7) {
                    val date = week.getOrNull(index)
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                totals = dailyTotals[date],
                                scheduled = scheduledTotals[date],
                                hasExcluded = date in excludedDates,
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
    hasExcluded: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MoneybookTheme.moneyColors
    val shape = MaterialTheme.shapes.small
    // 고른 날은 칸 전체를 연한 포인트 색으로 채우고 테두리를 두른다. 오늘은 숫자만 포인트 색·굵게.
    val selectedModifier = if (isSelected) {
        Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, shape)
            .border(SELECTED_BORDER, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .heightIn(min = CELL_MIN_HEIGHT)
            .padding(spacing.xxs)
            .then(selectedModifier)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xxs / 2),
    ) {
        val emphasized = isToday || isSelected
        Text(
            date.day.toString(),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium),
            color = if (emphasized) MaterialTheme.colorScheme.primary else weekdayColor(date.dayOfWeek),
        )
        if (totals != null) {
            if (totals.income != 0L) Amount(totals.income, colors.income, PLUS)
            if (totals.expense != 0L) Amount(totals.expense, colors.expense, MINUS)
            if (totals.saving != 0L) Amount(totals.saving, colors.saving, "")
        }
        if (scheduled != null) {
            if (scheduled.income != 0L) Amount(scheduled.income, colors.incomeScheduled, PLUS)
            if (scheduled.expense != 0L) Amount(scheduled.expense, colors.expenseScheduled, MINUS)
            if (scheduled.saving != 0L) Amount(scheduled.saving, colors.savingScheduled, "")
        }
        if (hasExcluded) {
            Box(Modifier.padding(top = spacing.xxs).size(EXCLUDED_DOT).background(colors.neutralScheduled, CircleShape))
        }
    }
}

/** 칸이 좁아 "원" 없이 숫자만, 수입은 +, 지출은 − 부호로 색 없이도 구분되게 한다. */
@Composable
private fun Amount(amount: Long, color: Color, sign: String) {
    FitText(
        sign + MoneyFormatter.formatCompact(amount),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = (-0.3).sp, fontFeatureSettings = "tnum"),
        color = color,
        minFontSize = 7.sp,
        // 선택 칸 테두리에 글자가 닿지 않게 양옆을 조금 비운다(그만큼 글자가 줄어든다).
        // 글자 크기는 칸 폭으로만 정한다. 남은 높이에 맞추면 마지막 줄만 작아진다.
        modifier = Modifier.padding(horizontal = CELL_AMOUNT_INSET).wrapContentHeight(unbounded = true),
    )
}

@Composable
private fun weekdayColor(day: DayOfWeek): Color = when (day) {
    DayOfWeek.SUNDAY -> MoneybookTheme.moneyColors.expense
    DayOfWeek.SATURDAY -> MoneybookTheme.moneyColors.income
    else -> MaterialTheme.colorScheme.onSurface
}

private const val PLUS = "+"
private const val MINUS = "-"
private val SELECTED_BORDER = 1.5.dp
private val EXCLUDED_DOT = 4.dp

/** 칸 최소 높이: 날짜와 금액 한 줄이 들어가는 높이. 금액 줄이 더 있으면 그 주만 늘어난다. */
private val CELL_MIN_HEIGHT = 52.dp

private val CELL_AMOUNT_INSET = 3.dp
