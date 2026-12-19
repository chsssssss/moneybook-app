package io.github.chsssssss.moneybook.feature.savings.presentation.close

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseError
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.SavingsCloseKind
import io.github.chsssssss.moneybook.feature.savings.presentation.component.AccountChooser
import io.github.chsssssss.moneybook.feature.savings.presentation.component.DateDialog
import io.github.chsssssss.moneybook.feature.savings.presentation.component.DateRow
import io.github.chsssssss.moneybook.feature.savings.presentation.component.ErrorText
import io.github.chsssssss.moneybook.feature.savings.presentation.component.EstimateCard
import io.github.chsssssss.moneybook.feature.savings.presentation.component.Hint
import io.github.chsssssss.moneybook.feature.savings.presentation.component.Notice
import io.github.chsssssss.moneybook.feature.savings.presentation.component.NumberField
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.savings_close_account_error
import moneybook.shared.generated.resources.savings_close_before_maturity
import moneybook.shared.generated.resources.savings_close_category_error
import moneybook.shared.generated.resources.savings_close_confirm
import moneybook.shared.generated.resources.savings_close_date
import moneybook.shared.generated.resources.savings_close_interest
import moneybook.shared.generated.resources.savings_close_interest_help
import moneybook.shared.generated.resources.savings_close_interest_negative
import moneybook.shared.generated.resources.savings_close_not_active
import moneybook.shared.generated.resources.savings_close_out_of_term
import moneybook.shared.generated.resources.savings_close_principal
import moneybook.shared.generated.resources.savings_close_principal_required
import moneybook.shared.generated.resources.savings_close_termination_help
import moneybook.shared.generated.resources.savings_close_to_account
import moneybook.shared.generated.resources.savings_not_found
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** 만기 수령·중도 해지: 실제 받은 원금·이자를 입력해 확정한다. */
@Composable
fun SavingsCloseScreen(
    productId: String,
    kind: SavingsCloseKind,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsCloseViewModel = koinViewModel { parametersOf(SavingsCloseArgs(productId, kind)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(stringResource(Res.string.savings_not_found), modifier.padding(spacing.lg))
        return
    }
    if (state.isLoading) return
    var picking by rememberSaveable { mutableStateOf(false) }
    val onEvent = viewModel::onEvent

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .clearFocusOnTap()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (state.notActive) Notice(stringResource(Res.string.savings_close_not_active))
        DateRow(stringResource(Res.string.savings_close_date), state.date) { picking = true }
        NumberField(
            state.principalText,
            stringResource(Res.string.savings_close_principal),
            { onEvent(SavingsCloseUiEvent.PrincipalChanged(it)) },
            isError = state.amountInvalid,
            amount = true,
        )
        NumberField(
            state.interestText,
            stringResource(Res.string.savings_close_interest),
            { onEvent(SavingsCloseUiEvent.InterestChanged(it)) },
            amount = true,
        )
        Hint(stringResource(Res.string.savings_close_interest_help))
        if (kind == SavingsCloseKind.EARLY_TERMINATION) Hint(stringResource(Res.string.savings_close_termination_help))
        AccountChooser(stringResource(Res.string.savings_close_to_account), state.accounts, state.toAccountId) {
            onEvent(SavingsCloseUiEvent.AccountSelected(it))
        }
        if (state.accountMissing) ErrorText(stringResource(Res.string.savings_close_account_error))
        if (kind == SavingsCloseKind.MATURITY) EstimateCard(state.summary?.estimate)
        state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }
        PrimaryActionButton(
            text = stringResource(Res.string.savings_close_confirm),
            onClick = { onEvent(SavingsCloseUiEvent.Confirm) },
            enabled = !state.isSaving && !state.notActive,
        )
    }

    if (picking) {
        DateDialog(
            initial = state.date,
            onDismiss = { picking = false },
            onConfirm = {
                picking = false
                onEvent(SavingsCloseUiEvent.DateSelected(it))
            },
        )
    }
}

@Composable
private fun SavingsCloseError.message(): String = when (this) {
    SavingsCloseError.PrincipalNotPositive -> stringResource(Res.string.savings_close_principal_required)
    SavingsCloseError.InterestNegative -> stringResource(Res.string.savings_close_interest_negative)
    SavingsCloseError.BeforeMaturity -> stringResource(Res.string.savings_close_before_maturity)
    SavingsCloseError.TerminationOutOfTerm -> stringResource(Res.string.savings_close_out_of_term)
    is SavingsCloseError.TransactionInvalid -> when (error) {
        is TransactionValidationError.CategoryNotFound,
        is TransactionValidationError.CategoryInactive,
        is TransactionValidationError.CategoryTypeMismatch,
        -> stringResource(Res.string.savings_close_category_error)
        else -> stringResource(Res.string.savings_close_account_error)
    }
}
