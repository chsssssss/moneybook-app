package io.github.chsssssss.moneybook.feature.card.presentation.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.ChoiceRow
import io.github.chsssssss.moneybook.core.designsystem.component.FormSectionLabel
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.SecondaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.component.clearFocusOnTap
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInputError
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.action_save
import moneybook.shared.generated.resources.card_activate
import moneybook.shared.generated.resources.card_auto_payment
import moneybook.shared.generated.resources.card_auto_payment_help
import moneybook.shared.generated.resources.card_auto_payment_needs_info
import moneybook.shared.generated.resources.card_billing
import moneybook.shared.generated.resources.card_billing_help
import moneybook.shared.generated.resources.card_billing_start_day
import moneybook.shared.generated.resources.card_catalog_benefits
import moneybook.shared.generated.resources.card_catalog_benefits_help
import moneybook.shared.generated.resources.card_catalog_discontinued
import moneybook.shared.generated.resources.card_catalog_issuer
import moneybook.shared.generated.resources.card_catalog_no_performance
import moneybook.shared.generated.resources.card_catalog_policy_help
import moneybook.shared.generated.resources.card_catalog_product
import moneybook.shared.generated.resources.card_catalog_tiers
import moneybook.shared.generated.resources.card_catalog_verified
import moneybook.shared.generated.resources.card_day_suffix
import moneybook.shared.generated.resources.card_deactivate
import moneybook.shared.generated.resources.card_error_account
import moneybook.shared.generated.resources.card_error_account_required
import moneybook.shared.generated.resources.card_error_billing_incomplete
import moneybook.shared.generated.resources.card_error_billing_range
import moneybook.shared.generated.resources.card_error_kind
import moneybook.shared.generated.resources.card_error_name_blank
import moneybook.shared.generated.resources.card_error_name_too_long
import moneybook.shared.generated.resources.card_error_not_found
import moneybook.shared.generated.resources.card_inactive_notice
import moneybook.shared.generated.resources.card_kind
import moneybook.shared.generated.resources.card_kind_from_catalog
import moneybook.shared.generated.resources.card_kind_locked
import moneybook.shared.generated.resources.card_linked_account_check
import moneybook.shared.generated.resources.card_linked_account_credit
import moneybook.shared.generated.resources.card_name
import moneybook.shared.generated.resources.card_name_hint
import moneybook.shared.generated.resources.card_no_account
import moneybook.shared.generated.resources.card_payment_day
import moneybook.shared.generated.resources.card_policy_tier_default_name
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * 카드 등록·수정(명세 8.1). [cardId]가 null이면 새 카드. [catalogProductId]가 있으면 상품 검색 등록(PLAN 6.4).
 * 저장하면 [onDone]을 부른다.
 */
