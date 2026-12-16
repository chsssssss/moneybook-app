package io.github.chsssssss.moneybook.core.database

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import io.github.chsssssss.moneybook.core.util.TransactionRunner

/** 쓰기 연결에서 IMMEDIATE 트랜잭션을 연다. 블록 안의 DAO 호출은 같은 연결·트랜잭션을 쓴다. */
class RoomTransactionRunner(private val database: AppDatabase) : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T =
        database.useWriterConnection { connection ->
            connection.immediateTransaction { block() }
        }
}
