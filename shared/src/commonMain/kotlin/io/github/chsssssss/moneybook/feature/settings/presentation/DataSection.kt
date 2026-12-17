package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_cancel
import moneybook.shared.generated.resources.settings_backup_export
import moneybook.shared.generated.resources.settings_backup_export_help
import moneybook.shared.generated.resources.settings_backup_import
import moneybook.shared.generated.resources.settings_backup_import_help
import moneybook.shared.generated.resources.settings_csv_export
import moneybook.shared.generated.resources.settings_csv_export_help
import moneybook.shared.generated.resources.settings_data_working
import moneybook.shared.generated.resources.settings_read_failed
import moneybook.shared.generated.resources.settings_restore_confirm
import moneybook.shared.generated.resources.settings_restore_confirm_text
import moneybook.shared.generated.resources.settings_restore_confirm_title
import moneybook.shared.generated.resources.settings_restore_invalid
import moneybook.shared.generated.resources.settings_restore_malformed
import moneybook.shared.generated.resources.settings_restore_version
import moneybook.shared.generated.resources.settings_restored
import moneybook.shared.generated.resources.settings_save_failed
import moneybook.shared.generated.resources.settings_saved
import moneybook.shared.generated.resources.settings_section_data
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 설정 화면의 '데이터' 영역: 백업 파일 만들기, 백업에서 복구, 거래 CSV 내보내기. */
@Composable
fun DataSection(viewModel: DataViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DataSectionContent(state, viewModel::onEvent)
}

@Composable
private fun DataSectionContent(state: DataUiState, onEvent: (DataUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Text(
        text = stringResource(Res.string.settings_section_data),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.sm),
    )
    DataRow(Res.string.settings_backup_export, Res.string.settings_backup_export_help, !state.isWorking) {
        onEvent(DataUiEvent.ExportBackup)
    }
    DataRow(Res.string.settings_backup_import, Res.string.settings_backup_import_help, !state.isWorking) {
        onEvent(DataUiEvent.RequestRestore)
    }
    DataRow(Res.string.settings_csv_export, Res.string.settings_csv_export_help, !state.isWorking) {
        onEvent(DataUiEvent.ExportCsv)
    }
    val status = when {
        state.isWorking -> stringResource(Res.string.settings_data_working)
        else -> state.message?.let { message ->
            when (message) {
                is DataMessage.Restored -> stringResource(Res.string.settings_restored, message.rowCount)
                else -> stringResource(message.text)
            }
        }
    }
    status?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
        )
    }
    if (state.isConfirmingRestore) {
        AlertDialog(
            onDismissRequest = { onEvent(DataUiEvent.DismissRestore) },
            title = { Text(stringResource(Res.string.settings_restore_confirm_title)) },
            text = { Text(stringResource(Res.string.settings_restore_confirm_text)) },
            confirmButton = {
                TextButton(onClick = { onEvent(DataUiEvent.ConfirmRestore) }) {
                    Text(stringResource(Res.string.settings_restore_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(DataUiEvent.DismissRestore) }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun DataRow(title: StringResource, help: StringResource, enabled: Boolean, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val DataMessage.text: StringResource
    get() = when (this) {
        DataMessage.Saved -> Res.string.settings_saved
        DataMessage.SaveFailed -> Res.string.settings_save_failed
        is DataMessage.Restored -> Res.string.settings_restored
        DataMessage.ReadFailed -> Res.string.settings_read_failed
        DataMessage.NotBackup -> Res.string.settings_restore_malformed
        DataMessage.OtherVersion -> Res.string.settings_restore_version
        DataMessage.InvalidContent -> Res.string.settings_restore_invalid
    }
