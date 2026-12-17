package io.github.chsssssss.moneybook.feature.catalog.data.local

import io.github.chsssssss.moneybook.feature.catalog.data.remote.CatalogConfig
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.BundledCatalogSource
import moneybook.shared.generated.resources.Res

/** composeResources/files에 든 카탈로그 파일을 읽는다. */
class ResourceBundledCatalogSource : BundledCatalogSource {
    override suspend fun readCards(): String = Res.readBytes(CatalogConfig.BUNDLED_CARDS_PATH).decodeToString()
}
