package io.github.chsssssss.moneybook.feature.asset.presentation

import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.feature.asset.domain.usecase.ObserveAccountOverviewUseCase
import io.github.chsssssss.moneybook.feature.savings.domain.model.InterestMethod
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsStatus
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsTerms
import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsType
import io.github.chsssssss.moneybook.feature.savings.domain.model.TaxType
import io.github.chsssssss.moneybook.feature.savings.domain.usecase.ObserveSavingsProductsUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeSavingsRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class AssetViewModelTest {
    private val accounts = FakeAccountRepository(
        listOf(
            account("bank"),
            account("sav", AccountType.INSTALLMENT_SAVINGS),
            account("dep", AccountType.FIXED_DEPOSIT),
        ),
    )
    private val savings = FakeSavingsRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun product(id: String, accountId: String, maturity: LocalDate, status: SavingsStatus) = SavingsProduct(
        id = id,
        accountId = accountId,
        institution = "가상은행",
        terms = SavingsTerms(
            type = SavingsType.INSTALLMENT_SAVINGS,
            initialAmount = 0,
            monthlyAmount = 100_000,
            paymentDay = 5,
            startDate = LocalDate(2026, 1, 5),
            maturityDate = maturity,
            annualRateBp = 300,
            interestMethod = InterestMethod.SIMPLE,
            taxType = TaxType.GENERAL,
        ),
        withdrawalAccountId = "bank",
        maturityAccountId = "bank",
        recurringRuleId = null,
        status = status,
        createdAt = T0,
        updatedAt = T0,
    )

    @Test
    fun showsMaturityOnlyForActiveSavingsAccounts() = runTest {
        savings.insert(product("p1", "sav", LocalDate(2027, 6, 30), SavingsStatus.ACTIVE))
        savings.insert(product("p2", "dep", LocalDate(2026, 6, 30), SavingsStatus.MATURED))
        val vm = AssetViewModel(
            ObserveAccountOverviewUseCase(accounts, FakeTransactionRepository(), FixedClock(T0), TimeZone.UTC),
            ObserveSavingsProductsUseCase(savings),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(mapOf("sav" to LocalDate(2027, 6, 30)), vm.uiState.value.maturities)
    }

    @Test
    fun balanceGuideDisappearsAfterAdjustment() = runTest {
        val transactions = FakeTransactionRepository()
        val vm = AssetViewModel(
            ObserveAccountOverviewUseCase(accounts, transactions, FixedClock(T0), TimeZone.UTC),
            ObserveSavingsProductsUseCase(savings),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals("bank", vm.uiState.value.overview?.balanceUnset?.id)

        transactions.insert(adjustment("bank", AdjustmentDirection.DECREASE, 1))

        assertNull(vm.uiState.value.overview?.balanceUnset)
    }
}
