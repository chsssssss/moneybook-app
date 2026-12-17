package io.github.chsssssss.moneybook.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * 1 → 2: 계좌·카테고리·확정 거래 테이블 추가(Phase 2.4). 기존 `app_settings`는 건드리지 않는다.
 * SQL은 Room이 만든 `shared/schemas/.../2.json`의 createSql과 같아야 한다(마이그레이션 테스트로 확인).
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_1_2_SQL.forEach { connection.execSQL(it) }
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

/**
 * 2 → 3: 반복 규칙·예정 거래 테이블 추가(Phase 4.1). 기존 테이블은 건드리지 않는다.
 * SQL은 Room이 만든 `shared/schemas/.../3.json`의 createSql과 같아야 한다(`RoomSchemaMatchTest`로 확인).
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_2_3_SQL.forEach { connection.execSQL(it) }
    }
}

internal val MIGRATION_2_3_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `recurring_rule` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
        "`transaction_type` TEXT NOT NULL, `amount` INTEGER NOT NULL, `is_variable_amount` INTEGER NOT NULL, " +
        "`frequency` TEXT NOT NULL, `repeat_interval` INTEGER NOT NULL, `start_date` TEXT NOT NULL, `end_date` TEXT, " +
        "`payment_method` TEXT, `account_id` TEXT, `destination_account_id` TEXT, `card_id` TEXT, `category_id` TEXT, " +
        "`auto_confirm` INTEGER NOT NULL, `status` TEXT NOT NULL, `trial_end_date` TEXT, `previous_rule_id` TEXT, " +
        "`memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`destination_account_id`) REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`previous_rule_id`) REFERENCES `recurring_rule`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_status` ON `recurring_rule` (`status`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_account_id` ON `recurring_rule` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_destination_account_id` ON `recurring_rule` (`destination_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_card_id` ON `recurring_rule` (`card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_category_id` ON `recurring_rule` (`category_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_previous_rule_id` ON `recurring_rule` (`previous_rule_id`)",
    "CREATE TABLE IF NOT EXISTS `scheduled_transaction` (`id` TEXT NOT NULL, `rule_id` TEXT NOT NULL, " +
        "`occurrence_index` INTEGER NOT NULL, `date` TEXT NOT NULL, `amount` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
        "`is_modified` INTEGER NOT NULL, `transaction_id` TEXT, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`rule_id`) REFERENCES `recurring_rule`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
        "FOREIGN KEY(`transaction_id`) REFERENCES `ledger_transaction`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_scheduled_transaction_rule_id_occurrence_index` " +
        "ON `scheduled_transaction` (`rule_id`, `occurrence_index`)",
    "CREATE INDEX IF NOT EXISTS `index_scheduled_transaction_date` ON `scheduled_transaction` (`date`)",
    "CREATE INDEX IF NOT EXISTS `index_scheduled_transaction_status` ON `scheduled_transaction` (`status`)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_scheduled_transaction_transaction_id` ON `scheduled_transaction` (`transaction_id`)",
)

/** 앱이 등록하는 모든 마이그레이션. 새 버전을 만들면 여기에 추가한다. */
val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
