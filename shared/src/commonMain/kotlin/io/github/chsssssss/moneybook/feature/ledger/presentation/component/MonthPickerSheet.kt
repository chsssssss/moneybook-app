package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_chevron_left
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.ledger_choose_year
import moneybook.shared.generated.resources.ledger_has_records
import moneybook.shared.generated.resources.ledger_month_short
import moneybook.shared.generated.resources.ledger_next_year
import moneybook.shared.generated.resources.ledger_next_years
import moneybook.shared.generated.resources.ledger_picker_legend
import moneybook.shared.generated.resources.ledger_previous_year
import moneybook.shared.generated.resources.ledger_previous_years
import moneybook.shared.generated.resources.ledger_this_month
import moneybook.shared.generated.resources.ledger_year
import moneybook.shared.generated.resources.ledger_year_range
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * 가계부 기간을 고르는 바텀시트.
 *
 * - 월 보기: 위에 `< 2026년 ˅ >`, 아래 1~12월 버튼. 월을 누르면 [onSelect]를 부르고 닫는다.
 * - 가운데 연도를 누르면 같은 자리가 연도 12개 목록으로 바뀐다. 연도를 고르면 그 해의 월 보기로 돌아간다.
 * - [recorded]에 있는 달(과 그 달이 있는 연도)은 점과 진한 글자로 표시한다.
 * 연도 이동만으로는 기간이 바뀌지 않는다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthPickerSheet(
    current: YearMonth,
    recorded: Set<YearMonth>,
    onSelect: (YearMonth) -> Unit,
    onThisMonth: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    var year by rememberSaveable(current) { mutableIntStateOf(current.year) }
    var choosingYear by rememberSaveable(current) { mutableStateOf(false) }
    // 연도 목록 첫 해. 고른 해가 셋째 줄쯤 오게 해서 지난 해를 더 많이 보여 준다.
    var yearPageStart by rememberSaveable(current) { mutableIntStateOf(current.year - YEARS_BEFORE) }
    val recordedYears = remember(recorded) { recorded.mapTo(mutableSetOf()) { it.year } }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceBright) {
        Column(
            Modifier.fillMaxWidth().padding(start = spacing.xl, end = spacing.xl, bottom = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            if (choosingYear) {
                PickerHeader(
                    title = stringResource(Res.string.ledger_year_range, yearPageStart, yearPageStart + YEARS_PER_PAGE - 1),
                    previousLabel = stringResource(Res.string.ledger_previous_years),
                    nextLabel = stringResource(Res.string.ledger_next_years),
                    onPrevious = { yearPageStart -= YEARS_PER_PAGE },
                    onNext = { yearPageStart += YEARS_PER_PAGE },
                    onTitleClick = { choosingYear = false },
                    expanded = true,
                )
                PickerGrid((yearPageStart until yearPageStart + YEARS_PER_PAGE).toList()) { y ->
                    PickerCell(
                        label = stringResource(Res.string.ledger_year, y),
                        selected = y == year,
                        hasRecords = y in recordedYears,
                        onClick = {
                            year = y
                            choosingYear = false
                        },
                    )
                }
            } else {
                PickerHeader(
                    title = stringResource(Res.string.ledger_year, year),
                    previousLabel = stringResource(Res.string.ledger_previous_year),
                    nextLabel = stringResource(Res.string.ledger_next_year),
                    onPrevious = { year-- },
                    onNext = { year++ },
                    onTitleClick = {
                        yearPageStart = year - YEARS_BEFORE
                        choosingYear = true
                    },
                    expanded = false,
                )
                PickerGrid(Month.entries) { month ->
                    val ym = YearMonth(year, month)
                    PickerCell(
                        label = stringResource(Res.string.ledger_month_short, month.number),
                        selected = current == ym,
                        hasRecords = ym in recorded,
                        onClick = { onSelect(ym) },
                    )
                }
            }
            Text(
                stringResource(Res.string.ledger_picker_legend),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = onThisMonth,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) { Text(stringResource(Res.string.ledger_this_month)) }
        }
    }
}

/** `<  제목 ˅  >`. 제목을 누르면 월 보기와 연도 보기를 오간다. */
@Composable
private fun PickerHeader(
    title: String,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTitleClick: () -> Unit,
    expanded: Boolean,
) {
    val chooseYear = stringResource(Res.string.ledger_choose_year)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(painterResource(Res.drawable.ic_chevron_left), previousLabel)
        }
        Row(
            Modifier
                .widthIn(min = 120.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = chooseYear, role = Role.Button, onClick = onTitleClick)
                .padding(horizontal = MoneybookTheme.spacing.md, vertical = MoneybookTheme.spacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Icon(
                painterResource(Res.drawable.ic_expand_more),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                // 연도 목록이 펼쳐져 있으면 위쪽 화살표(다시 누르면 접힘).
                modifier = Modifier.padding(start = MoneybookTheme.spacing.xxs).rotate(if (expanded) 180f else 0f),
            )
        }
        IconButton(onClick = onNext) {
            Icon(painterResource(Res.drawable.ic_chevron_right), nextLabel)
        }
    }
}

@Composable
private fun <T> PickerGrid(items: List<T>, cell: @Composable (T) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        items.chunked(CELLS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                row.forEach { item -> Box(Modifier.weight(1f)) { cell(item) } }
            }
        }
    }
}

/**
 * 월·연도 칸. 고른 칸은 포인트 색으로 채운다.
 * 기록이 있는 칸은 진한 글자와 아래 점, 없는 칸은 흐린 글자로 보여 준다.
 */
@Composable
private fun PickerCell(label: String, selected: Boolean, hasRecords: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = if (selected) colors.primary else colors.surfaceContainer
    val content = when {
        selected -> colors.onPrimary
        hasRecords -> colors.onSurface
        else -> colors.onSurfaceVariant
    }
    val dot: Color = when {
        !hasRecords -> Color.Transparent
        selected -> colors.onPrimary
        else -> colors.primary
    }
    val recordsLabel = stringResource(Res.string.ledger_has_records)
    Column(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(container)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = if (hasRecords) "$label, $recordsLabel" else label
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            color = content,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected || hasRecords) FontWeight.Bold else FontWeight.Normal,
        )
        Spacer(Modifier.height(MoneybookTheme.spacing.xxs))
        Box(Modifier.size(DOT_SIZE).clip(CircleShape).background(dot))
    }
}

private const val CELLS_PER_ROW = 4
private const val YEARS_PER_PAGE = 12
private const val YEARS_BEFORE = 9
private val DOT_SIZE = 5.dp
