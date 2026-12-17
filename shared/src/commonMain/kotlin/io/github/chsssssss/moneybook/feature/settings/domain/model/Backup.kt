package io.github.chsssssss.moneybook.feature.settings.domain.model

import kotlin.time.Instant

/** 백업 셀 값. 스키마의 열은 모두 INTEGER 또는 TEXT라 두 가지만 둔다. 빈 값은 Kotlin `null`. */
sealed interface BackupValue {
    data class Integer(val value: Long) : BackupValue

    data class Text(val value: String) : BackupValue
}

/** 테이블 하나의 열 이름(순서 고정)과 행. 각 행의 길이는 [columns]와 같아야 한다. */
data class BackupTable(
    val name: String,
    val columns: List<String>,
    val rows: List<List<BackupValue?>>,
)

/**
 * 사용자 데이터 전체 백업. 카드 카탈로그(card_product 등)는 앱이 다시 받을 수 있어 넣지 않는다.
 *
 * @property formatVersion 백업 파일 형식 버전([BACKUP_FORMAT_VERSION]).
 * @property schemaVersion 만든 앱의 DB 버전. 복구는 같은 버전일 때만 한다(ADR-0011).
 * @property appVersion 만든 앱의 버전 코드(참고용).
 */
data class BackupSnapshot(
    val formatVersion: Int,
    val schemaVersion: Int,
    val appVersion: Int,
    val createdAt: Instant,
    val tables: List<BackupTable>,
) {
    val rowCount: Int get() = tables.sumOf { it.rows.size }
}

const val BACKUP_FORMAT_VERSION: Int = 1

/** 백업 파일을 읽거나 복구할 때의 실패. 실패하면 기존 데이터는 그대로다. */
sealed interface BackupError {
    /** JSON이 아니거나 필수 항목이 없다. */
    data object Malformed : BackupError

    /** 이 앱이 모르는 파일 형식 버전. */
    data class UnsupportedFormat(val found: Int) : BackupError

    /** 백업의 DB 버전이 지금 앱과 다르다. */
    data class SchemaMismatch(val found: Int, val expected: Int) : BackupError

    data class UnknownTable(val table: String) : BackupError

    data class MissingTable(val table: String) : BackupError

    data class DuplicateTable(val table: String) : BackupError

    /** 열 이름·순서가 지금 스키마와 다르다. */
    data class ColumnMismatch(val table: String) : BackupError

    /** [rowIndex]번째 행(0부터)의 칸 수가 열 수와 다르다. */
    data class RowLength(val table: String, val rowIndex: Int) : BackupError

    /** 넣는 중 NOT NULL·UNIQUE·FK 같은 제약을 어겼다. 트랜잭션은 롤백됐다. */
    data class ConstraintViolation(val table: String?) : BackupError
}

sealed interface RestoreResult {
    data class Restored(val rowCount: Int) : RestoreResult

    data class Failed(val error: BackupError) : RestoreResult
}
