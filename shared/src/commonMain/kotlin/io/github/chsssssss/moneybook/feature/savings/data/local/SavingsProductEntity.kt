package io.github.chsssssss.moneybook.feature.savings.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountEntity
import io.github.chsssssss.moneybook.feature.recurring.data.local.RecurringRuleEntity
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * 예적금 상세(Phase 7, ADR-0010). 저축성 계좌 하나에 한 행이다(account_id UNIQUE).
 * 상품명은 계좌 이름을 쓴다. 잔액은 계좌의 확정 거래로 계산한다.
 *
 * - type: FIXED_DEPOSIT·INSTALLMENT_SAVINGS·FLEXIBLE_SAVINGS
 * - payment_day: 1~28, 월 납입이 없으면(월 납입액 0) null
 * - interest_method: SIMPLE·MONTHLY_COMPOUND, tax_type: GENERAL·TAX_FREE, annual_rate_bp: 연이율(100bp = 1%)
 * - withdrawal_account_id: 납입 출금 계좌, maturity_account_id: 만기 입금 계좌
 * - recurring_rule_id: 납입 반복 이체 규칙(정기적금 등). 규칙은 삭제하지 않고 종료한다.
 * - status: ACTIVE·MATURED·TERMINATED. 행은 삭제하지 않는다.
 */
@Entity(
    tableName = "savings_product",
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
            childColumns = ["withdrawal_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["maturity_account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = RecurringRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["recurring_rule_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["account_id"], unique = true),
        Index(value = ["withdrawal_account_id"]),
        Index(value = ["maturity_account_id"]),
        Index(value = ["recurring_rule_id"]),
    ],
)
data class SavingsProductEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "institution")
    val institution: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "initial_amount")
    val initialAmount: Long,
    @ColumnInfo(name = "monthly_amount")
    val monthlyAmount: Long,
    @ColumnInfo(name = "payment_day")
    val paymentDay: Int?,
    @ColumnInfo(name = "start_date")
    val startDate: LocalDate,
    @ColumnInfo(name = "maturity_date")
    val maturityDate: LocalDate,
    @ColumnInfo(name = "annual_rate_bp")
    val annualRateBp: Int,
    @ColumnInfo(name = "interest_method")
    val interestMethod: String,
    @ColumnInfo(name = "tax_type")
    val taxType: String,
    @ColumnInfo(name = "withdrawal_account_id")
    val withdrawalAccountId: String?,
    @ColumnInfo(name = "maturity_account_id")
    val maturityAccountId: String?,
    @ColumnInfo(name = "recurring_rule_id")
    val recurringRuleId: String?,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
