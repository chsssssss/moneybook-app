package io.github.chsssssss.moneybook.feature.ledger.presentation

import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.model.DefaultCategory
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryPayment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureLine
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveMultiEntryReaderUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ReadCaptureUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionsUseCase
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.CaptureStatus
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntryUiEvent
import io.github.chsssssss.moneybook.feature.ledger.presentation.multi.MultiEntryViewModel
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCaptureTextSource
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FakeTransactionRunner
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

@OptIn(ExperimentalCoroutinesApi::class)
class MultiEntryViewModelTest {
    private val clock = FixedClock(T0)
    private val today = clock.todayIn(TimeZone.UTC)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository(listOf(account("bank")))
    private val food = DefaultCategory.EXPENSE_FOOD.id
    private val categories = FakeCategoryRepository(
        listOf(
            Category(food, "식비", CategoryType.EXPENSE, true, 0, T0, T0),
            category("etc", CategoryType.EXPENSE),
            category("salary", CategoryType.INCOME),
        ),
    )
    private val cards = FakePaymentCardSource(listOf(FakePaymentCardSource.credit("visa")))
    private val capture = FakeCaptureTextSource()
    private var seq = 0

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(date: LocalDate? = null): MultiEntryViewModel {
        val getToday = GetTodayUseCase(clock, TimeZone.UTC)
        val save = SaveTransactionUseCase(transactions, accounts, categories, FakeTransactionRunner()) { cards.refs() }
        return MultiEntryViewModel(
            getToday,
            ObserveMultiEntryReaderUseCase(ObserveLedgerReferenceDataUseCase(accounts, categories, transactions, cards), transactions, getToday),
            SubmitTransactionsUseCase(SubmitTransactionUseCase(transactions, save, { "tx-${++seq}" }, clock, cards), FakeTransactionRunner()),
            ReadCaptureUseCase(capture, getToday),
        ).also { it.onEvent(MultiEntryUiEvent.Opened(date)) }
    }

    private val MultiEntryViewModel.state get() = uiState.value
    private fun MultiEntryViewModel.type(text: String) = onEvent(MultiEntryUiEvent.TextChanged(text))

    @Test
    fun completeLinesAreSavedTogetherAndSheetCloses() = runTest {
        val vm = viewModel(date = LocalDate(2026, 12, 1))
        vm.type("점심 12000 visa\n오늘 저녁 9000 bank")
        assertTrue(vm.state.canSave)

        vm.onEvent(MultiEntryUiEvent.Save)

        val saved = transactions.state.value.values.filterIsInstance<Transaction.Expense>().associateBy { it.description }
        assertEquals(PaymentMethod.CreditCard("visa"), saved.getValue("점심").payment)
        assertEquals(LocalDate(2026, 12, 1), saved.getValue("점심").date)
        assertEquals(PaymentMethod.Account("bank"), saved.getValue("저녁").payment)
        assertEquals(today, saved.getValue("저녁").date)
        assertFalse(vm.state.isOpen)
        assertEquals("", vm.state.text)
    }

    @Test
    fun expenseLinesGetTaxPurposeFromDescription() = runTest {
        val vm = viewModel()
        vm.type("교보문고 12000 visa\n영화 9000 bank\n중앙시장 5000 visa")
        repeat(3) { vm.onEvent(MultiEntryUiEvent.CategorySelected(it, "etc")) }
        assertEquals(listOf(TaxTreatment.CULTURE, null, TaxTreatment.GENERAL), vm.state.taxPurposes)
        vm.onEvent(MultiEntryUiEvent.PaymentSelected(1, EntryPayment.Card("visa")))
        assertEquals(TaxTreatment.CULTURE, vm.state.taxPurposes[1])
        vm.onEvent(MultiEntryUiEvent.PaymentSelected(1, EntryPayment.Account("bank")))
        vm.onEvent(MultiEntryUiEvent.Save)

        val saved = transactions.state.value.values.filterIsInstance<Transaction.Expense>().associate { it.description to it.taxTreatment }
        assertEquals(mapOf("교보문고" to TaxTreatment.CULTURE, "영화" to TaxTreatment.AUTO, "중앙시장" to TaxTreatment.AUTO), saved)
    }

    @Test
    fun missingValuesBlockSaveUntilFilled() = runTest {
        val vm = viewModel()
        vm.type("점심 12000\n모르는것 5000\n생일")
        assertFalse(vm.state.canSave)
        assertEquals(3, vm.state.incompleteCount)
        vm.onEvent(MultiEntryUiEvent.Save)
        assertTrue(transactions.state.value.isEmpty())

        vm.onEvent(MultiEntryUiEvent.MissingPaymentsFilled(EntryPayment.Card("visa")))
        vm.onEvent(MultiEntryUiEvent.CategorySelected(1, "etc"))
        vm.onEvent(MultiEntryUiEvent.CategorySelected(2, "etc"))
        vm.onEvent(MultiEntryUiEvent.ContentChanged(2, "생일 선물", 30_000))
        assertTrue(vm.state.canSave)
        vm.onEvent(MultiEntryUiEvent.Save)
        assertEquals(setOf(12_000L, 5_000L, 30_000L), transactions.state.value.values.map { it.amount }.toSet())
    }

    @Test
    fun editsStayWithTheirLineWhileTyping() = runTest {
        val vm = viewModel()
        vm.type("점심 12000\n저녁 9000")
        vm.onEvent(MultiEntryUiEvent.CategorySelected(1, "etc"))
        vm.onEvent(MultiEntryUiEvent.ContentChanged(1, "저녁", 8_000))

        vm.type("커피 3000\n점심 12000\n저녁 9000")
        assertEquals(listOf(null, null, "etc"), vm.state.drafts.map { it.edits.categoryId })
        assertEquals(8_000L, vm.state.drafts[2].amount)

        // 그 줄의 금액을 다시 적으면 새로 적은 금액이 이긴다. 카테고리는 남는다.
        vm.type("커피 3000\n점심 12000\n저녁 90000")
        assertEquals(90_000L, vm.state.drafts[2].amount)
        assertEquals("etc", vm.state.drafts[2].categoryId)
    }

