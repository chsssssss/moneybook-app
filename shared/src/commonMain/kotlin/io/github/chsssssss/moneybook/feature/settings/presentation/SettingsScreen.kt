package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.settings_categories
import moneybook.shared.generated.resources.settings_categories_help
import moneybook.shared.generated.resources.settings_month_start
import moneybook.shared.generated.resources.settings_month_start_help
import moneybook.shared.generated.resources.settings_month_start_value
import moneybook.shared.generated.resources.settings_section_display
import moneybook.shared.generated.resources.settings_section_ledger
import moneybook.shared.generated.resources.settings_theme
import moneybook.shared.generated.resources.settings_theme_dark
import moneybook.shared.generated.resources.settings_theme_light
import moneybook.shared.generated.resources.settings_theme_system
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        onEvent = viewModel::onEvent,
        onManageCategories = onManageCategories,
        modifier = modifier,
    )
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Column(modifier = modifier.fillMaxSize().padding(vertical = spacing.sm)) {
        Text(
            text = stringResource(Res.string.settings_section_display),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm),
        )
        Text(
            text = stringResource(Res.string.settings_theme),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
        )
        Column(Modifier.selectableGroup()) {
            ThemeMode.entries.forEach { mode ->
                val selected = !state.isLoading && state.themeMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected,
                            enabled = !state.isLoading,
                            role = Role.RadioButton,
                            onClick = { onEvent(SettingsUiEvent.ThemeModeSelected(mode)) },
                        )
                        .padding(horizontal = spacing.lg, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(
                        text = stringResource(mode.label),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = spacing.md),
                    )
                }
            }
        }
        MonthStartDaySection(state, onEvent)
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onManageCategories)
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
        ) {
            Text(stringResource(Res.string.settings_categories), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.settings_categories_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthStartDaySection(state: SettingsUiState, onEvent: (SettingsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    var expanded by remember { mutableStateOf(false) }
    Text(
        text = stringResource(Res.string.settings_section_ledger),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.sm),
    )
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.isLoading) { expanded = true }
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.settings_month_start), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.settings_month_start_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(Res.string.settings_month_start_value, state.monthStartDay),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = spacing.md),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (LedgerPeriod.MIN_START_DAY..LedgerPeriod.MAX_START_DAY).forEach { day ->
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.settings_month_start_value, day)) },
                    onClick = {
                        expanded = false
                        onEvent(SettingsUiEvent.MonthStartDaySelected(day))
                    },
                )
            }
        }
    }
}

private val ThemeMode.label: StringResource
    get() = when (this) {
        ThemeMode.SYSTEM -> Res.string.settings_theme_system
        ThemeMode.LIGHT -> Res.string.settings_theme_light
        ThemeMode.DARK -> Res.string.settings_theme_dark
    }