@Composable
fun CardEditScreen(
    cardId: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    catalogProductId: String? = null,
    viewModel: CardEditViewModel = koinViewModel { parametersOf(CardEditArgs(cardId, catalogProductId)) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    CardEditContent(state, viewModel::onEvent, modifier)
}

@Composable
private fun CardEditContent(
    state: CardEditUiState,
    onEvent: (CardEditUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    val tierCount = state.catalogCard?.performance?.tiers?.size ?: 0
    val tierNames = (1..tierCount).associateWith { stringResource(Res.string.card_policy_tier_default_name, it) }
    if (state.notFound) {
        Text(
            stringResource(Res.string.card_error_not_found),
            modifier = modifier.padding(spacing.lg),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    if (state.isLoading) return

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .clearFocusOnTap()
            .verticalScroll(rememberScrollState())
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (!state.isActive) {
            Text(
                stringResource(Res.string.card_inactive_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.catalogCard?.let { CatalogProductInfo(it) }
        val nameError = state.errors.firstOrNull { it is CardInputError.NameBlank || it is CardInputError.NameTooLong }
        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            value = state.name,
            onValueChange = { onEvent(CardEditUiEvent.NameChanged(it)) },
            label = { Text(stringResource(Res.string.card_name)) },
            placeholder = { Text(stringResource(Res.string.card_name_hint)) },
            singleLine = true,
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it.message()) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel(stringResource(Res.string.card_kind))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            CardKind.entries.forEach { kind ->
                RadioRow(
                    text = stringResource(kind.label),
                    selected = state.kind == kind,
                    enabled = state.canChangeKind,
                    onClick = { onEvent(CardEditUiEvent.KindSelected(kind)) },
                )
            }
        }
        if (!state.isNew) HelpText(stringResource(Res.string.card_kind_locked))
        if (state.isNew && state.catalogCard != null) HelpText(stringResource(Res.string.card_kind_from_catalog))

        val isCheck = state.kind == CardKind.CHECK
        SectionLabel(
            stringResource(if (isCheck) Res.string.card_linked_account_check else Res.string.card_linked_account_credit),
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (!isCheck) {
                RadioRow(
                    text = stringResource(Res.string.card_no_account),
                    selected = state.linkedAccountId == null,
                    onClick = { onEvent(CardEditUiEvent.AccountSelected(null)) },
                )
            }
            state.accounts.forEach { account ->
                RadioRow(
                    text = account.name,
                    selected = state.linkedAccountId == account.id,
                    onClick = { onEvent(CardEditUiEvent.AccountSelected(account.id)) },
                )
            }
        }
        state.errors.firstOrNull { it.isAccountError() }?.let { ErrorText(it.message()) }

        if (state.showsBilling) {
            SectionLabel(stringResource(Res.string.card_billing))
            HelpText(stringResource(Res.string.card_billing_help))
            val billingError = state.errors.any {
                it is CardInputError.BillingIncomplete || it is CardInputError.BillingDayOutOfRange
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                DayField(
                    value = state.billingStartText,
                    label = stringResource(Res.string.card_billing_start_day),
                    isError = billingError,
                    onValueChange = { onEvent(CardEditUiEvent.BillingStartChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
                DayField(
                    value = state.paymentDayText,
                    label = stringResource(Res.string.card_payment_day),
                    isError = billingError,
                    onValueChange = { onEvent(CardEditUiEvent.PaymentDayChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
            }
            state.errors.firstOrNull { it is CardInputError.BillingIncomplete || it is CardInputError.BillingDayOutOfRange }
                ?.let { ErrorText(it.message()) }
            AutoPaymentRow(state, onEvent)
        }
        state.errors.firstOrNull { it is CardInputError.KindChangeNotAllowed || it is CardInputError.BillingNotForCheckCard }
            ?.let { ErrorText(it.message()) }

        Spacer(Modifier.height(spacing.sm))
        PrimaryActionButton(
            text = stringResource(Res.string.action_save),
            onClick = { onEvent(CardEditUiEvent.Save { index -> tierNames[index] ?: index.toString() }) },
            enabled = !state.isSaving,
        )

        if (!state.isNew) {
            SecondaryActionButton(
                text = stringResource(if (state.isActive) Res.string.card_deactivate else Res.string.card_activate),
                onClick = { onEvent(if (state.isActive) CardEditUiEvent.Deactivate else CardEditUiEvent.Activate) },
                modifier = Modifier.fillMaxWidth(),
                destructive = state.isActive,
            )
        }
    }
}

/** 결제일 자동 상환 켜기·끄기. 필요한 칸을 다 채우기 전에는 무엇이 필요한지 알려 주고 스위치를 끈 모습으로 보여준다. */
@Composable
private fun AutoPaymentRow(state: CardEditUiState, onEvent: (CardEditUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val checked = state.autoPayment && state.canAutoPay
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = state.canAutoPay,
                role = Role.Switch,
                onValueChange = { onEvent(CardEditUiEvent.AutoPaymentToggled(it)) },
            )
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = spacing.md)) {
            Text(stringResource(Res.string.card_auto_payment), style = MaterialTheme.typography.bodyLarge)
            HelpText(
                stringResource(if (state.canAutoPay) Res.string.card_auto_payment_help else Res.string.card_auto_payment_needs_info),
            )
        }
        Switch(checked = checked, onCheckedChange = null, enabled = state.canAutoPay)
    }
}

@Composable
private fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    ChoiceRow(text = text, selected = selected, onClick = onClick, enabled = enabled)
}

@Composable
private fun DayField(
    value: String,
    label: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        shape = MaterialTheme.shapes.medium,
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        suffix = { Text(stringResource(Res.string.card_day_suffix)) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

/**
 * 고른 카드 상품 정보. 실적 조건은 등록할 때 실적 정책으로 옮기고, 혜택은 참고용으로 보여 주기만 한다(계산하지 않음).
 */
@Composable
private fun CatalogProductInfo(card: CatalogCard) {
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        SectionLabel(stringResource(Res.string.card_catalog_product))
        Text(card.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        HelpText(stringResource(Res.string.card_catalog_issuer, card.issuerName, stringResource(card.kind.label)))
        if (card.status == ProductStatus.DISCONTINUED) HelpText(stringResource(Res.string.card_catalog_discontinued))
        val tiers = card.performance?.tiers.orEmpty()
        if (tiers.isEmpty()) {
            HelpText(stringResource(Res.string.card_catalog_no_performance))
        } else {
            Text(
                stringResource(Res.string.card_catalog_tiers, tiers.joinToString(" · ") { MoneyFormatter.format(it.minimumAmount) }),
                style = MaterialTheme.typography.bodyMedium,
            )
            HelpText(stringResource(Res.string.card_catalog_policy_help))
        }
        if (card.benefits.isNotEmpty()) {
            Text(
                stringResource(Res.string.card_catalog_benefits, card.benefits.joinToString(", ") { it.name }),
                style = MaterialTheme.typography.bodyMedium,
            )
            HelpText(stringResource(Res.string.card_catalog_benefits_help))
        }
        if (card.notes.isNotBlank()) HelpText(card.notes)
        HelpText(stringResource(Res.string.card_catalog_verified, card.verifiedAt.toString()))
    }
}

@Composable
private fun SectionLabel(text: String) {
    FormSectionLabel(text)
}

@Composable
private fun HelpText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun CardInputError.isAccountError(): Boolean =
    this is CardInputError.LinkedAccountRequired || this is CardInputError.AccountNotFound || this is CardInputError.AccountInactive

@Composable
private fun CardInputError.message(): String = when (this) {
    CardInputError.NameBlank -> stringResource(Res.string.card_error_name_blank)
    CardInputError.NameTooLong -> stringResource(Res.string.card_error_name_too_long)
    CardInputError.LinkedAccountRequired -> stringResource(Res.string.card_error_account_required)
    is CardInputError.AccountNotFound, is CardInputError.AccountInactive -> stringResource(Res.string.card_error_account)
    CardInputError.BillingIncomplete -> stringResource(Res.string.card_error_billing_incomplete)
    CardInputError.BillingDayOutOfRange -> stringResource(Res.string.card_error_billing_range)
    CardInputError.BillingNotForCheckCard, CardInputError.KindChangeNotAllowed -> stringResource(Res.string.card_error_kind)
}
