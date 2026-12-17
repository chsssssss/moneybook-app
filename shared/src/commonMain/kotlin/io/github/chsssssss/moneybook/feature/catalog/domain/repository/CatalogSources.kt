package io.github.chsssssss.moneybook.feature.catalog.domain.repository

/** 앱에 들어 있는 카탈로그 파일(최초 실행·네트워크 없음에도 검색·등록이 되도록, 명세 7.7). */
interface BundledCatalogSource {
    suspend fun readCards(): String
}

/**
 * 배포된 카탈로그(GitHub Pages, C13). GET만 한다. 사용자 데이터를 보내지 않는다.
 * 네트워크 오류는 [Result.failure]로 돌려준다.
 */
interface CatalogRemoteSource {
    /** 배포 주소가 정해졌는지. 카탈로그 저장소가 생기기 전에는 false(ADR-0007). */
    val isConfigured: Boolean

    suspend fun fetchManifest(): Result<String>

    /** manifest의 상대 경로(예: releases/2/cards.json)에 있는 파일. */
    suspend fun fetchFile(path: String): Result<ByteArray>
}
