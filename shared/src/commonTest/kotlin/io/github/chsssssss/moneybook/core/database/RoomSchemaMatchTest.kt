package io.github.chsssssss.moneybook.core.database

import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/**
 * v1에서 모든 마이그레이션을 거친 스키마가 Room이 새로 만든 스키마(엔티티 = `shared/schemas/` 최신 JSON)와
 * 같은지 확인한다. 테이블·인덱스의 SQL을 이름별로 비교한다(Android 호스트·iOS 공통).
 *
 * 테이블을 새로 만들어 이름을 바꾸면(v4) SQLite가 저장된 SQL의 테이블 이름을 큰따옴표로 바꿔 적는다.
 * 의미는 같으므로 `CREATE TABLE "x"`는 `CREATE TABLE `x``로 맞춰 비교한다.
 */
class RoomSchemaMatchTest {
    private val schemaQuery =
        "SELECT name, sql FROM sqlite_master WHERE type IN ('table', 'index') AND sql IS NOT NULL " +
            "AND name NOT IN ('room_master_table', 'android_metadata', 'sqlite_sequence') ORDER BY name"

    private fun schemaOf(connection: SQLiteConnection): Map<String, String> =
        connection.prepare(schemaQuery).use { statement ->
            buildMap { while (statement.step()) put(statement.getText(0), normalized(statement.getText(1))) }
        }

    private fun normalized(sql: String): String = renamedTable.replace(sql) { "CREATE TABLE `${it.groupValues[1]}`" }

    private val renamedTable = Regex("^CREATE TABLE \"([^\"]+)\"")

    @Test
    fun migratedSchemaMatchesFreshRoomSchema() = runTest {
        val db = createTestDatabase()
        val fresh = try {
            db.useReaderConnection { connection ->
                connection.usePrepared(schemaQuery) { statement ->
                    buildMap { while (statement.step()) put(statement.getText(0), statement.getText(1)) }
                }
            }
        } finally {
            db.close()
        }

        val connection = BundledSQLiteDriver().open(":memory:")
        val migrated = try {
            Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
            ALL_MIGRATIONS.forEach { it.migrate(connection) }
            schemaOf(connection)
        } finally {
            connection.close()
        }

        assertEquals(fresh.keys, migrated.keys)
        fresh.forEach { (name, sql) -> assertEquals(sql, migrated[name], name) }
    }
}
