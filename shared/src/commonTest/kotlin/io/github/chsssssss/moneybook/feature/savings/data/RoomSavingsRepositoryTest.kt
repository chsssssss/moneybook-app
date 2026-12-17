package io.github.chsssssss.moneybook.feature.savings.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.feature.asset.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.savings.data.repository.RoomSavingsRepository
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

/** Room 예적금 저장소: 매핑 왕복, 납입일 null 처리, 계좌당 하나, 상태 변경. 금리는 계산 확인용 임의 값이다. */
class RoomSavingsRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomSavingsRepository

    private val installment = SavingsProduct(
        id = "p1",
        accountId = "sav",
        institution = "가상은행",
        terms = SavingsTerms(
            type = SavingsType.INSTALLMENT_SAVINGS,
            initialAmount = 500_000,
            monthlyAmount = 500_000,
            paymentDay = 5,
            startDate = LocalDate(2026, 1, 5),
            maturityDate = LocalDate(2027, 1, 5),
            annualRateBp = 300,
            interestMethod = InterestMethod.SIMPLE,
            taxType = TaxType.GENERAL,
        ),
        withdrawalAccountId = "bank",
        maturityAccountId = "bank",
        recurringRuleId = null,
        status = SavingsStatus.ACTIVE,
        createdAt = T0,
        updatedAt = T0,
    )

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        db.accountDao().insert(account("bank", AccountType.BANK).toEntity())
        db.accountDao().insert(account("sav", AccountType.INSTALLMENT_SAVINGS).toEntity())
        db.accountDao().insert(account("dep", AccountType.FIXED_DEPOSIT).toEntity())
        repository = RoomSavingsRepository(db.savingsProductDao())
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun roundTripsProduct() = runTest {
        repository.insert(installment)

        assertEquals(installment, repository.findById("p1"))
        assertEquals(installment, repository.findByAccountId("sav"))
        assertNull(repository.findByAccountId("bank"))
    }

    @Test
    fun paymentDayIsNotStoredWithoutMonthlyAmount() = runTest {
        val deposit = installment.copy(
            id = "p2",
            accountId = "dep",
            terms = installment.terms.copy(type = SavingsType.FIXED_DEPOSIT, monthlyAmount = 0, paymentDay = 5),
            withdrawalAccountId = null,
            maturityAccountId = null,
        )
        repository.insert(deposit)

        assertNull(db.savingsProductDao().findById("p2")?.paymentDay)
        assertEquals(0, repository.findById("p2")?.terms?.paymentDay)
    }

    @Test
    fun onlyOneProductPerAccount() = runTest {
        repository.insert(installment)
        assertFails { repository.insert(installment.copy(id = "p3")) }
    }

    @Test
    fun observeOrdersByMaturityAndReflectsStatus() = runTest {
        repository.insert(installment)
        val deposit = installment.copy(
            id = "p2",
            accountId = "dep",
            terms = installment.terms.copy(maturityDate = LocalDate(2026, 7, 5)),
        )
        repository.insert(deposit)
        repository.update(installment.copy(status = SavingsStatus.TERMINATED))

        val all = repository.observeAll().first()
        assertEquals(listOf("p2", "p1"), all.map { it.id })
        assertEquals(SavingsStatus.TERMINATED, all.last().status)
    }
}
