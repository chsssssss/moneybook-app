package io.github.chsssssss.moneybook.feature.asset.domain.model

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.domain.service.AssetAccountingEngine
import io.github.chsssssss.moneybook.testing.LedgerFixtures.DAY
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountOverviewTest {
    @Test
    fun groupsActiveAccountsByTypeInDeclarationOrder() {
        val accounts = listOf(
            account("saving", AccountType.INSTALLMENT_SAVINGS, initialBalance = 300).copy(sortOrder = 0),
            account("bank2", AccountType.BANK, initialBalance = 20).copy(sortOrder = 2),
            account("cash", AccountType.CASH, initialBalance = 5).copy(sortOrder = 3),
            account("bank1", AccountType.BANK, initialBalance = 10).copy(sortOrder = 1),
        )
        val overview = AccountOverview.of(accounts, AssetAccountingEngine.summarize(accounts, emptyList(), DAY))

        assertEquals(
            listOf(AccountType.CASH, AccountType.BANK, AccountType.INSTALLMENT_SAVINGS),
            overview.groups.map { it.type },
        )
        assertEquals(listOf("bank1", "bank2"), overview.groups[1].accounts.map { it.account.id })
        assertEquals(30L, overview.groups[1].total)
    }

    @Test
    fun balancesComeFromTransactions() {
        val accounts = listOf(account("a", initialBalance = 1_000), account("b"))
        val transactions = listOf(
            income("a", 500),
            expense(PaymentMethod.Account("a"), 200),
            transfer("a", "b", 300),
        )
        val overview = AccountOverview.of(accounts, AssetAccountingEngine.summarize(accounts, transactions, DAY))

        assertEquals(1_000L, overview.balanceOf("a"))
        assertEquals(300L, overview.balanceOf("b"))
        assertEquals(1_300L, overview.totalAssets)
        assertEquals(1_300L, overview.netWorth)
    }

    @Test
    fun inactiveAccountsAreListedSeparatelyButStillCountInTotal() {
        val accounts = listOf(account("a", initialBalance = 100), account("old", initialBalance = 50, isActive = false))
        val overview = AccountOverview.of(accounts, AssetAccountingEngine.summarize(accounts, emptyList(), DAY))

        assertEquals(listOf("a"), overview.groups.flatMap { g -> g.accounts.map { it.account.id } })
        assertEquals(listOf("old"), overview.inactive.map { it.account.id })
        assertEquals(150L, overview.totalAssets)
    }

    @Test
    fun emptyWhenNoAccounts() {
        val overview = AccountOverview.of(emptyList(), AssetAccountingEngine.summarize(emptyList(), emptyList(), DAY))
        assertTrue(overview.isEmpty)
        assertEquals(0L, overview.netWorth)
    }

    private fun balanceUnset(accounts: List<Account>, transactions: List<Transaction> = emptyList(), adjusted: Set<String> = emptySet()) =
        AccountOverview.of(accounts, AssetAccountingEngine.summarize(accounts, transactions, DAY), adjusted).balanceUnset?.id

    @Test
    fun balanceUnsetPointsToFirstAccountWithoutBalance() {
        val spent = expense(PaymentMethod.Account("a"), 4_500)
        assertEquals("a", balanceUnset(listOf(account("a"))))
        assertEquals("a", balanceUnset(listOf(account("a")), listOf(spent)))
        assertEquals("b", balanceUnset(listOf(account("a", initialBalance = 1_000), account("b"))))
    }

    @Test
    fun balanceUnsetIsNullOnceBalanceIsKnown() {
        val spent = expense(PaymentMethod.Account("a"), 4_500)
        assertNull(balanceUnset(listOf(account("a", initialBalance = 1_000)), listOf(spent)))
        assertNull(balanceUnset(listOf(account("a")), listOf(spent), adjusted = setOf("a")))
        assertNull(balanceUnset(listOf(account("a")), listOf(income("a", 500))))
        assertNull(balanceUnset(listOf(account("s", AccountType.INSTALLMENT_SAVINGS), account("old", isActive = false))))
        assertNull(balanceUnset(emptyList()))
    }
}
