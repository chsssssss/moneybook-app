package io.github.chsssssss.moneybook.feature.catalog

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.Sha256
import io.github.chsssssss.moneybook.feature.catalog.data.remote.JsonCatalogDecoder
import io.github.chsssssss.moneybook.feature.catalog.domain.model.BenefitType
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogDecision
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogError
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogVerification
import io.github.chsssssss.moneybook.feature.catalog.domain.service.CatalogVerifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

/** 명세 17.4 중 확인 단계(해시·해석·버전·내용)를 다룬다. 상품은 모두 가상(sample-)이다. */
class CatalogVerifierTest {
    private val verifier = CatalogVerifier(JsonCatalogDecoder(), appVersion = 1)

    private fun card(
        id: String = "sample-card-001",
        revision: Int = 1,
        tiers: String = """[{"minimumAmount": 300000, "totalBenefitLimit": 10000}, {"minimumAmount": 600000}]""",
        name: String = "샘플 생활카드",
        cardType: String = "CREDIT",
        status: String = "ACTIVE",
    ) = """
        {
          "id": "$id", "revision": $revision, "issuerId": "sample", "issuerName": "샘플카드",
          "name": "$name", "aliases": ["생활카드", "Sample Life"], "cardType": "$cardType", "status": "$status",
          "annualFees": [{"brand": "DOMESTIC", "amount": 15000}],
          "performance": {"period": "PREVIOUS_CALENDAR_MONTH", "dateBasis": "APPROVAL_DATE", "tiers": $tiers,
                          "exclusions": ["GIFT_CARD", "TAX", "FUTURE_TAG"]},
          "benefits": [{"id": "coffee", "name": "카페 할인", "type": "DISCOUNT", "category": "CAFE",
                        "rateBasisPoints": 1000, "monthlyLimit": 5000, "newField": true}],
          "effectiveFrom": "2026-12-01", "verifiedAt": "2026-12-16", "sourceUrl": null, "notes": "가상 상품"
        }
    """.trimIndent()

    private fun cards(vararg cards: String, catalogVersion: Int = 2, schemaVersion: Int = 1) =
        """{"schemaVersion": $schemaVersion, "catalogVersion": $catalogVersion, "cards": [${cards.joinToString(",")}]}"""

    private fun manifest(
        cardsText: String,
        catalogVersion: Int = 2,
        cardCount: Int = 1,
        sha: String = Sha256.hex(cardsText.encodeToByteArray()),
        schemaVersion: Int = 1,
        minAppVersion: Int? = null,
    ) = """
        {"schemaVersion": $schemaVersion, "catalogVersion": $catalogVersion, "publishedAt": "2026-12-16T00:00:00Z",
         "cardCount": $cardCount, ${minAppVersion?.let { "\"minAppVersion\": $it," } ?: ""}
         "files": {"cards": {"path": "releases/$catalogVersion/cards.json", "sha256": "$sha"},
                   "changelog": {"path": "releases/$catalogVersion/changelog.json"}}}
    """.trimIndent()

    private fun download(manifestText: String, current: Int? = 1) =
        assertIs<CatalogDecision.Download>(verifier.decide(manifestText, current)).manifest

    private fun errorsOf(result: CatalogVerification) = assertIs<CatalogVerification.Invalid>(result).errors

    @Test
    fun bundledCatalogParsesAllFields() {
        val catalog = assertIs<CatalogVerification.Valid>(verifier.verifyBundled(cards(card()))).catalog
        val card = catalog.cards.single()
        assertEquals(2, catalog.catalogVersion)
        assertEquals(CardKind.CREDIT, card.kind)
        assertEquals(ProductStatus.ACTIVE, card.status)
        assertEquals("샘플카드", card.issuerName)
        assertEquals(listOf(300_000L, 600_000L), card.performance!!.tiers.map { it.minimumAmount })
        assertEquals(null, card.performance!!.tiers[1].totalBenefitLimit)
        assertEquals(CatalogPerformancePeriod.PREVIOUS_CALENDAR_MONTH, card.performance!!.period)
        assertEquals(CatalogDateBasis.APPROVAL_DATE, card.performance!!.dateBasis)
        // 모르는 제외 항목 이름도 그대로 둔다(등록 때 건너뜀)
        assertEquals(listOf("GIFT_CARD", "TAX", "FUTURE_TAG"), card.performance!!.exclusions)
        assertEquals(BenefitType.DISCOUNT, card.benefits.single().type)
        assertEquals(LocalDate(2026, 12, 16), card.verifiedAt)
    }

    @Test
    fun newVersionDownloadsAndVerifies() {
        val text = cards(card())
        val manifest = download(manifest(text))
        assertEquals("releases/2/cards.json", manifest.cardsPath)
        assertIs<CatalogVerification.Valid>(verifier.verifyCards(manifest, text.encodeToByteArray(), emptyMap()))
        // 처음(가진 버전 없음)에도 받는다
        download(manifest(text), current = null)
    }

