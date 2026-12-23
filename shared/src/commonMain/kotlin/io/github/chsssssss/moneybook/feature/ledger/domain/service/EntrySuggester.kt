package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.CategoryType
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntryPayment
import io.github.chsssssss.moneybook.feature.ledger.domain.model.EntrySuggestion
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.PaymentCard

/** 예전에 같은 이름으로 쓴 거래의 카테고리·결제수단(이름마다 가장 최근에 입력한 것). */
class EntryHistory private constructor(private val latest: Map<Pair<CategoryType, String>, Used>) {
    data class Used(val categoryId: String, val payment: EntryPayment)

    fun find(type: CategoryType, name: String): Used? = latest[type to normalizeEntryText(name)]

    companion object {
        val Empty = EntryHistory(emptyMap())

        /** 지출·수입만 본다. 내용이 빈 거래는 세지 않는다. 최근 기준은 거래 날짜가 아니라 입력 시각이다. */
        fun from(transactions: Iterable<Transaction>): EntryHistory {
            val latest = HashMap<Pair<CategoryType, String>, Used>()
            transactions.sortedWith(compareBy<Transaction> { it.createdAt }.thenBy { it.id }).forEach { transaction ->
                val name = normalizeEntryText(transaction.description)
                if (name.isEmpty()) return@forEach
                when (transaction) {
                    is Transaction.Expense ->
                        latest[CategoryType.EXPENSE to name] = Used(transaction.categoryId, transaction.payment.toEntryPayment())
                    is Transaction.Income ->
                        latest[CategoryType.INCOME to name] = Used(transaction.categoryId, EntryPayment.Account(transaction.accountId))
                    is Transaction.Transfer, is Transaction.Refund, is Transaction.CardPayment, is Transaction.BalanceAdjustment -> Unit
                }
            }
            return EntryHistory(latest)
        }

        private fun PaymentMethod.toEntryPayment(): EntryPayment = when (this) {
            is PaymentMethod.Account -> EntryPayment.Account(accountId)
            is PaymentMethod.CheckCard -> EntryPayment.Card(cardId)
            is PaymentMethod.CreditCard -> EntryPayment.Card(cardId)
        }
    }
}

/**
 * [ParsedLine]의 남은 글에서 유형·이름·카테고리·결제수단을 찾는다. 활성 계좌·카드·카테고리만 고른다.
 *
 * - 카테고리: 적은 이름 → 예전에 같은 이름으로 쓴 것 → [EntryKeywords] → 비움
 * - 결제수단: 적은 이름 → 예전에 같은 이름으로 쓴 것 → 비움. 결제수단을 적었는데 어느 것인지 정할 수 없으면
 *   예전 기록으로 채우지 않고 비운다.
 */
