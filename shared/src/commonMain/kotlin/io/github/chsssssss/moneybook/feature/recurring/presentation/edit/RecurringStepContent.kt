package io.github.chsssssss.moneybook.feature.recurring.presentation.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chsssssss.moneybook.core.designsystem.component.AmountInputField
import io.github.chsssssss.moneybook.core.designsystem.component.CardMark
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.InitialBadge
import io.github.chsssssss.moneybook.core.designsystem.component.NoticeBox
import io.github.chsssssss.moneybook.core.designsystem.component.NumberKeypad
import io.github.chsssssss.moneybook.core.designsystem.component.PaymentOptionRow
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.QuickAddRow
import io.github.chsssssss.moneybook.core.designsystem.component.RowChevron
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.StepAmountBar
import io.github.chsssssss.moneybook.core.designsystem.component.StepButton
import io.github.chsssssss.moneybook.core.designsystem.component.StepQuestion
import io.github.chsssssss.moneybook.core.designsystem.component.StepScaffold
import io.github.chsssssss.moneybook.core.designsystem.component.SummaryRow
import io.github.chsssssss.moneybook.core.designsystem.component.ValueRow
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.component.withdrawalLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.shouldAppendCardKind
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryEditorDialog
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryGrid
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePatternError
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.RecurringRuleError
import io.github.chsssssss.moneybook.feature.recurring.presentation.component.label
import io.github.chsssssss.moneybook.feature.recurring.presentation.component.scheduleLabel
import io.github.chsssssss.moneybook.feature.recurring.presentation.component.unitLabel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.recurring_as_transfer
import moneybook.shared.generated.resources.recurring_auto_confirm
import moneybook.shared.generated.resources.recurring_auto_confirm_help
import moneybook.shared.generated.resources.recurring_auto_off
import moneybook.shared.generated.resources.recurring_auto_on
import moneybook.shared.generated.resources.recurring_auto_short
import moneybook.shared.generated.resources.recurring_auto_variable_help
import moneybook.shared.generated.resources.recurring_clear
import moneybook.shared.generated.resources.recurring_custom
import moneybook.shared.generated.resources.recurring_end
import moneybook.shared.generated.resources.recurring_ended_notice
import moneybook.shared.generated.resources.recurring_every_suffix
import moneybook.shared.generated.resources.recurring_first_date
import moneybook.shared.generated.resources.recurring_forever
import moneybook.shared.generated.resources.recurring_interval_less
import moneybook.shared.generated.resources.recurring_interval_more
import moneybook.shared.generated.resources.recurring_kind
import moneybook.shared.generated.resources.recurring_memo_optional
import moneybook.shared.generated.resources.recurring_month_and_day
import moneybook.shared.generated.resources.recurring_name
import moneybook.shared.generated.resources.recurring_name_hint
import moneybook.shared.generated.resources.recurring_pause
import moneybook.shared.generated.resources.recurring_paused_notice
import moneybook.shared.generated.resources.recurring_preview_forever
import moneybook.shared.generated.resources.recurring_preview_last_day
import moneybook.shared.generated.resources.recurring_preview_next
import moneybook.shared.generated.resources.recurring_preview_until
import moneybook.shared.generated.resources.recurring_question_amount
import moneybook.shared.generated.resources.recurring_question_amount_expected
import moneybook.shared.generated.resources.recurring_question_expense
import moneybook.shared.generated.resources.recurring_question_income
import moneybook.shared.generated.resources.recurring_question_payment
import moneybook.shared.generated.resources.recurring_question_schedule_expense
import moneybook.shared.generated.resources.recurring_question_schedule_income
import moneybook.shared.generated.resources.recurring_question_schedule_transfer
import moneybook.shared.generated.resources.recurring_question_transfer
import moneybook.shared.generated.resources.recurring_repeat
import moneybook.shared.generated.resources.recurring_resume
import moneybook.shared.generated.resources.recurring_split_notice
import moneybook.shared.generated.resources.recurring_trial_end
import moneybook.shared.generated.resources.recurring_until
import moneybook.shared.generated.resources.recurring_until_date
import moneybook.shared.generated.resources.recurring_variable_amount
import moneybook.shared.generated.resources.recurring_variable_amount_help
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_account_from
import moneybook.shared.generated.resources.tx_account_income
import moneybook.shared.generated.resources.tx_account_to
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.tx_memo
import moneybook.shared.generated.resources.tx_missing_account
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_missing_category
import moneybook.shared.generated.resources.tx_missing_to_account
import moneybook.shared.generated.resources.tx_next
import moneybook.shared.generated.resources.tx_no_accounts
import moneybook.shared.generated.resources.tx_none
import moneybook.shared.generated.resources.tx_payment_accounts
import moneybook.shared.generated.resources.tx_payment_cards
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 1단계: 금액을 넣고 지출·수입(또는 자동이체)을 고른다. 고르면 바로 다음 단계로 간다. */
@Composable
internal fun RecurringAmountStep(state: RecurringEditUiState, onEvent: (RecurringEditUiEvent) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        // 가로 화면처럼 낮으면 키패드와 버튼이 잘리지 않게 전체를 스크롤한다.
        val scrollsWhole = maxHeight < AMOUNT_STEP_MIN_HEIGHT
        val scroll = rememberScrollState()
        Column(if (scrollsWhole) Modifier.fillMaxSize().verticalScroll(scroll) else Modifier.fillMaxSize()) {
            AmountArea(state, onEvent, if (scrollsWhole) Modifier else Modifier.weight(1f).verticalScroll(scroll))
            AmountKeypad(state, onEvent)
        }
    }
}

