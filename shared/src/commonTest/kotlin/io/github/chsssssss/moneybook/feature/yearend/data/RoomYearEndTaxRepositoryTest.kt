package io.github.chsssssss.moneybook.feature.yearend.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.feature.yearend.data.repository.RoomYearEndTaxRepository
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Room 연말정산 저장소: 빈칸(NULL) 왕복, 연결 바꾸기·지우기, FK, 거래의 종류 저장. 비율은 임의 값이다. */
class RoomYearEndTaxRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomYearEndTaxRepository

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        RoomAccountRepository(db.accountDao()).insert(account("bank"))
        RoomCategoryRepository(db.categoryDao()).insert(category("bus", CategoryType.EXPENSE))
        repository = RoomYearEndTaxRepository(db.yearEndTaxDao(), FixedClock(T0))
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun settingRoundTripsAndUpdatesInPlace() = runTest {
        assertNull(repository.findSetting(2026))
        val partial = YearEndTaxSetting(2026, totalSalary = 40_000_000, creditRateBp = 1_000)
        repository.saveSetting(partial)
        assertEquals(partial, repository.observeSetting(2026).first())

        val changed = YearEndTaxSetting(
            2026, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18,
        )
        repository.saveSetting(changed)
        assertEquals(changed, repository.findSetting(2026))
        assertNull(repository.findSetting(2025))
    }

    @Test
    fun rulesAndAccountsCanBeSetChangedAndCleared() = runTest {
        repository.setCategoryRule("bus", TaxTreatment.CULTURE)
        repository.setCategoryRule("bus", TaxTreatment.PUBLIC_TRANSPORT)
        assertEquals(mapOf("bus" to TaxTreatment.PUBLIC_TRANSPORT), repository.observeCategoryRules().first())
        repository.setCategoryRule("bus", null)
        assertEquals(emptyMap(), repository.observeCategoryRules().first())

        repository.setSubscriptionAccount("bank", true)
        repository.setSubscriptionAccount("bank", true)
        assertEquals(setOf("bank"), repository.observeSubscriptionAccounts().first())
        repository.setSubscriptionAccount("bank", false)
        assertEquals(emptySet(), repository.observeSubscriptionAccounts().first())
    }

    @Test
    fun unknownReferencesAreRejected() = runTest {
        assertFails { repository.setCategoryRule("ghost", TaxTreatment.CULTURE) }
        assertFails { repository.setSubscriptionAccount("ghost", true) }
    }

    @Test
    fun refundTreatmentFollowsOriginal() = runTest {
        val transactions = RoomTransactionRepository(db.ledgerTransactionDao())
        val original = expense(PaymentMethod.Account("bank"), 5_000, categoryId = "bus", id = "t")
        transactions.insert(original)
        transactions.insert(refund(original, 1_000, id = "r"))
        transactions.update(original.copy(taxTreatment = TaxTreatment.GENERAL))
        transactions.setRefundsTaxTreatment("t", TaxTreatment.GENERAL)
        assertEquals(TaxTreatment.GENERAL, (transactions.findById("t") as Transaction.Expense).taxTreatment)
        assertEquals(TaxTreatment.GENERAL, (transactions.findById("r") as Transaction.Refund).taxTreatment)
    }
}
