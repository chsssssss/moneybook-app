package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.CategoryType.EXPENSE
import io.github.chsssssss.moneybook.core.model.CategoryType.INCOME
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryPayment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntrySuggestion
import io.github.chsssssss.moneybook.feature.ledger.domain.model.UnsupportedEntry
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

class EntrySuggesterTest {
    private fun default(category: DefaultCategory, name: String, isActive: Boolean = true) =
        Category(category.id, name, category.type, isActive, sortOrder = 0, createdAt = T0, updatedAt = T0)

    private val food = DefaultCategory.EXPENSE_FOOD.id
    private val cafe = DefaultCategory.EXPENSE_CAFE.id
    private val categories = listOf(
        default(DefaultCategory.EXPENSE_FOOD, "식비"),
        default(DefaultCategory.EXPENSE_CAFE, "카페·간식"),
        default(DefaultCategory.EXPENSE_TRANSPORT, "교통"),
        default(DefaultCategory.EXPENSE_SHOPPING, "쇼핑"),
        default(DefaultCategory.EXPENSE_HEALTH, "의료·건강", isActive = false),
        default(DefaultCategory.INCOME_SALARY, "급여"),
        default(DefaultCategory.INCOME_INTEREST, "이자·배당"),
        Category("date", "데이트", EXPENSE, true, 0, T0, T0),
    )
    private val bank = account("bank").copy(name = "내 통장")
    private val cash = account("cash", AccountType.CASH).copy(name = "지갑")
    private val credit = FakePaymentCardSource.credit("credit").copy(name = "현대카드 M")
    private val check = FakePaymentCardSource.check("check", "bank").copy(name = "나라사랑")

    private fun suggest(
        text: String,
        history: List<Transaction> = emptyList(),
        cards: List<io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard> = listOf(credit, check),
    ): EntrySuggestion = EntrySuggester(listOf(bank, cash), categories, cards, EntryHistory.from(history))
        .suggest(EntryLineParser.parse(text, DAY, DAY).single())

    private val EntrySuggestion.category get() = categoryIds[type]
    private val EntrySuggestion.payment get() = payments[type]

    @Test
    fun keywordsFindDefaultCategories() {
        assertEquals(food, suggest("점심 12000").category)
        assertEquals(cafe, suggest("스벅 4500").category)
        assertEquals(DefaultCategory.EXPENSE_TRANSPORT.id, suggest("택시 9000").category)
        assertEquals(DefaultCategory.EXPENSE_SHOPPING.id, suggest("쿠팡 9000").category)
        assertEquals(food, suggest("쿠팡이츠 9000").category)
        assertEquals(food, suggest("GS25 역삼점 3200").category)
        assertEquals(cafe, suggest("강남스타벅스 3200").category)
    }

    @Test
    fun unknownOrInactiveCategoryStaysEmpty() {
        assertNull(suggest("모르는말 5000").category)
        assertNull(suggest("병원 5000").category)
        assertNull(suggest("모르는말 5000").payment)
    }

    @Test
    fun writtenCategoryBeatsHistoryAndKeyword() {
        val history = listOf(expense(PaymentMethod.Account("bank"), 1, categoryId = "date").copy(description = "점심"))
        assertEquals("date", suggest("점심 1000", history).category)
        val written = suggest("점심 식비 1000", history)
        assertEquals(food, written.category)
        assertEquals("점심", written.name)
        val part = suggest("강남 카페 1000")
        assertEquals(cafe, part.category)
        assertEquals("강남 카페", part.name)
        assertEquals("데이트", suggest("데이트 1000").name)
    }

    @Test
    fun historyUsesMostRecentlyEnteredTransaction() {
        val old = expense(PaymentMethod.Account("bank"), 1, categoryId = food).copy(description = "GS 칼텍스")
        val recent = expense(PaymentMethod.CreditCard("credit"), 1, categoryId = "date")
            .copy(description = "gs칼텍스", createdAt = T0 + 1.minutes)
        val result = suggest("GS칼텍스 50000", listOf(recent, old))
        assertEquals("date", result.category)
        assertEquals(EntryPayment.Card("credit"), result.payment)
    }

    @Test
    fun inactiveCardFromHistoryIsNotUsed() {
        val history = listOf(expense(PaymentMethod.CreditCard("credit"), 1, categoryId = food).copy(description = "점심"))
        assertNull(suggest("점심 1000", history, cards = listOf(credit.copy(isActive = false))).payment)
    }

    @Test
    fun writtenPaymentIsFoundAndRemovedFromName() {
        listOf("점심 12000 현대카드 M", "점심 현대카드 12000", "현대카드로 점심 12000", "점심 신용카드 12000").forEach {
            val result = suggest(it)
            assertEquals(EntryPayment.Card("credit"), result.payment, it)
            assertEquals("점심", result.name, it)
        }
        assertEquals(EntryPayment.Card("check"), suggest("점심 체크카드 1000").payment)
        assertEquals(EntryPayment.Account("cash"), suggest("점심 현금 1000").payment)
        assertEquals(EntryPayment.Account("bank"), suggest("점심 내통장 1000").payment)
        // 가게 이름이 카드 이름의 앞부분과 같아도 결제수단으로 보지 않는다.
        assertNull(suggest("현대 1000").payment)
    }

    @Test
    fun ambiguousPaymentStaysEmptyEvenWithHistory() {
        val another = FakePaymentCardSource.credit("credit2").copy(name = "현대카드 X")
        val history = listOf(expense(PaymentMethod.Account("bank"), 1, categoryId = food).copy(description = "점심"))
        val result = suggest("점심 현대카드 1000", history, listOf(credit, another))
        assertNull(result.payment)
        assertEquals("점심", result.name)
    }

    @Test
    fun incomeIsReadFromWordsOrPlus() {
        val salary = suggest("월급 300만")
        assertEquals(INCOME, salary.type)
        assertEquals(DefaultCategory.INCOME_SALARY.id, salary.category)
        assertEquals(INCOME, suggest("당근 +20000").type)
        assertEquals(EXPENSE, suggest("월급날 회식 50000").type)
        assertEquals(EXPENSE, suggest("대출 이자 50000").type)
    }

    @Test
    fun incomeNeverUsesCard() {
        assertNull(suggest("월급 300만 현대카드").payment)
        val history = listOf(income("bank", 1).copy(description = "월급"))
        assertEquals(EntryPayment.Account("bank"), suggest("월급 300만", history).payment)
    }

    @Test
    fun refundTransferAndCardPaymentAreNotSaved() {
        assertEquals(UnsupportedEntry.REFUND, suggest("쿠팡 환불 5000").unsupported)
        assertEquals(UnsupportedEntry.TRANSFER, suggest("적금 이체 50만").unsupported)
        assertEquals(UnsupportedEntry.CARD_PAYMENT, suggest("카드값 50만").unsupported)
        assertNull(suggest("점심 5000").unsupported)
    }
}
