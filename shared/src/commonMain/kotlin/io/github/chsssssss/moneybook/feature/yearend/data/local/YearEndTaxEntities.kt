package io.github.chsssssss.moneybook.feature.yearend.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountEntity
import io.github.chsssssss.moneybook.feature.ledger.data.local.CategoryEntity
import kotlin.time.Instant

/** 연도별 연말정산 기준(v9, ADR-0017. 원천징수영수증 칸 3개는 v11, ADR-0028). 사용자가 넣은 값만 있고, 비운 칸은 NULL이다. 비율은 basis point. */
@Entity(tableName = "year_end_tax_setting")
data class YearEndTaxSettingEntity(
    @PrimaryKey
    @ColumnInfo(name = "year")
    val year: Int,
    @ColumnInfo(name = "total_salary")
    val totalSalary: Long?,
    @ColumnInfo(name = "minimum_rate_bp")
    val minimumRateBp: Int?,
    @ColumnInfo(name = "credit_rate_bp")
    val creditRateBp: Int?,
    @ColumnInfo(name = "debit_rate_bp")
    val debitRateBp: Int?,
    @ColumnInfo(name = "transport_rate_bp")
    val transportRateBp: Int?,
    @ColumnInfo(name = "culture_rate_bp")
    val cultureRateBp: Int?,
    @ColumnInfo(name = "market_rate_bp")
    val marketRateBp: Int?,
    @ColumnInfo(name = "base_limit")
    val baseLimit: Long?,
    @ColumnInfo(name = "extra_limit")
    val extraLimit: Long?,
    @ColumnInfo(name = "subscription_rate_bp")
    val subscriptionRateBp: Int?,
    @ColumnInfo(name = "subscription_payment_limit")
    val subscriptionPaymentLimit: Long?,
    @ColumnInfo(name = "rent_rate_bp")
    val rentRateBp: Int?,
    @ColumnInfo(name = "rent_payment_limit")
    val rentPaymentLimit: Long?,
    @ColumnInfo(name = "lease_loan_rate_bp")
    val leaseLoanRateBp: Int?,
    @ColumnInfo(name = "housing_limit")
    val housingLimit: Long?,
    @ColumnInfo(name = "taxable_base")
    val taxableBase: Long?,
    @ColumnInfo(name = "determined_tax")
    val determinedTax: Long?,
    @ColumnInfo(name = "previous_rent_credit")
    val previousRentCredit: Long?,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)

/** 카테고리 → 연말정산 종류 연결(v9). treatment는 `TaxTreatment` 이름. 연결을 지우면 행을 지운다. */
@Entity(
    tableName = "year_end_tax_category_rule",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class YearEndTaxCategoryRuleEntity(
    @PrimaryKey
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "treatment")
    val treatment: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)

/** 청약통장으로 고른 계좌(v9). 이 계좌로 들어온 이체를 청약 납입액으로 본다. */
@Entity(
    tableName = "year_end_tax_subscription_account",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class YearEndTaxSubscriptionAccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
)