@Composable
private fun AmountArea(state: RecurringEditUiState, onEvent: (RecurringEditUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier.fillMaxWidth().padding(horizontal = spacing.xl, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        AmountInputField(
            amount = state.amount,
            question = stringResource(
                if (state.isVariableAmount) Res.string.recurring_question_amount_expected else Res.string.recurring_question_amount,
            ),
            active = true,
            replacesOnType = state.replacesAmount,
            error = if (RecurringField.AMOUNT in state.missing) stringResource(Res.string.tx_missing_amount) else null,
        )
        GroupBox {
            SwitchRow(
                label = stringResource(Res.string.recurring_variable_amount),
                help = stringResource(Res.string.recurring_variable_amount_help),
                checked = state.isVariableAmount,
            ) { onEvent(RecurringEditUiEvent.VariableAmountChanged(it)) }
        }
    }
}

@Composable
private fun AmountKeypad(state: RecurringEditUiState, onEvent: (RecurringEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(top = spacing.sm, bottom = spacing.sm)) {
            QuickAddRow { onEvent(RecurringEditUiEvent.QuickAdd(it)) }
            NumberKeypad(
                onDigits = { onEvent(RecurringEditUiEvent.Digits(it)) },
                onBackspace = { onEvent(RecurringEditUiEvent.Backspace) },
                onDone = null,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg).padding(top = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (state.startsFromSummary) {
                    PrimaryActionButton(stringResource(Res.string.action_ok), onClick = { onEvent(RecurringEditUiEvent.StepConfirmed) })
                } else {
                    TypeButton(RecurringType.EXPENSE, onEvent)
                    TypeButton(RecurringType.INCOME, onEvent)
                }
            }
            if (!state.startsFromSummary) {
                TextButton(
                    onClick = { onEvent(RecurringEditUiEvent.TypeConfirmed(RecurringType.TRANSFER)) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text(stringResource(Res.string.recurring_as_transfer)) }
            }
        }
    }
}

@Composable
private fun RowScope.TypeButton(type: RecurringType, onEvent: (RecurringEditUiEvent) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = { onEvent(RecurringEditUiEvent.TypeConfirmed(type)) },
        modifier = Modifier.weight(1f).height(TYPE_BUTTON_HEIGHT),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = type.color,
            contentColor = if (type == RecurringType.EXPENSE) colors.onError else colors.onPrimary,
        ),
    ) { Text(stringResource(type.label), style = MaterialTheme.typography.titleMedium) }
}

