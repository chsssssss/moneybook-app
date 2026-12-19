package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import moneybook.shared.generated.resources.ledger_month_short
import moneybook.shared.generated.resources.ledger_next_year
import moneybook.shared.generated.resources.ledger_previous_year
import moneybook.shared.generated.resources.ledger_this_month
import moneybook.shared.generated.resources.ledger_year
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * 가계부 기간을 고르는 바텀시트. 위에 `< 2026년 >`(연도 이동), 아래 1~12월 버튼.
 * 월을 누르면 [onSelect]를 부르고 닫는다. 연도 이동만으로는 기간이 바뀌지 않는다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthPickerSheet(
    current: YearMonth,
    onSelect: (YearMonth) -> Unit,
    onThisMonth: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    var year by rememberSaveable(current) { mutableIntStateOf(current.year) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceBright) {
        Column(
            Modifier.fillMaxWidth().padding(start = spacing.xl, end = spacing.xl, bottom = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { year-- }) {
                    Icon(painterResource(Res.drawable.ic_chevron_left), stringResource(Res.string.ledger_previous_year))
                }
                Text(
                    stringResource(Res.string.ledger_year, year),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 96.dp),
                )
                IconButton(onClick = { year++ }) {
                    Icon(painterResource(Res.drawable.ic_chevron_right), stringResource(Res.string.ledger_next_year))
                }
            }
            Month.entries.chunked(MONTHS_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    row.forEach { month ->
                        val selected = current.year == year && current.month == month
                        val label = stringResource(Res.string.ledger_month_short, month.number)
                        val buttonModifier = Modifier.weight(1f).height(52.dp)
                        if (selected) {
                            Button(
                                onClick = { onSelect(YearMonth(year, month)) },
                                modifier = buttonModifier,
                                shape = MaterialTheme.shapes.medium,
                            ) { Text(label, fontWeight = FontWeight.Bold) }
                        } else {
                            FilledTonalButton(
                                onClick = { onSelect(YearMonth(year, month)) },
                                modifier = buttonModifier,
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) { Text(label, fontWeight = FontWeight.Medium) }
                        }
                    }
                }
            }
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

private const val MONTHS_PER_ROW = 4
