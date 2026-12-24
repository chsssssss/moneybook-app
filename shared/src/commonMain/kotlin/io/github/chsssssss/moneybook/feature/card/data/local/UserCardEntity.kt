package io.github.chsssssss.moneybook.feature.card.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountEntity
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * 사용자 카드(Phase 5.1). 삭제하지 않고 [isActive]로 비활성화한다.
 *
 * - kind: CHECK/CREDIT. linked_account_id: 체크카드는 연결 계좌, 신용카드는 대금 출금 계좌.
 * - billing_start_day(1~28)·payment_day(1~31): 신용카드 이용기간(ACCOUNTING_RULES 5.3). 비우면 미상환 총액만 보여준다.
 * - auto_payment: 결제일에 대금 상환을 자동으로 기록할지. auto_paid_through: 어느 날짜까지의 결제일을 처리했는지(ADR-0023).
 * - catalog_card_id: 카드 상품 카탈로그 ID(Phase 6). 카탈로그 테이블과 FK를 걸지 않는다(사용자 데이터와 분리).
 */
@Entity(
    tableName = "user_card",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["linked_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["linked_account_id"]),
    ],
)
data class UserCardEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "kind")
    val kind: String,
    @ColumnInfo(name = "linked_account_id")
    val linkedAccountId: String?,
    @ColumnInfo(name = "billing_start_day")
    val billingStartDay: Int?,
    @ColumnInfo(name = "payment_day")
    val paymentDay: Int?,
    @ColumnInfo(name = "auto_payment")
    val autoPayment: Boolean,
    @ColumnInfo(name = "auto_paid_through")
    val autoPaidThrough: LocalDate?,
    @ColumnInfo(name = "catalog_card_id")
    val catalogCardId: String?,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