/** 2단계: 이름, 분류, 카테고리. 수입은 입금 계좌, 이체는 두 계좌까지 고른다. */
@Composable
internal fun RecurringDetailStep(
    state: RecurringEditUiState,
    onEvent: (RecurringEditUiEvent) -> Unit,
    onPickTrialEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    RecurringStepScaffold(state, onEvent, supporting = "", modifier) {
        StepQuestion(
            stringResource(
                when (state.type) {
                    RecurringType.EXPENSE -> Res.string.recurring_question_expense
                    RecurringType.INCOME -> Res.string.recurring_question_income
                    RecurringType.TRANSFER -> Res.string.recurring_question_transfer
                },
            ),
        )
        OutlinedTextField(
            value = state.name,
            onValueChange = { onEvent(RecurringEditUiEvent.NameChanged(it)) },
            label = { Text(stringResource(Res.string.recurring_name_hint)) },
            isError = state.errors.any { it == RecurringRuleError.NameBlank || it == RecurringRuleError.NameTooLong },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            ChipRow(state.kinds, state.kind, { stringResource(it.label) }) { onEvent(RecurringEditUiEvent.KindSelected(it)) }
            if (state.kind == RecurringKind.SUBSCRIPTION) {
                ValueRow(
                    stringResource(Res.string.recurring_trial_end),
                    state.trialEndDate?.let { fullDateLabel(it) } ?: stringResource(Res.string.tx_none),
                    onPickTrialEnd,
                )
                if (state.trialEndDate != null) {
                    TextButton(onClick = { onEvent(RecurringEditUiEvent.TrialEndDateSelected(null)) }) {
                        Text(stringResource(Res.string.recurring_clear))
                    }
                }
            }
        }
        if (state.needsCategory) {
            CategoryGrid(
                categories = state.categories,
                selectedId = state.categoryId,
                onSelect = { onEvent(RecurringEditUiEvent.CategorySelected(it)) },
                onAdd = { onEvent(RecurringEditUiEvent.AddCategoryClicked) },
            )
            if (RecurringField.CATEGORY in state.missing) ErrorText(stringResource(Res.string.tx_missing_category))
        }
        if (state.type != RecurringType.EXPENSE) {
            AccountChips(
                label = stringResource(state.type.accountLabel),
                state = state,
                selectedId = state.accountId,
                error = if (RecurringField.ACCOUNT in state.missing) Res.string.tx_missing_account else null,
            ) { onEvent(RecurringEditUiEvent.AccountSelected(it)) }
        }
        if (state.type == RecurringType.TRANSFER) {
            AccountChips(
                label = stringResource(Res.string.tx_account_to),
                state = state,
                selectedId = state.toAccountId,
                error = if (RecurringField.TO_ACCOUNT in state.missing) Res.string.tx_missing_to_account else null,
            ) { onEvent(RecurringEditUiEvent.ToAccountSelected(it)) }
        }
    }
    state.newCategory?.let { editor ->
        CategoryEditorDialog(
            isNew = true,
            name = editor.name,
            icon = editor.icon,
            error = editor.error,
            isSaving = editor.isSaving,
            onNameChange = { onEvent(RecurringEditUiEvent.NewCategoryNameChanged(it)) },
            onIconChange = { onEvent(RecurringEditUiEvent.NewCategoryIconChanged(it)) },
            onSave = { onEvent(RecurringEditUiEvent.NewCategorySave) },
            onDismiss = { onEvent(RecurringEditUiEvent.NewCategoryDismissed) },
        )
    }
}

