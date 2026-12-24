package io.github.chsssssss.moneybook.feature.ledger.presentation.multi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.title_unlock
import moneybook.shared.generated.resources.unlock_multi_body
import moneybook.shared.generated.resources.unlock_multi_example
import moneybook.shared.generated.resources.unlock_multi_single
import moneybook.shared.generated.resources.unlock_multi_title
import org.jetbrains.compose.resources.stringResource

/** 여러 건 입력이 잠겨 있을 때 입력 창 대신 보이는 안내. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiEntryLockedSheet(onOpenUnlock: () -> Unit, onAddSingle: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceBright,
    ) { MultiEntryLockedContent(onOpenUnlock, onAddSingle) }
}

@Composable
internal fun MultiEntryLockedContent(onOpenUnlock: () -> Unit, onAddSingle: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = spacing.xl, end = spacing.xl, bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            stringResource(Res.string.unlock_multi_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            stringResource(Res.string.unlock_multi_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Text(
            stringResource(Res.string.unlock_multi_example),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.sm)
                .background(colors.surfaceContainer, MaterialTheme.shapes.medium)
                .padding(spacing.lg),
        )
        PrimaryActionButton(stringResource(Res.string.title_unlock), onOpenUnlock)
        TextButton(onClick = onAddSingle, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(Res.string.unlock_multi_single), color = colors.onSurfaceVariant)
        }
    }
}
