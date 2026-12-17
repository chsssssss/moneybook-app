package io.github.chsssssss.moneybook.feature.settings.domain.usecase

import io.github.chsssssss.moneybook.feature.settings.domain.model.BACKUP_FORMAT_VERSION
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupSnapshot
import io.github.chsssssss.moneybook.feature.settings.domain.model.RestoreResult
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupCodec
import io.github.chsssssss.moneybook.feature.settings.domain.repository.BackupStore
import io.github.chsssssss.moneybook.feature.settings.domain.repository.DecodedBackup
import io.github.chsssssss.moneybook.feature.settings.domain.service.BackupValidator
import kotlin.time.Clock

/** 사용자 데이터 전체를 백업 JSON 문자열로 만든다. */
class CreateBackupUseCase(
    private val store: BackupStore,
    private val codec: BackupCodec,
    private val clock: Clock,
    private val appVersion: Int,
) {
    suspend operator fun invoke(): String {
        val snapshot = BackupSnapshot(
            formatVersion = BACKUP_FORMAT_VERSION,
            schemaVersion = store.schemaVersion,
            appVersion = appVersion,
            createdAt = clock.now(),
            tables = store.readAll(),
        )
        return codec.encode(snapshot)
    }
}

/**
 * 백업 JSON으로 사용자 데이터를 통째로 바꾼다. 해석 → 구조 검증 → 한 트랜잭션 교체 순서이고,
 * 어느 단계에서 실패해도 기존 데이터는 그대로다.
 */
class RestoreBackupUseCase(
    private val store: BackupStore,
    private val codec: BackupCodec,
) {
    suspend operator fun invoke(text: String): RestoreResult {
        val snapshot = when (val decoded = codec.decode(text)) {
            is DecodedBackup.Failure -> return RestoreResult.Failed(decoded.error)
            is DecodedBackup.Success -> decoded.snapshot
        }
        BackupValidator.validate(snapshot, store.schemaVersion, store.layout())?.let { return RestoreResult.Failed(it) }
        store.replaceAll(snapshot.tables)?.let { return RestoreResult.Failed(it) }
        return RestoreResult.Restored(snapshot.rowCount)
    }
}
