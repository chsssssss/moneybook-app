package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.chsssssss.moneybook.core.datetime.CalendarGrid
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import kotlinx.datetime.todayIn
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.date_picker_choose_month
import moneybook.shared.generated.resources.date_picker_next_month
import moneybook.shared.generated.resources.date_picker_next_year
import moneybook.shared.generated.resources.date_picker_previous_month
import moneybook.shared.generated.resources.date_picker_previous_year
import moneybook.shared.generated.resources.ic_chevron_left
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.ledger_month_short
import moneybook.shared.generated.resources.ledger_period_title
import moneybook.shared.generated.resources.ledger_year
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Clock

/** 일요일부터 시작하는 요일 순서(홈 달력과 같다). */
private val WEEK = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
)

/**
 * 앱 전용 날짜 선택 대화상자(Material 기본 DatePicker 대신).
 *
 * - 맨 위에 고른 날짜를 크게, 그 아래 `< 2026년 12월 ˅ >`와 홈 달력과 같은 모양의 날짜 칸을 둔다.
 * - 고른 날은 연한 포인트 색 칸 + 테두리, 오늘은 포인트 색 숫자와 아래 점으로 표시한다. 일요일 빨강, 토요일 파랑.
 * - 가운데 제목을 누르면 같은 자리에서 연도(< 2026년 >)와 1~12월을 고른다.
 * - 화면 폭을 거의 다 쓰는 넓은 창(양옆 16dp, 최대 480dp). '오늘로 이동' 버튼은 두지 않는다(오늘은 점으로 표시).
 * - 아래에는 큰 취소·확인 버튼([ConfirmDialog]와 같은 모양). 확인을 눌러야 [onConfirm]이 불린다.
 *
 * @param initial 처음 고른 날짜. null이면 오늘.
 */
@Composable
fun AppDatePickerDialog(
    initial: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val today = rememberToday()
    val start = initial ?: today
    // 저장 가능한 값으로 들고 있는다: 고른 날 = epoch day, 보이는 달 = year * 12 + (월 - 1).
    var selectedEpochDay by rememberSaveable(start) { mutableLongStateOf(start.toEpochDays()) }
    val selectedDate = LocalDate.fromEpochDays(selectedEpochDay)
    var shownMonthIndex by rememberSaveable(start) { mutableIntStateOf(start.monthIndex()) }
    val month = monthOf(shownMonthIndex)
    var choosingMonth by rememberSaveable { mutableStateOf(false) }

    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    // 기본 대화상자 폭은 좁아 날짜 칸이 작다. 화면 폭에서 양옆 여백만 남기고 넓게 쓴다.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = colors.surfaceBright,
            modifier = Modifier.padding(horizontal = DIALOG_SIDE_MARGIN).widthIn(max = DIALOG_MAX_WIDTH),
        ) {
            Column(Modifier.fillMaxWidth().padding(spacing.xl)) {
                Text(
                    fullDateLabel(selectedDate),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(spacing.md))
                if (choosingMonth) {
                    MonthChooser(
                        month = month,
                        onMonthChange = {
                            shownMonthIndex = it.monthIndex()
                            choosingMonth = false
                        },
                        onCollapse = { choosingMonth = false },
                    )
                } else {
                    Header(
                        title = stringResource(Res.string.ledger_period_title, month.year, month.month.number),
                        previousLabel = stringResource(Res.string.date_picker_previous_month),
                        nextLabel = stringResource(Res.string.date_picker_next_month),
                        onPrevious = { shownMonthIndex = CalendarGrid.shift(month, -1).monthIndex() },
                        onNext = { shownMonthIndex = CalendarGrid.shift(month, 1).monthIndex() },
                        onTitleClick = { choosingMonth = true },
                        expanded = false,
                    )
                    Spacer(Modifier.height(spacing.xs))
                    DayGrid(month, selectedDate, today) { selectedEpochDay = it.toEpochDays() }
                }
                Spacer(Modifier.height(spacing.md))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    FilledTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(BUTTON_HEIGHT),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                        ),
                    ) { Text(stringResource(Res.string.action_cancel), style = MaterialTheme.typography.titleMedium) }
                    Button(
                        onClick = { onConfirm(selectedDate) },
                        modifier = Modifier.weight(1f).height(BUTTON_HEIGHT),
                        shape = MaterialTheme.shapes.medium,
                    ) { Text(stringResource(Res.string.action_ok), style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}

private fun LocalDate.monthIndex(): Int = year * MONTHS_PER_YEAR + month.number - 1

private fun YearMonth.monthIndex(): Int = year * MONTHS_PER_YEAR + month.number - 1

private fun monthOf(index: Int): YearMonth =
    YearMonth(index.floorDiv(MONTHS_PER_YEAR), index.mod(MONTHS_PER_YEAR) + 1)

/** 주입받은 Clock·TimeZone으로 오늘 날짜를 구한다(Clock.System을 직접 쓰지 않는다). */
@Composable
private fun rememberToday(): LocalDate {
    val clock = koinInject<Clock>()
    val timeZone = koinInject<TimeZone>()
    return remember(clock, timeZone) { clock.todayIn(timeZone) }
}

/** `<  제목 ˅  >`. 제목을 누르면 날짜 보기와 연·월 보기를 오간다. */
@Composable
private fun Header(
    title: String,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTitleClick: () -> Unit,
    expanded: Boolean,
) {
    val spacing = MoneybookTheme.spacing
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) { Icon(painterResource(Res.drawable.ic_chevron_left), previousLabel) }
        Row(
            Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    onClickLabel = stringResource(Res.string.date_picker_choose_month),
                    role = Role.Button,
                    onClick = onTitleClick,
                )
                .padding(vertical = spacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Icon(
                painterResource(Res.drawable.ic_expand_more),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = spacing.xxs).rotate(if (expanded) 180f else 0f),
            )
        }
        IconButton(onClick = onNext) { Icon(painterResource(Res.drawable.ic_chevron_right), nextLabel) }
    }
}

