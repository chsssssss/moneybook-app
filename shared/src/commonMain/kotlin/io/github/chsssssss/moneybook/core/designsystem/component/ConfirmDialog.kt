package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.util.keepWordsTogether

/**
 * 확인 대화상자. 아래에 꽉 찬 큰 버튼을 둔다(왼쪽 취소, 오른쪽 확인).
 *
 * @param dismissLabel null이면 확인 버튼 하나만 둔다(안내용).
 * @param destructive true면 확인 버튼을 빨간색으로 칠한다(삭제·종료처럼 되돌리기 어려운 동작).
 */
@Composable
fun ConfirmDialog(
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    dismissLabel: String? = null,
    destructive: Boolean = false,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceBright) {
            Column(Modifier.fillMaxWidth().padding(spacing.xl)) {
                if (title != null) {
                    Text(title.keepWordsTogether(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(spacing.sm))
                }
                Text(body.keepWordsTogether(), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(spacing.xl))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    if (dismissLabel != null) {
                        FilledTonalButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).height(BUTTON_HEIGHT),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.surfaceContainerHigh,
                                contentColor = colors.onSurface,
                            ),
                        ) { Text(dismissLabel, style = MaterialTheme.typography.titleMedium) }
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).height(BUTTON_HEIGHT),
                        shape = MaterialTheme.shapes.medium,
                        colors = if (destructive) {
                            ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                    ) { Text(confirmLabel, style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}

private val BUTTON_HEIGHT = 52.dp
