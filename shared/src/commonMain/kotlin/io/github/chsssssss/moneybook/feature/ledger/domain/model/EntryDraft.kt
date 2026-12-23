package io.github.chsssssss.moneybook.feature.ledger.domain.model

import io.github.chsssssss.moneybook.core.model.CategoryType
import kotlinx.datetime.LocalDate

/** 여러 줄 입력에서 고른 결제수단. 수입은 [Account]만 쓴다. */
sealed interface EntryPayment {
    data class Account(val accountId: String) : EntryPayment
    data class Card(val cardId: String) : EntryPayment
}

/** 한 줄 입력으로 만들 수 없는 거래. 지출도 수입도 아니거나(이체·카드 대금) 원거래가 필요해(환불) 저장하지 않고 안내만 한다. */
enum class UnsupportedEntry { REFUND, TRANSFER, CARD_PAYMENT }

/**
 * 글 한 줄에서 읽어 낸 값. 못 찾은 항목은 null이다(추측해서 채우지 않는다).
 *
 * @property raw 앞뒤 공백을 뺀 원문
 * @property range 전체 입력 글에서 이 줄의 위치(줄을 지울 때 쓴다)
 * @property type 지출 또는 수입
 * @property categoryIds 유형별로 찾은 카테고리(유형을 바꿔도 다시 읽지 않게 둘 다 구해 둔다)
 * @property payments 유형별로 찾은 결제수단
 * @property hasSeveralAmounts 금액으로 보이는 숫자가 둘 이상이라 줄을 나눠야 할 수 있음
 */
data class EntrySuggestion(
    val raw: String,
    val range: IntRange,
    val date: LocalDate,
    val amount: Long?,
    val type: CategoryType,
    val name: String,
    val categoryIds: Map<CategoryType, String> = emptyMap(),
    val payments: Map<CategoryType, EntryPayment> = emptyMap(),
    val unsupported: UnsupportedEntry? = null,
    val hasSeveralAmounts: Boolean = false,
)

/** 사용자가 직접 고친 값. null이면 [EntrySuggestion]의 값을 쓴다. */
data class EntryEdits(
    val date: LocalDate? = null,
    val amount: Long? = null,
    val type: CategoryType? = null,
    val name: String? = null,
    val categoryId: String? = null,
    val payment: EntryPayment? = null,
)

/** 저장 전 거래 후보 1건 = 읽어 낸 값 + 사용자가 고친 값(고친 값이 우선). */
data class EntryDraft(val suggestion: EntrySuggestion, val edits: EntryEdits = EntryEdits()) {
    val date: LocalDate get() = edits.date ?: suggestion.date
    val amount: Long? get() = edits.amount ?: suggestion.amount
    val type: CategoryType get() = edits.type ?: suggestion.type
    val name: String get() = edits.name ?: suggestion.name
    val categoryId: String? get() = edits.categoryId ?: suggestion.categoryIds[type]
    val payment: EntryPayment? get() = edits.payment ?: suggestion.payments[type]
    val unsupported: UnsupportedEntry? get() = suggestion.unsupported
    val isSavable: Boolean get() = unsupported == null

    /** 저장하려면 직접 채워야 하는 항목. */
    val missing: Set<TransactionFormField>
        get() = if (!isSavable) emptySet() else buildSet {
            if (amount == null) add(TransactionFormField.AMOUNT)
            if (categoryId == null) add(TransactionFormField.CATEGORY)
            if (payment == null) add(TransactionFormField.ACCOUNT)
        }

    /** 유형을 바꾼다. 카테고리는 유형마다 다르므로 고른 값을 버리고, 수입이면 고른 카드도 버린다. */
    fun withType(type: CategoryType): EntryDraft {
        if (type == this.type) return this
        val payment = edits.payment.takeUnless { type == CategoryType.INCOME && it is EntryPayment.Card }
        return copy(edits = edits.copy(type = type, categoryId = null, payment = payment))
    }

    /** 저장할 입력 값. 금액이 없거나 저장할 수 없는 줄이면 null. */
    fun toForm(): TransactionForm? {
        val amount = amount ?: return null
        if (!isSavable) return null
        val accountId = (payment as? EntryPayment.Account)?.accountId
        return when (type) {
            CategoryType.EXPENSE -> TransactionForm.Expense(
                amount = amount,
                date = date,
                accountId = accountId,
                categoryId = categoryId,
                description = name,
                cardId = (payment as? EntryPayment.Card)?.cardId,
            )
            CategoryType.INCOME -> TransactionForm.Income(amount, date, accountId, categoryId, name)
        }
    }

    companion object {
        /**
         * 글이 바뀌어 다시 읽은 [next]에 이전 후보의 고친 값을 옮긴다.
         *
         * - 앞에서부터, 뒤에서부터 원문이 같은 줄은 고친 값을 그대로 옮긴다.
         * - 가운데 바뀐 줄은 줄 수가 같을 때만(그 줄을 고쳐 쓰는 중) 순서대로 옮긴다. 이때 글에서 읽은 값이
         *   달라진 항목은 새로 적은 값이 우선이라 고친 값을 버린다.
         */
        fun merge(previous: List<EntryDraft>, next: List<EntrySuggestion>): List<EntryDraft> {
            val shorter = minOf(previous.size, next.size)
            var head = 0
            while (head < shorter && previous[head].suggestion.raw == next[head].raw) head++
            var tail = 0
            while (tail < shorter - head && previous[previous.lastIndex - tail].suggestion.raw == next[next.lastIndex - tail].raw) tail++
            return next.mapIndexed { index, suggestion ->
                val old = when {
                    index < head || previous.size == next.size -> previous[index]
                    index >= next.size - tail -> previous[previous.size - (next.size - index)]
                    else -> null
                }
                when {
                    old == null -> EntryDraft(suggestion)
                    old.suggestion.raw == suggestion.raw -> EntryDraft(suggestion, old.edits)
                    else -> EntryDraft(suggestion, carry(old, suggestion))
                }
            }
        }

        private fun carry(old: EntryDraft, next: EntrySuggestion): EntryEdits {
            val before = old.suggestion
            val sameType = before.type == next.type
            return EntryEdits(
                date = old.edits.date.takeIf { before.date == next.date },
                amount = old.edits.amount.takeIf { before.amount == next.amount },
                type = old.edits.type.takeIf { sameType },
                name = old.edits.name.takeIf { before.name == next.name },
                categoryId = old.edits.categoryId.takeIf { sameType && before.categoryIds == next.categoryIds },
                payment = old.edits.payment.takeIf { sameType && before.payments == next.payments },
            )
        }
    }
}
