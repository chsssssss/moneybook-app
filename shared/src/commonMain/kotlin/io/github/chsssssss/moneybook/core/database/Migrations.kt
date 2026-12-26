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

/**
 * 3 → 4: 사용자 카드·카드 실적 테이블 추가, 거래에 실적 열 추가, 거래·반복 규칙 card_id에 FK 추가(Phase 5.1).
 *
 * SQLite는 기존 테이블에 FK를 더할 수 없어서 `ledger_transaction`·`recurring_rule`은 새로 만들어 옮긴다
 * (새 테이블 생성 → 복사 → 기존 삭제 → 이름 변경 → 인덱스 재생성). 기존 거래의 실적 열은 AUTO·빈 태그로 채운다.
 * Room은 마이그레이션이 끝난 뒤 FK 검사를 켜므로, 마지막에 `PRAGMA foreign_key_check`로 위반이 없는지 확인한다.
 * SQL은 Room이 만든 `shared/schemas/.../4.json`의 createSql과 같아야 한다(`RoomSchemaMatchTest`로 확인).
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_3_4_SQL.forEach { connection.execSQL(it) }
        connection.prepare("PRAGMA foreign_key_check").use { statement ->
            check(!statement.step()) { "v4 마이그레이션 후 FK 위반: ${statement.getText(0)}" }
        }
    }
}

private const val RESTRICT = "ON UPDATE NO ACTION ON DELETE RESTRICT"

private val LEDGER_V3_COLUMNS = "`id`, `type`, `amount`, `date`, `payment_method`, `account_id`, " +
    "`destination_account_id`, `card_id`, `category_id`, `original_transaction_id`, `direction`, `description`, " +
    "`memo`, `created_at`, `updated_at`"

private val RECURRING_COLUMNS = "`id`, `name`, `kind`, `transaction_type`, `amount`, `is_variable_amount`, " +
    "`frequency`, `repeat_interval`, `start_date`, `end_date`, `payment_method`, `account_id`, " +
    "`destination_account_id`, `card_id`, `category_id`, `auto_confirm`, `status`, `trial_end_date`, " +
    "`previous_rule_id`, `memo`, `created_at`, `updated_at`"

internal val MIGRATION_3_4_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `user_card` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
        "`linked_account_id` TEXT, `billing_start_day` INTEGER, `payment_day` INTEGER, `catalog_card_id` TEXT, " +
        "`is_active` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`linked_account_id`) REFERENCES `account`(`id`) $RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_user_card_linked_account_id` ON `user_card` (`linked_account_id`)",
    "CREATE TABLE IF NOT EXISTS `card_performance_policy` (`id` TEXT NOT NULL, `card_id` TEXT NOT NULL, " +
        "`effective_from` TEXT NOT NULL, `basis` TEXT NOT NULL, `refund_month_rule` TEXT NOT NULL, " +
        "`excluded_types` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, " +
        "PRIMARY KEY(`id`), FOREIGN KEY(`card_id`) REFERENCES `user_card`(`id`) $RESTRICT )",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_card_performance_policy_card_id_effective_from` " +
        "ON `card_performance_policy` (`card_id`, `effective_from`)",
    "CREATE TABLE IF NOT EXISTS `card_performance_tier` (`id` TEXT NOT NULL, `policy_id` TEXT NOT NULL, " +
        "`amount` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`policy_id`) REFERENCES `card_performance_policy`(`id`) $RESTRICT )",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_card_performance_tier_policy_id_amount` " +
        "ON `card_performance_tier` (`policy_id`, `amount`)",
    "CREATE TABLE IF NOT EXISTS `card_performance_adjustment` (`id` TEXT NOT NULL, `card_id` TEXT NOT NULL, " +
        "`month` TEXT NOT NULL, `amount` INTEGER NOT NULL, `memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`card_id`) REFERENCES `user_card`(`id`) $RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_card_performance_adjustment_card_id_month` " +
        "ON `card_performance_adjustment` (`card_id`, `month`)",
    // ledger_transaction 재생성
    "CREATE TABLE IF NOT EXISTS `_new_ledger_transaction` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`amount` INTEGER NOT NULL, `date` TEXT NOT NULL, `payment_method` TEXT, `account_id` TEXT, " +
        "`destination_account_id` TEXT, `card_id` TEXT, `category_id` TEXT, `original_transaction_id` TEXT, " +
        "`direction` TEXT, `description` TEXT NOT NULL, `memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, `performance_override` TEXT NOT NULL, `exclusion_tags` TEXT NOT NULL, " +
        "PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`destination_account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`original_transaction_id`) REFERENCES `ledger_transaction`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`card_id`) REFERENCES `user_card`(`id`) $RESTRICT )",
    "INSERT INTO `_new_ledger_transaction` ($LEDGER_V3_COLUMNS, `performance_override`, `exclusion_tags`) " +
        "SELECT $LEDGER_V3_COLUMNS, 'AUTO', '' FROM `ledger_transaction`",
    "DROP TABLE `ledger_transaction`",
    "ALTER TABLE `_new_ledger_transaction` RENAME TO `ledger_transaction`",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_date` ON `ledger_transaction` (`date`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_account_id` ON `ledger_transaction` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_destination_account_id` ON `ledger_transaction` (`destination_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_card_id` ON `ledger_transaction` (`card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_category_id` ON `ledger_transaction` (`category_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_original_transaction_id` ON `ledger_transaction` (`original_transaction_id`)",
    // recurring_rule 재생성
    "CREATE TABLE IF NOT EXISTS `_new_recurring_rule` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
        "`transaction_type` TEXT NOT NULL, `amount` INTEGER NOT NULL, `is_variable_amount` INTEGER NOT NULL, " +
        "`frequency` TEXT NOT NULL, `repeat_interval` INTEGER NOT NULL, `start_date` TEXT NOT NULL, `end_date` TEXT, " +
        "`payment_method` TEXT, `account_id` TEXT, `destination_account_id` TEXT, `card_id` TEXT, `category_id` TEXT, " +
        "`auto_confirm` INTEGER NOT NULL, `status` TEXT NOT NULL, `trial_end_date` TEXT, `previous_rule_id` TEXT, " +
        "`memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`destination_account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`previous_rule_id`) REFERENCES `recurring_rule`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`card_id`) REFERENCES `user_card`(`id`) $RESTRICT )",
    "INSERT INTO `_new_recurring_rule` ($RECURRING_COLUMNS) SELECT $RECURRING_COLUMNS FROM `recurring_rule`",
    "DROP TABLE `recurring_rule`",
    "ALTER TABLE `_new_recurring_rule` RENAME TO `recurring_rule`",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_status` ON `recurring_rule` (`status`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_account_id` ON `recurring_rule` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_destination_account_id` ON `recurring_rule` (`destination_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_card_id` ON `recurring_rule` (`card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_category_id` ON `recurring_rule` (`category_id`)",
    "CREATE INDEX IF NOT EXISTS `index_recurring_rule_previous_rule_id` ON `recurring_rule` (`previous_rule_id`)",
)

/**
 * 4 → 5: 카드 카탈로그 테이블(Phase 6, ADR-0007). 사용자 데이터 테이블은 바꾸지 않는다.
 * 카탈로그 데이터는 앱이 처음 실행될 때 내장 JSON에서 채운다(마이그레이션에서는 빈 테이블만 만든다).
 * SQL은 Room이 만든 `shared/schemas/.../5.json`의 createSql과 같아야 한다(`RoomSchemaMatchTest`로 확인).
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_4_5_SQL.forEach { connection.execSQL(it) }
    }
}

internal val MIGRATION_4_5_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `card_product` (`id` TEXT NOT NULL, `issuer_id` TEXT NOT NULL, " +
        "`issuer_name` TEXT NOT NULL, `name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
        "`status` TEXT NOT NULL, `current_revision` INTEGER NOT NULL, `search_key` TEXT NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `card_product_revision` (`id` TEXT NOT NULL, `product_id` TEXT NOT NULL, " +
        "`revision` INTEGER NOT NULL, `catalog_version` INTEGER NOT NULL, `effective_from` TEXT NOT NULL, " +
        "`verified_at` TEXT NOT NULL, `source_url` TEXT, `notes` TEXT NOT NULL, `annual_fees` TEXT NOT NULL, " +
        "`performance` TEXT, `benefits` TEXT NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`product_id`) REFERENCES `card_product`(`id`) $RESTRICT )",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_card_product_revision_product_id_revision` " +
        "ON `card_product_revision` (`product_id`, `revision`)",
    "CREATE TABLE IF NOT EXISTS `catalog_metadata` (`id` INTEGER NOT NULL, `schema_version` INTEGER NOT NULL, " +
        "`catalog_version` INTEGER NOT NULL, `published_at` INTEGER, `source` TEXT NOT NULL, " +
        "`last_checked_at` INTEGER, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))",
)

/**
 * 5 → 6: 예적금 상세 테이블(Phase 7, ADR-0010). 기존 테이블은 바꾸지 않는다.
 * SQL은 Room이 만든 `shared/schemas/.../6.json`의 createSql과 같아야 한다(`RoomSchemaMatchTest`로 확인).
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_5_6_SQL.forEach { connection.execSQL(it) }
    }
}

internal val MIGRATION_5_6_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `savings_product` (`id` TEXT NOT NULL, `account_id` TEXT NOT NULL, " +
        "`institution` TEXT NOT NULL, `type` TEXT NOT NULL, `initial_amount` INTEGER NOT NULL, " +
        "`monthly_amount` INTEGER NOT NULL, `payment_day` INTEGER, `start_date` TEXT NOT NULL, " +
        "`maturity_date` TEXT NOT NULL, `annual_rate_bp` INTEGER NOT NULL, `interest_method` TEXT NOT NULL, " +
        "`tax_type` TEXT NOT NULL, `withdrawal_account_id` TEXT, `maturity_account_id` TEXT, " +
        "`recurring_rule_id` TEXT, `status` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`withdrawal_account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`maturity_account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`recurring_rule_id`) REFERENCES `recurring_rule`(`id`) $RESTRICT )",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_savings_product_account_id` ON `savings_product` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_savings_product_withdrawal_account_id` " +
        "ON `savings_product` (`withdrawal_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_savings_product_maturity_account_id` " +
        "ON `savings_product` (`maturity_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_savings_product_recurring_rule_id` ON `savings_product` (`recurring_rule_id`)",
)

/**
 * 6 → 7: 거래에 '수입·지출에서 제외' 열(`excluded_from_stats`, 기존 거래는 0) 추가(ADR-0012).
 *
 * `ALTER TABLE ADD COLUMN`은 열 정의를 FK 절 뒤에 붙여 Room이 만드는 SQL과 달라지므로,
 * v4처럼 새 테이블 생성 → 복사 → 기존 삭제 → 이름 변경 → 인덱스 재생성으로 옮긴다.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_6_7_SQL.forEach { connection.execSQL(it) }
        connection.prepare("PRAGMA foreign_key_check").use { statement ->
            check(!statement.step()) { "v7 마이그레이션 후 FK 위반: ${statement.getText(0)}" }
        }
    }
}

private val LEDGER_V6_COLUMNS = "$LEDGER_V3_COLUMNS, `performance_override`, `exclusion_tags`"

internal val MIGRATION_6_7_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `_new_ledger_transaction` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`amount` INTEGER NOT NULL, `date` TEXT NOT NULL, `payment_method` TEXT, `account_id` TEXT, " +
        "`destination_account_id` TEXT, `card_id` TEXT, `category_id` TEXT, `original_transaction_id` TEXT, " +
        "`direction` TEXT, `description` TEXT NOT NULL, `memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, `performance_override` TEXT NOT NULL, `exclusion_tags` TEXT NOT NULL, " +
        "`excluded_from_stats` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`destination_account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`original_transaction_id`) REFERENCES `ledger_transaction`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`card_id`) REFERENCES `user_card`(`id`) $RESTRICT )",
    "INSERT INTO `_new_ledger_transaction` ($LEDGER_V6_COLUMNS, `excluded_from_stats`) " +
        "SELECT $LEDGER_V6_COLUMNS, 0 FROM `ledger_transaction`",
    "DROP TABLE `ledger_transaction`",
    "ALTER TABLE `_new_ledger_transaction` RENAME TO `ledger_transaction`",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_date` ON `ledger_transaction` (`date`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_account_id` ON `ledger_transaction` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_destination_account_id` ON `ledger_transaction` (`destination_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_card_id` ON `ledger_transaction` (`card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_category_id` ON `ledger_transaction` (`category_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_original_transaction_id` ON `ledger_transaction` (`original_transaction_id`)",
)

/**
 * v7 → v8: 카테고리 아이콘 열(`icon`, NULL 허용)을 더하고, 기본 카테고리(고정 ID)에 아이콘을 채운다.
 * 사용자가 만든 카테고리는 NULL(첫 글자 표시)로 둔다. 이름을 바꾼 기본 카테고리도 ID 기준으로 채운다.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_7_8_SQL.forEach { connection.execSQL(it) }
        connection.prepare("PRAGMA foreign_key_check").use { statement ->
            check(!statement.step()) { "v8 마이그레이션 후 FK 위반: ${statement.getText(0)}" }
        }
    }
}

/** 마이그레이션 당시의 기본 카테고리 ID → 아이콘 키. 나중에 기본 목록이 바뀌어도 이 표는 고치지 않는다. */
private val V8_DEFAULT_CATEGORY_ICONS: List<Pair<String, String>> = listOf(
    "default-expense-food" to "restaurant",
    "default-expense-cafe" to "cafe",
    "default-expense-transport" to "bus",
    "default-expense-housing" to "home",
    "default-expense-telecom" to "phone",
    "default-expense-living" to "basket",
    "default-expense-shopping" to "shopping",
    "default-expense-health" to "hospital",
    "default-expense-leisure" to "movie",
    "default-expense-education" to "school",
    "default-expense-gift" to "gift",
    "default-expense-insurance" to "shield",
    "default-expense-tax" to "receipt",
    "default-expense-other" to "more",
    "default-income-salary" to "salary",
    "default-income-side" to "work",
    "default-income-allowance" to "wallet",
    "default-income-interest" to "savings",
    "default-income-other" to "more",
)

