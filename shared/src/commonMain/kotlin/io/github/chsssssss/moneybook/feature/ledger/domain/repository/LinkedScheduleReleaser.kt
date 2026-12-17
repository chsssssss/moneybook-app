package io.github.chsssssss.moneybook.feature.ledger.domain.repository

/**
 * 확정 거래를 지우기 전에, 그 거래로 확정된 예정 거래의 연결을 푼다(정기 거래 기능이 구현).
 * 예정 거래는 다시 PENDING이 되어 "확인 필요"로 보인다. 거래 삭제와 같은 DB 트랜잭션 안에서 부른다.
 */
fun interface LinkedScheduleReleaser {
    suspend fun release(transactionId: String)

    companion object {
        val None = LinkedScheduleReleaser { }
    }
}
