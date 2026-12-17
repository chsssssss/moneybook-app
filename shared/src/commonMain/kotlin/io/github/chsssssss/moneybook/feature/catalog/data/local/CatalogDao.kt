package io.github.chsssssss.moneybook.feature.catalog.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    /** [pattern]은 정규화한 검색어를 LIKE용으로 감싼 값(`%`·`_`·`\`는 `\`로 이스케이프). 판매 중 상품이 앞. */
    @Query(
        "SELECT * FROM card_product WHERE search_key LIKE :pattern ESCAPE '\\' " +
            "ORDER BY CASE status WHEN 'ACTIVE' THEN 0 ELSE 1 END, issuer_name, name",
    )
    fun search(pattern: String): Flow<List<CardProductEntity>>

    @Query("SELECT * FROM card_product WHERE id = :id")
    suspend fun findProduct(id: String): CardProductEntity?

    @Query("SELECT * FROM card_product_revision WHERE product_id = :productId AND revision = :revision")
    suspend fun findRevision(productId: String, revision: Int): CardProductRevisionEntity?

    @Query("SELECT id, current_revision FROM card_product")
    suspend fun currentRevisions(): List<ProductRevisionRow>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(entity: CardProductEntity)

    @Update
    suspend fun updateProduct(entity: CardProductEntity)

    /** 이미 있는 (상품, revision)은 건너뛴다. 저장한 revision은 바꾸지 않는다. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRevision(entity: CardProductRevisionEntity)

    @Query("SELECT * FROM catalog_metadata WHERE id = 1")
    suspend fun findMetadata(): CatalogMetadataEntity?

    @Query("SELECT * FROM catalog_metadata WHERE id = 1")
    fun observeMetadata(): Flow<CatalogMetadataEntity?>

    /** 메타데이터 행은 자식 테이블이 없어 REPLACE로 덮어써도 된다. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMetadata(entity: CatalogMetadataEntity)

    @Query("UPDATE catalog_metadata SET last_checked_at = :at WHERE id = 1")
    suspend fun markChecked(at: Instant)
}

data class ProductRevisionRow(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "current_revision") val currentRevision: Int,
)