/** 3단계: 얼마나 자주, 언제부터 언제까지. 고른 결과를 문장과 다음 예정일로 풀어 보여 준다. */
@Composable
internal fun RecurringScheduleStep(
    state: RecurringEditUiState,
    onEvent: (RecurringEditUiEvent) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    RecurringStepScaffold(state, onEvent, supporting = state.name.trim(), modifier) {
        StepQuestion(
            stringResource(
                when (state.type) {
                    RecurringType.EXPENSE -> Res.string.recurring_question_schedule_expense
                    RecurringType.INCOME -> Res.string.recurring_question_schedule_income
                    RecurringType.TRANSFER -> Res.string.recurring_question_schedule_transfer
                },
            ),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FREQUENCY_ORDER.forEach { frequency ->
                FilterChip(
                    selected = !state.isCustomInterval && frequency == state.frequency,
                    onClick = { onEvent(RecurringEditUiEvent.FrequencySelected(frequency)) },
                    label = { Text(stringResource(frequency.label)) },
                )
            }
            FilterChip(
                selected = state.isCustomInterval,
                onClick = { onEvent(RecurringEditUiEvent.CustomIntervalSelected) },
                label = { Text(stringResource(Res.string.recurring_custom)) },
            )
        }
        if (state.isCustomInterval) CustomInterval(state, onEvent)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            ValueRow(stringResource(Res.string.recurring_first_date), state.startDate?.let { fullDateLabel(it) }.orEmpty(), onPickStart)
            ValueRow(stringResource(Res.string.recurring_until), untilLabel(state.endDate), onPickEnd)
        }
        SchedulePreview(state)
        GroupBox {
            SwitchRow(
                label = stringResource(Res.string.recurring_auto_confirm),
                help = stringResource(
                    if (state.canAutoConfirm) Res.string.recurring_auto_confirm_help else Res.string.recurring_auto_variable_help,
                ),
                checked = state.confirmsAutomatically,
                enabled = state.canAutoConfirm,
            ) { onEvent(RecurringEditUiEvent.AutoConfirmChanged(it)) }
        }
        OutlinedTextField(
            value = state.memo,
            onValueChange = { onEvent(RecurringEditUiEvent.MemoChanged(it)) },
            label = { Text(stringResource(Res.string.recurring_memo_optional)) },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.willSplit) NoticeBox(stringResource(Res.string.recurring_split_notice))
    }
}

