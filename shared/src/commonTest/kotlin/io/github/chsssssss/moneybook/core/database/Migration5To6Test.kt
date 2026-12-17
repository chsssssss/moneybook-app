package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** 5 → 6 마이그레이션: 기존 데이터는 그대로, savings_product와 FK·UNIQUE가 생긴다. */
class Migration5To6Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private suspend fun v5Connection(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        MIGRATION_1_2.migrate(connection)
        MIGRATION_2_3.migrate(connection)
        MIGRATION_3_4.migrate(connection)
        MIGRATION_4_5.migrate(connection)
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO account VALUES ('sav', '적금', 'INSTALLMENT_SAVINGS', 0, 1, 1, 1, 1)")
        connection.execSQL(
            "INSERT INTO recurring_rule VALUES ('rule', '적금 납입', 'TRANSFER', 'TRANSFER', 500000, 0, 'MONTHLY', 1, " +
                "'2026-02-05', NULL, NULL, 'bank', 'sav', NULL, NULL, 0, 'ACTIVE', NULL, NULL, '', 1, 1)",
        )
        return connection
    }

    private fun productSql(id: String, account: String, rule: String = "'rule'") =
        "INSERT INTO savings_product VALUES ('$id', '$account', '가상은행', 'INSTALLMENT_SAVINGS', 500000, 500000, 5, " +
            "'2026-01-05', '2027-01-05', 300, 'SIMPLE', 'GENERAL', 'bank', 'bank', $rule, 'ACTIVE', 1, 1)"

    @Test
    fun addsSavingsTableAndKeepsData() = runTest {
        val connection = v5Connection()
        try {
            MIGRATION_5_6.migrate(connection)

            val tables = query(connection, "SELECT name FROM sqlite_master WHERE type = 'table'")
            assertTrue("savings_product" in tables, "$tables")
            assertEquals(listOf("bank", "sav"), query(connection, "SELECT id FROM account ORDER BY id"))
            assertEquals(listOf("rule"), query(connection, "SELECT id FROM recurring_rule"))
        } finally {
            connection.close()
        }
    }

    @Test
    fun productNeedsExistingRowsAndOnePerAccount() = runTest {
        val connection = v5Connection()
        try {
            MIGRATION_5_6.migrate(connection)
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(productSql("p1", "sav"))

            assertFails { connection.execSQL(productSql("p2", "sav")) }
            assertFails { connection.execSQL(productSql("p3", "ghost")) }
            assertFails { connection.execSQL(productSql("p4", "bank", rule = "'ghost'")) }
            assertFails { connection.execSQL("DELETE FROM account WHERE id = 'sav'") }
            assertFails { connection.execSQL("DELETE FROM recurring_rule WHERE id = 'rule'") }
        } finally {
            connection.close()
        }
    }
}
