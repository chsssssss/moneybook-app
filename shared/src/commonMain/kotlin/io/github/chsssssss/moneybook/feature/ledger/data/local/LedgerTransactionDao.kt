package io.github.chsssssss.moneybook.feature.ledger.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

@Dao
interface LedgerTransactionDao {
    @Query("SELECT * FROM ledger_transaction ORDER BY date, created_at")
    fun observeAll(): Flow<List<LedgerTransactionEntity>>

    /** 날짜가 [start] ~ [endInclusive]인 거래(ISO-8601 TEXT라 문자열 비교가 날짜 순서와 같다). */
    @Query("SELECT * FROM ledger_transaction WHERE date BETWEEN :start AND :endInclusive ORDER BY date, created_at")
    fun observeBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<LedgerTransactionEntity>>

    /** 가장 이른 거래 날짜(ISO-8601). 거래가 없으면 null. */
    @Query("SELECT MIN(date) FROM ledger_transaction")
    fun observeEarliestDate(): Flow<String?>

    /** 거래가 있는 날짜(ISO-8601, 중복 없음). 기간 선택에서 기록이 있는 달을 표시할 때 쓴다. */
    @Query("SELECT DISTINCT date FROM ledger_transaction")
    fun observeDistinctDates(): Flow<List<String>>

    @Query("SELECT * FROM ledger_transaction WHERE id = :id")
    suspend fun findById(id: String): LedgerTransactionEntity?

    @Query("SELECT * FROM ledger_transaction WHERE card_id = :cardId ORDER BY date, created_at")
    suspend fun findByCard(cardId: String): List<LedgerTransactionEntity>

    /** [originalId]에 연결된 환불 금액 합계. [excludeId]인 환불은 뺀다(수정 중인 환불 자신). */
    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM ledger_transaction " +
            "WHERE type = 'REFUND' AND original_transaction_id = :originalId AND id != :excludeId",
    )
    suspend fun refundTotal(originalId: String, excludeId: String): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: LedgerTransactionEntity)

    @Update
    suspend fun update(entity: LedgerTransactionEntity)

    @Query("DELETE FROM ledger_transaction WHERE id = :id")
    suspend fun deleteById(id: String)

    /** [originalId]의 환불들에 원거래의 '수입·지출에서 제외' 표시를 맞춘다. */
    @Query("UPDATE ledger_transaction SET excluded_from_stats = :excluded WHERE type = 'REFUND' AND original_transaction_id = :originalId")
    suspend fun setRefundsExcluded(originalId: String, excluded: Boolean)

    /** [originalId]의 환불들에 원거래의 연말정산 종류를 맞춘다. */
    @Query("UPDATE ledger_transaction SET tax_treatment = :treatment WHERE type = 'REFUND' AND original_transaction_id = :originalId")
    suspend fun setRefundsTaxTreatment(originalId: String, treatment: String)

    @Query("UPDATE ledger_transaction SET performance_override = :override, exclusion_tags = :tags WHERE id = :id")
    suspend fun updatePerformanceTag(id: String, override: String, tags: String)

    @Query(
        "SELECT id, performance_override, exclusion_tags FROM ledger_transaction " +
            "WHERE performance_override != 'AUTO' OR exclusion_tags != ''",
    )
    fun observePerformanceTags(): Flow<List<PerformanceTagRow>>
}

/** 카드 실적 태그만 읽는 조회 결과. */
data class PerformanceTagRow(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "performance_override") val performanceOverride: String,
    @ColumnInfo(name = "exclusion_tags") val exclusionTags: String,
)
