package io.github.chsssssss.moneybook.feature.catalog

import io.github.chsssssss.moneybook.core.util.Sha256
import io.github.chsssssss.moneybook.feature.catalog.data.remote.JsonCatalogDecoder
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogError
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogVerifier
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.BundledCatalogResult
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CatalogUpdateResult
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.CheckCatalogUpdateUseCase
import io.github.chsssssss.moneybook.feature.catalog.domain.usecase.LoadBundledCatalogUseCase
import io.github.chsssssss.moneybook.testing.FakeBundledCatalogSource
import io.github.chsssssss.moneybook.testing.FakeCatalogRemoteSource
import io.github.chsssssss.moneybook.testing.FakeCatalogRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest

/** 명세 17.4: 최초 내장 적재, 같은 버전 생략, 새 버전, 실패 시 기존 데이터 유지, 단종·과거 revision 유지. 상품은 가상이다. */
class CatalogUseCasesTest {
    private val clock = FixedClock(T0)
    private val repository = FakeCatalogRepository()
    private val verifier = CatalogVerifier(JsonCatalogDecoder(), appVersion = 1)
    private val remote = FakeCatalogRemoteSource()

    private fun card(id: String, revision: Int = 1, status: String = "ACTIVE", minimum: Long = 300_000) = """
        {"id": "$id", "revision": $revision, "issuerId": "sample", "issuerName": "샘플카드", "name": "$id 카드",
         "cardType": "CREDIT", "status": "$status",
         "performance": {"period": "PREVIOUS_CALENDAR_MONTH", "dateBasis": "APPROVAL_DATE", "tiers": [{"minimumAmount": $minimum}]},
         "effectiveFrom": "2026-12-01", "verifiedAt": "2026-12-16"}
    """.trimIndent()

    private fun cards(version: Int, vararg cards: String) =
        """{"schemaVersion": 1, "catalogVersion": $version, "cards": [${cards.joinToString(",")}]}"""

    /** [cardsText]를 version 버전으로 배포한 것처럼 원격에 올린다. */
    private fun publish(version: Int, cardsText: String, count: Int, sha: String = Sha256.hex(cardsText.encodeToByteArray())) {
        val path = "releases/$version/cards.json"
        remote.files[path] = cardsText.encodeToByteArray()
        remote.manifest = """
            {"schemaVersion": 1, "catalogVersion": $version, "publishedAt": "2026-12-17T00:00:00Z", "cardCount": $count,
             "files": {"cards": {"path": "$path", "sha256": "$sha"}}}
        """.trimIndent()
    }

    private fun loadBundled(text: String) =
        LoadBundledCatalogUseCase(repository, FakeBundledCatalogSource(text), verifier, FakeTransactionRunner())

    private fun check(source: FakeCatalogRemoteSource = remote) =
        CheckCatalogUpdateUseCase(repository, source, verifier, FakeTransactionRunner(), clock)

    @Test
    fun firstLaunchLoadsBundledCatalogOnce() = runTest {
        val bundled = cards(1, card("sample-a"), card("sample-b"))
        assertEquals(BundledCatalogResult.Loaded(1), loadBundled(bundled)())
        assertEquals(CatalogSource.BUNDLED, repository.metadata()!!.source)
        assertEquals(setOf("sample-a", "sample-b"), repository.storedRevisions().keys)

        assertEquals(BundledCatalogResult.AlreadyCurrent, loadBundled(bundled)())
        assertEquals(1, repository.saveCount)
    }

    @Test
    fun olderBundledFileAfterDownloadIsIgnored() = runTest {
        loadBundled(cards(1, card("sample-a")))()
        publish(2, cards(2, card("sample-a", revision = 2)), 1)
        check()(force = true)

        // 앱에 든 파일(버전 1, revision 1)은 더 낮으므로 건너뛴다(revision 감소 오류가 아니다)
        assertEquals(BundledCatalogResult.AlreadyCurrent, loadBundled(cards(1, card("sample-a")))())
        assertEquals(2, repository.metadata()!!.catalogVersion)
    }

    @Test
    fun invalidBundledFileKeepsExistingData() = runTest {
        assertIs<BundledCatalogResult.Invalid>(loadBundled(cards(1, card("dup"), card("dup")))())
        assertNull(repository.metadata())
    }

