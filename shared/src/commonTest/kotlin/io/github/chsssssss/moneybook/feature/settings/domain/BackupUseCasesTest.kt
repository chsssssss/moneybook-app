package io.github.chsssssss.moneybook.feature.settings.domain

import io.github.chsssssss.moneybook.feature.settings.data.backup.JsonBackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.model.RestoreResult
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupStore
import io.github.chsssssss.moneybook.feature.settings.domain.repository.DecodedBackup
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.CreateBackupUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.RestoreBackupUseCase
import io.github.chsssssss.moneybook.testing.FixedClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class BackupUseCasesTest {
    private class FakeBackupStore(var tables: List<BackupTable>, var failure: BackupError? = null) : BackupStore {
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

    private val original = listOf(
        BackupTable("account", listOf("id", "balance"), listOf(listOf(BackupValue.Text("a1"), BackupValue.Integer(1_000)))),
        BackupTable("category", listOf("id"), listOf(listOf(BackupValue.Text("food")), listOf(BackupValue.Text("pay")))),
    )
    private val codec = JsonBackupCodec()
    private val now = Instant.parse("2026-12-17T09:00:00Z")

    private suspend fun backupOf(store: BackupStore) = CreateBackupUseCase(store, codec, FixedClock(now), appVersion = 2)()

    @Test
    fun createdBackupCarriesVersionsTimeAndRows() = runTest {
        val decoded = codec.decode(backupOf(FakeBackupStore(original))) as DecodedBackup.Success
        assertEquals(1, decoded.snapshot.formatVersion)
        assertEquals(6, decoded.snapshot.schemaVersion)
        assertEquals(2, decoded.snapshot.appVersion)
        assertEquals(now, decoded.snapshot.createdAt)
        assertEquals(original, decoded.snapshot.tables)
    }

    @Test
    fun restoreReplacesEverythingAndCountsRows() = runTest {
        val text = backupOf(FakeBackupStore(original))
        val store = FakeBackupStore(original.map { it.copy(rows = emptyList()) })
        assertEquals(RestoreResult.Restored(3), RestoreBackupUseCase(store, codec)(text))
        assertEquals(original, store.tables)
    }

    @Test
    fun malformedOrInvalidBackupNeverTouchesStore() = runTest {
        val store = FakeBackupStore(original)
        val restore = RestoreBackupUseCase(store, codec)
        assertEquals(RestoreResult.Failed(BackupError.Malformed), restore("{}"))
        val text = backupOf(FakeBackupStore(original.take(1)))
        assertEquals(RestoreResult.Failed(BackupError.MissingTable("category")), restore(text))
        assertEquals(0, store.replaceCalls)
        assertEquals(original, store.tables)
    }

    @Test
    fun storeFailureIsReported() = runTest {
        val failure = BackupError.ConstraintViolation("account")
        val store = FakeBackupStore(original, failure)
        assertEquals(RestoreResult.Failed(failure), RestoreBackupUseCase(store, codec)(backupOf(FakeBackupStore(original))))
        assertNull(store.tables.firstOrNull { it.name == "missing" })
        assertEquals(1, store.replaceCalls)
    }
}
