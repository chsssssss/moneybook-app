package io.github.chsssssss.moneybook.feature.catalog.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.feature.catalog.data.repository.RoomCatalogRepository
import io.github.chsssssss.moneybook.feature.catalog.domain.model.AnnualFee
import io.github.chsssssss.moneybook.feature.catalog.domain.model.BenefitType
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogBenefit
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogCard
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogDateBasis
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogMetadata
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformance
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogPerformancePeriod
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogSource
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogTier
import io.github.chsssssss.moneybook.feature.catalog.domain.model.ProductStatus
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

/** Room 카탈로그 저장소: 왕복, revision 보존, 단종·빠진 상품 유지, 검색 정규화. 상품은 모두 가상이다. */
class RoomCatalogRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomCatalogRepository

    private val life = CatalogCard(
        id = "sample-card-001",
        revision = 1,
        issuerId = "sample",
        issuerName = "샘플카드",
        name = "샘플 생활카드",
        aliases = listOf("생활카드", "Sample Life"),
        kind = CardKind.CREDIT,
        status = ProductStatus.ACTIVE,
        annualFees = listOf(AnnualFee("DOMESTIC", 15_000)),
        performance = CatalogPerformance(
            CatalogPerformancePeriod.PREVIOUS_CALENDAR_MONTH,
            CatalogDateBasis.APPROVAL_DATE,
            listOf(CatalogTier(300_000, 10_000), CatalogTier(600_000, null)),
            listOf("GIFT_CARD", "TAX"),
        ),
        benefits = listOf(CatalogBenefit("coffee", "카페 할인", BenefitType.DISCOUNT, "CAFE", 1_000, null, 300_000, 5_000, 5)),
        effectiveFrom = LocalDate(2026, 12, 1),
        verifiedAt = LocalDate(2026, 12, 16),
        sourceUrl = null,
        notes = "가상 상품",
    )
    private val check = life.copy(
        id = "sample-card-002", name = "샘플 체크", aliases = emptyList(), kind = CardKind.CHECK,
        performance = null, benefits = emptyList(), annualFees = emptyList(),
    )

    private fun metadata(version: Int) = CatalogMetadata(1, version, null, CatalogSource.BUNDLED, lastCheckedAt = null)

    @BeforeTest
    fun setUp() {
        db = createTestDatabase()
        repository = RoomCatalogRepository(db.catalogDao(), FixedClock(T0))
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun savedCatalogRoundTrips() = runTest {
        repository.saveCatalog(CardCatalog(1, 1, listOf(life, check)), metadata(1))

        assertEquals(life, repository.findCard(life.id))
        assertEquals(check, repository.findCard(check.id))
        assertEquals(metadata(1), repository.metadata())
        assertEquals(mapOf(life.id to 1, check.id to 1), repository.storedRevisions())
        assertNull(repository.findCard("ghost"))
    }

    @Test
    fun newRevisionKeepsOldRevisionAndMissingProducts() = runTest {
        repository.saveCatalog(CardCatalog(1, 1, listOf(life, check)), metadata(1))
        val revised = life.copy(
            revision = 2,
            name = "샘플 생활카드 플러스",
            aliases = life.aliases + "샘플 생활카드",
            status = ProductStatus.DISCONTINUED,
            performance = life.performance!!.copy(tiers = listOf(CatalogTier(400_000, 12_000))),
        )

        repository.saveCatalog(CardCatalog(1, 2, listOf(revised)), metadata(2))

        assertEquals(revised, repository.findCard(life.id))
        // 과거 revision의 정책은 그대로, 이름·상태는 상품의 현재 값
        val old = repository.findRevision(life.id, 1)!!
        assertEquals(life.performance, old.performance)
        assertEquals("샘플 생활카드 플러스", old.name)
        // 새 카탈로그에 빠진 상품도 남는다
        assertEquals(check, repository.findCard(check.id))
        assertEquals(2, repository.metadata()!!.catalogVersion)
    }

    @Test
    fun searchIgnoresCaseSpacesAndMatchesAliasesAndIssuer() = runTest {
        repository.saveCatalog(CardCatalog(1, 1, listOf(life, check)), metadata(1))

        suspend fun ids(query: String) = repository.search(query).first().map { it.id }
        assertEquals(listOf(life.id), ids("샘플생활"))
        assertEquals(listOf(life.id), ids("sample life"))
        assertEquals(listOf(life.id), ids("SAMPLELIFE"))
        assertEquals(listOf(life.id, check.id), ids("샘플 카드"))
        assertEquals(listOf(life.id, check.id), ids(""))
        assertEquals(emptyList(), ids("100%"))
    }

    @Test
    fun markCheckedUpdatesOnlyCheckTime() = runTest {
        repository.saveCatalog(CardCatalog(1, 1, listOf(life)), metadata(1))
        repository.markChecked(T0)
        assertEquals(metadata(1).copy(lastCheckedAt = T0), repository.metadata())
    }

    /** 저장 중 앱이 죽은 것과 같은 상황: 트랜잭션 안에서 예외가 나면 상품·메타데이터 모두 이전 상태다(명세 17.4). */
    @Test
    fun interruptedSaveRollsBackEverything() = runTest {
        repository.saveCatalog(CardCatalog(1, 1, listOf(life)), metadata(1))
        val runner = RoomTransactionRunner(db)

        assertFails {
            runner.inTransaction {
                repository.saveCatalog(CardCatalog(1, 2, listOf(life.copy(revision = 2, name = "바뀐 이름"), check)), metadata(2))
                error("저장 도중 중단")
            }
        }

        assertEquals(life, repository.findCard(life.id))
        assertNull(repository.findCard(check.id))
        assertEquals(metadata(1), repository.metadata())
    }
}
