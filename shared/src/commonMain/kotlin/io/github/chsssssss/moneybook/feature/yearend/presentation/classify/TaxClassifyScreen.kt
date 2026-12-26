package io.github.chsssssss.moneybook.feature.yearend.presentation.classify

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ErrorContent
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.yearend.presentation.component.purposeLabel
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.tx_category
import moneybook.shared.generated.resources.yet_classify_accounts
import moneybook.shared.generated.resources.yet_classify_accounts_help
import moneybook.shared.generated.resources.yet_classify_help
import moneybook.shared.generated.resources.yet_classify_no_accounts
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 카테고리 → 연말정산 종류 연결, 청약통장 선택. */
@Composable
fun TaxClassifyScreen(modifier: Modifier = Modifier, viewModel: TaxClassifyViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (state.isError || state.isLoading) {
        Box(modifier.fillMaxSize()) {
            if (state.isError) ErrorContent(Modifier.align(Alignment.Center)) else CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
        return
    }
    val spacing = MoneybookTheme.spacing
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        FormSectionLabel(stringResource(Res.string.tx_category))
        HelpText(stringResource(Res.string.yet_classify_help))
        state.categories.forEach { row ->
            CategoryRow(row) { viewModel.onEvent(TaxClassifyUiEvent.CategoryRuleSelected(row.id, it)) }
        }
        FormSectionLabel(stringResource(Res.string.yet_classify_accounts), Modifier.padding(top = spacing.lg))
        HelpText(stringResource(Res.string.yet_classify_accounts_help))
        if (state.accounts.isEmpty()) HelpText(stringResource(Res.string.yet_classify_no_accounts))
        state.accounts.forEach { row ->
            AccountRow(row) { viewModel.onEvent(TaxClassifyUiEvent.SubscriptionAccountChanged(row.id, it)) }
        }
    }
}

@Composable
private fun CategoryRow(row: CategoryRuleRow, onSelect: (TaxTreatment?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(row.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(
                    stringResource((row.treatment ?: TaxTreatment.GENERAL).purposeLabel),
                    color = if (row.treatment == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                (listOf<TaxTreatment?>(null) + TaxTreatment.CATEGORY_OPTIONS).forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource((option ?: TaxTreatment.GENERAL).purposeLabel)) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountRow(row: SubscriptionAccountRow, onChange: (Boolean) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = row.selected, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(row.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Checkbox(checked = row.selected, onCheckedChange = null)
    }
}

@Composable
private fun HelpText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
