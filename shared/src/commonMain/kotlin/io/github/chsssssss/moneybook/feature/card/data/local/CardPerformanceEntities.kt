package io.github.chsssssss.moneybook.feature.card.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/**
 * 사용자가 입력한 카드 실적 정책의 한 버전(ACCOUNTING_RULES 5.4). 정책이 바뀌면 새 버전 행을 만든다.
 *
 * - effective_from: 적용 시작 달 `YYYY-MM`. 카드별로 하나뿐이다.
 * - basis: PerformanceBasis, refund_month_rule: RefundMonthRule.
 * - excluded_types: ExclusionType 이름을 쉼표로 이은 값. 없으면 빈 문자열.
 */
@Entity(
    tableName = "card_performance_policy",
    foreignKeys = [
        ForeignKey(
            entity = UserCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["card_id", "effective_from"], unique = true),
    ],
)
data class CardPerformancePolicyEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "card_id")
    val cardId: String,
    @ColumnInfo(name = "effective_from")
    val effectiveFrom: String,
    @ColumnInfo(name = "basis")
    val basis: String,
    @ColumnInfo(name = "refund_month_rule")
    val refundMonthRule: String,
    @ColumnInfo(name = "excluded_types")
    val excludedTypes: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)

/** 정책 버전의 실적 구간. 한 버전 안에서 금액은 중복되지 않는다. */
@Entity(
    tableName = "card_performance_tier",
    foreignKeys = [
        ForeignKey(
            entity = CardPerformancePolicyEntity::class,
            parentColumns = ["id"],
            childColumns = ["policy_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["policy_id", "amount"], unique = true),
    ],
)
data class CardPerformanceTierEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "policy_id")
    val policyId: String,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "name")
    val name: String,
)

/** 월별 수동 실적 보정. month = `YYYY-MM`, amount는 부호가 있다(음수 = 차감). */
@Entity(
    tableName = "card_performance_adjustment",
    foreignKeys = [
        ForeignKey(
            entity = UserCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["card_id", "month"]),
    ],
)
data class CardPerformanceAdjustmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "card_id")
    val cardId: String,
    @ColumnInfo(name = "month")
    val month: String,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "memo")
    val memo: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
