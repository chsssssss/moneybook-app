package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.test.runTest

/** 8 → 9 마이그레이션: 거래는 그대로 옮겨지고 연말정산 종류는 AUTO, 새 테이블은 비어 있고, FK는 유지된다. */
class Migration8To9Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private suspend fun migrated(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .forEach { it.migrate(connection) }
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO category VALUES ('food', '식비', 'EXPENSE', 1, 0, 1, 1, NULL)")
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 10000, '2026-12-16', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'food', NULL, NULL, '점심', '', 1, 1, 'AUTO', 'TAX', 1)",
        )
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('r1', 'REFUND', 3000, '2026-12-17', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'food', 't1', NULL, '', '', 2, 2, 'AUTO', '', 1)",
        )
        MIGRATION_8_9.migrate(connection)
        return connection
    }

    @Test
    fun keepsTransactionsAndDefaultsToAuto() = runTest {
        val connection = migrated()
        try {
            assertEquals(listOf("r1", "t1"), query(connection, "SELECT id FROM ledger_transaction ORDER BY id"))
            assertEquals(listOf("AUTO", "AUTO"), query(connection, "SELECT tax_treatment FROM ledger_transaction"))
            assertEquals(listOf("1", "1"), query(connection, "SELECT excluded_from_stats FROM ledger_transaction"))
            assertEquals(listOf("TAX"), query(connection, "SELECT exclusion_tags FROM ledger_transaction WHERE id = 't1'"))
            assertEquals(listOf("t1"), query(connection, "SELECT original_transaction_id FROM ledger_transaction WHERE id = 'r1'"))
            listOf("year_end_tax_setting", "year_end_tax_category_rule", "year_end_tax_subscription_account").forEach {
                assertEquals(listOf("0"), query(connection, "SELECT COUNT(*) FROM $it"))
            }
        } finally {
            connection.close()
        }
    }

    @Test
    fun foreignKeysHold() = runTest {
        val connection = migrated()
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            assertFails { connection.execSQL("DELETE FROM ledger_transaction WHERE id = 't1'") }
            assertFails { connection.execSQL("INSERT INTO year_end_tax_category_rule VALUES ('ghost', 'CULTURE', 1, 1)") }
            assertFails { connection.execSQL("INSERT INTO year_end_tax_subscription_account VALUES ('ghost', 1)") }
            connection.execSQL("INSERT INTO year_end_tax_category_rule VALUES ('food', 'CULTURE', 1, 1)")
        } finally {
            connection.close()
        }
    }
}
