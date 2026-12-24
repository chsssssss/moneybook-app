package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CatalogUpdateResult
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.settings_catalog
import moneybook.shared.generated.resources.settings_catalog_bundled
import moneybook.shared.generated.resources.settings_catalog_check
import moneybook.shared.generated.resources.settings_catalog_checking
import moneybook.shared.generated.resources.settings_catalog_network_error
import moneybook.shared.generated.resources.settings_catalog_none
import moneybook.shared.generated.resources.settings_catalog_not_configured
import moneybook.shared.generated.resources.settings_catalog_rejected
import moneybook.shared.generated.resources.settings_catalog_remote
import moneybook.shared.generated.resources.settings_catalog_up_to_date
import moneybook.shared.generated.resources.settings_catalog_updated
import moneybook.shared.generated.resources.settings_catalog_version
import moneybook.shared.generated.resources.settings_categories
import moneybook.shared.generated.resources.settings_categories_help
import moneybook.shared.generated.resources.settings_month_start
import moneybook.shared.generated.resources.settings_month_start_help
import moneybook.shared.generated.resources.settings_month_start_value
import moneybook.shared.generated.resources.settings_section_catalog
import moneybook.shared.generated.resources.settings_section_display
import moneybook.shared.generated.resources.settings_section_ledger
import moneybook.shared.generated.resources.settings_theme
import moneybook.shared.generated.resources.settings_theme_dark
import moneybook.shared.generated.resources.settings_theme_light
import moneybook.shared.generated.resources.settings_theme_system
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenUnlock: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(SettingsUiEvent.ScreenStarted) }
    SettingsContent(
        state = state,
        onEvent = viewModel::onEvent,
        onManageCategories = onManageCategories,
        onOpenUnlock = onOpenUnlock,
        modifier = modifier,
    )
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    onManageCategories: () -> Unit,
    onOpenUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(bottom = spacing.xl),
    ) {
        UnlockSection(onOpenUnlock)
        SettingsSectionHeader(stringResource(Res.string.settings_section_display))
        SettingsCard {
            SettingsItemTitle(
                text = stringResource(Res.string.settings_theme),
                modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.sm, bottom = spacing.xs),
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
        SettingsSectionHeader(stringResource(Res.string.settings_section_ledger))
        SettingsCard {
            MonthStartDayRow(state, onEvent)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onManageCategories)
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    SettingsItemTitle(stringResource(Res.string.settings_categories))
                    Text(
                        stringResource(Res.string.settings_categories_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    painter = painterResource(Res.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ReminderSection(state, onEvent)
        DataSection()
        CatalogSection(state, onEvent)
        AboutSection()
    }
}

/** 카드 상품 데이터 버전과 수동 업데이트(명세 7.7). */
@Composable
private fun CatalogSection(state: SettingsUiState, onEvent: (SettingsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    SettingsSectionHeader(stringResource(Res.string.settings_section_catalog))
    SettingsCard {
        Column(Modifier.padding(horizontal = spacing.lg, vertical = spacing.md)) {
            SettingsItemTitle(stringResource(Res.string.settings_catalog))
            val version = state.catalog?.let { catalog ->
                val source = when (catalog.source) {
                    CatalogSource.BUNDLED -> Res.string.settings_catalog_bundled
                    CatalogSource.REMOTE -> Res.string.settings_catalog_remote
                }
                stringResource(Res.string.settings_catalog_version, catalog.catalogVersion, stringResource(source))
            } ?: stringResource(Res.string.settings_catalog_none)
            Text(version, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.catalogUpdateAvailable) {
                TextButton(onClick = { onEvent(SettingsUiEvent.CheckCatalogUpdate) }, enabled = !state.isCheckingCatalog) {
                    Text(stringResource(if (state.isCheckingCatalog) Res.string.settings_catalog_checking else Res.string.settings_catalog_check))
                }
            } else {
                Text(
                    stringResource(Res.string.settings_catalog_not_configured),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.catalogResult?.let { result ->
                Text(stringResource(result.message), style = MaterialTheme.typography.bodySmall)
            }
    }
    }
}

private val CatalogUpdateResult.message: StringResource
    get() = when (this) {
        CatalogUpdateResult.NotConfigured -> Res.string.settings_catalog_not_configured
        CatalogUpdateResult.NotDue, CatalogUpdateResult.UpToDate -> Res.string.settings_catalog_up_to_date
        is CatalogUpdateResult.Updated -> Res.string.settings_catalog_updated
        CatalogUpdateResult.NetworkError -> Res.string.settings_catalog_network_error
        is CatalogUpdateResult.Rejected -> Res.string.settings_catalog_rejected
    }

@Composable
private fun MonthStartDayRow(state: SettingsUiState, onEvent: (SettingsUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.isLoading) { expanded = true }
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SettingsItemTitle(stringResource(Res.string.settings_month_start))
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
