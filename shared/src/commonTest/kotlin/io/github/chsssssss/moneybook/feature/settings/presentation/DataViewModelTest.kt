package io.github.chsssssss.moneybook.feature.settings.presentation

import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.core.util.OpenDocumentResult
import io.github.chsssssss.moneybook.core.util.SaveDocumentResult
import io.github.chsssssss.moneybook.feature.settings.data.backup.JsonBackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupStore
import io.github.chsssssss.moneybook.feature.settings.domain.repository.DecodedBackup
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvLabels
import io.github.chsssssss.moneybook.feature.settings.domain.service.TransactionCsv
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CreateBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportTransactionsCsvUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ImportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.RestoreBackupUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeDocumentPicker
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class DataViewModelTest {
    private class MemoryStore(var tables: List<BackupTable>, var failure: BackupError? = null) : BackupStore {
        var replaceCalls = 0
        override val schemaVersion = 6
        override suspend fun layout() = tables.associate { it.name to it.columns }
        override suspend fun readAll() = tables
        override suspend fun replaceAll(tables: List<BackupTable>): BackupError? {
            replaceCalls++
            if (failure == null) this.tables = tables
            return failure
        }
    }

    private val codec = JsonBackupCodec()
    private val clock = FixedClock(T0)
    private val tables = listOf(BackupTable("account", listOf("id"), listOf(listOf(BackupValue.Text("a1")))))
    private lateinit var store: MemoryStore
    private lateinit var picker: FakeDocumentPicker
    private lateinit var viewModel: DataViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        store = MemoryStore(tables)
        picker = FakeDocumentPicker()
        val labels = CsvLabels(List(TransactionCsv.COLUMN_COUNT) { "h" }, TransactionType.entries.associateWith { it.name }, "+", "-")
        viewModel = DataViewModel(
            ExportBackupFileUseCase(CreateBackupUseCase(store, codec, clock, 1), picker, clock, TimeZone.UTC),
            ImportBackupFileUseCase(picker, RestoreBackupUseCase(store, codec)),
            ExportTransactionsCsvUseCase(
                FakeTransactionRepository(),
                FakeAccountRepository(),
                FakeCategoryRepository(),
                FakePaymentCardSource(),
                { labels },
                picker,
                clock,
                TimeZone.UTC,
            ),
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val state get() = viewModel.uiState.value

    @Test
    fun exportShowsSavedAndCancelShowsNothing() = runTest {
        viewModel.onEvent(DataUiEvent.ExportBackup)
        assertEquals(DataMessage.Saved, state.message)
        assertFalse(state.isWorking)

        viewModel.onEvent(DataUiEvent.MessageShown)
        picker.saveResult = SaveDocumentResult.Cancelled
        viewModel.onEvent(DataUiEvent.ExportCsv)
        assertNull(state.message)

        picker.saveResult = SaveDocumentResult.Failed
        viewModel.onEvent(DataUiEvent.ExportCsv)
        assertEquals(DataMessage.SaveFailed, state.message)
        assertEquals(3, picker.saved.size)
    }

    @Test
    fun restoreAsksFirstAndDismissDoesNothing() = runTest {
        viewModel.onEvent(DataUiEvent.RequestRestore)
        assertTrue(state.isConfirmingRestore)
        viewModel.onEvent(DataUiEvent.DismissRestore)
        assertFalse(state.isConfirmingRestore)
        assertEquals(0, picker.openCalls)
    }

    @Test
    fun confirmedRestoreReportsRowCount() = runTest {
        val other = listOf(BackupTable("account", listOf("id"), listOf(listOf(BackupValue.Text("b1")), listOf(BackupValue.Text("b2")))))
        picker.openResult = OpenDocumentResult.Opened(CreateBackupUseCase(MemoryStore(other), codec, clock, 1)())
        viewModel.onEvent(DataUiEvent.RequestRestore)
        viewModel.onEvent(DataUiEvent.ConfirmRestore)
        assertFalse(state.isConfirmingRestore)
        assertEquals(DataMessage.Restored(2), state.message)
        assertEquals(other, store.tables)
    }

    @Test
    fun restoreFailuresMapToMessages() = runTest {
        fun restore() {
            viewModel.onEvent(DataUiEvent.RequestRestore)
            viewModel.onEvent(DataUiEvent.ConfirmRestore)
        }
        picker.openResult = OpenDocumentResult.Failed
        restore()
        assertEquals(DataMessage.ReadFailed, state.message)

        picker.openResult = OpenDocumentResult.Opened("{}")
        restore()
        assertEquals(DataMessage.NotBackup, state.message)

        picker.openResult = OpenDocumentResult.Opened(codec.encode(CreateBackupUseCase(store, codec, clock, 1)().let {
            (codec.decode(it) as DecodedBackup.Success).snapshot.copy(schemaVersion = 5)
        }))
        restore()
        assertEquals(DataMessage.OtherVersion, state.message)

        store.failure = BackupError.ConstraintViolation("account")
        picker.openResult = OpenDocumentResult.Opened(CreateBackupUseCase(store, codec, clock, 1)())
        restore()
        assertEquals(DataMessage.InvalidContent, state.message)
        assertEquals(1, store.replaceCalls)
        assertEquals(tables, store.tables)
    }
}
