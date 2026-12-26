package io.github.chsssssss.moneybook.feature.ledger.presentation.multi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryDraft
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryPayment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.TransactionFormField
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard
import io.github.chsssssss.moneybook.feature.ledger.domain.service.EntryLineParser
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetTodayUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.MultiEntryReader
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveMultiEntryReaderUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ReadCaptureResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ReadCaptureUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionsResult
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SubmitTransactionsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** 캡처에서 가져오기의 진행·결과 안내. */
sealed interface CaptureStatus {
    data object Reading : CaptureStatus
    data class Added(val count: Int, val undatedCount: Int, val cancelledCount: Int) : CaptureStatus
    data class NothingFound(val cancelledCount: Int) : CaptureStatus
    data object Failed : CaptureStatus
}

data class MultiEntryUiState(
    val isOpen: Boolean = false,
    val text: String = "",
    val drafts: List<EntryDraft> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val cards: List<PaymentCard> = emptyList(),
    /** 활성 카테고리(지출·수입). */
    val categories: List<Category> = emptyList(),
    /** [drafts]와 같은 순서의 연말정산 종류. 계산에 들어가지 않으면 null. */
    val taxPurposes: List<TaxTreatment?> = emptyList(),
    val isSaving: Boolean = false,
    /** 저장하지 못한 줄([drafts]의 위치). 아무것도 저장되지 않은 상태다. */
    val failedIndex: Int? = null,
    val capture: CaptureStatus? = null,
) {
    val savableCount: Int get() = drafts.count { it.isSavable }
    val incompleteCount: Int get() = drafts.count { it.missing.isNotEmpty() }
    val hasMissingPayment: Boolean get() = drafts.any { TransactionFormField.ACCOUNT in it.missing }
    val canSave: Boolean get() = savableCount > 0 && incompleteCount == 0 && !isSaving && !isReadingCapture
    val isReadingCapture: Boolean get() = capture == CaptureStatus.Reading
}

sealed interface MultiEntryUiEvent {
    /** [date]: 날짜를 적지 않은 줄의 날짜(달력에서 고른 날). null이면 오늘. */
    data class Opened(val date: LocalDate?) : MultiEntryUiEvent

    /** 창을 닫는다. 적던 글과 고친 값은 남겨 다시 열면 이어서 쓴다. */
    data object Dismissed : MultiEntryUiEvent
    data class TextChanged(val text: String) : MultiEntryUiEvent
    data class DateChanged(val index: Int, val date: LocalDate) : MultiEntryUiEvent
    data class ContentChanged(val index: Int, val name: String, val amount: Long) : MultiEntryUiEvent
    data class TypeToggled(val index: Int) : MultiEntryUiEvent
    data class CategorySelected(val index: Int, val categoryId: String) : MultiEntryUiEvent
    data class PaymentSelected(val index: Int, val payment: EntryPayment) : MultiEntryUiEvent

    /** 결제수단이 빈 줄을 모두 [payment]로 채운다. 카드는 수입에 넣지 않는다. */
    data class MissingPaymentsFilled(val payment: EntryPayment) : MultiEntryUiEvent
    data class Removed(val index: Int) : MultiEntryUiEvent

    /** 결제 내역 캡처를 골라 읽은 내용을 글 아래에 덧붙인다. */
    data object CaptureRequested : MultiEntryUiEvent
    data object Save : MultiEntryUiEvent
}