    @Test
    fun togglingTypeClearsCategoryAndCard() = runTest {
        val vm = viewModel()
        vm.type("점심 12000")
        vm.onEvent(MultiEntryUiEvent.PaymentSelected(0, EntryPayment.Card("visa")))
        vm.onEvent(MultiEntryUiEvent.TypeToggled(0))
        val draft = vm.state.drafts.single()
        assertEquals(CategoryType.INCOME, draft.type)
        assertEquals(setOf(TransactionFormField.CATEGORY, TransactionFormField.ACCOUNT), draft.missing)
        // 카드로 한 번에 채워도 수입에는 넣지 않는다.
        vm.onEvent(MultiEntryUiEvent.MissingPaymentsFilled(EntryPayment.Card("visa")))
        assertNull(vm.state.drafts.single().payment)
    }

    @Test
    fun unsupportedLineIsSkipped() = runTest {
        val vm = viewModel()
        vm.type("점심 12000 bank\n쿠팡 환불 5000")
        assertEquals(1, vm.state.savableCount)
        vm.onEvent(MultiEntryUiEvent.Save)
        assertEquals("점심", transactions.state.value.values.single().description)
    }

    @Test
    fun removingLineChangesTextAndKeepsOtherEdits() = runTest {
        val vm = viewModel()
        vm.type("점심 12000\n저녁 9000")
        vm.onEvent(MultiEntryUiEvent.CategorySelected(1, "etc"))
        vm.onEvent(MultiEntryUiEvent.Removed(0))
        assertEquals("저녁 9000", vm.state.text)
        assertEquals("etc", vm.state.drafts.single().categoryId)
    }

    @Test
    fun failedSaveMarksOriginalLineAndKeepsText() = runTest {
        val vm = viewModel()
        vm.type("쿠팡 환불 5000\n점심 12000 bank")
        vm.onEvent(MultiEntryUiEvent.CategorySelected(1, "deleted"))
        vm.onEvent(MultiEntryUiEvent.Save)
        assertEquals(1, vm.state.failedIndex)
        assertTrue(vm.state.isOpen)
        assertTrue(transactions.state.value.isEmpty())
    }

    @Test
    fun dismissKeepsDraftForNextOpen() = runTest {
        val vm = viewModel()
        vm.type("점심 12000")
        vm.onEvent(MultiEntryUiEvent.Dismissed)
        assertFalse(vm.state.isOpen)
        vm.onEvent(MultiEntryUiEvent.Opened(LocalDate(2026, 12, 5)))
        assertEquals("점심 12000", vm.state.text)
        assertEquals(LocalDate(2026, 12, 5), vm.state.drafts.single().date)
    }

    private fun captured(vararg rows: Pair<String, String>) = CaptureTextResult.Recognized(
        rows.flatMapIndexed { index, (name, amount) ->
            listOf(CaptureLine(name, 0, index * 60, 100, index * 60 + 20), CaptureLine(amount, 200, index * 60, 300, index * 60 + 20))
        },
    )

    @Test
    fun captureIsAppendedAndKeepsEdits() = runTest {
        val vm = viewModel(date = LocalDate(2026, 12, 5))
        vm.type("점심 12000")
        vm.onEvent(MultiEntryUiEvent.CategorySelected(0, "etc"))
        capture.result = captured("동네김밥" to "8,500원", "모퉁이카페" to "4,800원")

        vm.onEvent(MultiEntryUiEvent.CaptureRequested)

        assertEquals("점심 12000\n동네김밥 8,500원\n모퉁이카페 4,800원", vm.state.text)
        assertEquals("etc", vm.state.drafts[0].categoryId)
        assertEquals(LocalDate(2026, 12, 5), vm.state.drafts[1].date)
        assertEquals(CaptureStatus.Added(count = 2, undatedCount = 2, cancelledCount = 0), vm.state.capture)
        // 저장은 사용자가 확인한 뒤에만 한다.
        assertTrue(transactions.state.value.isEmpty())
    }

    @Test
    fun readingCaptureBlocksSaveAndSecondRequest() = runTest {
        val vm = viewModel()
        vm.type("점심 12000 bank")
        val gate = CompletableDeferred<Unit>()
        capture.gate = gate
        capture.result = captured("동네김밥" to "8,500원")
        vm.onEvent(MultiEntryUiEvent.CaptureRequested)
        vm.onEvent(MultiEntryUiEvent.CaptureRequested)
        assertEquals(1, capture.calls)
        assertFalse(vm.state.canSave)
        // 읽는 동안 고친 글이 남는다.
        vm.type("점심 13000 bank")
        gate.complete(Unit)
        assertEquals("점심 13000 bank\n동네김밥 8,500원", vm.state.text)
    }

    @Test
    fun captureFailuresLeaveTextUntouched() = runTest {
        val vm = viewModel()
        vm.type("점심 12000 bank")
        listOf(
            CaptureTextResult.Cancelled to null,
            CaptureTextResult.Failed to CaptureStatus.Failed,
            CaptureTextResult.Recognized(emptyList()) to CaptureStatus.NothingFound(0),
        ).forEach { (result, status) ->
            capture.result = result
            vm.onEvent(MultiEntryUiEvent.CaptureRequested)
            assertEquals(status, vm.state.capture)
            assertEquals("점심 12000 bank", vm.state.text)
        }
        assertTrue(vm.state.canSave)
    }
}
