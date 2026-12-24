package io.github.chsssssss.moneybook.feature.card.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.asset.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceAdjustmentEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformancePolicyEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceTierEntity
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardEntity
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toEntity
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** v4 카드 테이블의 DAO 동작과 card_id FK. 카드·정책은 가상 값(sample-)이다. */
class CardDaoTest {
    private lateinit var db: AppDatabase

    private fun card(id: String, sortOrder: Int) = UserCardEntity(
        id = id,
        name = "가상 카드 $id",
        kind = "CREDIT",
        linkedAccountId = "bank",
        billingStartDay = 1,
        paymentDay = 14,
        autoPayment = true,
        autoPaidThrough = null,
        catalogCardId = null,
        isActive = true,
        sortOrder = sortOrder,
        createdAt = T0,
        updatedAt = T0,
    )

    private fun policy(id: String, month: String) = CardPerformancePolicyEntity(
        id = id,
        cardId = "sample-card",
        effectiveFrom = month,
        basis = "APPROVAL_DATE_CALENDAR_MONTH",
        refundMonthRule = "ORIGINAL_MONTH",
        excludedTypes = "TAX,APARTMENT_FEE",
        createdAt = T0,
        updatedAt = T0,
    )

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        db.accountDao().insert(account("bank", AccountType.BANK).toEntity())
        db.categoryDao().insert(category("food", CategoryType.EXPENSE).toEntity())
        db.userCardDao().insert(card("sample-card", sortOrder = 0))
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun cardsAreOrderedAndMaxSortOrderIsTracked() = runTest {
        val dao = db.userCardDao()
        assertEquals(0, dao.maxSortOrder())
        dao.insert(card("sample-second", sortOrder = 1))
        dao.update(dao.findById("sample-card")!!.copy(isActive = false, sortOrder = 2))

        assertEquals(listOf("sample-second", "sample-card"), dao.observeAll().first().map { it.id })
        assertEquals(2, dao.maxSortOrder())
    }

    @Test
    fun policyVersionsAreUniquePerMonthAndTiersCanBeReplaced() = runTest {
        val dao = db.cardPerformanceDao()
        dao.insertPolicy(policy("p1", "2026-11"))
        dao.insertPolicy(policy("p2", "2026-12"))
        assertFails { dao.insertPolicy(policy("p3", "2026-12")) }

        dao.insertTiers(listOf(CardPerformanceTierEntity("t1", "p2", 300_000, "구간1"), CardPerformanceTierEntity("t2", "p2", 600_000, "구간2")))
        dao.deleteTiers("p2")
        dao.insertTiers(listOf(CardPerformanceTierEntity("t3", "p2", 500_000, "구간1")))

        assertEquals(listOf("2026-11", "2026-12"), dao.findPolicies("sample-card").map { it.effectiveFrom })
        assertEquals("p2", dao.findPolicy("sample-card", "2026-12")?.id)
        assertEquals(listOf(500_000L), dao.findTiers("p2").map { it.amount })
        assertEquals(listOf("t3"), dao.observeTiers("sample-card").first().map { it.id })
    }

    @Test
    fun adjustmentsAreSignedAndDeletable() = runTest {
        val dao = db.cardPerformanceDao()
        dao.insertAdjustment(CardPerformanceAdjustmentEntity("a1", "sample-card", "2026-12", -5_000, "", T0, T0))
        dao.insertAdjustment(CardPerformanceAdjustmentEntity("a2", "sample-card", "2026-11", 10_000, "", T0, T0))
        dao.deleteAdjustment("a2")

        assertEquals(listOf(-5_000L), dao.observeAdjustments("sample-card").first().map { it.amount })
    }

    @Test
    fun transactionCardIdMustReferenceUserCard() = runTest {
        val dao = db.ledgerTransactionDao()
        val ok = expense(PaymentMethod.CreditCard("sample-card"), 1_000).toEntity()
        dao.insert(ok)
        assertEquals("AUTO", ok.performanceOverride)

        assertFails { dao.insert(expense(PaymentMethod.CreditCard("ghost"), 1_000).toEntity()) }
        assertFails { db.cardPerformanceDao().insertPolicy(policy("p1", "2026-12").copy(cardId = "ghost")) }
    }
}
