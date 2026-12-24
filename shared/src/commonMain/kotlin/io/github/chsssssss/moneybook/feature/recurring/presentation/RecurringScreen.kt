package io.github.chsssssss.moneybook.feature.recurring.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AddFab
import io.github.chsssssss.moneybook.core.designsystem.component.rememberFabVisible
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.isAmountBelowText
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.InitialBadge
import io.github.chsssssss.moneybook.core.designsystem.component.ScheduledConfirmDialog
import io.github.chsssssss.moneybook.core.designsystem.component.SectionBand
import io.github.chsssssss.moneybook.core.designsystem.component.SectionTitle
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.keepWordsTogether
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.OverdueSchedule
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringOverview
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleSummary
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.UpcomingSchedule
import io.github.chsssssss.moneybook.feature.recurring.presentation.component.label
import io.github.chsssssss.moneybook.feature.recurring.presentation.component.patternLabel
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.recurring_add
import moneybook.shared.generated.resources.recurring_annual_cost
import moneybook.shared.generated.resources.recurring_d_day
import moneybook.shared.generated.resources.recurring_d_day_today
import moneybook.shared.generated.resources.recurring_intro_body
import moneybook.shared.generated.resources.recurring_intro_title
import moneybook.shared.generated.resources.recurring_monthly_cost
import moneybook.shared.generated.resources.recurring_next
import moneybook.shared.generated.resources.recurring_no_next
import moneybook.shared.generated.resources.recurring_overdue
import moneybook.shared.generated.resources.recurring_overdue_hide
import moneybook.shared.generated.resources.recurring_overdue_show
import moneybook.shared.generated.resources.recurring_overdue_total
import moneybook.shared.generated.resources.recurring_status_ended
import moneybook.shared.generated.resources.recurring_status_paused
import moneybook.shared.generated.resources.recurring_subscription_summary
import moneybook.shared.generated.resources.recurring_trial_until
import moneybook.shared.generated.resources.recurring_upcoming
import moneybook.shared.generated.resources.recurring_upcoming_hint
import moneybook.shared.generated.resources.recurring_variable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 고정 지출 탭: 정기 수입·고정 지출·구독·자동이체 목록. 맨 위에 탭 설명을 둔다. */
@Composable
fun RecurringScreen(
    onRuleClick: (ruleId: String) -> Unit,
    onAddRule: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecurringViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val overview = state.overview
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading || overview == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            overview.isEmpty -> RecurringEmpty(onAddRule, Modifier.align(Alignment.Center))
            else -> {
                val listState = rememberLazyListState()
                RuleList(overview, listState, state.overdueExpanded, viewModel::onEvent, onRuleClick)
                AddFab(
                    label = stringResource(Res.string.recurring_add),
                    onClick = onAddRule,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(MoneybookTheme.spacing.lg),
                    visible = rememberFabVisible(listState),
                )
            }
        }
    }
    state.action?.let { action ->
        ScheduledConfirmDialog(
            title = action.ruleName,
            date = action.date,
            amountText = action.amountText,
            isVariableAmount = action.isVariableAmount,
            amountInvalid = action.amountInvalid,
            hasError = action.hasError,
            isWorking = action.isWorking,
            onAmountChange = { viewModel.onEvent(RecurringUiEvent.AmountChanged(it)) },
            onConfirm = { viewModel.onEvent(RecurringUiEvent.Confirm) },
            onSkip = { viewModel.onEvent(RecurringUiEvent.Skip) },
            onDismiss = { viewModel.onEvent(RecurringUiEvent.Dismissed) },
        )
    }
}

@Composable
private fun RecurringEmpty(onAddRule: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier = modifier.padding(spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            stringResource(Res.string.recurring_intro_title).keepWordsTogether(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(Res.string.recurring_intro_body).keepWordsTogether(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.sm))
        Button(onClick = onAddRule) { Text(stringResource(Res.string.recurring_add)) }
    }
}

