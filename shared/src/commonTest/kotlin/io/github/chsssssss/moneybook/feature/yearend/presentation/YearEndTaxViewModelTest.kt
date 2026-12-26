package io.github.chsssssss.moneybook.feature.yearend.presentation

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.model.TaxSavingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.model.YearEndTaxSetting
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.GetYearEndTaxSettingUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxClassificationUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxPurposeReaderUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveTaxReviewUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.ObserveYearEndTaxUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveTaxReceiptUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveYearEndTaxSettingResult
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SaveYearEndTaxSettingUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetCategoryTaxRuleUseCase
import io.github.chsssssss.moneybook.feature.yearend.domain.usecase.SetSubscriptionAccountUseCase
import io.github.chsssssss.moneybook.feature.yearend.presentation.classify.TaxClassifyUiEvent
import io.github.chsssssss.moneybook.feature.yearend.presentation.classify.TaxClassifyViewModel
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.TaxField
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.YearEndTaxSettingArgs
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.YearEndTaxSettingUiEvent
import io.github.chsssssss.moneybook.feature.yearend.presentation.setting.YearEndTaxSettingViewModel
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FakeYearEndTaxRepository
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

/** 비율과 한도는 입력 확인용 임의 값이다. */
@OptIn(ExperimentalCoroutinesApi::class)
class YearEndTaxViewModelTest {
    private val repository = FakeYearEndTaxRepository()
    private val runner = FakeTransactionRunner()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun settingViewModel(year: Int = 2026) = YearEndTaxSettingViewModel(
        YearEndTaxSettingArgs(year), GetYearEndTaxSettingUseCase(repository), SaveYearEndTaxSettingUseCase(repository, runner),
    )

