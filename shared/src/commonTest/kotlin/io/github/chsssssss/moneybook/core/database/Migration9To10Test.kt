package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

/** 9 → 10 마이그레이션: 카드는 그대로 옮겨지고 자동 상환은 켜짐·미시작이며, 카드를 가리키는 FK는 유지된다. */
class Migration9To10Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private suspend fun migrated(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        ALL_MIGRATIONS.filter { it.endVersion <= 9 }.forEach { it.migrate(connection) }
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO category VALUES ('food', '식비', 'EXPENSE', 1, 0, 1, 1, NULL)")
        connection.execSQL("INSERT INTO user_card VALUES ('card', '가상 카드', 'CREDIT', 'bank', 1, 14, 'sample-card-001', 1, 3, 5, 6)")
        connection.execSQL("INSERT INTO user_card VALUES ('off', '가상 체크', 'CHECK', 'bank', NULL, NULL, NULL, 0, 4, 7, 8)")
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 10000, '2026-12-16', 'CREDIT_CARD', NULL, " +
                "NULL, 'card', 'food', NULL, NULL, '점심', '', 1, 1, 'AUTO', '', 0, 'AUTO')",
        )
        MIGRATION_9_10.migrate(connection)
        return connection
    }

    @Test
    fun keepsCardsAndStartsAutoPaymentOn() = runTest {
        val connection = migrated()
        try {
            assertEquals(
                listOf(
                    "card|가상 카드|CREDIT|bank|1|14|1|-|sample-card-001|1|3|5|6",
                    "off|가상 체크|CHECK|bank|-|-|1|-|-|0|4|7|8",
                ),
                query(
                    connection,
                    "SELECT id || '|' || name || '|' || kind || '|' || linked_account_id || '|' || IFNULL(billing_start_day, '-') || '|' || " +
                        "IFNULL(payment_day, '-') || '|' || auto_payment || '|' || IFNULL(auto_paid_through, '-') || '|' || " +
                        "IFNULL(catalog_card_id, '-') || '|' || is_active || '|' || sort_order || '|' || created_at || '|' || updated_at " +
                        "FROM user_card ORDER BY id",
                ),
            )
            assertEquals(listOf("card"), query(connection, "SELECT card_id FROM ledger_transaction"))
        } finally {
            connection.close()
        }
    }

    @Test
    fun foreignKeysHold() = runTest {
        val connection = migrated()
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            assertFails { connection.execSQL("DELETE FROM user_card WHERE id = 'card'") }
            assertFails { connection.execSQL("DELETE FROM account WHERE id = 'bank'") }
            connection.execSQL("DELETE FROM user_card WHERE id = 'off'")
        } finally {
            connection.close()
        }
    }
}
