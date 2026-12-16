package io.github.chsssssss.moneybook.feature.ledger.data.repository

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.ledger.data.local.LedgerTransactionDao
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.ledger.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTransactionRepository(private val dao: LedgerTransactionDao) : TransactionRepository {
    override fun observeAll(): Flow<List<Transaction>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun findById(id: String): Transaction? = dao.findById(id)?.toDomain()

    override suspend fun refundTotal(originalId: String, excludeRefundId: String): Long =
        dao.refundTotal(originalId, excludeRefundId)

    override suspend fun insert(transaction: Transaction) = dao.insert(transaction.toEntity())

    override suspend fun update(transaction: Transaction) = dao.update(transaction.toEntity())

    override suspend fun delete(id: String) = dao.deleteById(id)
}
