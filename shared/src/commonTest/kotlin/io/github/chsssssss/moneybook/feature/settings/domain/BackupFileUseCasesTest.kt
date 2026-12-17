package io.github.chsssssss.moneybook.feature.settings.domain

import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.core.util.DocumentType
import io.github.chsssssss.moneybook.core.util.OpenDocumentResult
import io.github.chsssssss.moneybook.core.util.SaveDocumentResult
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.settings.data.backup.JsonBackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.model.RestoreResult
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupStore
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvLabels
import io.github.chsssssss.moneybook.feature.settings.domain.service.TransactionCsv
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CreateBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportTransactionsCsvUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ImportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ImportBackupResult
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.RestoreBackupUseCase
import io.github.chsssssss.moneybook.testing.FakeAccountRepository
import io.github.chsssssss.moneybook.testing.FakeCategoryRepository
import io.github.chsssssss.moneybook.testing.FakeDocumentPicker
import io.github.chsssssss.moneybook.testing.FakePaymentCardSource
import io.github.chsssssss.moneybook.testing.FakeTransactionRepository
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class BackupFileUseCasesTest {
    private class MemoryStore(var tables: List<BackupTable>) : BackupStore {
        override val schemaVersion = 6
        override suspend fun layout() = tables.associate { it.name to it.columns }
        override suspend fun readAll() = tables
        override suspend fun replaceAll(tables: List<BackupTable>): BackupError? {
            this.tables = tables
            return null
        }
    }

    // 2026-12-17 23:30 UTC = 한국 12-18 08:30
    private val clock = FixedClock(Instant.parse("2026-12-17T23:30:00Z"))
    private val seoul = TimeZone.of("Asia/Seoul")
    private val codec = JsonBackupCodec()
    private val tables = listOf(BackupTable("account", listOf("id"), listOf(listOf(BackupValue.Text("a1")))))

    @Test
    fun exportBackupSavesJsonNamedWithLocalDate() = runTest {
        val picker = FakeDocumentPicker()
        val store = MemoryStore(tables)
        val result = ExportBackupFileUseCase(CreateBackupUseCase(store, codec, clock, 1), picker, clock, seoul)()
        assertEquals(SaveDocumentResult.Saved, result)
        val file = picker.saved.single()
        assertEquals("moneybook-backup-20261218.json", file.name)
        assertEquals(DocumentType.JSON, file.type)
        assertEquals(RestoreResult.Restored(1), RestoreBackupUseCase(MemoryStore(tables), codec)(file.content))
    }

    @Test
    fun cancelledSaveIsReported() = runTest {
        val picker = FakeDocumentPicker(saveResult = SaveDocumentResult.Cancelled)
        val result = ExportBackupFileUseCase(CreateBackupUseCase(MemoryStore(tables), codec, clock, 1), picker, clock, seoul)()
        assertEquals(SaveDocumentResult.Cancelled, result)
    }

    @Test
    fun importMapsEveryOutcome() = runTest {
        val store = MemoryStore(tables)
        val picker = FakeDocumentPicker()
        val import = ImportBackupFileUseCase(picker, RestoreBackupUseCase(store, codec))

        assertEquals(ImportBackupResult.Cancelled, import())
        picker.openResult = OpenDocumentResult.Failed
        assertEquals(ImportBackupResult.ReadFailed, import())
        picker.openResult = OpenDocumentResult.Opened("not a backup")
        assertEquals(ImportBackupResult.Rejected(BackupError.Malformed), import())

        val other = listOf(BackupTable("account", listOf("id"), listOf(listOf(BackupValue.Text("b1")), listOf(BackupValue.Text("b2")))))
        picker.openResult = OpenDocumentResult.Opened(CreateBackupUseCase(MemoryStore(other), codec, clock, 1)())
        assertEquals(ImportBackupResult.Restored(2), import())
        assertEquals(other, store.tables)
    }

    @Test
    fun csvExportUsesNamesAndLocalDate() = runTest {
        val picker = FakeDocumentPicker()
        val labels = CsvLabels(List(TransactionCsv.COLUMN_COUNT) { "h$it" }, TransactionType.entries.associateWith { it.name }, "+", "-")
        val export = ExportTransactionsCsvUseCase(
            transactions = FakeTransactionRepository(
                listOf(expense(PaymentMethod.CreditCard("card-1"), 9_000, LocalDate(2026, 12, 3), id = "e1")),
            ),
            accounts = FakeAccountRepository(listOf(account("bank"))),
            categories = FakeCategoryRepository(listOf(category("food", CategoryType.EXPENSE).copy(name = "식비"))),
            cards = FakePaymentCardSource(listOf(PaymentCard("card-1", "생활카드", CardKind.CREDIT, null, true))),
            labels = { labels },
            picker = picker,
            clock = clock,
            timeZone = seoul,
        )
        assertEquals(SaveDocumentResult.Saved, export())
        val file = picker.saved.single()
        assertEquals("moneybook-transactions-20261218.csv", file.name)
        assertEquals(DocumentType.CSV, file.type)
        assertEquals("2026-12-03,EXPENSE,9000,식비,생활카드,,,", file.content.split("\r\n")[1])
    }
}
