package io.github.chsssssss.moneybook.feature.card.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.asset.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.card.data.repository.RoomCardRepository
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingCycle
import io.github.chsssssss.moneybook.feature.card.domain.model.CardAdjustment
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformancePolicy
import io.github.chsssssss.moneybook.feature.card.domain.model.ExclusionType
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceBasis
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformanceTier
import io.github.chsssssss.moneybook.feature.card.domain.model.RefundMonthRule
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.YearMonth

/** Room 카드 저장소: 매핑 왕복, 정책 버전 덮어쓰기(구간 교체), 설정 묶음. 값은 가상(sample-)이다. */
class RoomCardRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomCardRepository
    private var seq = 0

    private val card = UserCard(
        id = "sample-card",
        name = "가상 카드",
        kind = CardKind.CREDIT,
        linkedAccountId = "bank",
        billingCycle = BillingCycle(13, 25),
        catalogCardId = null,
        isActive = true,
        sortOrder = 0,
        createdAt = T0,
        updatedAt = T0,
    )

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        db.accountDao().insert(account("bank", AccountType.BANK).toEntity())
        repository = RoomCardRepository(db.userCardDao(), db.cardPerformanceDao(), IdGenerator { "id-${++seq}" }, FixedClock(T0))
        repository.insert(card)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun cardRoundTripsAndSortOrderAdvances() = runTest {
        assertEquals(card, repository.findById("sample-card"))
        assertEquals(1, repository.nextSortOrder())
        repository.update(card.copy(billingCycle = null))
        assertEquals(null, repository.getCards().single().billingCycle)
    }

    @Test
    fun savePolicyReplacesSameMonthVersionWithItsTiers() = runTest {
        val dec = CardPerformancePolicy(
            effectiveFrom = YearMonth(2026, 12),
            basis = PerformanceBasis.APPROVAL_DATE_CALENDAR_MONTH,
            tiers = listOf(PerformanceTier(300_000, "구간1"), PerformanceTier(600_000, "구간2")),
            excludedTypes = setOf(ExclusionType.TAX, ExclusionType.GIFT_CARD),
        )
        repository.savePolicy("sample-card", dec.copy(effectiveFrom = YearMonth(2026, 11)))
        repository.savePolicy("sample-card", dec)
        val changed = dec.copy(
            tiers = listOf(PerformanceTier(500_000, "구간1")),
            excludedTypes = emptySet(),
            refundMonthRule = RefundMonthRule.REFUND_MONTH,
        )
        repository.savePolicy("sample-card", changed)
        repository.insertAdjustment(CardAdjustment("adj", "sample-card", YearMonth(2026, 12), -5_000, "", T0, T0))

        val settings = repository.observePerformanceSettings().first().getValue("sample-card")

        assertEquals(listOf(dec.copy(effectiveFrom = YearMonth(2026, 11)), changed), settings.policies)
        assertEquals(listOf(-5_000L), settings.adjustments.map { it.amount })
        assertEquals(2, db.cardPerformanceDao().findPolicies("sample-card").size)
    }
}