@Composable
private fun DayGrid(month: YearMonth, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val cells = remember(month) { CalendarGrid.cells(month) }
    Column(Modifier.fillMaxWidth()) {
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
        cells.chunked(WEEK.size).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f)) {
                        if (date != null) {
                            DayCell(date, isSelected = date == selected, isToday = date == today) { onSelect(date) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, isSelected: Boolean, isToday: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    // 홈 달력과 같은 선택 표시: 칸 전체를 연한 포인트 색으로 채우고 테두리를 두른다.
    val selectedModifier = if (isSelected) {
        Modifier.background(colors.primaryContainer, shape).border(SELECTED_BORDER, colors.primary, shape)
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(CELL_GAP)
            .then(selectedModifier)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = isSelected },
        contentAlignment = Alignment.Center,
    ) {
        val emphasized = isSelected || isToday
        Text(
            date.day.toString(),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium),
            color = if (emphasized) colors.primary else weekdayColor(date.dayOfWeek),
        )
        if (isToday) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = TODAY_DOT_BOTTOM)
                    .size(TODAY_DOT)
                    .background(colors.primary, CircleShape),
            )
        }
    }
}

/** 연·월 고르기: `< 2026년 ˄ >`와 1~12월 버튼. 월을 누르면 그 달의 날짜 보기로 돌아간다. */
@Composable
private fun MonthChooser(month: YearMonth, onMonthChange: (YearMonth) -> Unit, onCollapse: () -> Unit) {
    var year by rememberSaveable(month.year) { mutableIntStateOf(month.year) }
    val spacing = MoneybookTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Header(
            title = stringResource(Res.string.ledger_year, year),
            previousLabel = stringResource(Res.string.date_picker_previous_year),
            nextLabel = stringResource(Res.string.date_picker_next_year),
            onPrevious = { year-- },
            onNext = { year++ },
            onTitleClick = onCollapse,
            expanded = true,
        )
        Month.entries.chunked(MONTH_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                row.forEach { m ->
                    val isCurrent = year == month.year && m == month.month
                    val shape = MaterialTheme.shapes.medium
                    Box(
                        Modifier
                            .weight(1f)
                            .height(MONTH_CELL_HEIGHT)
                            .clip(shape)
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                shape,
                            )
                            .clickable(role = Role.Button) { onMonthChange(YearMonth(year, m)) }
                            .semantics { this.selected = isCurrent },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(Res.string.ledger_month_short, m.number),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun weekdayColor(day: DayOfWeek): Color = when (day) {
    DayOfWeek.SUNDAY -> MoneybookTheme.moneyColors.expense
    DayOfWeek.SATURDAY -> MoneybookTheme.moneyColors.income
    else -> MaterialTheme.colorScheme.onSurface
}

private val BUTTON_HEIGHT = 52.dp
private val DIALOG_SIDE_MARGIN = 16.dp
private val DIALOG_MAX_WIDTH = 480.dp
private val SELECTED_BORDER = 1.5.dp
private val CELL_GAP = 2.dp
private val TODAY_DOT = 4.dp
private val TODAY_DOT_BOTTOM = 5.dp
private val MONTH_CELL_HEIGHT = 48.dp
private const val MONTH_COLUMNS = 4
private const val MONTHS_PER_YEAR = 12
