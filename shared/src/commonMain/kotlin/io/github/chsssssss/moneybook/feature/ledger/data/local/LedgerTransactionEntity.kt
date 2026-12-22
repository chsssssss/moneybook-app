package io.github.chsssssss.moneybook.feature.ledger.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountEntity
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardEntity
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * 확정 거래(단일 테이블, ADR-0004). 유형별로 쓰는 열이 다르고, 필수 필드 검증은 도메인·mapper가 한다.
 *
 * | type | account_id | destination_account_id | card_id | category_id | original_transaction_id | payment_method | direction |
 * |---|---|---|---|---|---|---|---|
 * | INCOME | 입금 | | | 수입 | | | |
 * | EXPENSE | 출금(현금·계좌·체크카드) | | 카드 | 지출 | | O | |
 * | TRANSFER | 출금 | 입금 | | | | | |
 * | REFUND | 원거래 복사 | | 원거래 복사 | 원거래 복사 | 원거래 | 원거래 복사 | |
 * | CARD_PAYMENT | 출금 | | 신용카드 | | | | |
 * | BALANCE_ADJUSTMENT | 대상 | | | | | | O |
 *
 * - card_id → user_card FK는 v4(Phase 5)에서 추가했다.
 * - performance_override(AUTO/INCLUDE/EXCLUDE)·exclusion_tags(ExclusionType 이름 쉼표 목록)는 카드 실적용(v4).
 * - excluded_from_stats(0/1)는 '수입·지출에서 제외' 표시(v7). 지출·수입·환불만 1이 될 수 있다.
 * - tax_treatment는 연말정산 종류(`TaxTreatment` 이름, v9). 지출·환불 외에는 AUTO다.
 * - 계좌·카테고리·원거래 FK는 RESTRICT: 참조되는 행은 삭제할 수 없다.
 */
@Entity(
    tableName = "ledger_transaction",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["destination_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = LedgerTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["original_transaction_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = UserCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["date"]),
        Index(value = ["account_id"]),
        Index(value = ["destination_account_id"]),
        Index(value = ["card_id"]),
        Index(value = ["category_id"]),
        Index(value = ["original_transaction_id"]),
    ],
)
data class LedgerTransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "payment_method")
    val paymentMethod: String?,
    @ColumnInfo(name = "account_id")
    val accountId: String?,
    @ColumnInfo(name = "destination_account_id")
    val destinationAccountId: String?,
    @ColumnInfo(name = "card_id")
    val cardId: String?,
    @ColumnInfo(name = "category_id")
    val categoryId: String?,
    @ColumnInfo(name = "original_transaction_id")
    val originalTransactionId: String?,
    @ColumnInfo(name = "direction")
    val direction: String?,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "memo")
    val memo: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
    @ColumnInfo(name = "performance_override")
    val performanceOverride: String,
    @ColumnInfo(name = "exclusion_tags")
    val exclusionTags: String,
    @ColumnInfo(name = "excluded_from_stats")
    val excludedFromStats: Boolean = false,
    @ColumnInfo(name = "tax_treatment")
    val taxTreatment: String = "AUTO",
)
