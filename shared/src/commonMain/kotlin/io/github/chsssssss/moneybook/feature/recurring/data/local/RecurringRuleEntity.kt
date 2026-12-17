package io.github.chsssssss.moneybook.feature.recurring.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountEntity
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardEntity
import io.github.chsssssss.moneybook.feature.ledger.data.local.CategoryEntity
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * 반복 거래 규칙(명세 6.4, ADR-0005 초안). 일정 기준일은 [startDate]에서 정한다.
 *
 * - kind: INCOME·FIXED_EXPENSE·SUBSCRIPTION·TRANSFER·OTHER (정기관리 탭 분류)
 * - transaction_type: INCOME·EXPENSE·TRANSFER (확정 시 만드는 거래 유형)
 * - frequency: DAILY·WEEKLY·MONTHLY·YEARLY, repeat_interval: 1~99
 * - status: ACTIVE·PAUSED·ENDED
 * - previous_rule_id: 일정을 바꿀 때 규칙을 나눈 경우 이전 규칙(C8)
 * - card_id → user_card FK는 v4(Phase 5)에서 추가했다.
 * - 계좌·카테고리·이전 규칙 FK는 RESTRICT: 규칙은 삭제하지 않고 종료한다.
 */
@Entity(
    tableName = "recurring_rule",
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
            entity = RecurringRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["previous_rule_id"],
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
        Index(value = ["status"]),
        Index(value = ["account_id"]),
        Index(value = ["destination_account_id"]),
        Index(value = ["card_id"]),
        Index(value = ["category_id"]),
        Index(value = ["previous_rule_id"]),
    ],
)
data class RecurringRuleEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "kind")
    val kind: String,
    @ColumnInfo(name = "transaction_type")
    val transactionType: String,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "is_variable_amount")
    val isVariableAmount: Boolean,
    @ColumnInfo(name = "frequency")
    val frequency: String,
    @ColumnInfo(name = "repeat_interval")
    val repeatInterval: Int,
    @ColumnInfo(name = "start_date")
    val startDate: LocalDate,
    @ColumnInfo(name = "end_date")
    val endDate: LocalDate?,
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
    @ColumnInfo(name = "auto_confirm")
    val autoConfirm: Boolean,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "trial_end_date")
    val trialEndDate: LocalDate?,
    @ColumnInfo(name = "previous_rule_id")
    val previousRuleId: String?,
    @ColumnInfo(name = "memo")
    val memo: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
