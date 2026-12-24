package io.github.chsssssss.moneybook.feature.purchase.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.NoticeBox
import io.github.chsssssss.moneybook.core.designsystem.component.PrimaryActionButton
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.purchase.domain.model.PurchaseMarket
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_cat_receipt_long
import moneybook.shared.generated.resources.ic_cat_savings
import moneybook.shared.generated.resources.ic_check
import moneybook.shared.generated.resources.ic_notes
import moneybook.shared.generated.resources.ic_search
import moneybook.shared.generated.resources.ic_tab_card
import moneybook.shared.generated.resources.ic_widgets
import moneybook.shared.generated.resources.unlock_buy
import moneybook.shared.generated.resources.unlock_feature_card
import moneybook.shared.generated.resources.unlock_feature_card_body
import moneybook.shared.generated.resources.unlock_feature_multi
import moneybook.shared.generated.resources.unlock_feature_multi_body
import moneybook.shared.generated.resources.unlock_feature_savings
import moneybook.shared.generated.resources.unlock_feature_savings_body
import moneybook.shared.generated.resources.unlock_feature_search
import moneybook.shared.generated.resources.unlock_feature_search_body
import moneybook.shared.generated.resources.unlock_feature_tax
import moneybook.shared.generated.resources.unlock_feature_tax_body
import moneybook.shared.generated.resources.unlock_feature_widget
import moneybook.shared.generated.resources.unlock_feature_widget_body
import moneybook.shared.generated.resources.unlock_headline
import moneybook.shared.generated.resources.unlock_note_app_store
import moneybook.shared.generated.resources.unlock_note_google_play
import moneybook.shared.generated.resources.unlock_nothing_to_restore
import moneybook.shared.generated.resources.unlock_owned
import moneybook.shared.generated.resources.unlock_owned_body
import moneybook.shared.generated.resources.unlock_pending
import moneybook.shared.generated.resources.unlock_price_failed
import moneybook.shared.generated.resources.unlock_price_loading
import moneybook.shared.generated.resources.unlock_price_retry
import moneybook.shared.generated.resources.unlock_purchase_failed
import moneybook.shared.generated.resources.unlock_restore
import moneybook.shared.generated.resources.unlock_restore_failed
import moneybook.shared.generated.resources.unlock_restored
import moneybook.shared.generated.resources.unlock_subtitle
import moneybook.shared.generated.resources.unlock_unverified
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 결제 안내(모든 기능 열기). 잠긴 화면 자리에도 그대로 보인다. */
@Composable
fun UnlockScreen(modifier: Modifier = Modifier, viewModel: UnlockViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onEvent(UnlockUiEvent.OfferShown) }
    UnlockContent(state, viewModel::onEvent, modifier)
}

