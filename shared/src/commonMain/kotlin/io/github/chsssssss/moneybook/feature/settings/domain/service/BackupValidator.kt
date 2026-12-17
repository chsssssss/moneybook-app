package io.github.chsssssss.moneybook.feature.settings.domain.service

import io.github.chsssssss.moneybook.feature.settings.domain.model.BACKUP_FORMAT_VERSION
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupSnapshot

/**
 * 백업을 DB에 넣기 전에 구조를 확인한다. 값의 의미(FK·UNIQUE·NOT NULL)는 DB 제약이 넣는 중에 확인한다.
 *
 * @param snapshot 해석한 백업
 * @param schemaVersion 지금 DB 버전
 * @param layout 지금 백업 대상 테이블 → 열 이름(순서 포함)
 * @return 첫 번째 문제, 없으면 `null`. 순서: 형식 버전 → DB 버전 → 테이블 중복·모름·누락 → 열 → 행 길이
 */
object BackupValidator {
    fun validate(snapshot: BackupSnapshot, schemaVersion: Int, layout: Map<String, List<String>>): BackupError? {
        if (snapshot.formatVersion != BACKUP_FORMAT_VERSION) return BackupError.UnsupportedFormat(snapshot.formatVersion)
        if (snapshot.schemaVersion != schemaVersion) return BackupError.SchemaMismatch(snapshot.schemaVersion, schemaVersion)
        val seen = mutableSetOf<String>()
        snapshot.tables.forEach { table ->
            if (!seen.add(table.name)) return BackupError.DuplicateTable(table.name)
            val expected = layout[table.name] ?: return BackupError.UnknownTable(table.name)
            if (table.columns != expected) return BackupError.ColumnMismatch(table.name)
        }
        layout.keys.firstOrNull { it !in seen }?.let { return BackupError.MissingTable(it) }
        snapshot.tables.forEach { table ->
            table.rows.forEachIndexed { index, row ->
                if (row.size != table.columns.size) return BackupError.RowLength(table.name, index)
            }
        }
        return null
    }
}
