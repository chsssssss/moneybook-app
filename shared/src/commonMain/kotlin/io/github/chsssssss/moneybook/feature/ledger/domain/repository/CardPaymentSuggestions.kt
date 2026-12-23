package io.github.chsssssss.moneybook.feature.ledger.domain.repository

import kotlinx.datetime.LocalDate

/**
 * 카드 대금 상환 입력의 처음 값(ACCOUNTING_RULES 5.5). 모두 사용자가 고칠 수 있는 제안이다.
 *
 * @property amount 제안 금액(양수). 이용기간을 모르거나 갚을 금액이 없으면 null.
 * @property billedPeriod [amount]가 어느 이용기간의 청구분인지. [amount]가 null이면 null.
 * @property date 제안 날짜. 청구분의 결제일이 지났으면 결제일, 아니면 오늘.
 * @property accountId 카드에 등록한 대금 출금 계좌.
 * @property unpaidAmount 오늘까지의 미상환 총액. 음수면 초과 상환.
 */
data class CardPaymentSuggestion(
    val amount: Long?,
    val billedPeriod: ClosedRange<LocalDate>?,
    val date: LocalDate,
    val accountId: String?,
    val unpaidAmount: Long,
)

/** 카드 대금 상환 제안. 카드 기능이 제공한다(Koin). */
fun interface CardPaymentSuggestions {
    /** 신용카드가 아니거나 카드가 없으면 null. */
    suspend fun suggest(cardId: String): CardPaymentSuggestion?

    companion object {
        val None = CardPaymentSuggestions { null }
    }
}
