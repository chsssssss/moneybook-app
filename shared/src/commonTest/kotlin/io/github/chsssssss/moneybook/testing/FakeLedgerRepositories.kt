package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.Category
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CategoryRepository
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** UseCase·ViewModel 단위 테스트용 메모리 저장소. 트랜잭션은 호출 횟수만 센다. */
class FakeTransactionRunner : TransactionRunner {
    var calls = 0
        private set

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        calls++
        return block()
    }
}

class FakeAccountRepository(initial: List<Account> = emptyList()) : AccountRepository {
    val state = MutableStateFlow(initial.associateBy { it.id })
    override fun observeAccounts(): Flow<List<Account>> = state.map { it.values.toList() }
    override suspend fun getAccounts(): List<Account> = state.value.values.toList()
    override suspend fun findById(id: String): Account? = state.value[id]
    override suspend fun insert(account: Account) { state.value += account.id to account }
    override suspend fun update(account: Account) { state.value += account.id to account }
}

class FakeCategoryRepository(initial: List<Category> = emptyList()) : CategoryRepository {
    val state = MutableStateFlow(initial.associateBy { it.id })
    override fun observeCategories(): Flow<List<Category>> = state.map { it.values.toList() }
    override suspend fun getCategories(): List<Category> = state.value.values.toList()
    override suspend fun count(): Int = state.value.size
    override suspend fun insert(category: Category) { state.value += category.id to category }
    override suspend fun insertIfAbsent(categories: List<Category>) {
        state.value += categories.filter { it.id !in state.value }.associateBy { it.id }
    }
    override suspend fun update(category: Category) { state.value += category.id to category }
}

class FakeTransactionRepository(initial: List<Transaction> = emptyList()) : TransactionRepository {
    val state = MutableStateFlow(initial.associateBy { it.id })
    override fun observeAll(): Flow<List<Transaction>> = state.map { it.values.toList() }
    override fun observeBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<Transaction>> =
        state.map { map -> map.values.filter { it.date in start..endInclusive }.sortedWith(compareBy({ it.date }, { it.createdAt })) }
    override fun observeEarliestDate(): Flow<LocalDate?> = state.map { map -> map.values.minOfOrNull { it.date } }
    override fun observeTransactionDates(): Flow<Set<LocalDate>> = state.map { map -> map.values.mapTo(mutableSetOf()) { it.date } }
    override suspend fun findById(id: String): Transaction? = state.value[id]
    override suspend fun getByCard(cardId: String): List<Transaction> = state.value.values.filter { t ->
        when (t) {
            is Transaction.Expense -> t.payment.cardIdOrNull() == cardId
            is Transaction.Refund -> t.payment.cardIdOrNull() == cardId
            is Transaction.CardPayment -> t.cardId == cardId
            else -> false
        }
    }.sortedWith(compareBy({ it.date }, { it.createdAt }))
    private fun PaymentMethod.cardIdOrNull(): String? = when (this) {
        is PaymentMethod.CreditCard -> cardId
        is PaymentMethod.CheckCard -> cardId
        else -> null
    }
    override suspend fun refundTotal(originalId: String, excludeRefundId: String): Long =
        state.value.values.filterIsInstance<Transaction.Refund>()
            .filter { it.originalTransactionId == originalId && it.id != excludeRefundId }
            .sumOf { it.amount }
    override suspend fun insert(transaction: Transaction) { state.value += transaction.id to transaction }
    override suspend fun update(transaction: Transaction) { state.value += transaction.id to transaction }
    override suspend fun setRefundsExcluded(originalId: String, excluded: Boolean) {
        state.value = state.value.mapValues { (_, t) ->
            if (t is Transaction.Refund && t.originalTransactionId == originalId) t.copy(excludedFromStats = excluded) else t
        }
    }
    override suspend fun setRefundsTaxTreatment(originalId: String, treatment: TaxTreatment) {
        state.value = state.value.mapValues { (_, t) ->
            if (t is Transaction.Refund && t.originalTransactionId == originalId) t.copy(taxTreatment = treatment) else t
        }
    }
    override suspend fun delete(id: String) {
        state.value -= id
        tags.value -= id
    }

    val tags = MutableStateFlow<Map<String, PerformanceTag>>(emptyMap())
    override suspend fun findPerformanceTag(id: String): PerformanceTag = tags.value[id] ?: PerformanceTag.None
    override suspend fun setPerformanceTag(id: String, tag: PerformanceTag) {
        tags.value = if (tag == PerformanceTag.None) tags.value - id else tags.value + (id to tag)
    }
    override fun observePerformanceTags(): Flow<Map<String, PerformanceTag>> = tags
}

class FakeSettingsRepository : SettingsRepository {
    val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val monthStartDay = MutableStateFlow(1)
    override fun observeThemeMode(): Flow<ThemeMode> = themeMode
    override suspend fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
    }
    override fun observeMonthStartDay(): Flow<Int> = monthStartDay
    override suspend fun setMonthStartDay(day: Int) {
        monthStartDay.value = day
    }
    val entryReminder = MutableStateFlow(EntryReminder())
    override fun observeEntryReminder(): Flow<EntryReminder> = entryReminder
    override suspend fun setEntryReminderEnabled(enabled: Boolean) {
        entryReminder.value = entryReminder.value.copy(enabled = enabled)
    }
    override suspend fun setEntryReminderTime(time: LocalTime) {
        entryReminder.value = entryReminder.value.copy(time = time)
    }
}
