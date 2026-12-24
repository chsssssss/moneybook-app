package io.github.chsssssss.moneybook.feature.ledger.data.repository

import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.data.local.LedgerTransactionDao
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.performanceTagOf
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toColumns
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

class RoomTransactionRepository(private val dao: LedgerTransactionDao) : TransactionRepository {
    override fun observeAll(): Flow<List<Transaction>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeBetween(start: LocalDate, endInclusive: LocalDate): Flow<List<Transaction>> =
        dao.observeBetween(start, endInclusive).map { list -> list.map { it.toDomain() } }

    override fun observeEarliestDate(): Flow<LocalDate?> =
        dao.observeEarliestDate().map { it?.let(LocalDate::parse) }

    override fun observeTransactionDates(): Flow<Set<LocalDate>> =
        dao.observeDistinctDates().map { list -> list.mapTo(mutableSetOf(), LocalDate::parse) }

    override suspend fun findById(id: String): Transaction? = dao.findById(id)?.toDomain()

    override suspend fun getByCard(cardId: String): List<Transaction> = dao.findByCard(cardId).map { it.toDomain() }

    override suspend fun refundTotal(originalId: String, excludeRefundId: String): Long =
        dao.refundTotal(originalId, excludeRefundId)

    override suspend fun insert(transaction: Transaction) = dao.insert(transaction.toEntity())

    /** 엔티티 매핑은 태그를 기본값으로 채우므로, 저장된 태그를 다시 넣어 덮어쓰지 않게 한다. */
    override suspend fun update(transaction: Transaction) {
        val existing = dao.findById(transaction.id)
        val entity = transaction.toEntity()
        dao.update(
            if (existing == null) {
                entity
            } else {
                entity.copy(performanceOverride = existing.performanceOverride, exclusionTags = existing.exclusionTags)
            },
        )
    }

    override suspend fun findPerformanceTag(id: String): PerformanceTag =
        dao.findById(id)?.let { performanceTagOf(it.performanceOverride, it.exclusionTags) } ?: PerformanceTag.None

    override suspend fun setPerformanceTag(id: String, tag: PerformanceTag) {
        val (override, tags) = tag.toColumns()
        dao.updatePerformanceTag(id, override, tags)
    }

    override fun observePerformanceTags(): Flow<Map<String, PerformanceTag>> =
        dao.observePerformanceTags().map { rows ->
            rows.associate { it.id to performanceTagOf(it.performanceOverride, it.exclusionTags) }
        }

    override suspend fun setRefundsExcluded(originalId: String, excluded: Boolean) =
        dao.setRefundsExcluded(originalId, excluded)

    override suspend fun setRefundsTaxTreatment(originalId: String, treatment: TaxTreatment) =
        dao.setRefundsTaxTreatment(originalId, treatment.name)

    override suspend fun delete(id: String) = dao.deleteById(id)
}
