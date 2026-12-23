package io.github.chsssssss.moneybook.feature.ledger.presentation.edit

import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryIcon
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryBadge
import io.github.chsssssss.moneybook.feature.ledger.presentation.component.CategoryEditorDialog
import moneybook.shared.generated.resources.tx_category_add
import moneybook.shared.generated.resources.ic_add
import io.github.chsssssss.moneybook.core.util.shouldAppendCardKind
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.AppDatePickerDialog
import io.github.chsssssss.moneybook.core.designsystem.component.ConfirmDialog
import io.github.chsssssss.moneybook.core.navigation.BackGuard
import io.github.chsssssss.moneybook.core.designsystem.component.FitText
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.NumberKeypad
import io.github.chsssssss.moneybook.core.designsystem.component.fullDateLabel
import io.github.chsssssss.moneybook.core.designsystem.component.monthDayLabel
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.ExclusionType
import io.github.chsssssss.moneybook.core.model.PerformanceOverride
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.TransactionValidationError
import io.github.chsssssss.moneybook.core.navigation.TopBarActions
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.label
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_delete
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.action_delete
import moneybook.shared.generated.resources.action_ok
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.asset_add_account
import moneybook.shared.generated.resources.entry_type_expense
import moneybook.shared.generated.resources.entry_type_income
import moneybook.shared.generated.resources.entry_type_refund
import moneybook.shared.generated.resources.entry_type_transfer
import moneybook.shared.generated.resources.ledger_balance_adjustment
import moneybook.shared.generated.resources.tx_account
import moneybook.shared.generated.resources.tx_add_card
import moneybook.shared.generated.resources.tx_account_expense
import moneybook.shared.generated.resources.tx_account_from
import moneybook.shared.generated.resources.tx_account_income
import moneybook.shared.generated.resources.tx_account_to
import moneybook.shared.generated.resources.tx_amount_question_adjustment
import moneybook.shared.generated.resources.tx_amount_question_card_payment
import moneybook.shared.generated.resources.tx_amount_question_expense
import moneybook.shared.generated.resources.tx_amount_question_income
import moneybook.shared.generated.resources.tx_amount_question_refund
import moneybook.shared.generated.resources.tx_amount_question_transfer
import moneybook.shared.generated.resources.tx_card_chip
import moneybook.shared.generated.resources.tx_discard_body
import moneybook.shared.generated.resources.tx_discard_confirm
import moneybook.shared.generated.resources.tx_discard_edit_title
import moneybook.shared.generated.resources.tx_discard_keep
import moneybook.shared.generated.resources.tx_discard_new_title
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.tx_date
import moneybook.shared.generated.resources.tx_copy_action
import moneybook.shared.generated.resources.tx_delete_blocked_body
import moneybook.shared.generated.resources.tx_delete_blocked_title
import moneybook.shared.generated.resources.tx_delete_confirm_body
import moneybook.shared.generated.resources.tx_delete_confirm_title
import moneybook.shared.generated.resources.tx_description
import moneybook.shared.generated.resources.tx_error_account
import moneybook.shared.generated.resources.tx_error_amount
import moneybook.shared.generated.resources.tx_error_below_refunds
import moneybook.shared.generated.resources.tx_error_blocked_by_refunds
import moneybook.shared.generated.resources.tx_error_card
import moneybook.shared.generated.resources.tx_error_category
import moneybook.shared.generated.resources.tx_error_refund_before_original
import moneybook.shared.generated.resources.tx_error_refund_exceeds
import moneybook.shared.generated.resources.tx_error_refund_mismatch
import moneybook.shared.generated.resources.tx_error_refund_not_expense
import moneybook.shared.generated.resources.tx_error_refund_original
import moneybook.shared.generated.resources.tx_error_same_accounts
import moneybook.shared.generated.resources.tx_exclude_from_stats
import moneybook.shared.generated.resources.tx_exclude_from_stats_help
import moneybook.shared.generated.resources.tx_memo
import moneybook.shared.generated.resources.tx_missing_account
import moneybook.shared.generated.resources.tx_missing_amount
import moneybook.shared.generated.resources.tx_missing_category
import moneybook.shared.generated.resources.tx_missing_to_account
import moneybook.shared.generated.resources.tx_no_accounts
import moneybook.shared.generated.resources.tx_not_found
import moneybook.shared.generated.resources.tx_payment_cards
import moneybook.shared.generated.resources.tx_performance
import moneybook.shared.generated.resources.tx_performance_auto
import moneybook.shared.generated.resources.tx_performance_exclude
import moneybook.shared.generated.resources.tx_performance_exclusions
import moneybook.shared.generated.resources.tx_performance_exclusions_hint
import moneybook.shared.generated.resources.tx_performance_include
import moneybook.shared.generated.resources.ledger_card_payment
import moneybook.shared.generated.resources.tx_card_payment_card
import moneybook.shared.generated.resources.tx_card_payment_fill_unpaid
import moneybook.shared.generated.resources.tx_card_payment_help
import moneybook.shared.generated.resources.tx_card_payment_suggested
import moneybook.shared.generated.resources.tx_quick_add_description
import moneybook.shared.generated.resources.tx_quick_add_man
import moneybook.shared.generated.resources.tx_recent
import moneybook.shared.generated.resources.tx_refund_action
import moneybook.shared.generated.resources.tx_refund_original
import moneybook.shared.generated.resources.tx_refundable
import moneybook.shared.generated.resources.title_year_end_tax
import moneybook.shared.generated.resources.yet_auto_card
import moneybook.shared.generated.resources.yet_auto_cash
import moneybook.shared.generated.resources.yet_auto_rule
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 거래 입력·수정·복사·환불 등록 화면.
 *
 * 지출 기본 흐름: 키패드로 금액 → 카테고리 → 저장(계좌는 최근 사용 계좌가 미리 선택됨).
 */
