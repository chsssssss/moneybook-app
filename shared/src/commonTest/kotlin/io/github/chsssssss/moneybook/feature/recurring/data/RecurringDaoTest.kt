package io.github.chsssssss.moneybook.feature.recurring.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.asset.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.recurring.data.local.RecurringRuleEntity
import io.github.chsssssss.moneybook.feature.recurring.data.local.ScheduledTransactionEntity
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
import kotlinx.datetime.LocalDate

/** v3 테이블의 DAO 동작: 멱등 실체화, 기간 조회, 상태 갱신. */
class RecurringDaoTest {
    private lateinit var db: AppDatabase

    private val rule = RecurringRuleEntity(
        id = "rent",
        name = "월세",
        kind = "FIXED_EXPENSE",
        transactionType = "EXPENSE",
        amount = 500_000,
        isVariableAmount = false,
        frequency = "MONTHLY",
        repeatInterval = 1,
        startDate = LocalDate(2027, 1, 31),
        endDate = null,
        paymentMethod = "ACCOUNT",
        accountId = "bank",
        destinationAccountId = null,
        cardId = null,
        categoryId = null,
        autoConfirm = false,
        status = "ACTIVE",
        trialEndDate = null,
        previousRuleId = null,
        memo = "",
        createdAt = T0,
        updatedAt = T0,
    )

    private fun scheduled(index: Int, date: LocalDate, id: String = "rent-$index") = ScheduledTransactionEntity(
        id = id,
        ruleId = "rent",
        occurrenceIndex = index,
        date = date,
        amount = 500_000,
        status = "PENDING",
        isModified = false,
        transactionId = null,
        createdAt = T0,
        updatedAt = T0,
    )

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        db.accountDao().insert(account("bank", AccountType.BANK).toEntity())
        db.recurringRuleDao().insert(rule)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertMissingIsIdempotentPerOccurrence() = runTest {
        val dao = db.scheduledTransactionDao()
        val first = dao.insertMissing(listOf(scheduled(0, LocalDate(2027, 1, 31)), scheduled(1, LocalDate(2027, 2, 28))))
        assertEquals(2, first.count { it != -1L })

        // 같은 회차를 다른 ID로 다시 넣어도 무시되고, 새 회차만 들어간다
        val second = dao.insertMissing(
            listOf(scheduled(1, LocalDate(2027, 2, 28), id = "other"), scheduled(2, LocalDate(2027, 3, 31))),
        )
        assertEquals(listOf(-1L), second.filter { it == -1L })
        assertEquals(listOf("rent-0", "rent-1", "rent-2"), dao.findByRule("rent").map { it.id })
    }

    @Test
    fun observeBetweenFiltersByDateAndUpdateChangesStatus() = runTest {
        val dao = db.scheduledTransactionDao()
        dao.insertMissing((0..3).map { scheduled(it, LocalDate(2027, 1 + it, 1)) })
        assertEquals(listOf(1, 2), dao.observeBetween(LocalDate(2027, 2, 1), LocalDate(2027, 3, 31)).first().map { it.occurrenceIndex })

        dao.update(dao.findById("rent-1")!!.copy(status = "SKIPPED", updatedAt = T0))
        assertEquals("SKIPPED", dao.findById("rent-1")?.status)
        assertEquals(listOf("rent"), db.recurringRuleDao().findActive().map { it.id })
    }

    @Test
    fun observeLinkedReturnsOnlyConfirmedOccurrences() = runTest {
        val dao = db.scheduledTransactionDao()
        db.categoryDao().insert(category("food", CategoryType.EXPENSE).toEntity())
        db.ledgerTransactionDao().insert(expense(PaymentMethod.Account("bank"), 500_000, LocalDate(2027, 1, 31), id = "tx-0").toEntity())
        dao.insertMissing((0..1).map { scheduled(it, LocalDate(2027, 1 + it, 28)) })
        dao.update(dao.findById("rent-0")!!.copy(status = "CONFIRMED", transactionId = "tx-0", updatedAt = T0))

        assertEquals(listOf("rent-0" to "tx-0"), dao.observeLinked().first().map { it.id to it.transactionId })
    }

    @Test
    fun ruleReferencingMissingAccountIsRejected() = runTest {
        assertFails { db.recurringRuleDao().insert(rule.copy(id = "ghost", accountId = "nope")) }
    }
}
