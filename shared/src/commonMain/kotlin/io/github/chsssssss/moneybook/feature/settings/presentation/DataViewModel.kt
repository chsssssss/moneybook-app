package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.util.SaveDocumentResult
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ExportTransactionsCsvUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ImportBackupFileUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ImportBackupResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 설정 화면 '데이터' 영역: 백업 파일 만들기·복구, 거래 CSV 내보내기(PLAN 9.1). */
data class DataUiState(
    val isWorking: Boolean = false,
    val isConfirmingRestore: Boolean = false,
    val message: DataMessage? = null,
)

sealed interface DataMessage {
    data object Saved : DataMessage

    data object SaveFailed : DataMessage

    data class Restored(val rowCount: Int) : DataMessage

    data object ReadFailed : DataMessage

    /** 백업 파일이 아니거나 형식이 틀림. */
    data object NotBackup : DataMessage

    /** 다른 DB 버전의 앱에서 만든 백업. */
    data object OtherVersion : DataMessage

    /** 구조는 맞지만 내용이 DB 제약을 어김. */
    data object InvalidContent : DataMessage
}

sealed interface DataUiEvent {
    data object ExportBackup : DataUiEvent

    data object RequestRestore : DataUiEvent

    data object ConfirmRestore : DataUiEvent

    data object DismissRestore : DataUiEvent

    data object ExportCsv : DataUiEvent

    data object MessageShown : DataUiEvent
}

class DataViewModel(
    private val exportBackup: ExportBackupFileUseCase,
    private val importBackup: ImportBackupFileUseCase,
    private val exportCsv: ExportTransactionsCsvUseCase,
) : ViewModel() {
    private val state = MutableStateFlow(DataUiState())
    val uiState: StateFlow<DataUiState> = state.asStateFlow()

    fun onEvent(event: DataUiEvent) {
        when (event) {
            DataUiEvent.ExportBackup -> launchTask { saveMessage(exportBackup()) }
            DataUiEvent.ExportCsv -> launchTask { saveMessage(exportCsv()) }
            DataUiEvent.RequestRestore -> if (!state.value.isWorking) state.update { it.copy(isConfirmingRestore = true) }
            DataUiEvent.DismissRestore -> state.update { it.copy(isConfirmingRestore = false) }
            DataUiEvent.ConfirmRestore -> {
                state.update { it.copy(isConfirmingRestore = false) }
                launchTask { importBackup().message }
            }
            DataUiEvent.MessageShown -> state.update { it.copy(message = null) }
        }
    }

    /** 한 번에 하나만 실행한다. [block]이 `null`을 돌려주면(취소) 메시지를 띄우지 않는다. */
    private fun launchTask(block: suspend () -> DataMessage?) {
        if (state.value.isWorking) return
        state.update { it.copy(isWorking = true, message = null) }
        viewModelScope.launch {
            val message = block()
            state.update { it.copy(isWorking = false, message = message) }
        }
    }

    private fun saveMessage(result: SaveDocumentResult): DataMessage? = when (result) {
        SaveDocumentResult.Saved -> DataMessage.Saved
        SaveDocumentResult.Cancelled -> null
        SaveDocumentResult.Failed -> DataMessage.SaveFailed
    }

    private val ImportBackupResult.message: DataMessage?
        get() = when (this) {
            ImportBackupResult.Cancelled -> null
            ImportBackupResult.ReadFailed -> DataMessage.ReadFailed
            is ImportBackupResult.Restored -> DataMessage.Restored(rowCount)
            is ImportBackupResult.Rejected -> when (error) {
                BackupError.Malformed, is BackupError.UnsupportedFormat -> DataMessage.NotBackup
                is BackupError.SchemaMismatch -> DataMessage.OtherVersion
                is BackupError.UnknownTable,
                is BackupError.MissingTable,
                is BackupError.DuplicateTable,
                is BackupError.ColumnMismatch,
                is BackupError.RowLength,
                is BackupError.ConstraintViolation,
                -> DataMessage.InvalidContent
            }
        }
}