@Composable
fun TransactionEditScreen(
    args: TransactionEditArgs,
    onDone: () -> Unit,
    onCopy: (transactionId: String) -> Unit,
    onRefund: (transactionId: String) -> Unit,
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
    /** 탑바에 삭제 버튼을 올릴 때 쓰는 화면 키(내비게이션 키). null이면 탑바 버튼 없음. */
    topBarKey: Any? = null,
    viewModel: TransactionEditViewModel = koinViewModel { parametersOf(args) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    TransactionEditContent(
        state = state,
        onEvent = viewModel::onEvent,
        onCopy = { args.transactionId?.let(onCopy) },
        onRefund = { args.transactionId?.let(onRefund) },
        onAddAccount = onAddAccount,
        onAddCard = onAddCard,
        onDiscard = onDone,
        topBarKey = topBarKey,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionEditContent(
    state: TransactionEditUiState,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onCopy: () -> Unit,
    onRefund: () -> Unit,
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    onDiscard: () -> Unit,
    topBarKey: Any?,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    if (state.notFound) {
        Text(stringResource(Res.string.tx_not_found), modifier = modifier.padding(spacing.lg))
        return
    }
    if (state.isLoading) return

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // 입력한 내용이 있으면 뒤로 가기 전에 버릴지 묻는다.
    if (topBarKey != null) {
        BackGuard(owner = topBarKey, enabled = state.hasUnsavedChanges) { confirmDiscard = true }
    }

    // 삭제는 탑바 오른쪽 휴지통 아이콘으로(저장 버튼과 멀리 두어 잘못 누르지 않게).
    if (state.isEdit && topBarKey != null) {
        TopBarActions(owner = topBarKey) {
            IconButton(onClick = { confirmDelete = true }) {
                Icon(painterResource(Res.drawable.ic_delete), contentDescription = stringResource(Res.string.action_delete))
            }
        }
    }

    Column(modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            TypeTabs(state, onEvent)
            AmountField(state, onEvent)

            state.refundOriginal?.let { original ->
                Text(
                    stringResource(
                        Res.string.tx_refund_original,
                        fullDateLabel(original.date),
                        MoneyFormatter.format(original.amount),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            state.refundableAmount?.let {
                Text(
                    stringResource(Res.string.tx_refundable, MoneyFormatter.format(it)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.type == EntryType.CARD_PAYMENT) CardPaymentSection(state, onEvent)

            LabeledRow(stringResource(Res.string.tx_date)) {
                TextButton(onClick = { showDatePicker = true }, enabled = !state.isReadOnly) {
                    Text(state.date?.let { fullDateLabel(it) }.orEmpty())
                }
            }

            if (state.type != EntryType.REFUND) {
                AccountChooser(
                    label = stringResource(accountLabel(state.type)),
                    state = state,
                    selectedId = state.accountId.takeUnless { state.paidByCard },
                    enabled = !state.isReadOnly,
                    error = (TransactionFormField.ACCOUNT in state.missing).thenRes(Res.string.tx_missing_account),
                    onSelect = { onEvent(TransactionEditUiEvent.AccountSelected(it)) },
                    onAddAccount = onAddAccount,
                )
                if (state.type == EntryType.EXPENSE) {
                    CardChooser(state, enabled = !state.isReadOnly, onEvent = onEvent, onAddCard = onAddCard)
                }
                if (state.paidByCard) PerformanceSection(state, onEvent)
            }
            if (state.type == EntryType.TRANSFER) {
                AccountChooser(
                    label = stringResource(Res.string.tx_account_to),
                    state = state,
                    selectedId = state.toAccountId,
                    enabled = true,
                    error = (TransactionFormField.TO_ACCOUNT in state.missing).thenRes(Res.string.tx_missing_to_account),
                    onSelect = { onEvent(TransactionEditUiEvent.ToAccountSelected(it)) },
                    onAddAccount = onAddAccount,
                )
            }
            if (state.type == EntryType.EXPENSE || state.type == EntryType.INCOME) {
                CategoryChooser(state, onEvent)
            }
            if (state.type == EntryType.EXPENSE) TaxSection(state, onEvent)

            OutlinedTextField(
                value = state.description,
                onValueChange = { onEvent(TransactionEditUiEvent.DescriptionChanged(it)) },
                label = { Text(stringResource(Res.string.tx_description)) },
                singleLine = true,
                readOnly = state.isReadOnly,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().hideKeypadOnFocus(onEvent),
            )
            OutlinedTextField(
                value = state.memo,
                onValueChange = { onEvent(TransactionEditUiEvent.MemoChanged(it)) },
                label = { Text(stringResource(Res.string.tx_memo)) },
                readOnly = state.isReadOnly,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().hideKeypadOnFocus(onEvent),
            )
            if (state.canExcludeFromStats) {
                ExcludeFromStatsRow(state.excludedFromStats) { onEvent(TransactionEditUiEvent.ExcludedFromStatsChanged(it)) }
            }

            state.errors.map { it.message() }.distinct().forEach { ErrorText(it) }

            if (!state.isReadOnly) {
                Button(
                    onClick = { onEvent(TransactionEditUiEvent.Save) },
                    enabled = !state.isSaving,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().height(PRIMARY_BUTTON_HEIGHT),
                ) { Text(stringResource(Res.string.action_save), style = MaterialTheme.typography.titleMedium) }
            }

            if (state.isEdit) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    if (!state.isReadOnly) {
                        OutlinedButton(onClick = onCopy) { Text(stringResource(Res.string.tx_copy_action)) }
                    }
                    if (state.type == EntryType.EXPENSE) {
                        OutlinedButton(onClick = onRefund) { Text(stringResource(Res.string.tx_refund_action)) }
                    }
                }
            }
        }

        if (state.keypadVisible && !state.isReadOnly) {
            // 키패드 영역은 배경을 깔고 위에 선을 그어 폼과 구분한다.
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    QuickAddRow(onEvent)
                    NumberKeypad(
                        onDigits = { onEvent(TransactionEditUiEvent.Digits(it)) },
                        onBackspace = { onEvent(TransactionEditUiEvent.Backspace) },
                        onDone = { onEvent(TransactionEditUiEvent.KeypadDone) },
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                showDatePicker = false
                onEvent(TransactionEditUiEvent.DateSelected(it))
            },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(Res.string.tx_delete_confirm_title),
            body = stringResource(Res.string.tx_delete_confirm_body),
            confirmLabel = stringResource(Res.string.action_delete),
            dismissLabel = stringResource(Res.string.action_cancel),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onEvent(TransactionEditUiEvent.Delete)
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(if (state.isEdit) Res.string.tx_discard_edit_title else Res.string.tx_discard_new_title),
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
    state.deleteBlockedByRefunds?.let { refunded ->
        ConfirmDialog(
            title = stringResource(Res.string.tx_delete_blocked_title),
            body = stringResource(Res.string.tx_delete_blocked_body, MoneyFormatter.format(refunded)),
            confirmLabel = stringResource(Res.string.action_ok),
            onConfirm = { onEvent(TransactionEditUiEvent.DeleteBlockedDismissed) },
            onDismiss = { onEvent(TransactionEditUiEvent.DeleteBlockedDismissed) },
        )
    }
}

/** 지출·수입·이체 탭. 연회색 바탕 위에 고른 탭만 흰 칸으로 띄운다. */
@Composable
private fun TypeTabs(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    // 새 내역은 지출·수입만 고른다. 이체는 계좌 상세의 '이체' 버튼으로 만들고, 이미 있는 이체는 그 유형 하나만 보인다.
    val types = if (state.type in ENTRY_TAB_TYPES) ENTRY_TAB_TYPES else listOf(state.type)
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        types.forEach { type ->
            val selected = state.type == type
            val enabled = state.canChangeType || selected
            Box(
                Modifier
                    .weight(1f)
                    .height(TAB_HEIGHT)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (selected) MaterialTheme.colorScheme.surfaceBright else Color.Transparent)
                    .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                        onEvent(TransactionEditUiEvent.TypeSelected(type))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(type.label),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
                    color = when {
                        !selected -> MaterialTheme.colorScheme.onSurfaceVariant
                        type == EntryType.EXPENSE -> MoneybookTheme.moneyColors.expense
                        type == EntryType.INCOME -> MoneybookTheme.moneyColors.income
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

/**
 * 금액 칸. 키패드가 열려 있으면 입력 중임을 보여 준다:
 * 포인트 색 숫자 + 깜빡이는 커서 + 포인트 색 밑줄. 0원이면 흐린 "0"을 자리 표시로 둔다.
 * 위 라벨은 유형별 질문("얼마를 썼나요?")이다.
 */
@Composable
private fun AmountField(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val missing = TransactionFormField.AMOUNT in state.missing
    val colors = MaterialTheme.colorScheme
    val active = state.keypadVisible && !state.isReadOnly
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !state.isReadOnly) { onEvent(TransactionEditUiEvent.AmountClicked) }
            .padding(vertical = spacing.sm),
    ) {
        Text(
            stringResource(amountQuestion(state.type)),
            style = MaterialTheme.typography.titleSmall,
            color = if (active) colors.primary else colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(spacing.xs))
        // 잔액 보정은 방향을 부호로 보여 준다(금액 자체는 양수로 저장).
        val shown = if (state.adjustmentDirection == AdjustmentDirection.DECREASE) -state.amount else state.amount
        val amountColor = when {
            missing -> colors.error
            active -> colors.primary
            else -> colors.onSurface
        }
        val amountStyle = AmountTextStyles.large.copy(fontSize = AMOUNT_FONT_SIZE)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 큰 금액은 글자를 줄여 한 줄에 다 보이게 한다(잘림·말줄임 없음). 커서 자리는 남긴다.
            FitText(
                MoneyFormatter.format(
                    shown,
                    if (state.adjustmentDirection != null) MoneyFormatter.SignStyle.ALWAYS else MoneyFormatter.SignStyle.NEGATIVE_ONLY,
                ),
                style = amountStyle,
                // 아직 입력 전(0원)이면 흐리게: 자리 표시처럼 보이게 한다.
                color = if (state.amount == 0L && !missing) colors.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA) else amountColor,
                minFontSize = AMOUNT_MIN_FONT_SIZE,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (active) BlinkingCursor(color = colors.primary, height = AMOUNT_CURSOR_HEIGHT)
        }
        Spacer(Modifier.height(spacing.xs))
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (active || missing) 2.dp else 1.dp)
                .background(
                    when {
                        missing -> colors.error
                        active -> colors.primary
                        else -> colors.outlineVariant
                    },
                ),
        )
        // 큰 금액은 만·억 단위로 한 번 더 읽어 준다(예: 1만 2,000원).
        if (state.amount >= KOREAN_READING_MIN) {
            Text(
                MoneyFormatter.formatKorean(state.amount),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.xs),
            )
        }
        if (missing) ErrorText(stringResource(Res.string.tx_missing_amount))
    }
}

/** 입력 중인 칸 끝의 깜빡이는 세로 막대(0.5초 보임, 0.5초 숨김). */
@Composable
private fun BlinkingCursor(color: Color, height: Dp) {
    val transition = rememberInfiniteTransition()
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = CURSOR_BLINK_MILLIS
                1f at 0
                1f at CURSOR_BLINK_MILLIS / 2 - 1
                0f at CURSOR_BLINK_MILLIS / 2
                0f at CURSOR_BLINK_MILLIS
            },
        ),
    )
    Box(
        Modifier
            .padding(start = MoneybookTheme.spacing.xxs)
            .width(2.dp)
            .height(height)
            .alpha(alpha)
            .background(color),
    )
}

private fun amountQuestion(type: EntryType): StringResource = when (type) {
    EntryType.EXPENSE -> Res.string.tx_amount_question_expense
    EntryType.INCOME -> Res.string.tx_amount_question_income
    EntryType.TRANSFER -> Res.string.tx_amount_question_transfer
    EntryType.REFUND -> Res.string.tx_amount_question_refund
    EntryType.CARD_PAYMENT -> Res.string.tx_amount_question_card_payment
    EntryType.ADJUSTMENT -> Res.string.tx_amount_question_adjustment
}

/** 키패드 위 빠른 입력 버튼: 지금 금액에 만 원 단위를 더한다. */
@Composable
private fun QuickAddRow(onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        QUICK_ADD_MAN.forEach { man ->
            val description = stringResource(Res.string.tx_quick_add_description, man)
            FilledTonalButton(
                onClick = { onEvent(TransactionEditUiEvent.QuickAdd(man * MAN)) },
                modifier = Modifier.weight(1f).semantics { contentDescription = description },
                contentPadding = PaddingValues(horizontal = spacing.xxs),
            ) { Text(stringResource(Res.string.tx_quick_add_man, man), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

private val QUICK_ADD_MAN = listOf(1, 5, 10, 100)
private const val MAN = 10_000L
private const val KOREAN_READING_MIN = 10_000L

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountChooser(
    label: String,
    state: TransactionEditUiState,
    selectedId: String?,
    enabled: Boolean,
    error: StringResource?,
    onSelect: (String) -> Unit,
    onAddAccount: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        SectionLabel(label)
        if (state.accounts.isEmpty()) {
            // 첫 사용: 계좌가 없으면 저장할 수 없으니 여기서 바로 추가하게 한다(추가 후 돌아오면 자동 선택).
            Hint(stringResource(Res.string.tx_no_accounts))
            OutlinedButton(onClick = onAddAccount, enabled = enabled) { Text(stringResource(Res.string.asset_add_account)) }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
                state.accounts.forEach { account ->
                    FilterChip(
                        selected = account.id == selectedId,
                        onClick = { onSelect(account.id) },
                        enabled = enabled,
                        label = { Text(account.name) },
                    )
                }
            }
        }
        error?.let { ErrorText(stringResource(it)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardChooser(
    state: TransactionEditUiState,
    enabled: Boolean,
    onEvent: (TransactionEditUiEvent) -> Unit,
    onAddCard: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xs)) {
        Hint(stringResource(Res.string.tx_payment_cards))
        if (state.cards.isEmpty()) {
            // 카드가 없으면 여기서 바로 등록하게 한다(등록 후 돌아오면 목록에 보인다).
            OutlinedButton(onClick = onAddCard, enabled = enabled) { Text(stringResource(Res.string.tx_add_card)) }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
                state.cards.forEach { card ->
                    FilterChip(
                        selected = card.id == state.cardId,
                        onClick = { onEvent(TransactionEditUiEvent.CardSelected(card.id)) },
                        label = {
                            val kind = stringResource(card.kind.label)
                            Text(if (shouldAppendCardKind(card.name, kind)) stringResource(Res.string.tx_card_chip, card.name, kind) else card.name)
                        },
                    )
                }
            }
        }
    }
}

/** 카드 대금 상환: 갚는 카드(고정), 제안 금액의 근거, '미상환 전액' 버튼. */
@Composable
private fun CardPaymentSection(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val suggestion = state.cardPaymentSuggestion
    Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
        suggestion?.billedPeriod?.let { period ->
            Hint(
                stringResource(
                    Res.string.tx_card_payment_suggested,
                    monthDayLabel(period.start),
                    monthDayLabel(period.endInclusive),
                    MoneyFormatter.format(suggestion.amount ?: 0L),
                ),
            )
        }
        if (suggestion != null && suggestion.unpaidAmount > 0) {
            OutlinedButton(onClick = { onEvent(TransactionEditUiEvent.FillUnpaidAmount) }) {
                Text(stringResource(Res.string.tx_card_payment_fill_unpaid, MoneyFormatter.format(suggestion.unpaidAmount)))
            }
        }
        LabeledRow(stringResource(Res.string.tx_card_payment_card)) {
            Text(
                state.cards.firstOrNull { it.id == state.cardId }?.name.orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Hint(stringResource(Res.string.tx_card_payment_help))
    }
}

/** 카드 지출의 실적 인정 설정(명세 9.4). 제외 항목은 카드 정책이 그 항목을 제외할 때만 효과가 있다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceSection(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        SectionLabel(stringResource(Res.string.tx_performance))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            PerformanceOverride.entries.forEach { override ->
                FilterChip(
                    selected = override == state.performanceOverride,
                    onClick = { onEvent(TransactionEditUiEvent.OverrideSelected(override)) },
                    label = { Text(stringResource(override.label)) },
                )
            }
        }
        if (state.performanceOverride == PerformanceOverride.AUTO) {
            Hint(stringResource(Res.string.tx_performance_exclusions))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                ExclusionType.entries.forEach { type ->
                    FilterChip(
                        selected = type in state.exclusions,
                        onClick = { onEvent(TransactionEditUiEvent.ExclusionToggled(type)) },
                        label = { Text(stringResource(type.label)) },
                    )
                }
            }
            Hint(stringResource(Res.string.tx_performance_exclusions_hint))
        }
    }
}

private val PerformanceOverride.label: StringResource
    get() = when (this) {
        PerformanceOverride.AUTO -> Res.string.tx_performance_auto
        PerformanceOverride.INCLUDE -> Res.string.tx_performance_include
        PerformanceOverride.EXCLUDE -> Res.string.tx_performance_exclude
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChooser(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val recent = state.recentCategoryIds.mapNotNull { id -> state.categories.firstOrNull { it.id == id } }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SectionLabel(stringResource(Res.string.tx_category))
        if (recent.isNotEmpty()) {
            Hint(stringResource(Res.string.tx_recent))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                recent.forEach { category ->
                    FilterChip(
                        selected = category.id == state.categoryId,
                        onClick = { onEvent(TransactionEditUiEvent.CategorySelected(category.id)) },
                        label = { Text(category.name) },
                    )
                }
            }
        }
        // FlowRow의 fillMaxWidth(비율)는 줄에 남은 폭 기준이라 열 수가 줄어든다. 줄마다 Row + weight로 같은 폭을 준다.
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            // 마지막 칸(null)은 '+ 추가'.
            val tiles: List<Category?> = state.categories + if (state.canAddCategory) listOf(null) else emptyList()
            tiles.chunked(CATEGORY_COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { category ->
                        if (category != null) {
                            CategoryTile(
                                name = category.name,
                                icon = category.icon,
                                selected = category.id == state.categoryId,
                                onClick = { onEvent(TransactionEditUiEvent.CategorySelected(category.id)) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            AddCategoryTile(
                                onClick = { onEvent(TransactionEditUiEvent.AddCategoryClicked) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(CATEGORY_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (TransactionFormField.CATEGORY in state.missing) ErrorText(stringResource(Res.string.tx_missing_category))
    }
    state.newCategory?.let { editor ->
        CategoryEditorDialog(
            isNew = true,
            name = editor.name,
            icon = editor.icon,
            error = editor.error,
            isSaving = editor.isSaving,
            onNameChange = { onEvent(TransactionEditUiEvent.NewCategoryNameChanged(it)) },
            onIconChange = { onEvent(TransactionEditUiEvent.NewCategoryIconChanged(it)) },
            onSave = { onEvent(TransactionEditUiEvent.NewCategorySave) },
            onDismiss = { onEvent(TransactionEditUiEvent.NewCategoryDismissed) },
        )
    }
}

/** 카테고리 목록 끝의 '+ 추가' 칸. 누르면 이름·아이콘 입력 창을 연다. */
@Composable
private fun AddCategoryTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val shape = MaterialTheme.shapes.medium
    val label = stringResource(Res.string.tx_category_add)
    Column(
        modifier
            .clip(shape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            Modifier
                .size(CATEGORY_ICON_SIZE)
                .border(SELECTED_BORDER / 2, MaterialTheme.colorScheme.outlineVariant, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(Res.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** 카테고리 한 칸: 아이콘(없으면 첫 글자)을 담은 둥근 네모 + 이름. 고르면 연한 포인트 색과 테두리. */
@Composable
private fun CategoryTile(name: String, icon: CategoryIcon?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        CategoryBadge(
            name = name,
            icon = icon,
            size = CATEGORY_ICON_SIZE,
            shape = shape,
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (selected) Modifier.border(SELECTED_BORDER, MaterialTheme.colorScheme.primary, shape) else Modifier,
        )
        Text(
            name,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


/** 연말정산 종류. '자동'이 기본이고, 자동일 때 어떻게 계산하는지 아래에 알려 준다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaxSection(state: TransactionEditUiState, onEvent: (TransactionEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        SectionLabel(stringResource(Res.string.title_year_end_tax))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            TaxTreatment.entries.forEach { treatment ->
                FilterChip(
                    selected = treatment == state.taxTreatment,
                    onClick = { onEvent(TransactionEditUiEvent.TaxTreatmentSelected(treatment)) },
                    label = { Text(stringResource(treatment.label(state.paidByCard))) },
                )
            }
        }
        if (state.taxTreatment == TaxTreatment.AUTO) {
            when (val auto = state.autoTaxTreatment) {
                null -> Hint(stringResource(Res.string.yet_auto_cash))
                TaxTreatment.GENERAL -> Hint(stringResource(Res.string.yet_auto_card))
                else -> Hint(stringResource(Res.string.yet_auto_rule, stringResource(auto.label(state.paidByCard))))
            }
        }
    }
}

/** '수입·지출에서 제외' 스위치. 잔액에는 그대로 반영되고 합계·통계에서만 빠진다는 설명을 함께 보여 준다. */
@Composable
private fun ExcludeFromStatsRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.tx_exclude_from_stats),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                stringResource(Res.string.tx_exclude_from_stats_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LabeledRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(label, Modifier.weight(1f))
        content()
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    FormSectionLabel(text, modifier)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun Modifier.hideKeypadOnFocus(onEvent: (TransactionEditUiEvent) -> Unit): Modifier =
    onFocusChanged { if (it.isFocused) onEvent(TransactionEditUiEvent.KeypadDone) }

private fun Boolean.thenRes(res: StringResource): StringResource? = if (this) res else null

private fun accountLabel(type: EntryType): StringResource = when (type) {
    EntryType.EXPENSE -> Res.string.tx_account_expense
    EntryType.INCOME -> Res.string.tx_account_income
    EntryType.TRANSFER -> Res.string.tx_account_from
    EntryType.REFUND -> Res.string.tx_account_expense
    EntryType.CARD_PAYMENT -> Res.string.tx_account_from
    EntryType.ADJUSTMENT -> Res.string.tx_account
}

val EntryType.label: StringResource
    get() = when (this) {
        EntryType.EXPENSE -> Res.string.entry_type_expense
        EntryType.INCOME -> Res.string.entry_type_income
        EntryType.TRANSFER -> Res.string.entry_type_transfer
        EntryType.REFUND -> Res.string.entry_type_refund
        EntryType.CARD_PAYMENT -> Res.string.ledger_card_payment
        EntryType.ADJUSTMENT -> Res.string.ledger_balance_adjustment
    }

@Composable
private fun TransactionValidationError.message(): String = when (this) {
    TransactionValidationError.AmountNotPositive -> stringResource(Res.string.tx_error_amount)
    is TransactionValidationError.AccountNotFound,
    is TransactionValidationError.AccountInactive,
    -> stringResource(Res.string.tx_error_account)
    TransactionValidationError.SameTransferAccounts -> stringResource(Res.string.tx_error_same_accounts)
    is TransactionValidationError.CategoryNotFound,
    is TransactionValidationError.CategoryInactive,
    is TransactionValidationError.CategoryTypeMismatch,
    -> stringResource(Res.string.tx_error_category)
    is TransactionValidationError.CardNotFound,
    is TransactionValidationError.CardInactive,
    is TransactionValidationError.CardKindMismatch,
    -> stringResource(Res.string.tx_error_card)
    TransactionValidationError.RefundOriginalNotFound -> stringResource(Res.string.tx_error_refund_original)
    TransactionValidationError.RefundTargetNotExpense -> stringResource(Res.string.tx_error_refund_not_expense)
    TransactionValidationError.RefundBeforeOriginal -> stringResource(Res.string.tx_error_refund_before_original)
    TransactionValidationError.RefundMismatchWithOriginal -> stringResource(Res.string.tx_error_refund_mismatch)
    is TransactionValidationError.RefundExceedsOriginal ->
        stringResource(Res.string.tx_error_refund_exceeds, MoneyFormatter.format(refundableAmount))
    is TransactionValidationError.AmountBelowRefunds ->
        stringResource(Res.string.tx_error_below_refunds, MoneyFormatter.format(refundedAmount))
    TransactionValidationError.ChangeBlockedByRefunds -> stringResource(Res.string.tx_error_blocked_by_refunds)
}

private val TAB_HEIGHT = 40.dp
private val AMOUNT_FONT_SIZE = 36.sp
private val AMOUNT_CURSOR_HEIGHT = 36.dp
private val AMOUNT_MIN_FONT_SIZE = 16.sp
private const val PLACEHOLDER_ALPHA = 0.5f
private const val CURSOR_BLINK_MILLIS = 1_000
private val CATEGORY_ICON_SIZE = 48.dp
private val SELECTED_BORDER = 2.dp
private val PRIMARY_BUTTON_HEIGHT = 56.dp
private const val CATEGORY_COLUMNS = 4

private val ENTRY_TAB_TYPES = listOf(EntryType.EXPENSE, EntryType.INCOME)
