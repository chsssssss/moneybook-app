package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chsssssss.moneybook.core.designsystem.component.CardMark
import io.github.chsssssss.moneybook.core.designsystem.component.ExpandableCard
import io.github.chsssssss.moneybook.core.designsystem.component.ExpandableSummaryRow
import io.github.chsssssss.moneybook.core.designsystem.component.FieldWithResult
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.InitialBadge
import io.github.chsssssss.moneybook.core.designsystem.component.NumberKeypad
import io.github.chsssssss.moneybook.core.designsystem.component.PaymentOptionRow
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.QuickAddRow
import io.github.chsssssss.moneybook.core.designsystem.component.RowChevron
import io.github.chsssssss.moneybook.core.designsystem.component.StepAmountBar
import io.github.chsssssss.moneybook.core.designsystem.component.StepButton
import io.github.chsssssss.moneybook.core.designsystem.component.StepQuestion
import io.github.chsssssss.moneybook.core.designsystem.component.StepScaffold
import io.github.chsssssss.moneybook.core.designsystem.component.SummaryRow
import io.github.chsssssss.moneybook.core.designsystem.component.ValueRow
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.component.withdrawalLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.core.util.shouldAppendCardKind
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryBadge
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.ic_add
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.title_year_end_tax
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_add_card
import moneybook.shared.generated.resources.tx_as_transfer
import moneybook.shared.generated.resources.tx_cash_receipt
import moneybook.shared.generated.resources.tx_cash_receipt_help
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.tx_copy_action
import moneybook.shared.generated.resources.tx_date
import moneybook.shared.generated.resources.tx_description
import moneybook.shared.generated.resources.tx_extras
import moneybook.shared.generated.resources.tx_missing_account
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_next
import moneybook.shared.generated.resources.tx_no_accounts
import moneybook.shared.generated.resources.tx_none
import moneybook.shared.generated.resources.tx_payment_accounts
import moneybook.shared.generated.resources.tx_payment_cards
import moneybook.shared.generated.resources.tx_payment_open_accounts
import moneybook.shared.generated.resources.tx_payment_other_accounts
import moneybook.shared.generated.resources.tx_payment_suggested
import moneybook.shared.generated.resources.tx_payment_with_receipt
import moneybook.shared.generated.resources.tx_question_amount
import moneybook.shared.generated.resources.tx_question_expense_detail
import moneybook.shared.generated.resources.tx_question_income_detail
import moneybook.shared.generated.resources.tx_question_payment
import moneybook.shared.generated.resources.tx_refund_action
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 1단계: 날짜와 금액을 넣고 지출·수입을 고른다. 고르면 바로 다음 단계로 간다. */
@Composable
internal fun AmountStep(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // 가로 화면처럼 낮으면 키패드와 버튼이 잘리지 않게 전체를 스크롤한다.
        if (maxHeight < AMOUNT_STEP_MIN_HEIGHT) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                AmountArea(state, onPickDate, fillsHeight = false)
                AmountStepKeypad(state, onEvent)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                AmountArea(state, onPickDate, fillsHeight = true, Modifier.weight(1f))
                AmountStepKeypad(state, onEvent)
            }
        }
    }
}

@Composable
private fun AmountArea(state: TransactionEditUiState, onPickDate: () -> Unit, fillsHeight: Boolean, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = spacing.xl, vertical = spacing.md)) {
        Row(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .background(colors.surfaceContainer)
                .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.tx_date), onClick = onPickDate)
                .heightIn(min = DATE_CHIP_HEIGHT)
                .padding(start = spacing.lg, end = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                state.date?.let { fullDateLabel(it) }.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(painterResource(Res.drawable.ic_expand_more), contentDescription = null, tint = colors.onSurfaceVariant)
        }
        // 자리가 남으면 가운데에 두고, 모자라면(큰 글씨) 이 칸만 스크롤한다. 전체를 스크롤할 때는 겹쳐 스크롤하지 않는다.
        Box(if (fillsHeight) Modifier.weight(1f).fillMaxWidth() else Modifier, contentAlignment = Alignment.CenterStart) {
            Column(if (fillsHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier) {
                AmountField(
                    state = state,
                    question = if (state.startsFromSummary) amountQuestion(state.type) else Res.string.tx_question_amount,
                    active = true,
                )
                EntryErrors(state)
            }
        }
    }
}

