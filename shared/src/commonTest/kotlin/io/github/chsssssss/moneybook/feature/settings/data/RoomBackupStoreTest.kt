package io.github.chsssssss.moneybook.feature.settings.data

import androidx.room3.useReaderConnection
import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.RoomTransactionRunner
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.asset.data.repository.RoomAccountRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomCategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.data.repository.RoomTransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SaveTransactionUseCase
import io.github.chsssssss.moneybook.feature.settings.data.backup.JsonBackupCodec
import io.github.chsssssss.moneybook.feature.settings.data.backup.RoomBackupStore
import io.github.chsssssss.moneybook.feature.settings.data.repository.RoomSettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.model.RestoreResult
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CreateBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.RestoreBackupUseCase
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import io.github.chsssssss.moneybook.testing.LedgerFixtures.account
import io.github.chsssssss.moneybook.testing.LedgerFixtures.category
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** 백업 저장소를 실제 Room DB(인메모리)로 확인한다: 대상 테이블, 왕복, 자기 참조 지우기, 제약 위반 롤백. */
class RoomBackupStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: RoomBackupStore
    private lateinit var transactions: RoomTransactionRepository
    private lateinit var save: SaveTransactionUseCase

    @BeforeTest
    fun setUp() = runTest {
        db = createTestDatabase()
        store = RoomBackupStore(db)
        val accounts = RoomAccountRepository(db.accountDao())
        val categories = RoomCategoryRepository(db.categoryDao())
        transactions = RoomTransactionRepository(db.ledgerTransactionDao())
        save = SaveTransactionUseCase(transactions, accounts, categories, RoomTransactionRunner(db))
        accounts.insert(account("bank", AccountType.BANK, initialBalance = 1_000_000))
        categories.insert(category("salary", CategoryType.INCOME))
        categories.insert(category("food", CategoryType.EXPENSE))
        RoomSettingsRepository(db.appSettingsDao(), FixedClock(T0)).setThemeMode(ThemeMode.DARK)
        val lunch = expense(PaymentMethod.Account("bank"), 12_000, id = "lunch")
        listOf(income("bank", 3_000_000, id = "pay"), lunch, refund(lunch, 2_000, id = "lunch-refund")).forEach {
            assertEquals(SaveTransactionResult.Saved, save(it))
        }
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun userTablesCoverEverySchemaTableExceptCatalog() = runTest {
        val (tables, userVersion) = db.useReaderConnection { connection ->
            val names = connection.usePrepared(
                "SELECT name FROM sqlite_master WHERE type = 'table' " +
                    "AND name NOT IN ('room_master_table', 'android_metadata', 'sqlite_sequence')",
            ) { buildSet { while (it.step()) add(it.getText(0)) } }
            val version = connection.usePrepared("PRAGMA user_version") { it.step(); it.getLong(0).toInt() }
            names to version
        }
        assertEquals(tables - RoomBackupStore.EXCLUDED_TABLES, RoomBackupStore.USER_TABLES.toSet())
        assertEquals(userVersion, store.schemaVersion)
        assertEquals(RoomBackupStore.USER_TABLES.toSet(), store.layout().keys)
    }

    @Test
    fun replaceAllRestoresExactRowsAndRefreshesFlows() = runTest {
        val before = store.readAll()
        val savedBefore = transactions.observeAll().first().toSet()
        save(expense(PaymentMethod.Account("bank"), 5_000, id = "later"))

        assertNull(store.replaceAll(before))

        assertEquals(before, store.readAll())
        assertEquals(savedBefore, transactions.observeAll().first().toSet())
    }

    @Test
    fun replaceAllCanEmptyEveryTable() = runTest {
        val empty = store.readAll().map { it.copy(rows = emptyList()) }
        assertNull(store.replaceAll(empty))
        assertTrue(store.readAll().all { it.rows.isEmpty() })
    }

    @Test
    fun danglingForeignKeyRollsBack() = runTest {
        val before = store.readAll()
        val broken = before.map { table ->
            if (table.name != "ledger_transaction") return@map table
            val accountColumn = table.columns.indexOf("account_id")
            table.copy(rows = table.rows.map { row -> row.toMutableList().also { it[accountColumn] = BackupValue.Text("missing") } })
        }
        assertIs<BackupError.ConstraintViolation>(store.replaceAll(broken))
        assertEquals(before, store.readAll())
    }

    @Test
    fun notNullViolationRollsBack() = runTest {
        val before = store.readAll()
        val broken = before.map { table ->
            if (table.name != "category") return@map table
            table.copy(rows = table.rows.map { row -> listOf<BackupValue?>(null) + row.drop(1) })
        }
        assertEquals(BackupError.ConstraintViolation("category"), store.replaceAll(broken))
        assertEquals(before, store.readAll())
    }

    @Test
    fun backupFileRestoresIntoFreshDatabase() = runTest {
        val codec = JsonBackupCodec()
        val text = CreateBackupUseCase(store, codec, FixedClock(T0), appVersion = 1)()
        val other = createTestDatabase()
        try {
            val otherStore = RoomBackupStore(other)
            val rows = store.readAll().sumOf { it.rows.size }
            assertEquals(RestoreResult.Restored(rows), RestoreBackupUseCase(otherStore, codec)(text))
            assertEquals(store.readAll(), otherStore.readAll())
        } finally {
            other.close()
        }
    }

    @Test
    fun readAllKeepsColumnOrderFromSchema() = runTest {
        val layout = store.layout()
        store.readAll().forEach { table: BackupTable -> assertEquals(layout[table.name], table.columns) }
    }
}