class EntrySuggester(
    accounts: List<Account>,
    categories: List<Category>,
    cards: List<PaymentCard>,
    private val history: EntryHistory,
) {
    private val categories = categories.filter { it.isActive }
    private val activeIds = this.categories.mapTo(HashSet()) { it.id }
    private val payments: List<Named> =
        cards.filter { it.isActive }.map { Named(normalizeEntryText(it.name), EntryPayment.Card(it.id)) } +
            accounts.filter { it.isActive }.map { Named(normalizeEntryText(it.name), EntryPayment.Account(it.id)) }
    private val activePayments = payments.mapTo(HashSet()) { it.payment }
    private val generic: Map<String, List<EntryPayment>> = mapOf(
        "신용카드" to cards.filter { it.isActive && it.kind == CardKind.CREDIT }.map { EntryPayment.Card(it.id) },
        "체크카드" to cards.filter { it.isActive && it.kind == CardKind.CHECK }.map { EntryPayment.Card(it.id) },
        "현금" to accounts.filter { it.isActive && it.type == AccountType.CASH }.map { EntryPayment.Account(it.id) },
    )

    fun suggest(line: ParsedLine): EntrySuggestion {
        val words = line.text.split(' ').filter { it.isNotEmpty() }
        val tokens = words.map(::normalizeEntryText)
        val type = if (line.hasPlus || EntryKeywords.isIncome(tokens)) CategoryType.INCOME else CategoryType.EXPENSE

        val mentions = CategoryType.entries.associateWith { findPayment(tokens, it) }
        val categoryMention = CategoryType.entries.associateWith { findCategory(tokens, it) }
        val used = listOfNotNull(mentions[type]?.range, categoryMention[type]?.takeIf { it.isFullName }?.range).flatten().toSet()
        // 카드·카테고리 이름만 적은 줄은 이름이 비지 않게 그대로 둔다.
        val name = words.filterIndexed { index, _ -> index !in used }.joinToString(" ").ifEmpty { line.text }

        return EntrySuggestion(
            raw = line.raw,
            range = line.range,
            date = line.date,
            amount = line.amount,
            type = type,
            name = name,
            categoryIds = CategoryType.entries.mapNotNull { t ->
                val id = categoryMention[t]?.categoryId
                    ?: history.find(t, name)?.categoryId?.takeIf { it in activeIds }
                    ?: EntryKeywords.categoryOf(tokens, t)?.id?.takeIf { it in activeIds }
                id?.let { t to it }
            }.toMap(),
            payments = CategoryType.entries.mapNotNull { t ->
                val mention = mentions[t]
                val payment = if (mention != null) mention.payment else history.find(t, name)?.payment?.takeIf { it in activePayments }
                payment?.let { t to it }
            }.toMap(),
            unsupported = EntryKeywords.unsupported(tokens),
            hasSeveralAmounts = line.hasSeveralAmounts,
        )
    }

    private class Named(val name: String, val payment: EntryPayment)

    /** @property payment 적기는 했지만 하나로 정할 수 없으면 null */
    private class PaymentMention(val payment: EntryPayment?, val range: IntRange)

    private class CategoryMention(val categoryId: String, val range: IntRange, val isFullName: Boolean)

    private fun findPayment(tokens: List<String>, type: CategoryType): PaymentMention? {
        val usable = payments.filter { type == CategoryType.EXPENSE || it.payment is EntryPayment.Account }
        return spans(tokens).firstNotNullOfOrNull { (range, joined) ->
            val candidates = listOf(joined, joined.removeSuffix("으로"), joined.removeSuffix("로")).distinct()
            candidates.firstNotNullOfOrNull { text -> matchPayment(text, usable, type) }?.let { PaymentMention(it.payment, range) }
        }
    }

    private class Match(val payment: EntryPayment?)

    private fun matchPayment(text: String, usable: List<Named>, type: CategoryType): Match? {
        if (text.isEmpty()) return null
        val exact = usable.filter { it.name == text }
        if (exact.isNotEmpty()) return Match(exact.singleOrNull()?.payment)
        generic[text]?.let { options ->
            val allowed = options.filter { type == CategoryType.EXPENSE || it is EntryPayment.Account }
            return if (allowed.isEmpty() && type == CategoryType.INCOME) null else Match(allowed.singleOrNull())
        }
        // "현대카드"라고만 적어도 "현대카드 M"을 찾는다. 가게 이름과 헷갈리지 않게 결제수단 말로 끝날 때만.
        if (PAYMENT_ENDINGS.none { text.endsWith(it) && text.length > it.length }) return null
        val prefixed = usable.filter { it.name.startsWith(text) }
        return if (prefixed.isEmpty()) null else Match(prefixed.singleOrNull()?.payment)
    }

    private fun findCategory(tokens: List<String>, type: CategoryType): CategoryMention? {
        val candidates = categories.filter { it.type == type }
        return spans(tokens).firstNotNullOfOrNull { (range, joined) ->
            candidates.firstOrNull { normalizeEntryText(it.name) == joined }?.let { CategoryMention(it.id, range, isFullName = true) }
        } ?: spans(tokens).firstNotNullOfOrNull { (range, joined) ->
            // "카페·간식"은 "카페"나 "간식"만 적어도 찾는다.
            candidates.firstOrNull { category ->
                val parts = normalizeEntryText(category.name).split('·', '/', ',')
                parts.size > 1 && joined.length >= MIN_PART_LENGTH && joined in parts
            }?.let { CategoryMention(it.id, range, isFullName = false) }
        }
    }

    /** 이어진 낱말 묶음을 긴 것부터, 길이가 같으면 뒤쪽부터. 예) "신한 체크 카드" → 3개, 2개, 1개 묶음 */
    private fun spans(tokens: List<String>): Sequence<Pair<IntRange, String>> = sequence {
        for (size in minOf(tokens.size, MAX_NAME_WORDS) downTo 1) {
            for (start in tokens.size - size downTo 0) {
                yield((start until start + size) to tokens.subList(start, start + size).joinToString(""))
            }
        }
    }

    private companion object {
        val PAYMENT_ENDINGS = listOf("카드", "은행", "뱅크", "통장", "페이")
        const val MIN_PART_LENGTH = 2
        const val MAX_NAME_WORDS = 5
    }
}
