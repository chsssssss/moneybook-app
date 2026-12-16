package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.settings_section_display
import moneybook.shared.generated.resources.settings_theme
import moneybook.shared.generated.resources.settings_theme_dark
import moneybook.shared.generated.resources.settings_theme_light
import moneybook.shared.generated.resources.settings_theme_system
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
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
    }
}

private val ThemeMode.label: StringResource
    get() = when (this) {
        ThemeMode.SYSTEM -> Res.string.settings_theme_system
        ThemeMode.LIGHT -> Res.string.settings_theme_light
        ThemeMode.DARK -> Res.string.settings_theme_dark
    }
