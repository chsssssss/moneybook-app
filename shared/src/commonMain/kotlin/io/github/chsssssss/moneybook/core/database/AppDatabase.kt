package io.github.chsssssss.moneybook.core.database

import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountDao
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceAdjustmentEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceDao
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformancePolicyEntity
import io.github.chsssssss.moneybook.feature.card.data.local.CardPerformanceTierEntity
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardDao
import io.github.chsssssss.moneybook.feature.card.data.local.UserCardEntity
import io.github.chsssssss.moneybook.feature.catalog.data.local.CardProductEntity
import io.github.chsssssss.moneybook.feature.catalog.data.local.CardProductRevisionEntity
import io.github.chsssssss.moneybook.feature.catalog.data.local.CatalogDao
import io.github.chsssssss.moneybook.feature.catalog.data.local.CatalogMetadataEntity
import io.github.chsssssss.moneybook.feature.ledger.data.local.CategoryDao
import io.github.chsssssss.moneybook.feature.ledger.data.local.CategoryEntity
import io.github.chsssssss.moneybook.feature.ledger.data.local.LedgerTransactionDao
import io.github.chsssssss.moneybook.feature.ledger.data.local.LedgerTransactionEntity
import io.github.chsssssss.moneybook.feature.recurring.data.local.RecurringRuleDao
import io.github.chsssssss.moneybook.feature.recurring.data.local.RecurringRuleEntity
import io.github.chsssssss.moneybook.feature.recurring.data.local.ScheduledTransactionDao
import io.github.chsssssss.moneybook.feature.recurring.data.local.ScheduledTransactionEntity
import io.github.chsssssss.moneybook.feature.savings.data.local.SavingsProductDao
import io.github.chsssssss.moneybook.feature.savings.data.local.SavingsProductEntity
import io.github.chsssssss.moneybook.feature.settings.data.local.AppSettingEntity
import io.github.chsssssss.moneybook.feature.settings.data.local.AppSettingsDao
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxCategoryRuleEntity
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxDao
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxSettingEntity
import io.github.chsssssss.moneybook.feature.yearend.data.local.YearEndTaxSubscriptionAccountEntity

/**
 * 앱의 단일 Room 데이터베이스.
 *
 * 스키마를 바꿀 때는 version 증가 + Migration + 마이그레이션 테스트 + `shared/schemas/` 커밋을 함께 한다.
 * 파괴적 마이그레이션은 쓰지 않는다. 마이그레이션 목록: [ALL_MIGRATIONS].
 *
 * - v1: app_settings
 * - v2: account, category, ledger_transaction (Phase 2.4)
 * - v3: recurring_rule, scheduled_transaction (Phase 4.1)
 * - v4: user_card, card_performance_policy·tier·adjustment, 거래 실적 열, card_id FK (Phase 5.1)
 * - v5: card_product, card_product_revision, catalog_metadata (Phase 6, ADR-0007)
 * - v6: savings_product (Phase 7, ADR-0010)
 * - v7: ledger_transaction.excluded_from_stats '수입·지출에서 제외' (ADR-0012)
 * - v8: category.icon 카테고리 아이콘(ADR-0015)
 * - v9: year_end_tax_setting·category_rule·subscription_account, ledger_transaction.tax_treatment (ADR-0017)
 * - v10: user_card.auto_payment·auto_paid_through 결제일 자동 상환(ADR-0023)
 */
@Database(
    entities = [
        AppSettingEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        LedgerTransactionEntity::class,
        RecurringRuleEntity::class,
        ScheduledTransactionEntity::class,
        UserCardEntity::class,
        CardPerformancePolicyEntity::class,
        CardPerformanceTierEntity::class,
        CardPerformanceAdjustmentEntity::class,
        CardProductEntity::class,
        CardProductRevisionEntity::class,
        CatalogMetadataEntity::class,
        SavingsProductEntity::class,
        YearEndTaxSettingEntity::class,
        YearEndTaxCategoryRuleEntity::class,
        YearEndTaxSubscriptionAccountEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
@ColumnTypeConverters(DateTimeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao

    abstract fun accountDao(): AccountDao

    abstract fun categoryDao(): CategoryDao

    abstract fun ledgerTransactionDao(): LedgerTransactionDao

    abstract fun recurringRuleDao(): RecurringRuleDao

    abstract fun scheduledTransactionDao(): ScheduledTransactionDao

    abstract fun userCardDao(): UserCardDao

    abstract fun cardPerformanceDao(): CardPerformanceDao

    abstract fun catalogDao(): CatalogDao

    abstract fun savingsProductDao(): SavingsProductDao

    abstract fun yearEndTaxDao(): YearEndTaxDao

    companion object {
        const val FILE_NAME = "moneybook.db"
    }
}

// Room 컴파일러가 플랫폼별 actual 구현을 생성한다.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