/** 탭이 무엇을 하는지 알려 주는 안내 카드(목록 맨 위). */
@Composable
private fun IntroCard() {
    val spacing = MoneybookTheme.spacing
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
    ) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                stringResource(Res.string.recurring_intro_title).keepWordsTogether(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(Res.string.recurring_intro_body).keepWordsTogether(), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun RuleList(
    overview: RecurringOverview,
    listState: LazyListState,
    overdueExpanded: Boolean,
    onEvent: (RecurringUiEvent) -> Unit,
    onRuleClick: (String) -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl + spacing.xxl + spacing.xl),
    ) {
        item(key = "intro") { IntroCard() }
        if (overview.overdueCount > 0) {
            item(key = "overdue") { OverdueBanner(overview.overdueCount, overdueExpanded) { onEvent(RecurringUiEvent.OverdueToggled) } }
            if (overdueExpanded) {
                items(overview.overdue, key = { "overdue-${it.schedule.id}" }) { overdue ->
                    OverdueRow(overdue) { onEvent(RecurringUiEvent.OverdueClicked(overdue.schedule.id)) }
                }
            }
        }
        if (overview.groups.any { it.kind == RecurringKind.SUBSCRIPTION }) {
            item(key = "subscription-summary") { SubscriptionSummary(overview) }
        }
        if (overview.upcoming.isNotEmpty()) {
            item(key = "upcoming-header") {
                Column {
                    SectionBand(Modifier.padding(top = spacing.sm))
                    SectionTitle(stringResource(Res.string.recurring_upcoming)) {
                        Text(
                            stringResource(Res.string.recurring_upcoming_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(overview.upcoming, key = { "upcoming-${it.summary.rule.id}" }) { UpcomingRow(it, onRuleClick) }
        }
        overview.groups.forEach { group ->
            item(key = "header-${group.kind}") {
                Column {
                    SectionBand(Modifier.padding(top = spacing.sm))
                    SectionTitle(stringResource(group.kind.label))
                }
            }
            items(group.items, key = { it.rule.id }) { RuleRow(it, onRuleClick) }
        }
    }
}

/** '확인 필요' 안내. 누르면 지난 회차 목록을 펼치거나 접는다. */
@Composable
private fun OverdueBanner(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.sm)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.errorContainer)
            .clickable(onClick = onToggle)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.recurring_overdue_total, count),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(if (expanded) Res.string.recurring_overdue_hide else Res.string.recurring_overdue_show),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** 지난 회차 한 줄. 누르면 확정·건너뛰기 대화상자를 연다. */
@Composable
private fun OverdueRow(item: OverdueSchedule, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val amountBelow = isAmountBelowText()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        InitialBadge(item.rule.name)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(item.rule.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                monthDayLabel(item.schedule.date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            if (amountBelow) AmountText(item.schedule.amount, item.rule.target.amountKind())
        }
        if (!amountBelow) AmountText(item.schedule.amount, item.rule.target.amountKind())
    }
}

@Composable
private fun SubscriptionSummary(overview: RecurringOverview) {
    val spacing = MoneybookTheme.spacing
    Card(
        Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.sm),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(spacing.xl - spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                stringResource(Res.string.recurring_subscription_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FitText(
                stringResource(Res.string.recurring_monthly_cost, MoneyFormatter.format(overview.subscriptionMonthly)),
                style = AmountTextStyles.large,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                stringResource(Res.string.recurring_annual_cost, MoneyFormatter.format(overview.subscriptionAnnual)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RuleRow(item: RecurringRuleSummary, onClick: (String) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val rule = item.rule
    val inactive = rule.status != RuleStatus.ACTIVE
    val amountBelow = isAmountBelowText()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(rule.id) }
            .padding(horizontal = spacing.lg, vertical = spacing.md)
            .alpha(if (inactive) 0.6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        InitialBadge(rule.name)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(rule.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            val details = buildList {
                add(patternLabel(rule.pattern))
                when (rule.status) {
                    RuleStatus.PAUSED -> add(stringResource(Res.string.recurring_status_paused))
                    RuleStatus.ENDED -> add(stringResource(Res.string.recurring_status_ended))
                    RuleStatus.ACTIVE -> add(
                        item.next?.let { stringResource(Res.string.recurring_next, monthDayLabel(it.date)) }
                            ?: stringResource(Res.string.recurring_no_next),
                    )
                }
                if (rule.isVariableAmount) add(stringResource(Res.string.recurring_variable))
                rule.trialEndDate?.let { add(stringResource(Res.string.recurring_trial_until, monthDayLabel(it))) }
            }
            Text(
                details.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.overdueCount > 0) {
                Text(
                    stringResource(Res.string.recurring_overdue, item.overdueCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (amountBelow) RuleAmount(item)
        }
        if (!amountBelow) Column(horizontalAlignment = Alignment.End) { RuleAmount(item) }
    }
}

/** 다음 회차 금액과 구독의 월 환산 금액. */
@Composable
private fun RuleAmount(item: RecurringRuleSummary) {
    val rule = item.rule
    AmountText(item.next?.amount ?: rule.amount, rule.target.amountKind())
    if (rule.kind == RecurringKind.SUBSCRIPTION && item.monthlyCost > 0) {
        Text(
            stringResource(Res.string.recurring_monthly_cost, MoneyFormatter.format(item.monthlyCost)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpcomingRow(item: UpcomingSchedule, onClick: (String) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val rule = item.summary.rule
    val amountBelow = isAmountBelowText()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(rule.id) }
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        DDayPill(item.daysUntil)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(rule.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                monthDayLabel(item.date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (amountBelow) AmountText(item.amount, rule.target.amountKind())
        }
        if (!amountBelow) AmountText(item.amount, rule.target.amountKind())
    }
}

/** D-day 표시. 사흘 안이면 포인트색으로 눈에 띄게 한다. */
@Composable
private fun DDayPill(daysUntil: Int) {
    val soon = daysUntil <= D_DAY_SOON
    val colors = MaterialTheme.colorScheme
    Text(
        if (daysUntil == 0) stringResource(Res.string.recurring_d_day_today) else stringResource(Res.string.recurring_d_day, daysUntil),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (soon) colors.primary else colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .widthIn(min = D_DAY_MIN_WIDTH)
            .background(if (soon) colors.primaryContainer else colors.surfaceContainer, CircleShape)
            .padding(horizontal = MoneybookTheme.spacing.sm, vertical = MoneybookTheme.spacing.xxs),
    )
}

private const val D_DAY_SOON = 3
private val D_DAY_MIN_WIDTH = 52.dp

private fun RecurringTarget.amountKind(): AmountKind = when (this) {
    is RecurringTarget.Income -> AmountKind.INCOME
    is RecurringTarget.Expense -> AmountKind.EXPENSE
    is RecurringTarget.Transfer -> AmountKind.NEUTRAL
}
