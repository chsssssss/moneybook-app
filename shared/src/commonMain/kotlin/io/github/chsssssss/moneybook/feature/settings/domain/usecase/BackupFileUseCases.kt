package io.github.chsssssss.moneybook.feature.settings.domain.usecase

import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.core.util.DocumentType
import io.github.chsssssss.moneybook.core.util.OpenDocumentResult
import io.github.chsssssss.moneybook.core.util.SaveDocumentResult
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCardSource
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.settings.domain.model.BackupError
import io.github.chsssssss.moneybook.feature.settings.domain.model.RestoreResult
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvLabels
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvNames
import io.github.chsssssss.moneybook.feature.settings.domain.service.TransactionCsv
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 오늘 날짜를 붙인 파일 이름. 예: `moneybook-backup-20261217.json`. */
internal fun datedFileName(prefix: String, today: LocalDate, type: DocumentType): String {
    val date = today.toString().replace("-", "")
    return "$prefix-$date.${type.extension}"
}

/** 백업 JSON을 만들어 사용자가 고른 위치에 저장한다. */
class ExportBackupFileUseCase(
    private val createBackup: CreateBackupUseCase,
    private val picker: DocumentPicker,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(): SaveDocumentResult {
        val text = createBackup()
        val name = datedFileName("moneybook-backup", clock.todayIn(timeZone), DocumentType.JSON)
        return picker.save(name, DocumentType.JSON, text)
    }
}

sealed interface ImportBackupResult {
    data object Cancelled : ImportBackupResult

    /** 파일을 읽지 못했다(권한·인코딩 등). */
    data object ReadFailed : ImportBackupResult

    data class Restored(val rowCount: Int) : ImportBackupResult

    data class Rejected(val error: BackupError) : ImportBackupResult
}

/** 사용자가 고른 백업 파일로 데이터를 통째로 바꾼다. 실패하면 기존 데이터는 그대로다. */
class ImportBackupFileUseCase(
    private val picker: DocumentPicker,
    private val restoreBackup: RestoreBackupUseCase,
) {
    suspend operator fun invoke(): ImportBackupResult {
        val text = when (val opened = picker.open(DocumentType.JSON)) {
            OpenDocumentResult.Cancelled -> return ImportBackupResult.Cancelled
            OpenDocumentResult.Failed -> return ImportBackupResult.ReadFailed
            is OpenDocumentResult.Opened -> opened.text
        }
        return when (val result = restoreBackup(text)) {
            is RestoreResult.Restored -> ImportBackupResult.Restored(result.rowCount)
            is RestoreResult.Failed -> ImportBackupResult.Rejected(result.error)
        }
    }
}

/** CSV 머리글·유형 이름 제공자(리소스 구현은 presentation 쪽). */
fun interface CsvLabelProvider {
    suspend fun labels(): CsvLabels
}

/** 확정 거래 전체를 CSV로 만들어 사용자가 고른 위치에 저장한다. 예정 거래는 넣지 않는다. */
class ExportTransactionsCsvUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val categories: CategoryRepository,
    private val cards: PaymentCardSource,
    private val labels: CsvLabelProvider,
    private val picker: DocumentPicker,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(): SaveDocumentResult {
        val names = CsvNames(
            accounts = accounts.getAccounts().associate { it.id to it.name },
            categories = categories.getCategories().associate { it.id to it.name },
            cards = cards.observeCards().first().associate { it.id to it.name },
        )
        val csv = TransactionCsv.write(transactions.observeAll().first(), names, labels.labels())
        val name = datedFileName("moneybook-transactions", clock.todayIn(timeZone), DocumentType.CSV)
        return picker.save(name, DocumentType.CSV, csv)
    }
}
