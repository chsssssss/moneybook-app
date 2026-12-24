package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.presentation.UnlockUiEvent
import io.github.chsssssss.moneybook.feature.purchase.presentation.UnlockViewModel
import io.github.chsssssss.moneybook.feature.purchase.presentation.UnlockedNotice
import io.github.chsssssss.moneybook.feature.purchase.presentation.text
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.title_unlock
import moneybook.shared.generated.resources.unlock_data_free
import moneybook.shared.generated.resources.unlock_pending
import moneybook.shared.generated.resources.unlock_restore
import moneybook.shared.generated.resources.unlock_restore_help
import moneybook.shared.generated.resources.unlock_settings_help
import moneybook.shared.generated.resources.unlock_settings_section
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 유료 기능: 결제 안내와 구매 복원. 결제를 연결하지 않은 앱에서는 보이지 않는다. */
@Composable
internal fun UnlockSection(onOpenUnlock: () -> Unit, viewModel: UnlockViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = MoneybookTheme.spacing
    if (state.status == UnlockStatus.NOT_ON_SALE || state.status == UnlockStatus.CHECKING) return
    SettingsSectionHeader(stringResource(Res.string.unlock_settings_section))
    if (!state.status.isLocked) {
        UnlockedNotice(Modifier.padding(horizontal = spacing.lg))
        return
    }
    SettingsCard {
        LinkRow(Res.string.title_unlock, Res.string.unlock_settings_help, onClick = onOpenUnlock)
        LinkRow(Res.string.unlock_restore, Res.string.unlock_restore_help, enabled = !state.isWorking) {
            viewModel.onEvent(UnlockUiEvent.Restore)
        }
        val message = state.message?.text ?: Res.string.unlock_pending.takeIf { state.status == UnlockStatus.PAYMENT_PENDING }
        message?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
            )
        }
        Text(
            stringResource(Res.string.unlock_data_free),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.xs, bottom = spacing.sm),
        )
    }
}

@Composable
private fun LinkRow(title: StringResource, help: StringResource, enabled: Boolean = true, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SettingsItemTitle(stringResource(title))
            Text(
                stringResource(help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