internal val MIGRATION_7_8_SQL: List<String> = listOf(
    // ADD COLUMN은 저장된 CREATE 문이 Room이 만드는 문과 달라지므로(v7과 같은 방식) 새 테이블로 옮긴다.
    "CREATE TABLE IF NOT EXISTS `_new_category` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`is_active` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, `icon` TEXT, PRIMARY KEY(`id`))",
    "INSERT INTO `_new_category` (`id`, `name`, `type`, `is_active`, `sort_order`, `created_at`, `updated_at`, `icon`) " +
        "SELECT `id`, `name`, `type`, `is_active`, `sort_order`, `created_at`, `updated_at`, NULL FROM `category`",
    "DROP TABLE `category`",
    "ALTER TABLE `_new_category` RENAME TO `category`",
    "CREATE INDEX IF NOT EXISTS `index_category_type` ON `category` (`type`)",
) + V8_DEFAULT_CATEGORY_ICONS.map { (id, icon) -> "UPDATE `category` SET `icon` = '$icon' WHERE `id` = '$id'" }

/**
 * v8 → v9: 연말정산(ADR-0017). 기준·카테고리 연결·청약통장 테이블을 만들고, 거래에 `tax_treatment`('AUTO')를 더한다.
 * 거래 테이블은 v7과 같은 방식으로 새로 만들어 옮긴다.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_8_9_SQL.forEach { connection.execSQL(it) }
        connection.prepare("PRAGMA foreign_key_check").use { statement ->
            check(!statement.step()) { "v9 마이그레이션 후 FK 위반: ${statement.getText(0)}" }
        }
    }
}

private val LEDGER_V7_COLUMNS = "$LEDGER_V6_COLUMNS, `excluded_from_stats`"

internal val MIGRATION_8_9_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `_new_ledger_transaction` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, " +
        "`amount` INTEGER NOT NULL, `date` TEXT NOT NULL, `payment_method` TEXT, `account_id` TEXT, " +
        "`destination_account_id` TEXT, `card_id` TEXT, `category_id` TEXT, `original_transaction_id` TEXT, " +
        "`direction` TEXT, `description` TEXT NOT NULL, `memo` TEXT NOT NULL, `created_at` INTEGER NOT NULL, " +
        "`updated_at` INTEGER NOT NULL, `performance_override` TEXT NOT NULL, `exclusion_tags` TEXT NOT NULL, " +
        "`excluded_from_stats` INTEGER NOT NULL, `tax_treatment` TEXT NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`destination_account_id`) REFERENCES `account`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`original_transaction_id`) REFERENCES `ledger_transaction`(`id`) $RESTRICT , " +
        "FOREIGN KEY(`card_id`) REFERENCES `user_card`(`id`) $RESTRICT )",
    "INSERT INTO `_new_ledger_transaction` ($LEDGER_V7_COLUMNS, `tax_treatment`) " +
        "SELECT $LEDGER_V7_COLUMNS, 'AUTO' FROM `ledger_transaction`",
    "DROP TABLE `ledger_transaction`",
    "ALTER TABLE `_new_ledger_transaction` RENAME TO `ledger_transaction`",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_date` ON `ledger_transaction` (`date`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_account_id` ON `ledger_transaction` (`account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_destination_account_id` ON `ledger_transaction` (`destination_account_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_card_id` ON `ledger_transaction` (`card_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_category_id` ON `ledger_transaction` (`category_id`)",
    "CREATE INDEX IF NOT EXISTS `index_ledger_transaction_original_transaction_id` ON `ledger_transaction` (`original_transaction_id`)",
    "CREATE TABLE IF NOT EXISTS `year_end_tax_setting` (" +
        "`year` INTEGER NOT NULL, `total_salary` INTEGER, `minimum_rate_bp` INTEGER, `credit_rate_bp` INTEGER, " +
        "`debit_rate_bp` INTEGER, `transport_rate_bp` INTEGER, `culture_rate_bp` INTEGER, `market_rate_bp` INTEGER, " +
        "`base_limit` INTEGER, `extra_limit` INTEGER, `subscription_rate_bp` INTEGER, `subscription_payment_limit` INTEGER, " +
        "`rent_rate_bp` INTEGER, `rent_payment_limit` INTEGER, `lease_loan_rate_bp` INTEGER, `housing_limit` INTEGER, " +
        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, " +
        "PRIMARY KEY(`year`))",
    "CREATE TABLE IF NOT EXISTS `year_end_tax_category_rule` (`category_id` TEXT NOT NULL, `treatment` TEXT NOT NULL, " +
        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`category_id`), " +
        "FOREIGN KEY(`category_id`) REFERENCES `category`(`id`) $RESTRICT )",
    "CREATE TABLE IF NOT EXISTS `year_end_tax_subscription_account` (`account_id` TEXT NOT NULL, " +
        "`created_at` INTEGER NOT NULL, PRIMARY KEY(`account_id`), " +
        "FOREIGN KEY(`account_id`) REFERENCES `account`(`id`) $RESTRICT )",
)

/**
 * v9 → v10: 카드 대금 자동 상환(ADR-0023). `user_card`에 `auto_payment`(1)와 `auto_paid_through`(NULL)를 더한다.
 * 카드와 다른 데이터는 그대로다. 카드 테이블은 v8과 같은 방식으로 새로 만들어 옮긴다.
 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_9_10_SQL.forEach { connection.execSQL(it) }
        connection.prepare("PRAGMA foreign_key_check").use { statement ->
            check(!statement.step()) { "v10 마이그레이션 후 FK 위반: ${statement.getText(0)}" }
        }
    }
}

internal val MIGRATION_9_10_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `_new_user_card` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
        "`linked_account_id` TEXT, `billing_start_day` INTEGER, `payment_day` INTEGER, `auto_payment` INTEGER NOT NULL, " +
        "`auto_paid_through` TEXT, `catalog_card_id` TEXT, `is_active` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, " +
        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`linked_account_id`) REFERENCES `account`(`id`) $RESTRICT )",
    "INSERT INTO `_new_user_card` (`id`, `name`, `kind`, `linked_account_id`, `billing_start_day`, `payment_day`, `auto_payment`, " +
        "`auto_paid_through`, `catalog_card_id`, `is_active`, `sort_order`, `created_at`, `updated_at`) " +
        "SELECT `id`, `name`, `kind`, `linked_account_id`, `billing_start_day`, `payment_day`, 1, NULL, `catalog_card_id`, " +
        "`is_active`, `sort_order`, `created_at`, `updated_at` FROM `user_card`",
    "DROP TABLE `user_card`",
    "ALTER TABLE `_new_user_card` RENAME TO `user_card`",
    "CREATE INDEX IF NOT EXISTS `index_user_card_linked_account_id` ON `user_card` (`linked_account_id`)",
)

/**
 * v10 → v11: 줄어드는 세금 보기(ADR-0028). `year_end_tax_setting`에 비워 둘 수 있는 칸 3개를 더한다.
 * 새로 설치한 앱과 열 순서가 같도록 테이블을 새로 만들어 옮긴다(백업이 열 순서를 확인한다).
 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRATION_10_11_SQL.forEach { connection.execSQL(it) }
    }
}

private const val YEAR_END_TAX_SETTING_V10_VALUES =
    "`year`, `total_salary`, `minimum_rate_bp`, `credit_rate_bp`, `debit_rate_bp`, `transport_rate_bp`, `culture_rate_bp`, " +
        "`market_rate_bp`, `base_limit`, `extra_limit`, `subscription_rate_bp`, `subscription_payment_limit`, `rent_rate_bp`, " +
        "`rent_payment_limit`, `lease_loan_rate_bp`, `housing_limit`"

internal val MIGRATION_10_11_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `_new_year_end_tax_setting` (" +
        "`year` INTEGER NOT NULL, `total_salary` INTEGER, `minimum_rate_bp` INTEGER, `credit_rate_bp` INTEGER, " +
        "`debit_rate_bp` INTEGER, `transport_rate_bp` INTEGER, `culture_rate_bp` INTEGER, `market_rate_bp` INTEGER, " +
        "`base_limit` INTEGER, `extra_limit` INTEGER, `subscription_rate_bp` INTEGER, `subscription_payment_limit` INTEGER, " +
        "`rent_rate_bp` INTEGER, `rent_payment_limit` INTEGER, `lease_loan_rate_bp` INTEGER, `housing_limit` INTEGER, " +
        "`taxable_base` INTEGER, `determined_tax` INTEGER, `previous_rent_credit` INTEGER, " +
        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, " +
        "PRIMARY KEY(`year`))",
    "INSERT INTO `_new_year_end_tax_setting` ($YEAR_END_TAX_SETTING_V10_VALUES, `created_at`, `updated_at`) " +
        "SELECT $YEAR_END_TAX_SETTING_V10_VALUES, `created_at`, `updated_at` FROM `year_end_tax_setting`",
    "DROP TABLE `year_end_tax_setting`",
    "ALTER TABLE `_new_year_end_tax_setting` RENAME TO `year_end_tax_setting`",
)

/** 앱이 등록하는 모든 마이그레이션. 새 버전을 만들면 여기에 추가한다. */
val ALL_MIGRATIONS: Array<Migration> =
    arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
        MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10,
        MIGRATION_10_11,
    )
