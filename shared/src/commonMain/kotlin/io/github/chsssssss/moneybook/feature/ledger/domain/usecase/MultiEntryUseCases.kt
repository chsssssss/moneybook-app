package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.resolveTaxTreatment
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryDraft
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryPayment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntrySuggestion
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionForm
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextResult
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.service.CaptureReader
import io.github.chsssssss.moneybook.feature.ledger.domain.service.EntryHistory
import io.github.chsssssss.moneybook.feature.ledger.domain.service.EntryLineParser
import io.github.chsssssss.moneybook.feature.ledger.domain.service.EntrySuggester
import io.github.chsssssss.moneybook.feature.yearend.domain.repository.TaxPurposeReaderSource
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate

/** 여러 줄 입력에 쓰는 자료: 고를 수 있는 항목과, 글에서 거래 후보를 읽는 함수. */
class MultiEntryReader(
    val reference: LedgerReferenceData,
    history: EntryHistory,
    private val taxes: TaxPurposeReader,
    private val today: () -> LocalDate,
) {
    private val suggester = EntrySuggester(reference.accounts, reference.categories, reference.cards, history)

    /** [text]를 줄마다 읽는다. 날짜를 적지 않은 줄은 [defaultDate]. */
    fun read(text: String, defaultDate: LocalDate): List<EntrySuggestion> =
        EntryLineParser.parse(text, today(), defaultDate).map(suggester::suggest)

    /** 저장할 입력 값. 지출의 연말정산 종류는 내용과 카테고리로 정한다. 저장할 수 없는 줄이면 null. */
    fun toForm(draft: EntryDraft): TransactionForm? = when (val form = draft.toForm()) {
        is TransactionForm.Expense -> form.copy(taxTreatment = taxTreatmentOf(draft))
        else -> form
    }

    /** 이대로 저장하면 계산되는 연말정산 종류. 지출이 아니거나 계산에 들어가지 않으면 null. */
    fun taxPurposeOf(draft: EntryDraft): TaxTreatment? {
        if (!draft.isSavable || draft.type != CategoryType.EXPENSE) return null
        return resolveTaxTreatment(taxTreatmentOf(draft), taxes.categoryRules[draft.categoryId], draft.payment is EntryPayment.Card)
    }

    private fun taxTreatmentOf(draft: EntryDraft): TaxTreatment =
        taxes.treatmentFor(draft.name, draft.categoryId, paidByCard = draft.payment is EntryPayment.Card)
}

class ObserveMultiEntryReaderUseCase(
    private val observeReferenceData: ObserveLedgerReferenceDataUseCase,
    private val transactions: TransactionRepository,
    private val getToday: GetTodayUseCase,
    private val taxPurposes: TaxPurposeReaderSource = TaxPurposeReaderSource.WordsOnly,
) {
    operator fun invoke(): Flow<MultiEntryReader> =
        combine(observeReferenceData(), transactions.observeAll(), taxPurposes.observe(null)) { reference, all, taxes ->
            MultiEntryReader(reference, EntryHistory.from(all), taxes) { getToday() }
        }
}

sealed interface ReadCaptureResult {
    /** [text]: 여러 줄 입력 칸에 넣을 글. */
    data class Read(val text: String, val count: Int, val undatedCount: Int, val cancelledCount: Int) : ReadCaptureResult

    /** 글자는 읽었지만 기록할 거래를 찾지 못했다. */
    data class NothingFound(val cancelledCount: Int) : ReadCaptureResult

    data object Cancelled : ReadCaptureResult

    data object Failed : ReadCaptureResult
}

/** 사용자가 고른 결제 내역 캡처를 여러 줄 입력 글로 바꾼다. 저장은 하지 않는다. */
class ReadCaptureUseCase(private val source: CaptureTextSource, private val getToday: GetTodayUseCase) {
    suspend operator fun invoke(): ReadCaptureResult = when (val result = source.pick()) {
        CaptureTextResult.Cancelled -> ReadCaptureResult.Cancelled
        CaptureTextResult.Failed -> ReadCaptureResult.Failed
        is CaptureTextResult.Recognized -> {
            val today = getToday()
            val reading = CaptureReader.read(result.lines, today)
            if (reading.entries.isEmpty()) {
                ReadCaptureResult.NothingFound(reading.cancelledCount)
            } else {
                ReadCaptureResult.Read(reading.toEntryText(today), reading.entries.size, reading.undatedCount, reading.cancelledCount)
            }
        }
    }
}

sealed interface SubmitTransactionsResult {
    data class Saved(val transactionIds: List<String>) : SubmitTransactionsResult

    /** [index]번째 입력을 저장할 수 없어 아무것도 저장하지 않았다. */
    data class Failed(val index: Int, val reason: SubmitTransactionResult) : SubmitTransactionsResult
}

/**
 * 새 거래 여러 건을 하나의 DB 트랜잭션으로 저장한다. 한 건이라도 저장할 수 없으면 모두 되돌린다.
 * 각 건의 규칙은 [SubmitTransactionUseCase]와 같다.
 */
class SubmitTransactionsUseCase(
    private val submit: SubmitTransactionUseCase,
    private val runner: TransactionRunner,
) {
    suspend operator fun invoke(forms: List<TransactionForm>): SubmitTransactionsResult =
        try {
            runner.inTransaction {
                SubmitTransactionsResult.Saved(
                    forms.mapIndexed { index, form ->
                        when (val result = submit(null, form)) {
                            is SubmitTransactionResult.Saved -> result.transactionId
                            else -> throw Rollback(SubmitTransactionsResult.Failed(index, result))
                        }
                    },
                )
            }
        } catch (rollback: Rollback) {
            rollback.result
        }

    /** 트랜잭션을 되돌리려면 블록 밖으로 예외가 나가야 한다. 이 클래스 밖으로는 나가지 않는다. */
    private class Rollback(val result: SubmitTransactionsResult.Failed) : Exception()
}
