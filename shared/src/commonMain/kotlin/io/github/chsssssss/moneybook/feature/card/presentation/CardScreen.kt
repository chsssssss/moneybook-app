package io.github.chsssssss.moneybook.feature.card.presentation

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AddFab
import io.github.chsssssss.moneybook.core.designsystem.component.rememberFabVisible
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformance
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardStatus
import io.github.chsssssss.moneybook.feature.card.presentation.component.CardBillingLines
import io.github.chsssssss.moneybook.feature.card.presentation.component.CardUnpaidLine
import io.github.chsssssss.moneybook.feature.card.presentation.component.LockedPerformanceCard
import io.github.chsssssss.moneybook.feature.card.presentation.component.LockedPerformanceRow
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.card_add
import moneybook.shared.generated.resources.card_empty_body
import moneybook.shared.generated.resources.card_empty_title
import moneybook.shared.generated.resources.card_estimate_notice
import moneybook.shared.generated.resources.card_inactive
import moneybook.shared.generated.resources.card_performance_achieved
import moneybook.shared.generated.resources.card_performance_current
import moneybook.shared.generated.resources.card_performance_previous
import moneybook.shared.generated.resources.card_performance_remaining
import moneybook.shared.generated.resources.card_performance_scheduled
import moneybook.shared.generated.resources.card_performance_target
import moneybook.shared.generated.resources.card_performance_unknown
import moneybook.shared.generated.resources.card_performance_unknown_amount
import moneybook.shared.generated.resources.card_spent_current
import moneybook.shared.generated.resources.card_spent_previous
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 카드 탭(명세 8.3): 카드별 이번 달·전월 실적, 미상환 총액, 다음 예상 청구. */
@Composable
fun CardScreen(
    onCardClick: (cardId: String) -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
    /** 실적이 잠겨 있으면 카드와 미상환 금액만 보이고 실적 자리에는 예시를 보인다. */
    isPaidLocked: Boolean = false,
    onOpenUnlock: () -> Unit = {},
    viewModel: CardViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.cards.isEmpty() -> CardEmpty(onAddCard, Modifier.align(Alignment.Center))
            else -> {
                val listState = rememberLazyListState()
                CardList(state.cards, listState, isPaidLocked, onCardClick, onOpenUnlock)
                AddFab(
                    label = stringResource(Res.string.card_add),
                    onClick = onAddCard,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(MoneybookTheme.spacing.lg),
                    visible = rememberFabVisible(listState),
                )
            }
        }
    }
}

@Composable
private fun CardEmpty(onAddCard: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier = modifier.padding(spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(stringResource(Res.string.card_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.card_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.sm))
        Button(onClick = onAddCard) { Text(stringResource(Res.string.card_add)) }
    }
}

@Composable
private fun CardList(
    cards: List<CardStatus>,
    listState: LazyListState,
    isPaidLocked: Boolean,
    onCardClick: (String) -> Unit,
    onOpenUnlock: () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl + spacing.xxl + spacing.xl),
    ) {
        if (!isPaidLocked) {
            item(key = "notice") {
                Text(
                    stringResource(Res.string.card_estimate_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm),
                )
            }
        }
        items(cards, key = { it.card.id }) { CardItem(it, isPaidLocked, onCardClick) }
        if (isPaidLocked) {
            item(key = "locked-example") {
                LockedPerformanceCard(onOpenUnlock, Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm))
            }
        }
    }
}

@Composable
private fun CardItem(status: CardStatus, isPaidLocked: Boolean, onClick: (String) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val card = status.card
    Card(
        onClick = { onClick(card.id) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.sm)
            .alpha(if (card.isActive) 1f else 0.6f),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(spacing.xl - spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                // 카드 모양 표시. 신용카드는 포인트 색, 체크카드는 보조 색.
                Box(
                    Modifier
                        .size(width = CARD_CHIP_WIDTH, height = CARD_CHIP_HEIGHT)
                        .background(
                            if (card.kind == CardKind.CREDIT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.shapes.extraSmall,
                        ),
                )
                Column {
                    Text(card.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    val kind = stringResource(card.kind.label)
                    Text(
                        if (card.isActive) kind else "$kind · ${stringResource(Res.string.card_inactive)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(spacing.xs))
            if (isPaidLocked) {
                CardUnpaidLine(status)
                LockedPerformanceRow()
            } else {
                PerformanceSummary(status.performance.current)
                Text(
                    status.performance.previous.let {
                        if (it.isSpendingOnly) {
                            stringResource(Res.string.card_spent_previous, MoneyFormatter.format(it.totalAmount))
                        } else {
                            stringResource(Res.string.card_performance_previous, MoneyFormatter.format(it.currentAmount))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CardBillingLines(status)
            }
        }
    }
}

@Composable
private fun PerformanceSummary(performance: CardPerformance) {
    if (performance.isSpendingOnly) {
        Text(
            stringResource(Res.string.card_spent_current, MoneyFormatter.format(performance.totalAmount)),
            style = AmountTextStyles.medium.copy(fontWeight = FontWeight.Bold),
        )
        return
    }
    Text(
        stringResource(Res.string.card_performance_current, MoneyFormatter.format(performance.currentAmount)),
        style = AmountTextStyles.medium.copy(fontWeight = FontWeight.Bold),
    )
    if (performance.isPolicyUnknown) {
        Text(
            stringResource(Res.string.card_performance_unknown),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text(
            stringResource(
                Res.string.card_performance_target,
                MoneyFormatter.format(performance.targetAmount),
                performance.achievementPercent,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { performance.achievementPercent / 100f },
            modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT).clip(MaterialTheme.shapes.extraSmall),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
        )
        Text(
            if (performance.isAchieved) {
                stringResource(Res.string.card_performance_achieved)
            } else {
                stringResource(Res.string.card_performance_remaining, MoneyFormatter.format(performance.remainingAmount))
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (performance.scheduledEligibleAmount != 0L) {
            Text(
                stringResource(
                    Res.string.card_performance_scheduled,
                    MoneyFormatter.format(performance.scheduledEligibleAmount),
                    MoneyFormatter.format(performance.expectedRemainingAmount),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (performance.unknownAmount != 0L) {
        Text(
            stringResource(Res.string.card_performance_unknown_amount, MoneyFormatter.format(performance.unknownAmount)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val CARD_CHIP_WIDTH = 40.dp
private val CARD_CHIP_HEIGHT = 28.dp
private val PROGRESS_HEIGHT = 8.dp
