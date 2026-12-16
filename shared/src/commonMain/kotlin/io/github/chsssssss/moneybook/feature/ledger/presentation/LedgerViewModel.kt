package io.github.chsssssss.moneybook.feature.ledger.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveLedgerReferenceDataUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveTransactionsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate

/** 같은 날짜의 거래 묶음(날짜 내림차순). */
data class LedgerDay(val date: LocalDate, val items: List<LedgerItem>)

/** 목록 한 줄. 이름은 표시용으로 미리 찾아 둔다(없는 ID면 null). */
data class LedgerItem(
    val transaction: Transaction,
    val categoryName: String?,
    val accountName: String?,
    val toAccountName: String?,
)

data class LedgerUiState(
    val isLoading: Boolean = true,
    val days: List<LedgerDay> = emptyList(),
)

/** 임시 거래 목록(최신순). 달력·일별·전체 내역은 다음 PR(phase3/calendar)에서 이 화면을 대신한다. */
class LedgerViewModel(
    observeTransactions: ObserveTransactionsUseCase,
    observeReferenceData: ObserveLedgerReferenceDataUseCase,
) : ViewModel() {
    val uiState: StateFlow<LedgerUiState> =
        combine(observeTransactions(), observeReferenceData()) { transactions, reference ->
            val accounts = reference.accounts.associate { it.id to it.name }
            val categories = reference.categories.associate { it.id to it.name }
            val items = transactions.map { transaction ->
                when (transaction) {
                    is Transaction.Expense -> LedgerItem(transaction, categories[transaction.categoryId], accountOf(transaction.payment, accounts), null)
                    is Transaction.Income -> LedgerItem(transaction, categories[transaction.categoryId], accounts[transaction.accountId], null)
                    is Transaction.Transfer -> LedgerItem(transaction, null, accounts[transaction.fromAccountId], accounts[transaction.toAccountId])
                    is Transaction.Refund -> LedgerItem(transaction, categories[transaction.categoryId], accountOf(transaction.payment, accounts), null)
                    is Transaction.CardPayment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
                    is Transaction.BalanceAdjustment -> LedgerItem(transaction, null, accounts[transaction.accountId], null)
                }
            }
            LedgerUiState(
                isLoading = false,
                days = items.groupBy { it.transaction.date }.map { (date, list) -> LedgerDay(date, list) },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedgerUiState())

    private fun accountOf(payment: PaymentMethod, accounts: Map<String, String>): String? =
        when (payment) {
            is PaymentMethod.Account -> accounts[payment.accountId]
            is PaymentMethod.CheckCard -> accounts[payment.accountId]
            is PaymentMethod.CreditCard -> null
        }
}
