package io.github.chsssssss.moneybook.feature.recurring.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AppDatePickerDialog
import io.github.chsssssss.moneybook.core.designsystem.component.PaymentOptionRow
import io.github.chsssssss.moneybook.core.designsystem.component.ConfirmDialog
import io.github.chsssssss.moneybook.core.designsystem.component.StepQuestion
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.navigation.BackGuard
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleError
import kotlinx.datetime.LocalDate
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.recurring_discard_new_title
import moneybook.shared.generated.resources.recurring_end
import moneybook.shared.generated.resources.recurring_end_confirm_body
import moneybook.shared.generated.resources.recurring_end_confirm_title
import moneybook.shared.generated.resources.recurring_error_change_before_settled
import moneybook.shared.generated.resources.recurring_error_end_before_start
import moneybook.shared.generated.resources.recurring_error_interval
import moneybook.shared.generated.resources.recurring_error_name_blank
import moneybook.shared.generated.resources.recurring_error_name_too_long
import moneybook.shared.generated.resources.recurring_error_rule_ended
import moneybook.shared.generated.resources.recurring_forever
import moneybook.shared.generated.resources.recurring_forever_help
import moneybook.shared.generated.resources.recurring_not_found
import moneybook.shared.generated.resources.recurring_pick_end
import moneybook.shared.generated.resources.recurring_pick_end_help
import moneybook.shared.generated.resources.recurring_question_end
import moneybook.shared.generated.resources.recurring_until_date
import moneybook.shared.generated.resources.tx_discard_body
import moneybook.shared.generated.resources.tx_discard_confirm
import moneybook.shared.generated.resources.tx_discard_edit_title
import moneybook.shared.generated.resources.tx_discard_keep
import moneybook.shared.generated.resources.tx_error_account
import moneybook.shared.generated.resources.tx_error_amount
import moneybook.shared.generated.resources.tx_error_card
import moneybook.shared.generated.resources.tx_error_category
import moneybook.shared.generated.resources.tx_error_same_accounts
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private enum class DateTarget { START, END, TRIAL }

