package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.core.util.DocumentType
import io.github.chsssssss.moneybook.core.util.OpenDocumentResult
import io.github.chsssssss.moneybook.core.util.SaveDocumentResult

/** 저장한 파일을 기억하고, 열기에는 [openResult]를 돌려준다. */
class FakeDocumentPicker(
    var saveResult: SaveDocumentResult = SaveDocumentResult.Saved,
    var openResult: OpenDocumentResult = OpenDocumentResult.Cancelled,
) : DocumentPicker {
    data class SavedFile(val name: String, val type: DocumentType, val content: String)

    val saved = mutableListOf<SavedFile>()
    var openCalls = 0

    override suspend fun save(fileName: String, type: DocumentType, content: String): SaveDocumentResult {
        saved += SavedFile(fileName, type, content)
        return saveResult
    }

    override suspend fun open(type: DocumentType): OpenDocumentResult {
        openCalls++
        return openResult
    }
}
