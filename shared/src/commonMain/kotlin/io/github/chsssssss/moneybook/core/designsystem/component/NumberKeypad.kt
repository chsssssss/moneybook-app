package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_delete_digit
import moneybook.shared.generated.resources.action_done
import moneybook.shared.generated.resources.ic_backspace
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * 금액 입력용 자체 숫자 키패드(PLAN 3.3, R3: 플랫폼 IME에 의존하지 않는다).
 * 숫자 키는 "0"~"9"와 "00"을 [onDigits]로 넘긴다. 입력값 처리는 호출하는 쪽(`AmountInput`)이 한다.
 */
@Composable
fun NumberKeypad(
    onDigits: (String) -> Unit,
    onBackspace: () -> Unit,
    /** null이면 완료 버튼을 두지 않는다(키패드 아래에 다른 버튼이 있는 화면). */
    onDone: (() -> Unit)?,
    doneLabel: String = stringResource(Res.string.action_done),
    doneEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                KeypadRow { row.forEach { DigitKey(it, onDigits) } }
            }
            KeypadRow {
                DigitKey("00", onDigits)
                DigitKey("0", onDigits)
                KeyButton(onClick = onBackspace) {
                    Icon(painterResource(Res.drawable.ic_backspace), stringResource(Res.string.action_delete_digit))
                }
            }
            if (onDone != null) {
                // 완료는 포인트 색 큰 버튼으로: 숫자 키와 구분되고 바로 눈에 띄게.
                Button(
                    onClick = onDone,
                    enabled = doneEnabled,
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.xs).height(DONE_BUTTON_HEIGHT),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(doneLabel, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun KeypadRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.xxs),
        content = content,
    )
}

@Composable
private fun RowScope.DigitKey(digits: String, onDigits: (String) -> Unit) {
    KeyButton(onClick = { onDigits(digits) }) {
        // 키 높이는 고정이라 시스템 글자를 크게 하면 숫자가 잘린다. 키 안에 다 보이는 크기까지만 키운다.
        FitText(
            text = digits,
            style = MaterialTheme.typography.headlineSmall.copy(lineHeight = TextUnit.Unspecified),
            color = LocalContentColor.current,
        )
    }
}

@Composable
private fun RowScope.KeyButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.weight(1f).height(MoneybookTheme.spacing.xxl + MoneybookTheme.spacing.lg),
        contentPadding = PaddingValues(horizontal = MoneybookTheme.spacing.xs),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

private val DONE_BUTTON_HEIGHT = 52.dp
