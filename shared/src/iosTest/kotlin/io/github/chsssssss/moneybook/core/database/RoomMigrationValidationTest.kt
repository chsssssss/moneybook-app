package io.github.chsssssss.moneybook.core.database

import androidx.room3.Room
import androidx.sqlite.execSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory

/**
 * v1 파일 DB를 만든 뒤 앱과 같은 설정(createAppDatabase)으로 열어, Room이 마이그레이션 결과를
 * v2 스키마와 비교·검증하게 한다. 스키마가 다르면 Room이 열 때 예외를 던진다.
 * (Android 호스트 테스트에서는 Context가 없어 파일 DB 빌더를 쓸 수 없어 iOS에서만 실행)
 */
@OptIn(ExperimentalForeignApi::class)
class RoomMigrationValidationTest {
    @Test
    fun roomOpensMigratedV1Database() = runTest {
        val path = NSTemporaryDirectory() + "migration-1-2-test.db"
        NSFileManager.defaultManager.removeItemAtPath(path, null)
        BundledSQLiteDriver().open(path).let { connection ->
            Migration1To2Test.V1_SCHEMA_SQL.forEach { connection.execSQL(it) }
            connection.execSQL("PRAGMA user_version = 1")
            connection.execSQL("INSERT INTO app_settings VALUES ('theme_mode', 'DARK', 1, 2)")
            connection.close()
        }

        val db = createAppDatabase(Room.databaseBuilder<AppDatabase>(name = path))
        try {
            assertEquals("DARK", db.appSettingsDao().observeValue("theme_mode").first())
            assertEquals(0, db.categoryDao().count())
            assertEquals(emptyList(), db.ledgerTransactionDao().observeAll().first())
        } finally {
            db.close()
            NSFileManager.defaultManager.removeItemAtPath(path, null)
        }
    }
}
