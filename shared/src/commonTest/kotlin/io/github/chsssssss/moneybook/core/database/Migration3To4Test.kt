package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** 3 → 4 마이그레이션을 SQL 수준에서 확인한다. 재생성한 테이블의 데이터 보존과 새 FK·UNIQUE. */
class Migration3To4Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private suspend fun v3Connection(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        MIGRATION_1_2.migrate(connection)
        MIGRATION_2_3.migrate(connection)
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO category VALUES ('food', '식비', 'EXPENSE', 1, 0, 1, 1)")
        // 환불을 원거래보다 먼저 넣어도 옮길 수 있어야 한다
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('r1', 'REFUND', 300, '2026-12-17', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'food', 't1', NULL, '', '', 1, 1)",
        )
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 1000, '2026-12-16', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'food', NULL, NULL, '점심', '메모', 1, 2)",
        )
        connection.execSQL(
            "INSERT INTO recurring_rule VALUES ('rule', '월세', 'FIXED_EXPENSE', 'EXPENSE', 500000, 0, 'MONTHLY', 1, " +
                "'2026-12-16', NULL, 'ACCOUNT', 'bank', NULL, NULL, 'food', 0, 'ACTIVE', NULL, NULL, '', 1, 1)",
        )
        connection.execSQL(
            "INSERT INTO scheduled_transaction VALUES ('s0', 'rule', 0, '2026-12-16', 500000, 'CONFIRMED', 0, 't1', 1, 1)",
        )
        return connection
    }

    @Test
    fun keepsDataAndFillsPerformanceDefaults() = runTest {
        val connection = v3Connection()
        try {
            MIGRATION_3_4.migrate(connection)

            assertEquals(
                listOf("r1|AUTO||t1", "t1|AUTO||"),
                query(
                    connection,
                    "SELECT id || '|' || performance_override || '|' || exclusion_tags || '|' || " +
                        "COALESCE(original_transaction_id, '') FROM ledger_transaction ORDER BY id",
                ),
            )
            assertEquals(listOf("점심|메모|2"), query(connection, "SELECT description || '|' || memo || '|' || updated_at FROM ledger_transaction WHERE id = 't1'"))
            assertEquals(listOf("rule"), query(connection, "SELECT id FROM recurring_rule"))
            assertEquals(listOf("t1"), query(connection, "SELECT transaction_id FROM scheduled_transaction"))
            val tables = query(connection, "SELECT name FROM sqlite_master WHERE type = 'table'")
            assertTrue(
                tables.containsAll(listOf("user_card", "card_performance_policy", "card_performance_tier", "card_performance_adjustment")),
                "$tables",
            )
            assertTrue(tables.none { it.startsWith("_new_") }, "$tables")
            assertEquals(
                6,
                query(connection, "SELECT name FROM sqlite_master WHERE type = 'index' AND tbl_name = 'ledger_transaction' AND name LIKE 'index_%'").size,
            )
        } finally {
            connection.close()
        }
    }

    @Test
    fun enforcesCardForeignKeysAndUniquePolicyMonth() = runTest {
        val connection = v3Connection()
        try {
            MIGRATION_3_4.migrate(connection)
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL("INSERT INTO user_card VALUES ('card', '가상 카드', 'CREDIT', 'bank', 1, 14, NULL, 1, 0, 1, 1)")
            connection.execSQL(
                "INSERT INTO ledger_transaction VALUES ('t2', 'EXPENSE', 1000, '2026-12-16', 'CREDIT_CARD', NULL, " +
                    "NULL, 'card', 'food', NULL, NULL, '', '', 1, 1, 'INCLUDE', 'TAX')",
            )
            connection.execSQL("INSERT INTO card_performance_policy VALUES ('p1', 'card', '2026-12', 'APPROVAL_DATE_CALENDAR_MONTH', 'ORIGINAL_MONTH', '', 1, 1)")
            connection.execSQL("INSERT INTO card_performance_tier VALUES ('tier1', 'p1', 300000, '구간1')")
            connection.execSQL("INSERT INTO card_performance_adjustment VALUES ('adj', 'card', '2026-12', -5000, '', 1, 1)")

            // 없는 카드 참조, 같은 달 정책 두 개, 같은 구간 금액 두 개, 참조 중인 카드 삭제를 막는다
            assertFails {
                connection.execSQL(
                    "INSERT INTO ledger_transaction VALUES ('t3', 'EXPENSE', 1000, '2026-12-16', 'CREDIT_CARD', NULL, " +
                        "NULL, 'ghost', 'food', NULL, NULL, '', '', 1, 1, 'AUTO', '')",
                )
            }
            assertFails {
                connection.execSQL(
                    "UPDATE recurring_rule SET card_id = 'ghost', payment_method = 'CREDIT_CARD' WHERE id = 'rule'",
                )
            }
            assertFails { connection.execSQL("INSERT INTO card_performance_policy VALUES ('p2', 'card', '2026-12', 'OTHER', 'ORIGINAL_MONTH', '', 1, 1)") }
            assertFails { connection.execSQL("INSERT INTO card_performance_tier VALUES ('tier2', 'p1', 300000, '중복')") }
            assertFails { connection.execSQL("INSERT INTO card_performance_adjustment VALUES ('adj2', 'ghost', '2026-12', 1, '', 1, 1)") }
            assertFails { connection.execSQL("DELETE FROM user_card WHERE id = 'card'") }
        } finally {
            connection.close()
        }
    }

    @Test
    fun orphanCardIdFailsMigration() = runTest {
        val connection = v3Connection()
        try {
            connection.execSQL("UPDATE ledger_transaction SET card_id = 'ghost' WHERE id = 't1'")

            assertFails { MIGRATION_3_4.migrate(connection) }
        } finally {
            connection.close()
        }
    }
}
