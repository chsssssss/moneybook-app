package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import kotlinx.datetime.LocalDate
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.ledger_scheduled_confirm
import moneybook.shared.generated.resources.ledger_scheduled_confirm_failed
import moneybook.shared.generated.resources.ledger_scheduled_skip
import moneybook.shared.generated.resources.ledger_scheduled_variable_help
import moneybook.shared.generated.resources.recurring_amount
import moneybook.shared.generated.resources.tx_missing_amount
import org.jetbrains.compose.resources.stringResource

/**
 * 예정 거래(정기 회차) 확정·건너뛰기 대화상자. 가계부 달력과 정기관리 탭이 함께 쓴다.
 * 상태와 처리는 호출하는 화면의 ViewModel이 맡는다.
 *
 * @param amountText 확정할 금액 입력값(숫자만).
 * @param hasError 확정이 검증에서 막혔을 때 true(예: 비활성 계좌).
 */
@Composable
fun ScheduledConfirmDialog(
    title: String,
    date: LocalDate,
    amountText: String,
    isVariableAmount: Boolean,
    amountInvalid: Boolean,
    hasError: Boolean,
    isWorking: Boolean,
    onAmountChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.sm)) {
                Text(fullDateLabel(date), style = MaterialTheme.typography.bodyMedium)
                if (isVariableAmount) {
                    Text(
                        stringResource(Res.string.ledger_scheduled_variable_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = onAmountChange,
                    label = { Text(stringResource(Res.string.recurring_amount)) },
                    singleLine = true,
                    isError = amountInvalid,
                    visualTransformation = AmountVisualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (amountInvalid) {
                    Text(
                        stringResource(Res.string.tx_missing_amount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (hasError) {
                    Text(
                        stringResource(Res.string.ledger_scheduled_confirm_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isWorking) {
                Text(stringResource(Res.string.ledger_scheduled_confirm))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onSkip, enabled = !isWorking) {
                    Text(stringResource(Res.string.ledger_scheduled_skip))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
            }
        },
    )
}
