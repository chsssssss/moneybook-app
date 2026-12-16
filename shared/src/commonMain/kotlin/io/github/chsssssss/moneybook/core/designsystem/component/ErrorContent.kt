package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.error_load_body
import moneybook.shared.generated.resources.error_load_title
import org.jetbrains.compose.resources.stringResource

/** 데이터를 읽지 못했을 때의 오류 상태. 앱을 다시 열면 대부분 해결되므로 다시 시도 버튼은 두지 않는다. */
@Composable
fun ErrorContent(modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier.padding(spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(stringResource(Res.string.error_load_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.error_load_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