@Composable
private fun AmountStepKeypad(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(top = spacing.sm, bottom = if (state.startsFromSummary) spacing.lg else spacing.sm)) {
            QuickAddRow { onEvent(TransactionEditUiEvent.QuickAdd(it)) }
            NumberKeypad(
                onDigits = { onEvent(TransactionEditUiEvent.Digits(it)) },
                onBackspace = { onEvent(TransactionEditUiEvent.Backspace) },
                onDone = null,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.lg).padding(top = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (state.startsFromSummary) {
                    PrimaryActionButton(stringResource(Res.string.action_ok), onClick = { onEvent(TransactionEditUiEvent.StepConfirmed) })
                } else {
                    TypeButton(EntryType.EXPENSE, onEvent)
                    TypeButton(EntryType.INCOME, onEvent)
                }
            }
            if (!state.startsFromSummary) {
                TextButton(
                    onClick = { onEvent(TransactionEditUiEvent.TypeConfirmed(EntryType.TRANSFER)) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text(stringResource(Res.string.tx_as_transfer)) }
            }
        }
    }
}

/** 지출·수입 버튼. 누르면 유형이 정해지고 다음 단계로 간다. */
@Composable
private fun RowScope.TypeButton(type: EntryType, onEvent: (TransactionEditUiEvent) -> Unit) {
    val isExpense = type == EntryType.EXPENSE
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = { onEvent(TransactionEditUiEvent.TypeConfirmed(type)) },
        modifier = Modifier.weight(1f).height(TYPE_BUTTON_HEIGHT),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isExpense) MoneybookTheme.moneyColors.expense else MoneybookTheme.moneyColors.income,
            contentColor = if (isExpense) colors.onError else colors.onPrimary,
        ),
    ) { Text(stringResource(type.label), style = MaterialTheme.typography.titleMedium) }
}

