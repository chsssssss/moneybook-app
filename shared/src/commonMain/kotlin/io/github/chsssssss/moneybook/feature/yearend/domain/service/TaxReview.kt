package io.github.chsssssss.moneybook.feature.yearend.domain.service

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.service.normalizeEntryText
import kotlinx.datetime.LocalDate

/**
 * 내용이 같아 한 번에 확인하는 지출.
 *
 * @property description 가장 최근 기록에 적은 내용
 * @property categoryId 가장 최근 기록의 카테고리
 * @property guess 미리 고를 종류와 그 까닭
 */
data class TaxReviewGroup(
    val description: String,
    val categoryId: String,
    val transactionIds: List<String>,
    val totalAmount: Long,
    val latestDate: LocalDate,
    val guess: TaxPurposeGuess,
)

object TaxReview {
    /**
     * 확인할 지출을 최근 것부터 돌려준다.
     *
     * 종류를 고르지 않은 카드 지출 가운데 내용만으로 정할 수 없거나, 내용으로 짐작한 종류가 지금 계산되는 종류와 다른 것이다.
     * 현금·계좌 지출은 현금영수증을 받았는지 알 수 없어 넣지 않는다.
     */
    fun find(transactions: List<Transaction>, reader: TaxPurposeReader): List<TaxReviewGroup> =
        transactions.asSequence()
            .filterIsInstance<Transaction.Expense>()
            .filter { it.taxTreatment == TaxTreatment.AUTO && it.payment !is PaymentMethod.Account }
            .mapNotNull { expense ->
                val guess = reader.guess(expense.description, expense.categoryId) ?: return@mapNotNull null
                val isSettled = guess.decided == reader.defaultFor(expense.categoryId)
                if (isSettled) null else expense to guess
            }
            .groupBy { (expense, guess) -> normalizeEntryText(expense.description) to guess.treatment }
            .values
            .map { group ->
                val (latest, guess) = group.maxWith(compareBy({ it.first.date }, { it.first.createdAt }))
                TaxReviewGroup(
                    description = latest.description.trim(),
                    categoryId = latest.categoryId,
                    transactionIds = group.map { it.first.id },
                    totalAmount = group.sumOf { it.first.amount },
                    latestDate = latest.date,
                    guess = guess,
                )
            }
            .sortedByDescending { it.latestDate }
}
