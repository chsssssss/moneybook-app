package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** 2 → 3 마이그레이션을 SQL 수준에서 확인한다. 기존 데이터 보존, 새 테이블의 제약조건. */
class Migration2To3Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private fun insertRule(connection: SQLiteConnection, id: String, previousRuleId: String? = null) {
        val previous = previousRuleId?.let { "'$it'" } ?: "NULL"
        connection.execSQL(
            "INSERT INTO recurring_rule VALUES ('$id', '월세', 'FIXED_EXPENSE', 'EXPENSE', 500000, 0, 'MONTHLY', 1, " +
                "'2027-01-31', NULL, 'ACCOUNT', 'bank', NULL, NULL, 'food', 0, 'ACTIVE', NULL, $previous, '', 1, 1)",
        )
    }

    private fun insertScheduled(connection: SQLiteConnection, id: String, ruleId: String, index: Int, transactionId: String? = null) {
        val txn = transactionId?.let { "'$it'" } ?: "NULL"
        connection.execSQL(
            "INSERT INTO scheduled_transaction VALUES ('$id', '$ruleId', $index, '2027-02-28', 500000, 'PENDING', 0, $txn, 1, 1)",
        )
    }

    @Test
    fun keepsLedgerDataAndCreatesRecurringTables() = runTest {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
            MIGRATION_1_2.migrate(connection)
            connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
            connection.execSQL("INSERT INTO category VALUES ('food', '식비', 'EXPENSE', 1, 0, 1, 1)")
            connection.execSQL(
                "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 1000, '2026-12-16', 'ACCOUNT', 'bank', " +
                    "NULL, NULL, 'food', NULL, NULL, '', '', 1, 1)",
            )

            MIGRATION_2_3.migrate(connection)

            assertEquals(listOf("t1"), query(connection, "SELECT id FROM ledger_transaction"))
            val tables = query(connection, "SELECT name FROM sqlite_master WHERE type = 'table'")
            assertTrue(tables.containsAll(listOf("recurring_rule", "scheduled_transaction")), "$tables")

            connection.execSQL("PRAGMA foreign_keys = ON")
            insertRule(connection, "r1")
            insertRule(connection, "r2", previousRuleId = "r1")
            insertScheduled(connection, "s1", "r1", 1)
            insertScheduled(connection, "s2", "r1", 2, transactionId = "t1")

            // 같은 회차 중복 생성, 한 거래를 두 회차에 연결하는 중복 확정을 막는다
            assertFails { insertScheduled(connection, "dup", "r1", 1) }
            assertFails { insertScheduled(connection, "dup2", "r2", 1, transactionId = "t1") }
            // 없는 규칙·계좌 참조와 참조 중인 행 삭제를 막는다
            assertFails { insertScheduled(connection, "ghost", "nope", 0) }
            assertFails { connection.execSQL("DELETE FROM recurring_rule WHERE id = 'r1'") }
            assertFails { connection.execSQL("DELETE FROM ledger_transaction WHERE id = 't1'") }
            assertFails { connection.execSQL("DELETE FROM account WHERE id = 'bank'") }
        } finally {
            connection.close()
        }
    }
}