@Composable
private fun UnlockContent(state: UnlockUiState, onEvent: (UnlockUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    Column(modifier.fillMaxSize().padding(horizontal = spacing.xl)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    stringResource(Res.string.unlock_headline),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    stringResource(Res.string.unlock_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PaidFeatureItem.entries
                .filter { it.market == null || it.market == state.market }
                .forEach { FeatureRow(it) }
        }
        if (state.status.isLocked) PurchaseArea(state, onEvent) else UnlockedNotice(Modifier.padding(vertical = spacing.lg))
    }
}

@Composable
private fun FeatureRow(item: PaidFeatureItem) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MoneybookTheme.spacing.md),
    ) {
        Box(
            Modifier.size(ICON_BOX_SIZE).background(colors.primaryContainer, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(item.icon), contentDescription = null, tint = colors.primary, modifier = Modifier.size(ICON_SIZE)) }
        Column(Modifier.weight(1f)) {
            Text(stringResource(item.title), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(stringResource(item.body), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun PurchaseArea(state: UnlockUiState, onEvent: (UnlockUiEvent) -> Unit) {
    val spacing = MoneybookTheme.spacing
    val price = state.price
    Column(
        Modifier.fillMaxWidth().padding(bottom = spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        val notice = state.message?.text ?: when {
            state.status == UnlockStatus.PAYMENT_PENDING -> Res.string.unlock_pending
            state.status == UnlockStatus.UNVERIFIED -> Res.string.unlock_unverified
            price == null && !state.isLoadingPrice -> Res.string.unlock_price_failed
            else -> null
        }
        notice?.let { NoticeBox(stringResource(it), Modifier.padding(bottom = spacing.xs)) }
        when {
            price != null -> PrimaryActionButton(
                stringResource(Res.string.unlock_buy, price),
                onClick = { onEvent(UnlockUiEvent.Purchase) },
                // 결제가 처리되는 중에 한 번 더 결제하지 않게 막는다.
                enabled = !state.isWorking && state.status != UnlockStatus.PAYMENT_PENDING,
            )
            state.isLoadingPrice -> PrimaryActionButton(stringResource(Res.string.unlock_price_loading), onClick = {}, enabled = false)
            else -> PrimaryActionButton(stringResource(Res.string.unlock_price_retry), onClick = { onEvent(UnlockUiEvent.OfferShown) })
        }
        TextButton(onClick = { onEvent(UnlockUiEvent.Restore) }, enabled = !state.isWorking) {
            Text(stringResource(Res.string.unlock_restore))
        }
        state.market?.let {
            Text(
                stringResource(it.note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 결제한 뒤의 상태. 설정에서도 쓴다. */
@Composable
fun UnlockedNotice(modifier: Modifier = Modifier) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().background(colors.primaryContainer, MaterialTheme.shapes.large).padding(spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Icon(painterResource(Res.drawable.ic_check), contentDescription = null, tint = colors.primary)
        Column {
            Text(stringResource(Res.string.unlock_owned), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                stringResource(Res.string.unlock_owned_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

internal val UnlockMessage.text: StringResource
    get() = when (this) {
        UnlockMessage.RESTORED -> Res.string.unlock_restored
        UnlockMessage.NOTHING_TO_RESTORE -> Res.string.unlock_nothing_to_restore
        UnlockMessage.RESTORE_FAILED -> Res.string.unlock_restore_failed
        UnlockMessage.PURCHASE_FAILED -> Res.string.unlock_purchase_failed
    }

private val PurchaseMarket.note: StringResource
    get() = when (this) {
        PurchaseMarket.GOOGLE_PLAY -> Res.string.unlock_note_google_play
        PurchaseMarket.APP_STORE -> Res.string.unlock_note_app_store
    }

/** 안내에 적는 유료 기능. [market]이 있으면 그 스토어의 앱에만 있는 기능이다. */
private enum class PaidFeatureItem(
    val icon: DrawableResource,
    val title: StringResource,
    val body: StringResource,
    val market: PurchaseMarket? = null,
) {
    CARD(Res.drawable.ic_tab_card, Res.string.unlock_feature_card, Res.string.unlock_feature_card_body),
    MULTI_ENTRY(Res.drawable.ic_notes, Res.string.unlock_feature_multi, Res.string.unlock_feature_multi_body),
    SEARCH(Res.drawable.ic_search, Res.string.unlock_feature_search, Res.string.unlock_feature_search_body),
    SAVINGS(Res.drawable.ic_cat_savings, Res.string.unlock_feature_savings, Res.string.unlock_feature_savings_body),
    YEAR_END_TAX(Res.drawable.ic_cat_receipt_long, Res.string.unlock_feature_tax, Res.string.unlock_feature_tax_body),
    WIDGET(Res.drawable.ic_widgets, Res.string.unlock_feature_widget, Res.string.unlock_feature_widget_body, PurchaseMarket.GOOGLE_PLAY),
}

private val ICON_BOX_SIZE = 40.dp
private val ICON_SIZE = 22.dp
