package io.github.chsssssss.moneybook.feature.savings.domain.repository

import kotlinx.datetime.LocalDate

/** 월 납입 반복 이체 규칙의 내용. 매달 [firstDate]의 일자에 [amount]원을 이체한다. */
data class SavingsPaymentPlan(
    val name: String,
    val fromAccountId: String,
    val toAccountId: String,
    val amount: Long,
    val firstDate: LocalDate,
    val lastDate: LocalDate,
)

/**
 * 예적금 월 납입을 반복 거래 기능에 맡기는 창구. 구현은 반복 거래 기능에 있다.
 * 모든 함수는 호출하는 UseCase의 DB 트랜잭션 안에서 실행된다(직접 트랜잭션을 열지 않는다).
 */
interface SavingsPaymentRules {
    /** 반복 이체 규칙을 만들고 예정 거래를 생성한다. 만든 규칙 ID를 돌려준다. */
    suspend fun create(plan: SavingsPaymentPlan): String

    /**
     * 규칙을 종료하고 [cancelFrom] 이후(당일 포함) 대기 중인 회차를 취소한다.
     * 확정된 거래는 바꾸지 않는다. 규칙이 없거나 이미 종료됐으면 대기 회차만 정리한다.
     */
    suspend fun end(ruleId: String, cancelFrom: LocalDate)
}
