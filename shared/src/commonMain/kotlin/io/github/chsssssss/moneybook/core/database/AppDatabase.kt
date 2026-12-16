package io.github.chsssssss.moneybook.core.database

import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import io.github.chsssssss.moneybook.feature.settings.data.local.AppSettingEntity
import io.github.chsssssss.moneybook.feature.settings.data.local.AppSettingsDao

/**
 * 앱의 단일 Room 데이터베이스.
 *
 * 스키마를 바꿀 때는 version 증가 + Migration + 마이그레이션 테스트 + `shared/schemas/` 커밋을 함께 한다.
 * 파괴적 마이그레이션은 쓰지 않는다.
 */
@Database(
    entities = [AppSettingEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
@ColumnTypeConverters(DateTimeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        const val FILE_NAME = "moneybook.db"
    }
}

// Room 컴파일러가 플랫폼별 actual 구현을 생성한다.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