    @Test
    fun sameVersionIsSkippedAndLowerVersionIsDowngrade() {
        val text = cards(card())
        assertEquals(CatalogDecision.UpToDate, verifier.decide(manifest(text), 2))
        assertEquals(CatalogDecision.Rejected(CatalogError.Downgrade(3, 2)), verifier.decide(manifest(text), 3))
    }

    @Test
    fun malformedJsonIsRejected() {
        assertIs<CatalogError.UnsupportedSchema>(assertIs<CatalogDecision.Rejected>(verifier.decide("{not json", 1)).error)
        assertIs<CatalogError.Malformed>(
            assertIs<CatalogDecision.Rejected>(verifier.decide("""{"schemaVersion": 1, "catalogVersion": 2}""", 1)).error,
        )
        assertIs<CatalogError.Malformed>(errorsOf(verifier.verifyBundled(cards(card().replace("\"2026-12-01\"", "\"2026-13-01\"")))).single())
        assertIs<CatalogError.Malformed>(errorsOf(verifier.verifyBundled(cards(card(cardType = "PREPAID")))).single())
    }

    @Test
    fun unsupportedSchemaVersionIsRejected() {
        val text = cards(card(), schemaVersion = 2)
        assertEquals(
            CatalogDecision.Rejected(CatalogError.UnsupportedSchema(2)),
            verifier.decide(manifest(text, schemaVersion = 2), 1),
        )
        assertEquals(listOf<CatalogError>(CatalogError.UnsupportedSchema(2)), errorsOf(verifier.verifyBundled(text)))
    }

    @Test
    fun hashMismatchIsRejected() {
        val text = cards(card())
        val manifest = download(manifest(text, sha = "0".repeat(64)))
        assertEquals(listOf<CatalogError>(CatalogError.HashMismatch), errorsOf(verifier.verifyCards(manifest, text.encodeToByteArray(), emptyMap())))
        // 해시 형식이 아니면 manifest부터 거절
        assertIs<CatalogError.Malformed>(assertIs<CatalogDecision.Rejected>(verifier.decide(manifest(text, sha = "abc"), 1)).error)
    }

    @Test
    fun manifestAndFileMustDescribeSameRelease() {
        val text = cards(card())
        val manifest = download(manifest(text, cardCount = 2))
        assertEquals(listOf<CatalogError>(CatalogError.ManifestMismatch), errorsOf(verifier.verifyCards(manifest, text.encodeToByteArray(), emptyMap())))
    }

    @Test
    fun duplicateProductIdIsRejected() {
        val errors = errorsOf(verifier.verifyBundled(cards(card(), card(name = "다른 이름"))))
        assertEquals(listOf<CatalogError>(CatalogError.DuplicateId("sample-card-001")), errors)
    }

    @Test
    fun contentRulesAreChecked() {
        val errors = errorsOf(
            verifier.verifyBundled(
                cards(
                    card(id = "sample-a", revision = 0),
                    card(id = "sample-b", tiers = """[{"minimumAmount": 300000}, {"minimumAmount": 300000}]"""),
                    card(id = "sample-c", name = " "),
                    card(id = "sample-d", tiers = """[{"minimumAmount": -1}]"""),
                ),
            ),
        )
        assertEquals(
            listOf(
                CatalogError.InvalidRevision("sample-a"),
                CatalogError.TiersNotAscending("sample-b"),
                CatalogError.BlankField("sample-c", "name"),
                CatalogError.NegativeAmount("sample-d", "performance.tiers"),
            ),
            errors,
        )
    }

    @Test
    fun storedRevisionMustNotDecreaseButMissingProductsAreAllowed() {
        val text = cards(card(revision = 1))
        val errors = errorsOf(verifier.verifyBundled(text, mapOf("sample-card-001" to 2, "sample-discontinued" to 5)))
        assertEquals(listOf<CatalogError>(CatalogError.RevisionDecreased("sample-card-001", 2, 1)), errors)
        assertIs<CatalogVerification.Valid>(verifier.verifyBundled(text, mapOf("sample-discontinued" to 5)))
    }

    @Test
    fun discontinuedStatusIsAccepted() {
        val card = assertIs<CatalogVerification.Valid>(verifier.verifyBundled(cards(card(status = "DISCONTINUED")))).catalog.cards.single()
        assertEquals(ProductStatus.DISCONTINUED, card.status)
    }

    @Test
    fun manifestRequiringNewerAppIsRejected() {
        val text = cards(card())
        assertEquals(CatalogDecision.Rejected(CatalogError.AppTooOld(5)), verifier.decide(manifest(text, minAppVersion = 5), 1))
        assertTrue(verifier.decide(manifest(text, minAppVersion = 1), 1) is CatalogDecision.Download)
    }
}
