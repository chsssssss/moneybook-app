package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.test.runTest

/** 6 → 7 마이그레이션: 거래는 그대로 옮겨지고 '수입·지출에서 제외'는 0, FK는 유지된다. */
class Migration6To7Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private suspend fun v6Connection(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).forEach { it.migrate(connection) }
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO category VALUES ('food', '식비', 'EXPENSE', 1, 0, 1, 1)")
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 10000, '2026-12-16', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'food', NULL, NULL, '점심', '', 1, 1, 'AUTO', '')",
        )
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('r1', 'REFUND', 3000, '2026-12-17', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'food', 't1', NULL, '', '', 2, 2, 'AUTO', '')",
        )
        return connection
    }

    @Test
    fun keepsTransactionsWithExcludedFlagOff() = runTest {
        val connection = v6Connection()
        try {
            MIGRATION_6_7.migrate(connection)

            assertEquals(listOf("r1", "t1"), query(connection, "SELECT id FROM ledger_transaction ORDER BY id"))
            assertEquals(
                listOf("0", "0"),
                query(connection, "SELECT excluded_from_stats FROM ledger_transaction ORDER BY id"),
            )
            assertEquals(listOf("점심"), query(connection, "SELECT description FROM ledger_transaction WHERE id = 't1'"))
            assertEquals(
                listOf("t1"),
                query(connection, "SELECT original_transaction_id FROM ledger_transaction WHERE id = 'r1'"),
            )
        } finally {
            connection.close()
        }
    }

    @Test
    fun foreignKeysStillHoldAfterRebuild() = runTest {
        val connection = v6Connection()
        try {
            MIGRATION_6_7.migrate(connection)
            connection.execSQL("PRAGMA foreign_keys = ON")

            // 환불이 가리키는 원거래, 거래가 쓰는 계좌는 지울 수 없다
            assertFails { connection.execSQL("DELETE FROM ledger_transaction WHERE id = 't1'") }
            assertFails { connection.execSQL("DELETE FROM account WHERE id = 'bank'") }
            assertFails {
                connection.execSQL(
                    "INSERT INTO ledger_transaction VALUES ('x', 'INCOME', 1, '2026-12-18', NULL, 'ghost', " +
                        "NULL, NULL, 'food', NULL, NULL, '', '', 3, 3, 'AUTO', '', 0)",
                )
            }
        } finally {
            connection.close()
        }
    }
}
