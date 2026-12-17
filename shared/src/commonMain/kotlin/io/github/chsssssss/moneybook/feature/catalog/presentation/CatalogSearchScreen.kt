package io.github.chsssssss.moneybook.feature.catalog.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.component.label
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.catalog_search_direct
import moneybook.shared.generated.resources.catalog_search_direct_help
import moneybook.shared.generated.resources.catalog_search_discontinued
import moneybook.shared.generated.resources.catalog_search_empty
import moneybook.shared.generated.resources.catalog_search_error
import moneybook.shared.generated.resources.catalog_search_hint
import moneybook.shared.generated.resources.catalog_search_issuer
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** 카드 상품 검색 등록(명세 8.1). 상품을 고르면 [onSelect], 찾는 카드가 없으면 [onDirect](직접 등록). */
@Composable
fun CatalogSearchScreen(
    onSelect: (productId: String) -> Unit,
    onDirect: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CatalogSearchViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CatalogSearchContent(state, viewModel::onEvent, onSelect, onDirect, modifier)
}

@Composable
private fun CatalogSearchContent(
    state: CatalogSearchUiState,
    onEvent: (CatalogSearchUiEvent) -> Unit,
    onSelect: (String) -> Unit,
    onDirect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MoneybookTheme.spacing
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onEvent(CatalogSearchUiEvent.QueryChanged(it)) },
            placeholder = { Text(stringResource(Res.string.catalog_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
        )
        LazyColumn(Modifier.weight(1f)) {
            items(state.products, key = { it.id }) { product ->
                ProductRow(product, onClick = { onSelect(product.id) })
                HorizontalDivider()
            }
            item {
                Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    when {
                        state.isError -> Text(stringResource(Res.string.catalog_search_error), style = MaterialTheme.typography.bodyMedium)
                        !state.isLoading && state.products.isEmpty() ->
                            Text(stringResource(Res.string.catalog_search_empty), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        stringResource(Res.string.catalog_search_direct_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onDirect) { Text(stringResource(Res.string.catalog_search_direct)) }
                }
            }
        }
    }
}

@Composable
private fun ProductRow(product: CatalogProduct, onClick: () -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
    ) {
        Text(product.name, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.catalog_search_issuer, product.issuerName, stringResource(product.kind.label)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (product.status == ProductStatus.DISCONTINUED) {
            Text(
                stringResource(Res.string.catalog_search_discontinued),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
