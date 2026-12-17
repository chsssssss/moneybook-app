package io.github.chsssssss.moneybook.feature.settings.domain.repository

import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupSnapshot
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupTable

/** 사용자 데이터 테이블을 통째로 읽고 바꾼다. */
interface BackupStore {
    /** 지금 DB 버전. */
    val schemaVersion: Int

    /** 백업 대상 테이블과 열 이름(순서 포함). 복구 전 검증에 쓴다. */
    suspend fun layout(): Map<String, List<String>>

    /** 백업 대상 테이블 전체를 한 읽기 연결에서 읽는다. */
    suspend fun readAll(): List<BackupTable>

    /**
     * 한 트랜잭션에서 백업 대상 테이블을 모두 비우고 [tables]로 채운다.
     * 제약 위반이면 롤백하고 [BackupError.ConstraintViolation]을, 성공하면 `null`을 돌려준다.
     */
    suspend fun replaceAll(tables: List<BackupTable>): BackupError?
}

/** 백업 파일 형식(JSON) 변환. */
interface BackupCodec {
    fun encode(snapshot: BackupSnapshot): String

    /** 형식이 틀리면 [BackupError.Malformed] 또는 [BackupError.UnsupportedFormat]. */
    fun decode(text: String): DecodedBackup
}

sealed interface DecodedBackup {
    data class Success(val snapshot: BackupSnapshot) : DecodedBackup

    data class Failure(val error: BackupError) : DecodedBackup
}