    @Test
    fun newYearStartsBlankAndSavesOnlyEnteredValues() = runTest {
        val vm = settingViewModel()
        assertTrue(vm.uiState.value.values.isEmpty())
        assertFalse(vm.uiState.value.canCopyPrevious)

        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.TOTAL_SALARY, "40,000,000"))
        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.CREDIT_RATE, "12.5"))
        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.DEBIT_RATE, "3"))
        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.DEBIT_RATE, ""))
        assertTrue(vm.uiState.value.hasUnsavedChanges)
        vm.onEvent(YearEndTaxSettingUiEvent.Save)

        assertTrue(vm.uiState.value.isDone)
        assertEquals(YearEndTaxSetting(2026, totalSalary = 40_000_000, creditRateBp = 1_250), repository.findSetting(2026))
    }

    @Test
    fun rateAboveHundredPercentIsRejected() = runTest {
        val vm = settingViewModel()
        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.RENT_RATE, "100.01"))
        vm.onEvent(YearEndTaxSettingUiEvent.Save)
        assertEquals(setOf(TaxField.RENT_RATE), vm.uiState.value.errors)
        assertNull(repository.findSetting(2026))

        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.RENT_RATE, "100"))
        vm.onEvent(YearEndTaxSettingUiEvent.Save)
        assertEquals(10_000, repository.findSetting(2026)?.rentRateBp)
    }

    @Test
    fun copyPreviousFillsWithoutSaving() = runTest {
        val previous = YearEndTaxSetting(
            year = 2025, totalSalary = 1, minimumRateBp = 2, creditRateBp = 3, debitRateBp = 4, transportRateBp = 5,
            cultureRateBp = 6, marketRateBp = 7, baseLimit = 8, extraLimit = 0, subscriptionRateBp = 10,
            subscriptionPaymentLimit = 11, rentRateBp = 12, rentPaymentLimit = 13, leaseLoanRateBp = 14, housingLimit = 15,
        )
        repository.saveSetting(previous)
        val vm = settingViewModel()
        assertTrue(vm.uiState.value.canCopyPrevious)
        vm.onEvent(YearEndTaxSettingUiEvent.CopyPrevious)
        assertNull(repository.findSetting(2026))

        vm.onEvent(YearEndTaxSettingUiEvent.Save)
        assertEquals(previous.copy(year = 2026), repository.findSetting(2026))
    }

    @Test
    fun useCaseRejectsOutOfRangeValues() = runTest {
        val save = SaveYearEndTaxSettingUseCase(repository, runner)
        assertEquals(SaveYearEndTaxSettingResult.Invalid, save(YearEndTaxSetting(2026, creditRateBp = 10_001)))
        assertEquals(SaveYearEndTaxSettingResult.Invalid, save(YearEndTaxSetting(2026, baseLimit = -1)))
        assertEquals(SaveYearEndTaxSettingResult.Saved, save(YearEndTaxSetting(2026, creditRateBp = 0, baseLimit = 0)))
    }

    @Test
    fun movingYearsShowsThatYearsUsage() = runTest {
        val transactions = FakeTransactionRepository(
            listOf(
                expense(PaymentMethod.CreditCard("visa"), 100, LocalDate(2025, 12, 31)),
                expense(PaymentMethod.CreditCard("visa"), 200, LocalDate(2026, 1, 1)),
            ),
        )
        val vm = YearEndTaxViewModel(
            YearEndTaxArgs(2026),
            ObserveYearEndTaxUseCase(transactions, repository, ObserveTaxClassificationUseCase(repository)),
            ObserveTaxReviewUseCase(transactions, ObserveTaxPurposeReaderUseCase(transactions, repository)),
            GetYearEndTaxSettingUseCase(repository),
            SaveTaxReceiptUseCase(repository, runner),
        )
        assertEquals(200, vm.uiState.first { it.summary != null }.summary?.usage?.credit)
        vm.onEvent(YearEndTaxUiEvent.PreviousYear)
        assertEquals(100, vm.uiState.first { it.year == 2025 && it.summary != null }.summary?.usage?.credit)
    }

    private val rentOnly = YearEndTaxSetting(2026, totalSalary = 40_000_000, rentRateBp = 1_000, rentPaymentLimit = 5_000_000)

    private fun rentViewModel(): YearEndTaxViewModel {
        val transactions = FakeTransactionRepository(
            listOf(expense(PaymentMethod.CreditCard("visa"), 1_000_000, LocalDate(2026, 1, 1)).copy(taxTreatment = TaxTreatment.MONTHLY_RENT)),
        )
        return YearEndTaxViewModel(
            YearEndTaxArgs(2026),
            ObserveYearEndTaxUseCase(transactions, repository, ObserveTaxClassificationUseCase(repository)),
            ObserveTaxReviewUseCase(transactions, ObserveTaxPurposeReaderUseCase(transactions, repository)),
            GetYearEndTaxSettingUseCase(repository),
            SaveTaxReceiptUseCase(repository, runner),
        )
    }

    @Test
    fun receiptIsEnteredInPlaceAndKeepsOtherSettings() = runTest {
        repository.saveSetting(rentOnly)
        val vm = rentViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(TaxSavingResult.ReceiptMissing, vm.uiState.value.summary?.taxSaving)

        vm.onEvent(YearEndTaxUiEvent.SavingToggled)
        assertFalse(assertNotNull(vm.uiState.value.saving.form).canSave)
        vm.onEvent(YearEndTaxUiEvent.ReceiptChanged(ReceiptField.DETERMINED_TAX, "0"))
        assertFalse(assertNotNull(vm.uiState.value.saving.form).canSave)
        vm.onEvent(YearEndTaxUiEvent.ReceiptChanged(ReceiptField.RENT_CREDIT, "500,000"))
        vm.onEvent(YearEndTaxUiEvent.ReceiptChanged(ReceiptField.TAXABLE_BASE, "24,000,000"))
        assertTrue(vm.uiState.value.hasUnsavedChanges)
        // 접었다 펴도 입력하던 값이 남는다.
        repeat(2) { vm.onEvent(YearEndTaxUiEvent.SavingToggled) }
        vm.onEvent(YearEndTaxUiEvent.ReceiptSaved)

        val saved = rentOnly.copy(taxableBase = 24_000_000, determinedTax = 0, previousRentCredit = 500_000)
        assertEquals(saved, repository.findSetting(2026))
        assertFalse(vm.uiState.value.hasUnsavedChanges)
        assertEquals(110_000, assertIs<TaxSavingResult.Ready>(vm.uiState.value.summary?.taxSaving).rent)

        vm.onEvent(YearEndTaxUiEvent.ReceiptEditStarted)
        assertEquals("24000000", vm.uiState.value.saving.form?.values?.get(ReceiptField.TAXABLE_BASE))
        vm.onEvent(YearEndTaxUiEvent.PreviousYear)
        assertEquals(TaxSavingUiState(), vm.uiState.value.saving)
    }

    @Test
    fun savingStandardsKeepsReceiptAndCopyPreviousSkipsIt() = runTest {
        val receipt = rentOnly.copy(taxableBase = 1, determinedTax = 2, previousRentCredit = 3)
        repository.saveSetting(receipt)
        val vm = settingViewModel()
        vm.onEvent(YearEndTaxSettingUiEvent.ValueChanged(TaxField.TOTAL_SALARY, "50000000"))
        vm.onEvent(YearEndTaxSettingUiEvent.Save)
        assertEquals(receipt.copy(totalSalary = 50_000_000), repository.findSetting(2026))

        val next = settingViewModel(2027)
        next.onEvent(YearEndTaxSettingUiEvent.CopyPrevious)
        next.onEvent(YearEndTaxSettingUiEvent.Save)
        assertEquals(rentOnly.copy(year = 2027, totalSalary = 50_000_000), repository.findSetting(2027))
    }

    @Test
    fun classifySavesRulesAndSubscriptionAccounts() = runTest {
        val vm = TaxClassifyViewModel(
            ObserveLedgerReferenceDataUseCase(
                FakeAccountRepository(listOf(account("housing"), account("closed", isActive = false))),
                FakeCategoryRepository(listOf(category("bus", CategoryType.EXPENSE), category("salary", CategoryType.INCOME))),
                FakeTransactionRepository(),
            ),
            ObserveTaxClassificationUseCase(repository),
            SetCategoryTaxRuleUseCase(repository, runner),
            SetSubscriptionAccountUseCase(repository, runner),
        )
        val initial = vm.uiState.first { !it.isLoading }
        assertEquals(listOf("bus"), initial.categories.map { it.id })
        assertEquals(listOf("housing"), initial.accounts.map { it.id })

        vm.onEvent(TaxClassifyUiEvent.CategoryRuleSelected("bus", TaxTreatment.PUBLIC_TRANSPORT))
        vm.onEvent(TaxClassifyUiEvent.SubscriptionAccountChanged("housing", true))
        assertEquals(mapOf("bus" to TaxTreatment.PUBLIC_TRANSPORT), repository.rules.value)
        assertEquals(setOf("housing"), repository.accounts.value)

        vm.onEvent(TaxClassifyUiEvent.CategoryRuleSelected("bus", null))
        vm.onEvent(TaxClassifyUiEvent.SubscriptionAccountChanged("housing", false))
        assertTrue(repository.rules.value.isEmpty() && repository.accounts.value.isEmpty())
    }
}
