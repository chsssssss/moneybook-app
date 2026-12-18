package io.github.chsssssss.moneybook.feature.ledger.data

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.CorruptTransactionException
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toEntity
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class TransactionMapperTest {
    @Test
    fun everyTypeRoundTrips() {
        val credit = expense(PaymentMethod.CreditCard("credit"), 90_000)
        val all = listOf(
            income("bank", 3_000_000),
            expense(PaymentMethod.Account("cash"), 12_000),
            expense(PaymentMethod.CheckCard("check", "bank"), 8_000),
            credit,
            transfer("bank", "savings", 500_000),
            refund(credit, 30_000),
            cardPayment("bank", "credit", 100_000),
            adjustment("bank", AdjustmentDirection.DECREASE, 700),
            income("bank", 10_000).copy(excludedFromStats = true),
            credit.copy(excludedFromStats = true),
            refund(credit, 1_000).copy(excludedFromStats = true),
        )
        all.forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    @Test
    fun columnsFollowTypeTable() {
        val entity = expense(PaymentMethod.CheckCard("check", "bank"), 8_000).toEntity()
        assertEquals("EXPENSE", entity.type)
        assertEquals("CHECK_CARD", entity.paymentMethod)
        assertEquals("bank", entity.accountId)
        assertEquals("check", entity.cardId)
        assertNull(entity.destinationAccountId)
        assertNull(entity.direction)

        val tr = transfer("bank", "savings", 1).toEntity()
        assertEquals("bank", tr.accountId)
        assertEquals("savings", tr.destinationAccountId)
        assertNull(tr.paymentMethod)
    }

    @Test
    fun corruptRowIsRejected() {
        val broken = income("bank", 1_000).toEntity().copy(accountId = null)
        assertFailsWith<CorruptTransactionException> { broken.toDomain() }
        val unknownType = income("bank", 1_000).toEntity().copy(type = "GIFT")
        assertFailsWith<CorruptTransactionException> { unknownType.toDomain() }
    }
}
