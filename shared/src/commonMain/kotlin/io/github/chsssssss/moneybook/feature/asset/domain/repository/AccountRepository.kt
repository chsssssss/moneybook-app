package io.github.chsssssss.moneybook.feature.asset.domain.repository

import io.github.chsssssss.moneybook.core.model.Account
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    /** 비활성 계좌를 포함한 전체 계좌(정렬 순서). */
    fun observeAccounts(): Flow<List<Account>>

    suspend fun getAccounts(): List<Account>

    suspend fun findById(id: String): Account?

    suspend fun insert(account: Account)

    suspend fun update(account: Account)
}
