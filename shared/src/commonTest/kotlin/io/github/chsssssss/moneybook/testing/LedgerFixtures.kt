package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CardRef
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** 도메인 테스트용 거래·계좌 생성 도우미. 날짜 기본값은 2026-12-16. */
object LedgerFixtures {
    val T0: Instant = Instant.fromEpochMilliseconds(1_797_465_600_000)
    val DAY: LocalDate = LocalDate(2026, 12, 16)

    private var seq = 0
    private fun nextId(prefix: String) = "$prefix-${++seq}"

    fun account(
        id: String,
        type: AccountType = AccountType.BANK,
        initialBalance: Long = 0,
        isActive: Boolean = true,
    ) = Account(id, id, type, initialBalance, isActive, sortOrder = 0, createdAt = T0, updatedAt = T0)

    fun category(id: String, type: CategoryType, isActive: Boolean = true) =
        Category(id, id, type, isActive, sortOrder = 0, createdAt = T0, updatedAt = T0)

    fun card(id: String, kind: CardKind, isActive: Boolean = true) = CardRef(id, kind, isActive)

    fun income(accountId: String, amount: Long, date: LocalDate = DAY, categoryId: String = "salary", id: String = nextId("in")) =
        Transaction.Income(id, amount, date, accountId, categoryId, createdAt = T0, updatedAt = T0)

    fun expense(payment: PaymentMethod, amount: Long, date: LocalDate = DAY, categoryId: String = "food", id: String = nextId("ex")) =
        Transaction.Expense(id, amount, date, payment, categoryId, createdAt = T0, updatedAt = T0)

    fun transfer(from: String, to: String, amount: Long, date: LocalDate = DAY, id: String = nextId("tr")) =
        Transaction.Transfer(id, amount, date, from, to, createdAt = T0, updatedAt = T0)

    fun refund(original: Transaction.Expense, amount: Long, date: LocalDate = original.date, id: String = nextId("rf")) =
        Transaction.Refund(id, amount, date, original.id, original.payment, original.categoryId, createdAt = T0, updatedAt = T0)

    fun cardPayment(accountId: String, cardId: String, amount: Long, date: LocalDate = DAY, id: String = nextId("cp")) =
        Transaction.CardPayment(id, amount, date, accountId, cardId, createdAt = T0, updatedAt = T0)

    fun adjustment(accountId: String, direction: AdjustmentDirection, amount: Long, date: LocalDate = DAY, id: String = nextId("adj")) =
        Transaction.BalanceAdjustment(id, amount, date, accountId, direction, createdAt = T0, updatedAt = T0)
}
