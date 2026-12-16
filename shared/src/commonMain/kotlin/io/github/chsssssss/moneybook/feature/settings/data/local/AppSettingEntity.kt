package io.github.chsssssss.moneybook.feature.settings.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/**
 * 앱 설정 키-값 저장소(ADR-0006). 설정 항목마다 열을 추가하는 대신 키로 구분해
 * 설정이 늘어도 스키마 변경 없이 대응한다. 값의 해석은 Repository가 맡는다.
 */
@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey
    @ColumnInfo(name = "key")
    val key: String,
    @ColumnInfo(name = "value")
    val value: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
