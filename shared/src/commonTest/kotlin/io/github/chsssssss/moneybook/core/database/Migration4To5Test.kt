package io.github.chsssssss.moneybook.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** 4 → 5 마이그레이션: 사용자 데이터는 그대로, 카탈로그 테이블과 FK·UNIQUE가 생긴다. */
class Migration4To5Test {
    private fun query(connection: SQLiteConnection, sql: String): List<String> =
        connection.prepare(sql).use { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }

    private suspend fun v4Connection(): SQLiteConnection {
        val connection = BundledSQLiteDriver().open(":memory:")
        Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
        MIGRATION_1_2.migrate(connection)
        MIGRATION_2_3.migrate(connection)
        MIGRATION_3_4.migrate(connection)
        connection.execSQL("INSERT INTO account VALUES ('bank', '통장', 'BANK', 0, 1, 0, 1, 1)")
        connection.execSQL("INSERT INTO user_card VALUES ('card', '가상 카드', 'CREDIT', 'bank', 1, 14, 'sample-card-001', 1, 0, 1, 1)")
        return connection
    }

    @Test
    fun addsCatalogTablesAndKeepsUserData() = runTest {
        val connection = v4Connection()
        try {
            MIGRATION_4_5.migrate(connection)

            val tables = query(connection, "SELECT name FROM sqlite_master WHERE type = 'table'")
            assertTrue(tables.containsAll(listOf("card_product", "card_product_revision", "catalog_metadata")), "$tables")
            assertEquals(listOf("card|sample-card-001"), query(connection, "SELECT id || '|' || catalog_card_id FROM user_card"))
            assertEquals(listOf("0"), query(connection, "SELECT COUNT(*) FROM card_product"))
        } finally {
            connection.close()
        }
    }

    @Test
    fun revisionNeedsProductAndIsUniquePerProduct() = runTest {
        val connection = v4Connection()
        try {
            MIGRATION_4_5.migrate(connection)
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL("INSERT INTO card_product VALUES ('sample-1', 'sample', '샘플카드', '샘플 생활카드', '', 'CREDIT', 'ACTIVE', 1, '샘플생활카드', 1)")
            // String.format은 JVM 전용이라 commonTest(iOS)에서 쓰지 않는다.
            fun revision(id: String, productId: String) =
                "INSERT INTO card_product_revision VALUES ('$id', '$productId', 1, 1, '2026-12-01', '2026-12-16', NULL, '', '[]', NULL, '[]', 1)"
            connection.execSQL(revision("sample-1@1", "sample-1"))

            assertFails { connection.execSQL(revision("ghost@1", "ghost")) }
            assertFails { connection.execSQL(revision("dup", "sample-1")) }
            assertFails { connection.execSQL("DELETE FROM card_product WHERE id = 'sample-1'") }
        } finally {
            connection.close()
        }
    }
}
