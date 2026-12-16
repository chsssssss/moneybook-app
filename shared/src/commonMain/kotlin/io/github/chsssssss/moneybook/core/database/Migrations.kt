package io.github.chsssssss.moneybook.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL

/**
 * 1 → 2: 계좌·카테고리·확정 거래 테이블 추가(Phase 2.4). 기존 `app_settings`는 건드리지 않는다.
 * SQL은 Room이 만든 `shared/schemas/.../2.json`의 createSql과 같아야 한다(마이그레이션 테스트로 확인).
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_1_2_SQL.forEach { connection.executeSQL(it) }
    }
}

internal val MIGRATION_1_2_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `account` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`initial_balance` INTEGER NOT NULL, `is_active` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, " +
        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `category` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`is_active` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_category_type` ON `category` (`type`)",
    "CREATE TABLE IF NOT EXISTS `ledger_transaction` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`amount` INTEGER NOT NULL, `date` TEXT NOT NULL, `payment_method` TEXT, `account_id` TEXT, " +
        "`destination_account_id` TEXT, `card_id` TEXT, `category_id` TEXT, `original_transaction_id` TEXT, " +
        "`direction` TEXT, `description` TEXT NOT NULL, `memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`destination_account_id`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`original_transaction_id`) REFERENCES `ledger_transaction`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_date` ON `ledger_transaction` (`date`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_account_id` ON `ledger_transaction` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_destination_account_id` ON `ledger_transaction` (`destination_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_card_id` ON `ledger_transaction` (`card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_category_id` ON `ledger_transaction` (`category_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_original_transaction_id` ON `ledger_transaction` (`original_transaction_id`)",
)

/** 앱이 등록하는 모든 마이그레이션. 새 버전을 만들면 여기에 추가한다. */
val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
