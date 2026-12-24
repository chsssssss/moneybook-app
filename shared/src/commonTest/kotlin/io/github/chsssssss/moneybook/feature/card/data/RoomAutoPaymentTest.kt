package io.github.chsssssss.moneybook.feature.card.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.card.data.repository.RoomCardRepository
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.RecordDueCardPaymentsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SetCardActiveUseCase
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** 실제 DB(인메모리)에서 카드 저장·자동 상환 기록·삭제가 함께 동작하는지 확인한다(ACCOUNTING_RULES 5.6). */
class RoomAutoPaymentTest {
    private lateinit var db: AppDatabase
    private lateinit var accounts: RoomAccountRepository
    private lateinit var cards: RoomCardRepository
    private lateinit var transactions: RoomTransactionRepository
    private lateinit var saveCard: SaveCardUseCase
    private lateinit var setActive: SetCardActiveUseCase
    private lateinit var record: RecordDueCardPaymentsUseCase
    private val clock = FixedClock(T0)

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        var seq = 0
        val ids = IdGenerator { "id-${++seq}" }
        val runner = RoomTransactionRunner(db)
        accounts = RoomAccountRepository(db.accountDao())
        cards = RoomCardRepository(db.userCardDao(), db.cardPerformanceDao(), ids, clock)
        transactions = RoomTransactionRepository(db.ledgerTransactionDao())
        saveCard = SaveCardUseCase(cards, accounts, runner, ids, clock, TimeZone.UTC)
        setActive = SetCardActiveUseCase(cards, clock, TimeZone.UTC)
        record = RecordDueCardPaymentsUseCase(cards, transactions, accounts, runner, ids, clock, TimeZone.UTC)
        accounts.insert(account("bank"))
        RoomCategoryRepository(db.categoryDao()).insert(category("food", CategoryType.EXPENSE))
        today(2026, 11, 20)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun today(year: Int, month: Int, day: Int) {
        clock.current = LocalDate(year, month, day).atStartOfDayIn(TimeZone.UTC)
    }

    private fun input(id: String? = null, payment: Int? = 14, accountId: String? = "bank", auto: Boolean = true) =
        CardInput(id, "가상 신용카드", CardKind.CREDIT, accountId, payment?.let { 1 }, payment, autoPayment = auto)

    private suspend fun save(input: CardInput): String = assertIs<SaveCardResult.Saved>(saveCard(input)).cardId

    private suspend fun spend(cardId: String, amount: Long, date: LocalDate) =
        transactions.insert(expense(PaymentMethod.CreditCard(cardId), amount, date))

    private suspend fun payments(cardId: String) = transactions.getByCard(cardId).filterIsInstance<Transaction.CardPayment>()

    @Test
    fun recordsOnceAndDoesNotRecreateDeletedPayment() = runTest {
        val id = save(input())
        spend(id, 50_000, LocalDate(2026, 11, 5))

        assertEquals(0, record())
        today(2026, 12, 16)
        assertEquals(1, record())
        val payment = payments(id).single()
        assertEquals(50_000L, payment.amount)
        assertEquals(LocalDate(2026, 12, 14), payment.date)
        assertEquals("bank", payment.accountId)
        assertEquals(LocalDate(2026, 12, 14), cards.findById(id)!!.autoPaidThrough)

        assertEquals(0, record())
        transactions.delete(payment.id)
        assertEquals(0, record())
        assertEquals(emptyList(), payments(id))
    }

    @Test
    fun cardFromBeforeUpdateStartsTodayWithoutBackfill() = runTest {
        val id = save(input())
        cards.update(cards.findById(id)!!.copy(autoPaidThrough = null)) // v10 마이그레이션 직후 상태
        spend(id, 50_000, LocalDate(2026, 11, 5))
        today(2026, 12, 20)

        assertEquals(0, record())
        assertEquals(LocalDate(2026, 12, 20), cards.findById(id)!!.autoPaidThrough)

        spend(id, 7_000, LocalDate(2026, 12, 5))
        today(2027, 1, 14)
        assertEquals(1, record())
        assertEquals(7_000L, payments(id).single().amount)
    }

    @Test
    fun turningBackOnOrChangingCycleRestartsFromToday() = runTest {
        val id = save(input(auto = false))
        spend(id, 50_000, LocalDate(2026, 11, 5))
        assertNull(cards.findById(id)!!.autoPaidThrough)
        today(2026, 12, 16)
        assertEquals(0, record())

        save(input(id))
        assertEquals(LocalDate(2026, 12, 16), cards.findById(id)!!.autoPaidThrough)
        assertEquals(0, record())

        today(2026, 12, 18)
        save(input(id).copy(name = "새 이름"))
        assertEquals(LocalDate(2026, 12, 16), cards.findById(id)!!.autoPaidThrough) // 이름만 바꾸면 그대로
        save(input(id, payment = 15))
        assertEquals(LocalDate(2026, 12, 18), cards.findById(id)!!.autoPaidThrough)
        assertEquals(0, record())
    }

    @Test
    fun reactivatedCardStartsFromToday() = runTest {
        val id = save(input())
        spend(id, 50_000, LocalDate(2026, 11, 5))
        setActive(id, false)
        today(2026, 12, 16)
        assertEquals(0, record())

        setActive(id, true)
        assertEquals(0, record())
        assertEquals(LocalDate(2026, 12, 16), cards.findById(id)!!.autoPaidThrough)
    }

    @Test
    fun inactiveAccountWaitsAndFillsLater() = runTest {
        val id = save(input())
        spend(id, 50_000, LocalDate(2026, 11, 5))
        accounts.update(accounts.findById("bank")!!.copy(isActive = false))
        today(2026, 12, 16)
        assertEquals(0, record())
        assertEquals(LocalDate(2026, 11, 20), cards.findById(id)!!.autoPaidThrough)

        accounts.update(accounts.findById("bank")!!.copy(isActive = true))
        assertEquals(1, record())
        assertEquals(LocalDate(2026, 12, 14), payments(id).single().date)
    }

    @Test
    fun cardWithoutAccountOrPaymentDayIsSkipped() = runTest {
        val noDay = save(input(payment = null))
        val noAccount = save(input(accountId = null))
        spend(noDay, 50_000, LocalDate(2026, 11, 5))
        spend(noAccount, 50_000, LocalDate(2026, 11, 5))
        today(2026, 12, 16)

        assertEquals(0, record())
        assertNull(cards.findById(noDay)!!.autoPaidThrough)
        assertNull(cards.findById(noAccount)!!.autoPaidThrough)
    }
}
