package io.github.chsssssss.moneybook.feature.asset.data.repository

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.feature.asset.data.local.AccountDao
import io.github.chsssssss.moneybook.feature.asset.data.mapper.toDomain
import io.github.chsssssss.moneybook.feature.asset.data.mapper.toEntity
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAccountRepository(private val dao: AccountDao) : AccountRepository {
    override fun observeAccounts(): Flow<List<Account>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAccounts(): List<Account> = dao.getAll().map { it.toDomain() }

    override suspend fun findById(id: String): Account? = dao.findById(id)?.toDomain()

    override suspend fun insert(account: Account) = dao.insert(account.toEntity())

    override suspend fun update(account: Account) = dao.update(account.toEntity())
}