/** "3개월마다"를 정한다: − 3 + 와 단위. */
@Composable
private fun CustomInterval(state: RecurringEditUiState, onEvent: (RecurringEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val interval = state.intervalText.toIntOrNull() ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            StepperButton("−", stringResource(Res.string.recurring_interval_less), interval > RecurrencePattern.MIN_INTERVAL) {
                onEvent(RecurringEditUiEvent.IntervalStepped(-1))
            }
            OutlinedTextField(
                value = state.intervalText,
                onValueChange = { onEvent(RecurringEditUiEvent.IntervalChanged(it)) },
                singleLine = true,
                isError = RecurringRuleError.Pattern(RecurrencePatternError.IntervalOutOfRange) in state.errors,
                textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.width(INTERVAL_FIELD_WIDTH),
            )
            StepperButton("+", stringResource(Res.string.recurring_interval_more), interval < RecurrencePattern.MAX_INTERVAL) {
                onEvent(RecurringEditUiEvent.IntervalStepped(1))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
            RecurrenceFrequency.entries.forEach { unit ->
                FilterChip(
                    selected = unit == state.frequency,
                    onClick = { onEvent(RecurringEditUiEvent.UnitSelected(unit)) },
                    label = { Text(stringResource(unit.unitLabel)) },
                )
            }
            Text(stringResource(Res.string.recurring_every_suffix), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun StepperButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.semantics { contentDescription = description },
    ) { Text(symbol, style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {}) }
}

/** 고른 일정을 "매월 25일, 계속 반복해요"와 다음 예정일 세 번으로 풀어 준다. */
@Composable
private fun SchedulePreview(state: RecurringEditUiState) {
    val pattern = state.pattern ?: return
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    val dates = state.nextDates.map { stringResource(Res.string.recurring_month_and_day, it.month.number, it.day) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.primaryContainer, MaterialTheme.shapes.medium)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        val schedule = scheduleLabel(pattern)
        Text(
            pattern.endDate?.let { stringResource(Res.string.recurring_preview_until, schedule, fullDateLabel(it)) }
                ?: stringResource(Res.string.recurring_preview_forever, schedule),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.onPrimaryContainer,
        )
        if (dates.isNotEmpty()) Hint(stringResource(Res.string.recurring_preview_next, dates.joinToString(", ")))
        // 29~31일은 없는 달이 있다(2/29 포함).
        val hasShortMonths = pattern.frequency == RecurrenceFrequency.MONTHLY || pattern.frequency == RecurrenceFrequency.YEARLY &&
            pattern.startDate.month.number == 2
        if (hasShortMonths && pattern.startDate.day > SHORTEST_MONTH_DAYS) Hint(stringResource(Res.string.recurring_preview_last_day))
    }
}

/** 4단계(지출만): 카드나 계좌를 고르고 저장한다. */
@Composable
internal fun RecurringPaymentStep(state: RecurringEditUiState, onEvent: (RecurringEditUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    RecurringStepScaffold(state, onEvent, supporting = state.pattern?.let { scheduleLabel(it) }.orEmpty(), modifier) {
        StepQuestion(stringResource(Res.string.recurring_question_payment))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            if (state.cards.isNotEmpty()) FormSectionLabel(stringResource(Res.string.tx_payment_cards))
            state.cards.forEach { card ->
                val kind = stringResource(card.kind.label)
                val linkedAccount = state.allAccounts.firstOrNull { it.id == card.linkedAccountId }?.name
                PaymentOptionRow(
                    name = card.name,
                    supporting = when {
                        linkedAccount != null -> stringResource(card.kind.withdrawalLabel, linkedAccount)
                        shouldAppendCardKind(card.name, kind) -> kind
                        else -> null
                    },
                    selected = card.id == state.cardId,
                    onClick = { onEvent(RecurringEditUiEvent.CardSelected(card.id)) },
                ) { CardMark(card.kind) }
            }
            FormSectionLabel(stringResource(Res.string.tx_payment_accounts))
            state.accounts.forEach { account ->
                PaymentOptionRow(
                    name = account.name,
                    supporting = null,
                    selected = state.cardId == null && account.id == state.accountId,
                    onClick = { onEvent(RecurringEditUiEvent.AccountSelected(account.id)) },
                ) { InitialBadge(account.name, shape = MaterialTheme.shapes.small) }
            }
            if (state.accounts.isEmpty()) Hint(stringResource(Res.string.tx_no_accounts))
        }
        if (RecurringField.ACCOUNT in state.missing) ErrorText(stringResource(Res.string.tx_missing_account))
    }
}

/** 수정의 첫 화면: 적은 내용을 모두 보여 주고, 누른 줄만 고친다. 종료된 규칙은 보기만 한다. */
@Composable
internal fun RecurringSummaryStep(
    state: RecurringEditUiState,
    onEvent: (RecurringEditUiEvent) -> Unit,
    onPickEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    val editable = !state.isReadOnly
    val open: (RecurringStep) -> (() -> Unit)? = { step ->
        if (editable) ({ onEvent(RecurringEditUiEvent.StepOpened(step)) }) else null
    }
    val none = stringResource(Res.string.tx_none)
    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = spacing.xl, vertical = spacing.md)) {
            when (state.status) {
                RuleStatus.ENDED -> NoticeBox(stringResource(Res.string.recurring_ended_notice), Modifier.padding(bottom = spacing.md))
                RuleStatus.PAUSED -> NoticeBox(stringResource(Res.string.recurring_paused_notice), Modifier.padding(bottom = spacing.md))
                RuleStatus.ACTIVE, null -> Unit
            }
            Text(
                stringResource(state.type.label),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = state.type.color,
            )
            val openAmount = open(RecurringStep.AMOUNT)
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (openAmount != null) Modifier.clickable(role = Role.Button, onClick = openAmount) else Modifier)
                    .padding(vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FitText(
                    MoneyFormatter.format(state.amount),
                    style = AmountTextStyles.large.copy(fontSize = SUMMARY_AMOUNT_FONT_SIZE),
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = SUMMARY_AMOUNT_MIN_FONT_SIZE,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (editable) RowChevron()
            }
            if (state.isVariableAmount) Hint(stringResource(Res.string.recurring_variable_amount))
            if (RecurringField.AMOUNT in state.missing) ErrorText(stringResource(Res.string.tx_missing_amount))
            Spacer(Modifier.height(spacing.sm))
            SummaryRow(stringResource(Res.string.recurring_name), state.name.ifBlank { none }, open(RecurringStep.DETAIL))
            SummaryRow(stringResource(Res.string.recurring_kind), stringResource(state.kind.label), open(RecurringStep.DETAIL))
            if (state.kind == RecurringKind.SUBSCRIPTION) {
                SummaryRow(
                    stringResource(Res.string.recurring_trial_end),
                    state.trialEndDate?.let { fullDateLabel(it) } ?: none,
                    open(RecurringStep.DETAIL),
                )
            }
            if (state.needsCategory) {
                SummaryRow(
                    stringResource(Res.string.tx_category),
                    state.categories.firstOrNull { it.id == state.categoryId }?.name ?: none,
                    open(RecurringStep.DETAIL),
                )
            }
            SummaryRow(
                stringResource(Res.string.recurring_repeat),
                state.pattern?.let { scheduleLabel(it) } ?: none,
                open(RecurringStep.SCHEDULE),
            )
            SummaryRow(stringResource(Res.string.recurring_until), untilLabel(state.endDate), onPickEnd.takeIf { editable })
            SummaryRow(
                stringResource(state.type.accountLabel),
                state.paymentName ?: none,
                open(if (state.type == RecurringType.EXPENSE) RecurringStep.PAYMENT else RecurringStep.DETAIL),
            )
            if (state.type == RecurringType.TRANSFER) {
                SummaryRow(
                    stringResource(Res.string.tx_account_to),
                    state.accounts.firstOrNull { it.id == state.toAccountId }?.name ?: none,
                    open(RecurringStep.DETAIL),
                )
            }
            SummaryRow(
                stringResource(Res.string.recurring_auto_short),
                stringResource(if (state.confirmsAutomatically) Res.string.recurring_auto_on else Res.string.recurring_auto_off),
                open(RecurringStep.SCHEDULE),
            )
            SummaryRow(stringResource(Res.string.tx_memo), state.memo.ifBlank { none }, open(RecurringStep.SCHEDULE))
            if (state.willSplit) NoticeBox(stringResource(Res.string.recurring_split_notice), Modifier.padding(top = spacing.md))
            RecurringErrors(state)
            if (editable) StatusButtons(state, onEvent)
        }
        if (editable) {
            StepButton(
                stringResource(Res.string.action_save),
                onClick = { onEvent(RecurringEditUiEvent.StepConfirmed) },
                enabled = !state.isSaving,
            )
        }
    }
}

