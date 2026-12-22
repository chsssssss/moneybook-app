package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import kotlinx.datetime.LocalTime
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.settings_reminder
import moneybook.shared.generated.resources.settings_reminder_blocked
import moneybook.shared.generated.resources.settings_reminder_help
import moneybook.shared.generated.resources.settings_reminder_time
import moneybook.shared.generated.resources.settings_reminder_time_am
import moneybook.shared.generated.resources.settings_reminder_time_pm
import moneybook.shared.generated.resources.settings_section_reminder
import org.jetbrains.compose.resources.stringResource

/** 저녁 기록 알림 켜기·끄기와 시간. 시간은 켰을 때만 보인다. */
@Composable
internal fun ReminderSection(state: SettingsUiState, onEvent: (SettingsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    SettingsSectionHeader(stringResource(Res.string.settings_section_reminder))
    SettingsCard {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = state.reminder.enabled,
                    enabled = !state.isLoading,
                    role = Role.Switch,
                    onValueChange = { onEvent(SettingsUiEvent.ReminderToggled(it)) },
                )
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = spacing.md)) {
                SettingsItemTitle(stringResource(Res.string.settings_reminder))
                Text(
                    stringResource(Res.string.settings_reminder_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.isReminderBlocked) {
                    Text(
                        stringResource(Res.string.settings_reminder_blocked),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Switch(checked = state.reminder.enabled, onCheckedChange = null, enabled = !state.isLoading)
        }
        if (state.reminder.enabled) ReminderTimeRow(state.reminder.time, onEvent)
    }
}

@Composable
private fun ReminderTimeRow(time: LocalTime, onEvent: (SettingsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsItemTitle(stringResource(Res.string.settings_reminder_time), Modifier.weight(1f))
            Text(
                timeLabel(time),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = spacing.md),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            EntryReminder.TIME_OPTIONS.forEach { option ->
                DropdownMenuItem(
                    text = { Text(timeLabel(option)) },
                    onClick = {
                        expanded = false
                        onEvent(SettingsUiEvent.ReminderTimeSelected(option))
                    },
                )
            }
        }
    }
}

/** 12시간 표기(예: 오후 9:00). */
@Composable
private fun timeLabel(time: LocalTime): String {
    val format = if (time.hour < 12) Res.string.settings_reminder_time_am else Res.string.settings_reminder_time_pm
    val hour = if (time.hour % 12 == 0) 12 else time.hour % 12
    return stringResource(format, hour, time.minute.toString().padStart(2, '0'))
}
