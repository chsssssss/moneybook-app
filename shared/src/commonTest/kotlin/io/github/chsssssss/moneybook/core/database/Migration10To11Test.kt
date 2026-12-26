package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** 10 → 11 마이그레이션: 연말정산 기준은 그대로 옮겨지고 새 칸 3개는 비어 있다. */
class Migration10To11Test {
    private suspend fun migrated(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        ALL_MIGRATIONS.filter { it.endVersion <= 10 }.forEach { it.migrate(connection) }
        connection.execSQL("INSERT INTO year_end_tax_setting VALUES (2025, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17)")
        connection.execSQL("INSERT INTO year_end_tax_setting (year, created_at, updated_at) VALUES (2026, 18, 19)")
        MIGRATION_10_11.migrate(connection)
        return connection
    }

    @Test
    fun keepsSettingsAndLeavesNewColumnsEmpty() = runTest {
        val connection = migrated()
        try {
            connection.prepare("SELECT * FROM year_end_tax_setting ORDER BY year").use { statement ->
                val names = (0 until statement.getColumnCount()).map { statement.getColumnName(it) }
                assertEquals(listOf("housing_limit", "taxable_base", "determined_tax", "previous_rent_credit", "created_at", "updated_at"), names.takeLast(6))
                statement.step()
                val row = names.indices.map { if (statement.isNull(it)) null else statement.getLong(it) }
                assertEquals(listOf(2025L) + (1L..15L) + listOf(null, null, null, 16L, 17L), row)
                statement.step()
                assertEquals(listOf(2026L) + List(18) { null } + listOf(18L, 19L), names.indices.map { if (statement.isNull(it)) null else statement.getLong(it) })
            }
        } finally {
            connection.close()
        }
    }
}
