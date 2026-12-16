package io.github.chsssssss.moneybook.core.util

/**
 * 여러 저장소 호출을 하나의 DB 트랜잭션으로 묶는다. 도메인(UseCase)은 이 인터페이스만 알고,
 * Room 구현은 `core/database`에 있다. [block]이 예외를 던지면 모두 되돌린다.
 */
interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
