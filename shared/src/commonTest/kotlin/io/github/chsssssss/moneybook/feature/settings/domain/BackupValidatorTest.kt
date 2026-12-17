package io.github.chsssssss.moneybook.feature.settings.domain

import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupSnapshot
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.service.BackupValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class BackupValidatorTest {
    private val layout = mapOf("account" to listOf("id", "name"), "category" to listOf("id"))
    private val account = BackupTable("account", listOf("id", "name"), listOf(listOf(BackupValue.Text("a1"), null)))
    private val category = BackupTable("category", listOf("id"), emptyList())

    private fun snapshot(vararg tables: BackupTable, format: Int = 1, schema: Int = 6) =
        BackupSnapshot(format, schema, 1, Instant.fromEpochMilliseconds(0), tables.toList())

    private fun validate(snapshot: BackupSnapshot) = BackupValidator.validate(snapshot, 6, layout)

    @Test
    fun matchingBackupPasses() {
        assertNull(validate(snapshot(account, category)))
        assertNull(validate(snapshot(category, account)))
    }

    @Test
    fun unknownFormatVersionIsRejectedFirst() {
        assertEquals(BackupError.UnsupportedFormat(2), validate(snapshot(account, format = 2, schema = 1)))
    }

    @Test
    fun otherSchemaVersionIsRejected() {
        assertEquals(BackupError.SchemaMismatch(5, 6), validate(snapshot(account, category, schema = 5)))
        assertEquals(BackupError.SchemaMismatch(7, 6), validate(snapshot(account, category, schema = 7)))
    }

    @Test
    fun tableSetMustMatch() {
        assertEquals(BackupError.MissingTable("category"), validate(snapshot(account)))
        assertEquals(BackupError.DuplicateTable("account"), validate(snapshot(account, account, category)))
        val extra = BackupTable("card_product", listOf("id"), emptyList())
        assertEquals(BackupError.UnknownTable("card_product"), validate(snapshot(account, category, extra)))
    }

    @Test
    fun columnsMustMatchNamesAndOrder() {
        val swapped = account.copy(columns = listOf("name", "id"))
        assertEquals(BackupError.ColumnMismatch("account"), validate(snapshot(swapped, category)))
        val missing = account.copy(columns = listOf("id"), rows = emptyList())
        assertEquals(BackupError.ColumnMismatch("account"), validate(snapshot(missing, category)))
    }

    @Test
    fun rowLengthMustMatchColumns() {
        val short = account.copy(rows = account.rows + listOf(listOf(BackupValue.Text("a2"))))
        assertEquals(BackupError.RowLength("account", 1), validate(snapshot(short, category)))
    }
}
