package io.github.chsssssss.moneybook.feature.recurring.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.chsssssss.moneybook.feature.ledger.data.local.LedgerTransactionEntity
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * 반복 규칙의 회차별 예정 거래(명세 6.6~6.8). 잔액·통계에는 넣지 않고 따로 표시·합산한다.
 *
 * - (rule_id, occurrence_index) UNIQUE: 같은 회차는 한 번만 만든다.
 * - status: PENDING·CONFIRMED·SKIPPED·CANCELED
 * - is_modified: 이 회차만 날짜·금액을 바꿨으면 1. 규칙을 바꿔도 덮어쓰지 않는다.
 * - transaction_id: 확정으로 만든 거래. UNIQUE라 한 거래가 두 회차에 연결되지 않는다(중복 확정 방지).
 */
@Entity(
    tableName = "scheduled_transaction",
    foreignKeys = [
        ForeignKey(
            entity = RecurringRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["rule_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = LedgerTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["rule_id", "occurrence_index"], unique = true),
        Index(value = ["date"]),
        Index(value = ["status"]),
        Index(value = ["transaction_id"], unique = true),
    ],
)
data class ScheduledTransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "rule_id")
    val ruleId: String,
    @ColumnInfo(name = "occurrence_index")
    val occurrenceIndex: Int,
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "is_modified")
    val isModified: Boolean,
    @ColumnInfo(name = "transaction_id")
    val transactionId: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
