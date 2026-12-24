package io.github.chsssssss.moneybook.feature.card.domain

import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.card.data.repository.RoomCardRepository
import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardItem
import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardNames
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.usecase.CardInput
import io.github.chsssssss.moneybook.feature.card.domain.usecase.EnsureDefaultCardsUseCase
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardResult
import io.github.chsssssss.moneybook.feature.card.domain.usecase.SaveCardUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCardRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** 처음 설치 때 기본 통장·체크카드·신용카드 시드: 내용, 멱등, 기존 데이터 보존, 실제 DB FK. */
class EnsureDefaultCardsUseCaseTest {
    private val names = DefaultCardNames { item ->
        when (item) {
            DefaultCardItem.BANK_ACCOUNT -> "내 통장"
            DefaultCardItem.CHECK_CARD -> "체크카드"
            DefaultCardItem.CREDIT_CARD -> "신용카드"
        }
    }
    private val clock = FixedClock(T0)

    private fun useCase(accounts: FakeAccountRepository, cards: FakeCardRepository) =
        EnsureDefaultCardsUseCase(accounts, cards, names, FakeTransactionRunner(), clock)

    @Test
    fun firstRunAddsBankCheckAndCreditCard() = runTest {
        val accounts = FakeAccountRepository()
        val cards = FakeCardRepository()

        assertTrue(useCase(accounts, cards)())

        val bank = accounts.getAccounts().single()
        assertEquals(DefaultCardItem.BANK_ACCOUNT.id, bank.id)
        assertEquals("내 통장", bank.name)
        assertEquals(AccountType.BANK, bank.type)
        assertEquals(0L, bank.initialBalance)
        assertTrue(bank.isActive)

        val (check, credit) = cards.getCards()
        assertEquals(CardKind.CHECK, check.kind)
        assertEquals("체크카드", check.name)
        assertEquals(bank.id, check.linkedAccountId)
        assertEquals(CardKind.CREDIT, credit.kind)
        assertEquals("신용카드", credit.name)
        assertEquals(bank.id, credit.linkedAccountId)
        // 결제일·실적 조건은 추측하지 않는다.
        assertNull(credit.billingCycle)
        assertNull(credit.catalogCardId)
        assertTrue(cards.policiesOf(credit.id).isEmpty())
    }

    @Test
    fun runningTwiceDoesNotDuplicate() = runTest {
        val accounts = FakeAccountRepository()
        val cards = FakeCardRepository()
        val seed = useCase(accounts, cards)

        assertTrue(seed())
        assertFalse(seed())

        assertEquals(1, accounts.getAccounts().size)
        assertEquals(2, cards.getCards().size)
    }

    @Test
    fun existingAccountSkipsSeed() = runTest {
        val accounts = FakeAccountRepository(listOf(account("mine", AccountType.CASH)))
        val cards = FakeCardRepository()

        assertFalse(useCase(accounts, cards)())

        assertEquals(listOf("mine"), accounts.getAccounts().map { it.id })
        assertTrue(cards.getCards().isEmpty())
    }

    @Test
    fun existingInactiveCardSkipsSeed() = runTest {
        val accounts = FakeAccountRepository()
        val card = UserCard("mine", "내 카드", CardKind.CREDIT, null, null, null, isActive = false, 0, T0, T0)
        val cards = FakeCardRepository(listOf(card))

        assertFalse(useCase(accounts, cards)())

        assertTrue(accounts.getAccounts().isEmpty())
        assertEquals(listOf(card), cards.getCards())
    }

    @Test
    fun seededCheckCardPassesCardValidation() = runTest {
        val accounts = FakeAccountRepository()
        val cards = FakeCardRepository()
        useCase(accounts, cards)()

        val save = SaveCardUseCase(cards, accounts, FakeTransactionRunner(), IdGenerator { "new" }, clock, TimeZone.UTC)
        val result = save(
            CardInput(
                id = DefaultCardItem.CHECK_CARD.id,
                name = "생활비 체크",
                kind = CardKind.CHECK,
                linkedAccountId = DefaultCardItem.BANK_ACCOUNT.id,
                billingStartDay = null,
                paymentDay = null,
            ),
        )

        assertEquals(SaveCardResult.Saved(DefaultCardItem.CHECK_CARD.id), result)
    }

    @Test
    fun seedSatisfiesForeignKeysInRoom() = runTest {
        val db = createTestDatabase()
        try {
            val accounts = RoomAccountRepository(db.accountDao())
            val cards = RoomCardRepository(db.userCardDao(), db.cardPerformanceDao(), IdGenerator { "id" }, clock)
            val seed = EnsureDefaultCardsUseCase(accounts, cards, names, RoomTransactionRunner(db), clock)

            assertTrue(seed())
            assertFalse(seed())

            assertEquals(listOf(DefaultCardItem.BANK_ACCOUNT.id), accounts.getAccounts().map { it.id })
            assertEquals(
                listOf(DefaultCardItem.CHECK_CARD.id, DefaultCardItem.CREDIT_CARD.id),
                cards.getCards().map { it.id },
            )
        } finally {
            db.close()
        }
    }
}
