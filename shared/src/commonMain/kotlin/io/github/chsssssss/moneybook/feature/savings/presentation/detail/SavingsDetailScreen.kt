package io.github.chsssssss.moneybook.feature.savings.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AmountKind
import io.github.chsssssss.moneybook.core.designsystem.component.AmountText
import io.github.chsssssss.moneybook.core.designsystem.component.DetailHeader
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.RateInput
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsSummary
import io.github.chsssssss.moneybook.feature.savings.presentation.component.EstimateCard
import io.github.chsssssss.moneybook.feature.savings.presentation.component.LabeledAmount
import io.github.chsssssss.moneybook.feature.savings.presentation.component.LabeledText
import io.github.chsssssss.moneybook.feature.savings.presentation.component.Notice
import io.github.chsssssss.moneybook.feature.savings.presentation.component.SectionLabel
import io.github.chsssssss.moneybook.feature.savings.presentation.component.closedLabel
import io.github.chsssssss.moneybook.feature.savings.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.savings_closed_notice
import moneybook.shared.generated.resources.savings_detail_balance
import moneybook.shared.generated.resources.savings_detail_monthly
import moneybook.shared.generated.resources.savings_detail_next
import moneybook.shared.generated.resources.savings_detail_none
import moneybook.shared.generated.resources.savings_detail_period
import moneybook.shared.generated.resources.savings_detail_planned
import moneybook.shared.generated.resources.savings_detail_progress
import moneybook.shared.generated.resources.savings_detail_progress_value
import moneybook.shared.generated.resources.savings_detail_rate
import moneybook.shared.generated.resources.savings_detail_terms
import moneybook.shared.generated.resources.savings_initial_amount
import moneybook.shared.generated.resources.savings_interest_method
import moneybook.shared.generated.resources.savings_mature
import moneybook.shared.generated.resources.savings_maturity_date
import moneybook.shared.generated.resources.savings_monthly_amount
import moneybook.shared.generated.resources.savings_not_found
import moneybook.shared.generated.resources.savings_start_date
import moneybook.shared.generated.resources.savings_terminate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 예적금 상세: 현재 잔액, 계획 회차·원금·다음 납입일, 가입 조건, 만기 예상(참고용), 만기 수령·중도 해지. */
@Composable
fun SavingsDetailScreen(
    productId: String,
    onMature: () -> Unit,
    onTerminate: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsDetailViewModel = koinViewModel { parametersOf(SavingsDetailArgs(productId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val summary = state.summary
    Box(modifier.fillMaxSize()) {
        when {
            state.isError -> ErrorContent(Modifier.align(Alignment.Center))
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.notFound || summary == null ->
                Text(stringResource(Res.string.savings_not_found), Modifier.padding(MoneybookTheme.spacing.lg))
            else -> DetailContent(summary, onMature, onTerminate)
        }
    }
}

@Composable
private fun DetailContent(summary: SavingsSummary, onMature: () -> Unit, onTerminate: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val product = summary.product
    val terms = product.terms
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        product.status.closedLabel?.let {
            Box(Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.md)) {
                Notice("${stringResource(it)} · ${stringResource(Res.string.savings_closed_notice)}")
            }
        }
        DetailHeader(
            title = summary.accountName,
            label = listOfNotNull(stringResource(terms.type.label), product.institution.ifBlank { null }).joinToString(" · "),
        ) {
            Text(
                stringResource(Res.string.savings_detail_balance),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AmountText(summary.balance, AmountKind.SAVING, style = AmountTextStyles.large)
            if (summary.progress.totalCount > 0) {
                LinearProgressIndicator(
                    progress = { summary.progress.paidCount.toFloat() / summary.progress.totalCount },
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.xs).height(PROGRESS_HEIGHT)
                        .clip(MaterialTheme.shapes.extraSmall),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    stringResource(Res.string.savings_detail_progress_value, summary.progress.paidCount, summary.progress.totalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg)
                .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            SectionLabel(stringResource(Res.string.savings_detail_terms))
            LabeledText(
                stringResource(Res.string.savings_start_date) + " ~ " + stringResource(Res.string.savings_maturity_date),
                stringResource(Res.string.savings_detail_period, fullDateLabel(terms.startDate), fullDateLabel(terms.maturityDate)),
            )
            LabeledText(
                stringResource(Res.string.savings_interest_method),
                stringResource(
                    Res.string.savings_detail_rate,
                    RateInput.format(terms.annualRateBp) + "%",
                    stringResource(terms.interestMethod.label),
                    stringResource(terms.taxType.label),
                ),
            )
            if (terms.initialAmount > 0) LabeledAmount(stringResource(Res.string.savings_initial_amount), terms.initialAmount)
            if (terms.monthlyAmount > 0) {
                LabeledText(
                    stringResource(Res.string.savings_monthly_amount),
                    stringResource(Res.string.savings_detail_monthly, terms.paymentDay) + " " +
                        MoneyFormatter.format(terms.monthlyAmount),
                )
            }
            LabeledText(
                stringResource(Res.string.savings_detail_progress),
                stringResource(Res.string.savings_detail_progress_value, summary.progress.paidCount, summary.progress.totalCount),
            )
            LabeledAmount(stringResource(Res.string.savings_detail_planned), summary.progress.plannedPrincipal)
            if (product.status == SavingsStatus.ACTIVE) {
                LabeledText(
                    stringResource(Res.string.savings_detail_next),
                    summary.progress.nextPaymentDate?.let { fullDateLabel(it) } ?: stringResource(Res.string.savings_detail_none),
                )
            }
        }
        EstimateCard(summary.estimate, Modifier.padding(horizontal = spacing.lg))
        if (product.status == SavingsStatus.ACTIVE) {
            Column(Modifier.padding(horizontal = spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                PrimaryActionButton(text = stringResource(Res.string.savings_mature), onClick = onMature)
                SecondaryActionButton(
                    text = stringResource(Res.string.savings_terminate),
                    onClick = onTerminate,
                    modifier = Modifier.fillMaxWidth(),
                    destructive = true,
                )
            }
        }
    }
}

private val PROGRESS_HEIGHT = 8.dp
