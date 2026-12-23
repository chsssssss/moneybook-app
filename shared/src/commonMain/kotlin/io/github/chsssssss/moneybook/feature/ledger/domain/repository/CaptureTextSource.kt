package io.github.chsssssss.moneybook.feature.ledger.domain.repository

/** 캡처에서 읽은 글자 한 줄과 그림 안의 위치(왼쪽 위가 0, 아래로 갈수록 커진다). */
data class CaptureLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height: Int get() = bottom - top
}

/**
 * 사용자가 고른 사진 한 장의 글자를 기기 안에서 읽는다(시스템 사진 선택 화면이라 사진 권한이 필요 없다).
 * 구현: Android `ActivityCaptureTextSource`(androidApp, ML Kit), iOS `IosCaptureTextSource`(Vision).
 * 사진과 읽은 글은 저장하거나 기기 밖으로 보내지 않는다(ADR-0021).
 */
interface CaptureTextSource {
    suspend fun pick(): CaptureTextResult
}

sealed interface CaptureTextResult {
    /** 글자가 없는 사진이면 [lines]가 비어 있다. */
    data class Recognized(val lines: List<CaptureLine>) : CaptureTextResult

    data object Cancelled : CaptureTextResult

    data object Failed : CaptureTextResult
}