/** 2단계: 카테고리와 내용. 수입은 입금 계좌까지 고르고 여기서 저장한다. */
@Composable
internal fun DetailStep(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isExpense = state.type == EntryType.EXPENSE
    EntryStepScaffold(state, onEvent, modifier) {
        StepQuestion(stringResource(if (isExpense) Res.string.tx_question_expense_detail else Res.string.tx_question_income_detail))
        CategoryChooser(state, onEvent)
        FieldWithResult(
            text = state.description,
            field = { fieldModifier ->
                OutlinedTextField(
                    value = state.description,
                    onValueChange = { onEvent(TransactionEditUiEvent.DescriptionChanged(it)) },
                    label = { Text(stringResource(Res.string.tx_description)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = fieldModifier.fillMaxWidth(),
                )
            },
            result = {
                if (isExpense) {
                    ExpandableCard(
                        label = stringResource(Res.string.title_year_end_tax),
                        value = taxSummary(state),
                        highlighted = state.taxPurpose != TaxTreatment.GENERAL || state.isTaxUnsure,
                    ) { TaxPurposeOptions(state, onEvent) }
                }
            },
        )
        if (!isExpense) {
            AccountChooser(
                label = stringResource(accountLabel(state.type)),
                state = state,
                selectedId = state.accountId,
                enabled = true,
                error = if (TransactionFormField.ACCOUNT in state.missing) Res.string.tx_missing_account else null,
                onSelect = { onEvent(TransactionEditUiEvent.AccountSelected(it)) },
                onAddAccount = onAddAccount,
            )
        }
        ExpandableCard(
            label = stringResource(Res.string.tx_extras),
            value = extrasSummary(state),
            highlighted = state.hasExtras,
        ) { EntryExtras(state, onEvent) }
    }
}

/** 3단계(지출만): 카드나 계좌를 고르고 저장한다. */
@Composable
internal fun PaymentStep(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    var accountsOpened by rememberSaveable { mutableStateOf(false) }
    EntryStepScaffold(state, onEvent, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            StepQuestion(stringResource(Res.string.tx_question_payment))
            if (state.isPaymentSuggested) Hint(stringResource(Res.string.tx_payment_suggested))
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            SectionLabel(stringResource(Res.string.tx_payment_cards))
            state.cards.forEach { card -> CardRow(card, state, onEvent) }
            TextButton(onClick = onAddCard) {
                Icon(painterResource(Res.drawable.ic_add), contentDescription = null)
                Text(stringResource(Res.string.tx_add_card), modifier = Modifier.padding(start = spacing.xs))
            }
            // 카드 대금은 연결 계좌에서 알아서 빠지므로 계좌는 접어 둔다. 이미 고른 계좌는 가리지 않는다.
            val selectedAccount = state.accounts.firstOrNull { !state.paidByCard && it.id == state.accountId }
            val showsAll = accountsOpened || state.cards.isEmpty()
            val shownAccounts = if (showsAll) state.accounts else listOfNotNull(selectedAccount)
            if (shownAccounts.isNotEmpty()) SectionLabel(stringResource(Res.string.tx_payment_accounts))
            shownAccounts.forEach { account ->
                PaymentOptionRow(
                    name = account.name,
                    supporting = null,
                    selected = !state.paidByCard && account.id == state.accountId,
                    onClick = { onEvent(TransactionEditUiEvent.AccountSelected(account.id)) },
                ) { InitialBadge(account.name, shape = MaterialTheme.shapes.small) }
            }
            if (shownAccounts.size < state.accounts.size) {
                val label = if (selectedAccount == null) Res.string.tx_payment_open_accounts else Res.string.tx_payment_other_accounts
                ValueRow(stringResource(label), value = "", onClick = { accountsOpened = true })
            }
            if (state.accounts.isEmpty()) {
                Hint(stringResource(Res.string.tx_no_accounts))
                OutlinedButton(onClick = onAddAccount) { Text(stringResource(Res.string.asset_add_account)) }
            }
        }
        if (TransactionFormField.ACCOUNT in state.missing) ErrorText(stringResource(Res.string.tx_missing_account))
        // 현금영수증은 받은 것만 연말정산에 들어간다. 월세처럼 결제수단과 무관한 종류에는 묻지 않는다.
        if (!state.paidByCard && state.accountId != null && state.taxPurpose.isCardUsage) {
            SwitchRow(
                label = stringResource(Res.string.tx_cash_receipt),
                help = stringResource(Res.string.tx_cash_receipt_help),
                checked = state.cashReceipt,
                onCheckedChange = { onEvent(TransactionEditUiEvent.CashReceiptChanged(it)) },
            )
        }
    }
}

@Composable
private fun CardRow(card: PaymentCard, state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val kind = stringResource(card.kind.label)
    val linkedAccount = state.accounts.firstOrNull { it.id == card.linkedAccountId }?.name
    PaymentOptionRow(
        name = card.name,
        supporting = when {
            linkedAccount != null -> stringResource(card.kind.withdrawalLabel, linkedAccount)
            shouldAppendCardKind(card.name, kind) -> kind
            else -> null
        },
        selected = state.paidByCard && card.id == state.cardId,
        onClick = { onEvent(TransactionEditUiEvent.CardSelected(card.id)) },
    ) { CardMark(card.kind) }
}

/** 수정·복사의 첫 화면: 적은 내용을 모두 보여 주고, 누른 줄만 고친다. */
@Composable
internal fun SummaryStep(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onPickDate: () -> Unit,
    onCopy: () -> Unit,
    onRefund: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    val open = { step: EntryStep -> { onEvent(TransactionEditUiEvent.StepOpened(step)) } }
    val none = stringResource(Res.string.tx_none)
    Column(modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = spacing.xl, vertical = spacing.md)) {
            Text(
                stringResource(state.type.label),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = typeColor(state.type),
            )
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open(EntryStep.AMOUNT)).padding(vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FitText(
                    MoneyFormatter.format(state.amount),
                    style = AmountTextStyles.large.copy(fontSize = SUMMARY_AMOUNT_FONT_SIZE),
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = SUMMARY_AMOUNT_MIN_FONT_SIZE,
                    modifier = Modifier.weight(1f, fill = false),
                )
                RowChevron()
            }
            if (TransactionFormField.AMOUNT in state.missing) ErrorText(stringResource(Res.string.tx_missing_amount))
            Spacer(Modifier.height(spacing.sm))
            SummaryRow(stringResource(Res.string.tx_date), state.date?.let { fullDateLabel(it) }.orEmpty(), onPickDate)
            val category = state.categories.firstOrNull { it.id == state.categoryId }
            SummaryRow(
                stringResource(Res.string.tx_category),
                category?.name ?: none,
                open(EntryStep.DETAIL),
                valueLeading = category?.let { { CategoryBadge(it.name, it.icon, size = SUMMARY_ICON_SIZE) } },
            )
            SummaryRow(stringResource(Res.string.tx_description), state.description.ifBlank { none }, open(EntryStep.DETAIL))
            if (state.type == EntryType.EXPENSE) {
                val payment = paymentName(state) ?: none
                SummaryRow(
                    stringResource(Res.string.tx_account_expense),
                    if (!state.paidByCard && state.savedTaxTreatment.isCardUsage) stringResource(Res.string.tx_payment_with_receipt, payment) else payment,
                    open(EntryStep.PAYMENT),
                )
            } else {
                SummaryRow(
                    stringResource(accountLabel(state.type)),
                    state.accounts.firstOrNull { it.id == state.accountId }?.name ?: none,
                    open(EntryStep.DETAIL),
                )
            }
            if (state.type == EntryType.EXPENSE) {
                ExpandableSummaryRow(stringResource(Res.string.title_year_end_tax), taxSummary(state)) { TaxPurposeOptions(state, onEvent) }
            }
            ExpandableSummaryRow(stringResource(Res.string.tx_extras), extrasSummary(state)) { EntryExtras(state, onEvent) }
            EntryErrors(state)
            if (state.isEdit) {
                FlowRow(Modifier.padding(top = spacing.lg), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    OutlinedButton(onClick = onCopy) { Text(stringResource(Res.string.tx_copy_action)) }
                    if (state.type == EntryType.EXPENSE) {
                        OutlinedButton(onClick = onRefund) { Text(stringResource(Res.string.tx_refund_action)) }
                    }
                }
            }
        }
        StepButton(
            stepButtonLabel(state),
            onClick = { onEvent(TransactionEditUiEvent.StepConfirmed) },
            enabled = !state.isSaving,
        )
    }
}

