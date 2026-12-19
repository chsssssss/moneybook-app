package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.test.runTest

/** 7 → 8 마이그레이션: 카테고리는 그대로 옮겨지고, 기본 카테고리만 아이콘이 채워지며, 거래 FK는 유지된다. */
class Migration7To8Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String?> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(if (statement.isNull(0)) null else statement.getText(0)) }
        }

    private suspend fun v7Connection(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .forEach { it.migrate(connection) }
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        // 기본 카테고리(이름을 바꾼 것 포함)와 사용자 카테고리
        connection.execSQL("INSERT INTO category VALUES ('default-expense-food', '밥값', 'EXPENSE', 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO category VALUES ('default-income-salary', '급여', 'INCOME', 0, 0, 1, 1)")
        connection.execSQL("INSERT INTO category VALUES ('mine', '반려동물', 'EXPENSE', 1, 1, 2, 3)")
        connection.execSQL(
            "INSERT INTO ledger_transaction VALUES ('t1', 'EXPENSE', 10000, '2026-12-16', 'ACCOUNT', 'bank', " +
                "NULL, NULL, 'mine', NULL, NULL, '사료', '', 1, 1, 'AUTO', '', 0)",
        )
        return connection
    }

    @Test
    fun keepsCategoriesAndFillsDefaultIcons() = runTest {
        val connection = v7Connection()
        try {
            MIGRATION_7_8.migrate(connection)

            assertEquals(
                listOf("default-expense-food", "default-income-salary", "mine"),
                query(connection, "SELECT id FROM category ORDER BY id"),
            )
            assertEquals(listOf("밥값", "급여", "반려동물"), query(connection, "SELECT name FROM category ORDER BY id"))
            assertEquals(listOf("1", "0", "1"), query(connection, "SELECT is_active FROM category ORDER BY id"))
            assertEquals(listOf("restaurant", "salary", null), query(connection, "SELECT icon FROM category ORDER BY id"))
            assertEquals(listOf("mine"), query(connection, "SELECT category_id FROM ledger_transaction"))
        } finally {
            connection.close()
        }
    }

    @Test
    fun foreignKeysToCategoryStillHold() = runTest {
        val connection = v7Connection()
        try {
            MIGRATION_7_8.migrate(connection)
            connection.execSQL("PRAGMA foreign_keys = ON")

            // 거래가 쓰는 카테고리는 지울 수 없고, 없는 카테고리로 거래를 넣을 수 없다
            assertFails { connection.execSQL("DELETE FROM category WHERE id = 'mine'") }
            assertFails {
                connection.execSQL(
                    "INSERT INTO ledger_transaction VALUES ('x', 'EXPENSE', 1, '2026-12-18', 'ACCOUNT', 'bank', " +
                        "NULL, NULL, 'ghost', NULL, NULL, '', '', 3, 3, 'AUTO', '', 0)",
                )
            }
        } finally {
            connection.close()
        }
    }
}