/** 정기 거래 등록·수정 화면. 등록은 단계로 나누고, 수정은 요약에서 시작한다. 수정에서는 일시정지·재개·종료도 한다. */
@Composable
fun RecurringEditScreen(
    ruleId: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    /** 뒤로 가기를 앞 단계로 돌릴 때 쓰는 화면 키(내비게이션 키). */
    topBarKey: Any? = null,
    viewModel: RecurringEditViewModel = koinViewModel { parametersOf(RecurringEditArgs(ruleId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    RecurringEditContent(state, viewModel::onEvent, onDiscard = onDone, topBarKey = topBarKey, modifier = modifier)
}

@Composable
internal fun RecurringEditContent(
    state: RecurringEditUiState,
    onEvent: (RecurringEditUiEvent) -> Unit,
    onDiscard: () -> Unit,
    topBarKey: Any?,
    modifier: Modifier = Modifier,
) {
    if (state.notFound) {
        Text(stringResource(Res.string.recurring_not_found), modifier = modifier.padding(MoneybookTheme.spacing.lg))
        return
    }
    if (state.isLoading) return
    var dateTarget by rememberSaveable { mutableStateOf<DateTarget?>(null) }
    var showEndSheet by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // 앞 단계가 있으면 그리로 돌아가고, 첫 화면에서 입력한 내용이 있으면 나가기 전에 버릴지 묻는다.
    if (topBarKey != null) {
        BackGuard(owner = topBarKey, enabled = state.canStepBack || state.hasUnsavedChanges) {
            if (state.canStepBack) onEvent(RecurringEditUiEvent.StepBack) else confirmDiscard = true
        }
    }

    val stepModifier = modifier.fillMaxSize().imePadding().clearFocusOnTap()
    val pickEnd = { showEndSheet = true }
    when (state.step) {
        RecurringStep.AMOUNT -> RecurringAmountStep(state, onEvent, stepModifier)
        RecurringStep.DETAIL -> RecurringDetailStep(state, onEvent, onPickTrialEnd = { dateTarget = DateTarget.TRIAL }, stepModifier)
        RecurringStep.SCHEDULE -> RecurringScheduleStep(state, onEvent, onPickStart = { dateTarget = DateTarget.START }, pickEnd, stepModifier)
        RecurringStep.PAYMENT -> RecurringPaymentStep(state, onEvent, stepModifier)
        RecurringStep.SUMMARY -> RecurringSummaryStep(state, onEvent, pickEnd, stepModifier)
    }

    if (showEndSheet) {
        EndDateSheet(
            endDate = state.endDate,
            onForever = {
                showEndSheet = false
                onEvent(RecurringEditUiEvent.EndDateSelected(null))
            },
            onPickDate = {
                showEndSheet = false
                dateTarget = DateTarget.END
            },
            onDismiss = { showEndSheet = false },
        )
    }
    dateTarget?.let { target ->
        AppDatePickerDialog(
            initial = when (target) {
                DateTarget.START -> state.startDate
                DateTarget.END -> state.endDate ?: state.startDate
                DateTarget.TRIAL -> state.trialEndDate ?: state.startDate
            },
            onDismiss = { dateTarget = null },
            onConfirm = { date ->
                dateTarget = null
                onEvent(
                    when (target) {
                        DateTarget.START -> RecurringEditUiEvent.StartDateSelected(date)
                        DateTarget.END -> RecurringEditUiEvent.EndDateSelected(date)
                        DateTarget.TRIAL -> RecurringEditUiEvent.TrialEndDateSelected(date)
                    },
                )
            },
        )
    }
    if (state.confirmEnd) {
        ConfirmDialog(
            title = stringResource(Res.string.recurring_end_confirm_title),
            body = stringResource(Res.string.recurring_end_confirm_body),
            confirmLabel = stringResource(Res.string.recurring_end),
            dismissLabel = stringResource(Res.string.action_cancel),
            destructive = true,
            onConfirm = { onEvent(RecurringEditUiEvent.EndConfirmed) },
            onDismiss = { onEvent(RecurringEditUiEvent.EndDismissed) },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(if (state.isNew) Res.string.recurring_discard_new_title else Res.string.tx_discard_edit_title),
            body = stringResource(Res.string.tx_discard_body),
            confirmLabel = stringResource(Res.string.tx_discard_confirm),
            dismissLabel = stringResource(Res.string.tx_discard_keep),
            destructive = true,
            onConfirm = {
                confirmDiscard = false
                onDiscard()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}

/** 언제까지 반복할지: 계속 반복(기본) 또는 끝나는 날. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EndDateSheet(endDate: LocalDate?, onForever: () -> Unit, onPickDate: () -> Unit, onDismiss: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceBright) {
        EndDateOptions(endDate, onForever, onPickDate, Modifier.padding(start = spacing.xl, end = spacing.xl, bottom = spacing.xl))
    }
}

@Composable
internal fun EndDateOptions(endDate: LocalDate?, onForever: () -> Unit, onPickDate: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.md)) {
        StepQuestion(stringResource(Res.string.recurring_question_end))
        PaymentOptionRow(
            name = stringResource(Res.string.recurring_forever),
            supporting = stringResource(Res.string.recurring_forever_help),
            selected = endDate == null,
            onClick = onForever,
        ) {}
        PaymentOptionRow(
            name = endDate?.let { stringResource(Res.string.recurring_until_date, fullDateLabel(it)) }
                ?: stringResource(Res.string.recurring_pick_end),
            supporting = stringResource(Res.string.recurring_pick_end_help),
            selected = endDate != null,
            onClick = onPickDate,
        ) {}
    }
}

@Composable
internal fun RecurringRuleError.message(): String = when (this) {
    RecurringRuleError.NameBlank -> stringResource(Res.string.recurring_error_name_blank)
    RecurringRuleError.NameTooLong -> stringResource(Res.string.recurring_error_name_too_long)
    is RecurringRuleError.Pattern -> when (error) {
        RecurrencePatternError.IntervalOutOfRange -> stringResource(Res.string.recurring_error_interval)
        RecurrencePatternError.EndBeforeStart -> stringResource(Res.string.recurring_error_end_before_start)
    }
    RecurringRuleError.RuleEnded -> stringResource(Res.string.recurring_error_rule_ended)
    is RecurringRuleError.ChangeBeforeSettled ->
        stringResource(Res.string.recurring_error_change_before_settled, fullDateLabel(lastSettledDate))
    is RecurringRuleError.Target -> when (error) {
        TransactionValidationError.AmountNotPositive -> stringResource(Res.string.tx_error_amount)
        TransactionValidationError.SameTransferAccounts -> stringResource(Res.string.tx_error_same_accounts)
        is TransactionValidationError.AccountNotFound, is TransactionValidationError.AccountInactive ->
            stringResource(Res.string.tx_error_account)
        is TransactionValidationError.CategoryNotFound,
        is TransactionValidationError.CategoryInactive,
        is TransactionValidationError.CategoryTypeMismatch,
        -> stringResource(Res.string.tx_error_category)
        // 카드 오류(없음·비활성·종류 불일치). 환불 관련 오류는 정기 거래에 생기지 않는다.
        else -> stringResource(Res.string.tx_error_card)
    }
}
