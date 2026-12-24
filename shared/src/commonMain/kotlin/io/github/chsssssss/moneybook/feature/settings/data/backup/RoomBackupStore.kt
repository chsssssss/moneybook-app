package io.github.chsssssss.moneybook.feature.settings.data.backup

import androidx.room3.TransactionScope
import androidx.room3.executeSQL
import androidx.room3.immediateTransaction
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.room3.PooledConnection
import androidx.sqlite.SQLiteStatement
import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupValue
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupStore
import kotlin.coroutines.cancellation.CancellationException

/**
 * Room DB의 사용자 데이터 테이블을 SQL로 직접 읽고 바꾼다(ADR-0011).
 *
 * - 대상 테이블은 [USER_TABLES]. 카드 카탈로그·Room 내부 테이블은 건드리지 않는다.
 * - 복구는 IMMEDIATE 트랜잭션 하나: FK 검사를 커밋 때로 미루고(`defer_foreign_keys`) 자식부터 지운 뒤
 *   부모부터 넣고, `foreign_key_check`로 확인한다. 제약 위반이면 롤백한다.
 * - FK가 모두 RESTRICT라 지울 때는 미뤄지지 않는다. 그래서 자식 테이블부터, 자기 참조 테이블은 참조되지 않는 행부터 지운다.
 * - 쓰기 연결을 쓰므로 끝나면 Room이 관찰 중인 Flow를 갱신한다.
 */
class RoomBackupStore(private val database: AppDatabase) : BackupStore {
    override val schemaVersion: Int = SCHEMA_VERSION

    override suspend fun layout(): Map<String, List<String>> =
        database.useReaderConnection { connection -> layoutOf(connection) }

    override suspend fun readAll(): List<BackupTable> =
        database.useReaderConnection { connection ->
            val layout = layoutOf(connection)
            USER_TABLES.map { table ->
                val columns = layout.getValue(table)
                val sql = "SELECT ${columns.joinToString { quote(it) }} FROM ${quote(table)} ORDER BY rowid"
                val rows = connection.usePrepared(sql) { statement ->
                    buildList { while (statement.step()) add(columns.indices.map { statement.valueAt(it) }) }
                }
                BackupTable(table, columns, rows)
            }
        }

    override suspend fun replaceAll(tables: List<BackupTable>): BackupError? {
        var failedTable: String? = null
        return try {
            database.useWriterConnection { transactor ->
                transactor.immediateTransaction<BackupError?> {
                    executeSQL("PRAGMA defer_foreign_keys = ON")
                    USER_TABLES.asReversed().forEach { table -> clear(table) }
                    val byName = tables.associateBy { it.name }
                    USER_TABLES.forEach { table ->
                        failedTable = table
                        byName[table]?.let { insertAll(it) }
                    }
                    failedTable = null
                    val violation = usePrepared("PRAGMA foreign_key_check") { if (it.step()) it.getText(0) else null }
                    if (violation != null) rollback(BackupError.ConstraintViolation(violation))
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // NOT NULL·UNIQUE·CHECK 위반은 SQLiteException으로 오고, 트랜잭션은 이미 롤백됐다.
            BackupError.ConstraintViolation(failedTable)
        }
    }

    private suspend fun TransactionScope<*>.clear(table: String) {
        val selfColumn = SELF_REFERENCES[table]
        if (selfColumn == null) {
            executeSQL("DELETE FROM ${quote(table)}")
            return
        }
        // 다른 행이 참조하지 않는 행부터 지우기를 반복한다(환불 → 원거래, 분할 규칙 → 이전 규칙).
        val q = quote(table)
        val c = quote(selfColumn)
        while (count(table) > 0) {
            executeSQL("DELETE FROM $q WHERE id NOT IN (SELECT $c FROM $q WHERE $c IS NOT NULL)")
        }
    }

    private suspend fun TransactionScope<*>.count(table: String): Long =
        usePrepared("SELECT COUNT(*) FROM ${quote(table)}") { it.step(); it.getLong(0) }

    private suspend fun TransactionScope<*>.insertAll(table: BackupTable) {
        if (table.rows.isEmpty()) return
        val sql = "INSERT INTO ${quote(table.name)} (${table.columns.joinToString { quote(it) }}) " +
            "VALUES (${table.columns.joinToString { "?" }})"
        usePrepared(sql) { statement ->
            table.rows.forEach { row ->
                row.forEachIndexed { index, value ->
                    when (value) {
                        null -> statement.bindNull(index + 1)
                        is BackupValue.Integer -> statement.bindLong(index + 1, value.value)
                        is BackupValue.Text -> statement.bindText(index + 1, value.value)
                    }
                }
                statement.step()
                statement.reset()
                statement.clearBindings()
            }
        }
    }

    private suspend fun layoutOf(connection: PooledConnection): Map<String, List<String>> =
        USER_TABLES.associateWith { table ->
            connection.usePrepared("PRAGMA table_info(${quote(table)})") { statement ->
                buildList { while (statement.step()) add(statement.getText(1)) }
            }
        }

    private fun SQLiteStatement.valueAt(index: Int): BackupValue? = when {
        isNull(index) -> null
        getColumnType(index) == SQLITE_INTEGER -> BackupValue.Integer(getLong(index))
        else -> BackupValue.Text(getText(index))
    }

    private fun quote(name: String) = "`$name`"

    companion object {
        /** AppDatabase.version과 같게 올린다(RoomBackupStoreTest가 확인). */
        const val SCHEMA_VERSION: Int = 10

        /**
         * 백업 대상 테이블. 부모가 자식보다 먼저 오게 둔다(넣을 때 이 순서, 지울 때 반대 순서).
         * 사용자 데이터 테이블을 새로 만들면 여기에 넣는다(RoomBackupStoreTest가 빠진 테이블을 찾는다).
         */
        val USER_TABLES: List<String> = listOf(
            "app_settings",
            "account",
            "category",
            "user_card",
            "recurring_rule",
            "ledger_transaction",
            "scheduled_transaction",
            "card_performance_policy",
            "card_performance_tier",
            "card_performance_adjustment",
            "savings_product",
            "year_end_tax_setting",
            "year_end_tax_category_rule",
            "year_end_tax_subscription_account",
        )

        /** 백업하지 않는 테이블: 카드 카탈로그(앱이 다시 받는다). */
        val EXCLUDED_TABLES: Set<String> = setOf("card_product", "card_product_revision", "catalog_metadata")

        private val SELF_REFERENCES = mapOf(
            "ledger_transaction" to "original_transaction_id",
            "recurring_rule" to "previous_rule_id",
        )

        /** SQLite 기본 타입 코드(sqlite3_column_type의 SQLITE_INTEGER). */
        private const val SQLITE_INTEGER = 1
    }
}