/** 여러 줄 입력 창. 글이 바뀔 때마다 거래 후보를 다시 읽고, 사용자가 고친 값은 같은 줄에 남긴다. */
class MultiEntryViewModel(
    private val getToday: GetTodayUseCase,
    private val observeReader: ObserveMultiEntryReaderUseCase,
    private val submitTransactions: SubmitTransactionsUseCase,
    private val readCapture: ReadCaptureUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MultiEntryUiState())
    val uiState: StateFlow<MultiEntryUiState> = _uiState.asStateFlow()

    private var reader: MultiEntryReader? = null
    private var defaultDate: LocalDate = getToday()

    /** 창이 열려 있는 동안만 자료를 읽는다(전체 거래를 보므로 닫혀 있을 때는 쉬게 한다). */
    private var observing: Job? = null

    private fun open(date: LocalDate?) {
        defaultDate = date ?: getToday()
        _uiState.update { it.copy(isOpen = true, failedIndex = null, capture = it.capture.takeIf { status -> status == CaptureStatus.Reading }).reread() }
        observing?.cancel()
        observing = viewModelScope.launch {
            observeReader().collect { next ->
                reader = next
                val data = next.reference
                _uiState.update {
                    it.copy(
                        accounts = data.accounts.filter { account -> account.isActive },
                        cards = data.cards.filter { card -> card.isActive },
                        categories = data.categories.filter { category -> category.isActive },
                    ).reread()
                }
            }
        }
    }

    private fun close() {
        observing?.cancel()
        observing = null
    }

    fun onEvent(event: MultiEntryUiEvent) {
        when (event) {
            is MultiEntryUiEvent.Opened -> open(event.date)
            MultiEntryUiEvent.Dismissed -> {
                _uiState.update { it.copy(isOpen = false) }
                close()
            }
            is MultiEntryUiEvent.TextChanged -> change { it.copy(text = event.text).reread() }
            is MultiEntryUiEvent.DateChanged -> edit(event.index) { it.copy(edits = it.edits.copy(date = event.date)) }
            is MultiEntryUiEvent.ContentChanged -> if (event.amount > 0) {
                edit(event.index) { it.copy(edits = it.edits.copy(name = event.name.trim(), amount = event.amount)) }
            }
            is MultiEntryUiEvent.TypeToggled -> edit(event.index) {
                it.withType(if (it.type == CategoryType.EXPENSE) CategoryType.INCOME else CategoryType.EXPENSE)
            }
            is MultiEntryUiEvent.CategorySelected -> edit(event.index) { it.copy(edits = it.edits.copy(categoryId = event.categoryId)) }
            is MultiEntryUiEvent.PaymentSelected -> edit(event.index) { it.copy(edits = it.edits.copy(payment = event.payment)) }
            is MultiEntryUiEvent.MissingPaymentsFilled -> change { state ->
                state.copy(
                    drafts = state.drafts.map { draft ->
                        val fits = event.payment is EntryPayment.Account || draft.type == CategoryType.EXPENSE
                        if (fits && TransactionFormField.ACCOUNT in draft.missing) {
                            draft.copy(edits = draft.edits.copy(payment = event.payment))
                        } else {
                            draft
                        }
                    },
                )
            }
            is MultiEntryUiEvent.Removed -> change { state ->
                val draft = state.drafts.getOrNull(event.index) ?: return@change state
                state.copy(
                    text = EntryLineParser.remove(state.text, draft.suggestion.range),
                    drafts = state.drafts - draft,
                ).reread()
            }
            MultiEntryUiEvent.CaptureRequested -> addFromCapture()
            MultiEntryUiEvent.Save -> save()
        }
    }

    /** 저장하는 동안에는 바꾸지 않는다. 바꾸면 이전 저장 오류 표시를 지운다. */
    private fun change(transform: (MultiEntryUiState) -> MultiEntryUiState) {
        _uiState.update { if (it.isSaving) it else transform(it).copy(failedIndex = null).withTaxPurposes() }
    }

    private fun edit(index: Int, transform: (EntryDraft) -> EntryDraft) = change { state ->
        state.copy(drafts = state.drafts.mapIndexed { i, draft -> if (i == index) transform(draft) else draft })
    }

    private fun MultiEntryUiState.reread(): MultiEntryUiState {
        val suggestions = reader?.read(text, defaultDate) ?: return this
        return copy(drafts = EntryDraft.merge(drafts, suggestions)).withTaxPurposes()
    }

    private fun MultiEntryUiState.withTaxPurposes(): MultiEntryUiState =
        copy(taxPurposes = drafts.map { draft -> reader?.taxPurposeOf(draft) })

    private fun addFromCapture() {
        val state = _uiState.value
        if (state.isReadingCapture || state.isSaving) return
        _uiState.update { it.copy(capture = CaptureStatus.Reading) }
        viewModelScope.launch {
            val result = readCapture()
            // 읽는 동안 사용자가 글을 고쳤을 수 있으므로 지금 글에 덧붙인다.
            _uiState.update {
                when (result) {
                    is ReadCaptureResult.Read -> it.copy(
                        text = if (it.text.isBlank()) result.text else it.text.trimEnd() + "\n" + result.text,
                        failedIndex = null,
                        capture = CaptureStatus.Added(result.count, result.undatedCount, result.cancelledCount),
                    ).reread()
                    is ReadCaptureResult.NothingFound -> it.copy(capture = CaptureStatus.NothingFound(result.cancelledCount))
                    ReadCaptureResult.Cancelled -> it.copy(capture = null)
                    ReadCaptureResult.Failed -> it.copy(capture = CaptureStatus.Failed)
                }
            }
        }
    }

    private fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        // 안내만 하는 줄은 빼고 저장하되, 오류 위치를 되찾을 수 있게 원래 위치를 함께 둔다.
        val targets = state.drafts.withIndex().mapNotNull { (index, draft) -> reader?.toForm(draft)?.let { index to it } }
        _uiState.update { it.copy(isSaving = true, failedIndex = null) }
        viewModelScope.launch {
            val result = submitTransactions(targets.map { it.second })
            _uiState.update {
                when (result) {
                    is SubmitTransactionsResult.Saved -> it.copy(isOpen = false, isSaving = false, text = "", drafts = emptyList(), capture = null)
                    is SubmitTransactionsResult.Failed -> it.copy(isSaving = false, failedIndex = targets[result.index].first)
                }
            }
            if (result is SubmitTransactionsResult.Saved) close()
        }
    }
}
