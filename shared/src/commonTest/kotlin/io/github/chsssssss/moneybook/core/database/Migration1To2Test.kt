package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * 1 → 2 마이그레이션을 SQL 수준에서 확인한다(Android 호스트·iOS 공통).
 * Room이 스키마를 검증하는 전체 경로(파일 DB 열기)는 iosTest의 `RoomMigrationValidationTest`가 확인한다.
 */
class Migration1To2Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    @Test
    fun keepsSettingsAndCreatesTables() = runTest {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            V1_SCHEMA_SQL.forEach { connection.executeSQL(it) }
            connection.executeSQL("INSERT INTO app_settings VALUES ('theme_mode', 'DARK', 1, 2)")

            MIGRATION_1_2.migrate(connection)

            assertEquals(listOf("DARK"), query(connection, "SELECT value FROM app_settings WHERE `key` = 'theme_mode'"))
            val tables = query(connection, "SELECT name FROM sqlite_master WHERE type = 'table'")
            assertTrue(tables.containsAll(listOf("account", "category", "ledger_transaction")), "$tables")
            val indices = query(connection, "SELECT name FROM sqlite_master WHERE type = 'index' AND tbl_name = 'ledger_transaction'")
            listOf("date", "account_id", "destination_account_id", "card_id", "category_id", "original_transaction_id")
                .forEach { assertTrue("index_ledger_transaction_$it" in indices, "$it missing: $indices") }

            connection.executeSQL("PRAGMA foreign_keys = ON")
            connection.executeSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
            connection.executeSQL("INSERT INTO category VALUES ('food', '식비', 'EXPENSE', 1, 0, 1, 1)")
            connection.executeSQL(
                "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 1000, '2026-12-16', 'ACCOUNT', 'bank', " +
                    "NULL, NULL, 'food', NULL, NULL, '', '', 1, 1)",
            )
            assertFails {
                connection.executeSQL(
                    "INSERT INTO ledger_transaction VALUES ('t2', 'INCOME', 1000, '2026-12-16', NULL, 'ghost', " +
                        "NULL, NULL, NULL, NULL, NULL, '', '', 1, 1)",
                )
            }
            assertFails { connection.executeSQL("DELETE FROM account WHERE id = 'bank'") }
        } finally {
            connection.close()
        }
    }

    companion object {
        /** `shared/schemas/.../1.json`의 v1 스키마. */
        val V1_SCHEMA_SQL = listOf(
            "CREATE TABLE IF NOT EXISTS `app_settings` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`key`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '429d306a31802eeed3068d93eed82a5c')",
        )
    }
}
