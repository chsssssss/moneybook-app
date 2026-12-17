package io.github.chsssssss.moneybook.core.util

/**
 * 사용자가 고른 위치의 텍스트 파일을 저장·열기(시스템 파일 선택 화면).
 * 구현: Android `ActivityDocumentPicker`(androidApp, Storage Access Framework), iOS `IosDocumentPicker`(UIDocumentPicker).
 * 앱이 파일을 외부로 보내지 않는다. 저장 위치는 사용자가 고른다.
 */
interface DocumentPicker {
    /** [fileName]을 기본 이름으로 저장 위치를 고르게 하고 [content]를 UTF-8로 쓴다. */
    suspend fun save(fileName: String, type: DocumentType, content: String): SaveDocumentResult

    /** 파일을 고르게 하고 UTF-8 텍스트로 읽는다. */
    suspend fun open(type: DocumentType): OpenDocumentResult
}

enum class DocumentType(val mimeType: String, val extension: String) {
    JSON("application/json", "json"),
    CSV("text/csv", "csv"),
}

sealed interface SaveDocumentResult {
    data object Saved : SaveDocumentResult

    data object Cancelled : SaveDocumentResult

    data object Failed : SaveDocumentResult
}

sealed interface OpenDocumentResult {
    data class Opened(val text: String) : OpenDocumentResult

    data object Cancelled : OpenDocumentResult

    data object Failed : OpenDocumentResult
}