@Composable
private fun StatusButtons(state: RecurringEditUiState, onEvent: (RecurringEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(Modifier.padding(top = spacing.lg), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        when (state.status) {
            RuleStatus.ACTIVE -> SecondaryActionButton(
                text = stringResource(Res.string.recurring_pause),
                onClick = { onEvent(RecurringEditUiEvent.Pause) },
                modifier = Modifier.weight(1f),
            )
            RuleStatus.PAUSED -> SecondaryActionButton(
                text = stringResource(Res.string.recurring_resume),
                onClick = { onEvent(RecurringEditUiEvent.Resume) },
                modifier = Modifier.weight(1f),
            )
            RuleStatus.ENDED, null -> Unit
        }
        SecondaryActionButton(
            text = stringResource(Res.string.recurring_end),
            onClick = { onEvent(RecurringEditUiEvent.End) },
            modifier = Modifier.weight(1f),
            destructive = true,
        )
    }
}

/** 2~4단계 공통 틀: 위에 지금까지 적은 금액 줄, 끝에 걸린 문제. */
@Composable
private fun RecurringStepScaffold(
    state: RecurringEditUiState,
    onEvent: (RecurringEditUiEvent) -> Unit,
    supporting: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    StepScaffold(
        buttonLabel = stringResource(
            when {
                state.isLastStep -> Res.string.action_save
                state.startsFromSummary -> Res.string.action_ok
                else -> Res.string.tx_next
            },
        ),
        onConfirm = { onEvent(RecurringEditUiEvent.StepConfirmed) },
        buttonEnabled = !state.isSaving,
        modifier = modifier,
    ) {
        StepAmountBar(
            typeLabel = stringResource(state.type.label),
            typeColor = state.type.color,
            amount = state.amount,
            supporting = supporting,
            onClick = { onEvent(RecurringEditUiEvent.StepOpened(RecurringStep.AMOUNT)) },
        )
        content()
        RecurringErrors(state)
    }
}

@Composable
private fun RecurringErrors(state: RecurringEditUiState) {
    state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T?, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}

@Composable
private fun AccountChips(
    label: String,
    state: RecurringEditUiState,
    selectedId: String?,
    error: StringResource?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        FormSectionLabel(label)
        if (state.accounts.isEmpty()) {
            Hint(stringResource(Res.string.tx_no_accounts))
        } else {
            ChipRow(state.accounts, state.accounts.firstOrNull { it.id == selectedId }, { it.name }) { onSelect(it.id) }
        }
        error?.let { ErrorText(stringResource(it)) }
    }
}