    @Test
    fun newVersionIsDownloadedAndKeepsOldRevisionsAndMissingProducts() = runTest {
        loadBundled(cards(1, card("sample-a"), card("sample-old")))()
        publish(2, cards(2, card("sample-a", revision = 2, minimum = 400_000), card("sample-new", status = "DISCONTINUED")), 2)

        assertEquals(CatalogUpdateResult.Updated(2), check()(force = false))

        val metadata = repository.metadata()!!
        assertEquals(2, metadata.catalogVersion)
        assertEquals(CatalogSource.REMOTE, metadata.source)
        assertEquals(T0, metadata.lastCheckedAt)
        assertEquals(400_000L, repository.findCard("sample-a")!!.performance!!.tiers.single().minimumAmount)
        assertEquals(300_000L, repository.findRevision("sample-a", 1)!!.performance!!.tiers.single().minimumAmount)
        assertEquals("sample-old 카드", repository.findCard("sample-old")!!.name)
        assertEquals(ProductStatus.DISCONTINUED, repository.findCard("sample-new")!!.status)
    }

    @Test
    fun sameVersionIsNotDownloadedAndCheckWaits24Hours() = runTest {
        loadBundled(cards(1, card("sample-a")))()
        publish(1, cards(1, card("sample-a")), 1)
        remote.files.clear() // 받으려 하면 실패하게

        assertEquals(CatalogUpdateResult.UpToDate, check()(force = false))
        assertEquals(T0, repository.metadata()!!.lastCheckedAt)

        clock.current = T0 + 23.hours
        assertEquals(CatalogUpdateResult.NotDue, check()(force = false))
        assertEquals(1, remote.manifestRequests)
        // 수동 확인은 주기와 상관없이 한다
        assertEquals(CatalogUpdateResult.UpToDate, check()(force = true))
        // 마지막 확인(23시간 시점)에서 24시간 뒤
        clock.current = T0 + 47.hours
        assertEquals(CatalogUpdateResult.UpToDate, check()(force = false))
        assertEquals(3, remote.manifestRequests)
    }

    @Test
    fun failuresKeepExistingData() = runTest {
        loadBundled(cards(1, card("sample-a")))()
        val before = repository.revisions.value

        // 해시 불일치
        publish(2, cards(2, card("sample-a", revision = 2)), 1, sha = "0".repeat(64))
        assertEquals(CatalogUpdateResult.Rejected(listOf(CatalogError.HashMismatch)), check()(force = true))
        // 상품 ID 중복
        publish(3, cards(3, card("sample-x"), card("sample-x")), 2)
        assertEquals(CatalogUpdateResult.Rejected(listOf(CatalogError.DuplicateId("sample-x"))), check()(force = true))
        // 잘못된 JSON
        remote.manifest = "{broken"
        assertIs<CatalogUpdateResult.Rejected>(check()(force = true))
        // 네트워크 오류: 확인 시각을 남기지 않아 다음에 다시 확인한다
        clock.current = T0 + 1.hours
        remote.offline = true
        assertEquals(CatalogUpdateResult.NetworkError, check()(force = true))
        assertEquals(T0, repository.metadata()!!.lastCheckedAt)

        assertEquals(before, repository.revisions.value)
        assertEquals(1, repository.metadata()!!.catalogVersion)
    }

    @Test
    fun downgradeAndUnsupportedSchemaAreRejected() = runTest {
        loadBundled(cards(3, card("sample-a")))()
        publish(2, cards(2, card("sample-a")), 1)
        assertEquals(CatalogUpdateResult.Rejected(listOf(CatalogError.Downgrade(3, 2))), check()(force = true))

        remote.manifest = remote.manifest!!.replace("\"schemaVersion\": 1", "\"schemaVersion\": 9")
        assertEquals(CatalogUpdateResult.Rejected(listOf(CatalogError.UnsupportedSchema(9))), check()(force = true))
        assertEquals(3, repository.metadata()!!.catalogVersion)
    }

    @Test
    fun notConfiguredRemoteIsSkipped() = runTest {
        assertEquals(CatalogUpdateResult.NotConfigured, check(FakeCatalogRemoteSource(isConfigured = false))(force = true))
    }
}
