package io.github.chsssssss.moneybook.feature.ledger.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/** 수입·지출 카테고리. type은 `CategoryType` 이름. 삭제하지 않고 비활성화한다. */
@Entity(
    tableName = "category",
    indices = [Index(value = ["type"])],
)
data class CategoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
    /** `CategoryIcon.key`. null이면 아이콘 없음(v8에서 추가). */
    @ColumnInfo(name = "icon")
    val icon: String? = null,
)