/** 스위치 줄을 담는 회색 상자. */
@Composable
private fun GroupBox(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainer, contentColor = colors.onSurface, shape = MaterialTheme.shapes.medium) { content() }
}

@Composable
private fun SwitchRow(label: String, help: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Hint(help)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun untilLabel(endDate: LocalDate?): String =
    endDate?.let { stringResource(Res.string.recurring_until_date, fullDateLabel(it)) } ?: stringResource(Res.string.recurring_forever)

private val RecurringEditUiState.paymentName: String?
    get() = cards.firstOrNull { it.id == cardId }?.name ?: accounts.firstOrNull { it.id == accountId }?.name

private val RecurringType.label: StringResource
    get() = when (this) {
        RecurringType.EXPENSE -> Res.string.entry_type_expense
        RecurringType.INCOME -> Res.string.entry_type_income
        RecurringType.TRANSFER -> Res.string.entry_type_transfer
    }

private val RecurringType.accountLabel: StringResource
    get() = when (this) {
        RecurringType.EXPENSE -> Res.string.tx_account_expense
        RecurringType.INCOME -> Res.string.tx_account_income
        RecurringType.TRANSFER -> Res.string.tx_account_from
    }

private val RecurringType.color: Color
    @Composable get() = when (this) {
        RecurringType.EXPENSE -> MoneybookTheme.moneyColors.expense
        RecurringType.INCOME -> MoneybookTheme.moneyColors.income
        RecurringType.TRANSFER -> MoneybookTheme.moneyColors.neutral
    }

/** 가장 많이 쓰는 매월을 앞에 둔다. */
private val FREQUENCY_ORDER = listOf(
    RecurrenceFrequency.MONTHLY,
    RecurrenceFrequency.WEEKLY,
    RecurrenceFrequency.YEARLY,
    RecurrenceFrequency.DAILY,
)
private const val SHORTEST_MONTH_DAYS = 28

/** 이보다 낮은 화면에서는 금액 단계 전체를 스크롤한다. */
private val AMOUNT_STEP_MIN_HEIGHT = 560.dp
private val TYPE_BUTTON_HEIGHT = 60.dp
private val INTERVAL_FIELD_WIDTH = 72.dp
private val SUMMARY_AMOUNT_FONT_SIZE = 34.sp
private val SUMMARY_AMOUNT_MIN_FONT_SIZE = 16.sp