/** 2·3단계 공통 틀: 위에 지금까지 적은 금액 줄, 끝에 저장할 때 걸린 문제. */
@Composable
private fun EntryStepScaffold(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 결제수단 단계에서는 날짜 대신 방금 고른 카테고리를 보여 준다.
    val category = state.categories.firstOrNull { it.id == state.categoryId }?.name.takeIf { state.step == EntryStep.PAYMENT }
    StepScaffold(
        buttonLabel = stepButtonLabel(state),
        onConfirm = { onEvent(TransactionEditUiEvent.StepConfirmed) },
        buttonEnabled = !state.isSaving,
        modifier = modifier,
    ) {
        StepAmountBar(
            typeLabel = stringResource(state.type.label),
            typeColor = typeColor(state.type),
            amount = state.amount,
            supporting = category ?: state.date?.let { monthDayLabel(it) }.orEmpty(),
            onClick = { onEvent(TransactionEditUiEvent.StepOpened(EntryStep.AMOUNT)) },
        )
        content()
        EntryErrors(state)
    }
}

/** 다음, 확인(목록으로), 저장 중 하나. */
@Composable
private fun stepButtonLabel(state: TransactionEditUiState): String = stringResource(
    when {
        state.isLastStep -> Res.string.action_save
        state.startsFromSummary -> Res.string.action_ok
        else -> Res.string.tx_next
    },
)

@Composable
private fun typeColor(type: EntryType): Color =
    if (type == EntryType.EXPENSE) MoneybookTheme.moneyColors.expense else MoneybookTheme.moneyColors.income

private fun paymentName(state: TransactionEditUiState): String? =
    if (state.paidByCard) state.cards.firstOrNull { it.id == state.cardId }?.name
    else state.accounts.firstOrNull { it.id == state.accountId }?.name

/** 이보다 낮은 화면에서는 금액 단계 전체를 스크롤한다. */
private val AMOUNT_STEP_MIN_HEIGHT = 520.dp
private val DATE_CHIP_HEIGHT = 40.dp
private val TYPE_BUTTON_HEIGHT = 60.dp
private val SUMMARY_ICON_SIZE = 32.dp
private val SUMMARY_AMOUNT_FONT_SIZE = 34.sp
private val SUMMARY_AMOUNT_MIN_FONT_SIZE = 16.sp
