package io.github.chsssssss.moneybook.feature.catalog.domain.usecase

import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogProduct
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.BundledCatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRemoteSource
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRepository
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogDecision
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogError
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogVerification
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogVerifier
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

sealed interface BundledCatalogResult {
    data class Loaded(val catalogVersion: Int) : BundledCatalogResult

    /** 이미 같거나 더 새 버전을 가지고 있다. */
    data object AlreadyCurrent : BundledCatalogResult

    /** 앱에 든 파일이 잘못됐다(빌드 문제). 기존 데이터는 그대로다. */
    data class Invalid(val errors: List<CatalogError>) : BundledCatalogResult
}

/**
 * 앱 내장 카탈로그를 적재한다(최초 실행, 또는 앱 업데이트로 내장 파일이 더 새 버전이 됐을 때).
 * 이미 가진 버전 이상이면 아무것도 하지 않는다(다운그레이드 금지). 상품과 메타데이터를 한 트랜잭션에 저장한다.
 */
class LoadBundledCatalogUseCase(
    private val catalogs: CatalogRepository,
    private val bundled: BundledCatalogSource,
    private val verifier: CatalogVerifier,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(): BundledCatalogResult {
        val current = catalogs.metadata()
        val text = bundled.readCards()
        // 버전을 먼저 본다. 이미 더 새 카탈로그(다운로드)를 가졌으면 내장 파일의 낮은 revision은 오류가 아니다.
        val parsed = when (val result = verifier.verifyBundled(text)) {
            is CatalogVerification.Valid -> result.catalog
            is CatalogVerification.Invalid -> return BundledCatalogResult.Invalid(result.errors)
        }
        if (current != null && parsed.catalogVersion <= current.catalogVersion) return BundledCatalogResult.AlreadyCurrent
        val catalog = when (val result = verifier.verifyBundled(text, catalogs.storedRevisions())) {
            is CatalogVerification.Valid -> result.catalog
            is CatalogVerification.Invalid -> return BundledCatalogResult.Invalid(result.errors)
        }
        runner.inTransaction {
            catalogs.saveCatalog(
                catalog,
                CatalogMetadata(
                    schemaVersion = catalog.schemaVersion,
                    catalogVersion = catalog.catalogVersion,
                    publishedAt = null,
                    source = CatalogSource.BUNDLED,
                    lastCheckedAt = current?.lastCheckedAt,
                ),
            )
        }
        return BundledCatalogResult.Loaded(catalog.catalogVersion)
    }
}

sealed interface CatalogUpdateResult {
    /** 배포 주소가 아직 없다. */
    data object NotConfigured : CatalogUpdateResult

    /** 마지막 확인 후 24시간이 지나지 않았다(자동 확인만). */
    data object NotDue : CatalogUpdateResult
    data object UpToDate : CatalogUpdateResult
    data class Updated(val catalogVersion: Int) : CatalogUpdateResult
    data object NetworkError : CatalogUpdateResult

    /** 받은 파일이 검증을 통과하지 못했다. 기존 데이터는 그대로다. */
    data class Rejected(val errors: List<CatalogError>) : CatalogUpdateResult
}

/**
 * 카탈로그 업데이트 확인(명세 7.6·7.7). [force]가 false면 마지막 확인 후 [CHECK_INTERVAL]이 지났을 때만 확인한다.
 *
 * manifest를 받으면(결과와 무관하게) 확인 시각을 남긴다. 네트워크 오류면 남기지 않아 다음 실행 때 다시 확인한다.
 * 새 버전은 해시·검증을 통과해야 저장하고, 상품·메타데이터를 한 트랜잭션에 저장한다. 사용자 데이터는 건드리지 않는다.
 */
class CheckCatalogUpdateUseCase(
    private val catalogs: CatalogRepository,
    private val remote: CatalogRemoteSource,
    private val verifier: CatalogVerifier,
    private val runner: TransactionRunner,
    private val clock: Clock,
) {
    /** 배포 주소가 있어 업데이트를 확인할 수 있는지. */
    val isAvailable: Boolean get() = remote.isConfigured

    suspend operator fun invoke(force: Boolean): CatalogUpdateResult {
        if (!remote.isConfigured) return CatalogUpdateResult.NotConfigured
        val now = clock.now()
        val current = catalogs.metadata()
        val lastChecked = current?.lastCheckedAt
        if (!force && lastChecked != null && now - lastChecked < CHECK_INTERVAL) return CatalogUpdateResult.NotDue

        val manifestText = remote.fetchManifest().getOrElse { return CatalogUpdateResult.NetworkError }
        val manifest = when (val decision = verifier.decide(manifestText, current?.catalogVersion)) {
            CatalogDecision.UpToDate -> {
                catalogs.markChecked(now)
                return CatalogUpdateResult.UpToDate
            }
            is CatalogDecision.Rejected -> {
                catalogs.markChecked(now)
                return CatalogUpdateResult.Rejected(listOf(decision.error))
            }
            is CatalogDecision.Download -> decision.manifest
        }
        val bytes = remote.fetchFile(manifest.cardsPath).getOrElse { return CatalogUpdateResult.NetworkError }
        return when (val verification = verifier.verifyCards(manifest, bytes, catalogs.storedRevisions())) {
            is CatalogVerification.Invalid -> {
                catalogs.markChecked(now)
                CatalogUpdateResult.Rejected(verification.errors)
            }
            is CatalogVerification.Valid -> {
                runner.inTransaction {
                    catalogs.saveCatalog(
                        verification.catalog,
                        CatalogMetadata(manifest.schemaVersion, manifest.catalogVersion, manifest.publishedAt, CatalogSource.REMOTE, now),
                    )
                }
                CatalogUpdateResult.Updated(manifest.catalogVersion)
            }
        }
    }

    companion object {
        val CHECK_INTERVAL = 24.hours
    }
}

class ObserveCatalogMetadataUseCase(private val catalogs: CatalogRepository) {
    operator fun invoke(): Flow<CatalogMetadata?> = catalogs.observeMetadata()
}

/** 로컬 카드 상품 검색(오프라인에서도 동작, PLAN 6.3). 가상 샘플 상품은 빼고 찾는다. */
class SearchCatalogUseCase(private val catalogs: CatalogRepository) {
    operator fun invoke(query: String): Flow<List<CatalogProduct>> =
        catalogs.search(query).map { products -> products.filterNot { it.isSample } }
}

/** 찾을 수 있는 실제 카드 상품이 있는지. 없으면 카드 추가는 검색을 건너뛰고 직접 입력으로 연다. */
class ObserveCatalogSearchAvailableUseCase(private val searchCatalog: SearchCatalogUseCase) {
    operator fun invoke(): Flow<Boolean> = searchCatalog("").map { it.isNotEmpty() }.distinctUntilChanged()
}

/** 상품의 최신 revision(등록 화면 미리 채우기). */
class GetCatalogCardUseCase(private val catalogs: CatalogRepository) {
    suspend operator fun invoke(productId: String): CatalogCard? = catalogs.findCard(productId)
}
