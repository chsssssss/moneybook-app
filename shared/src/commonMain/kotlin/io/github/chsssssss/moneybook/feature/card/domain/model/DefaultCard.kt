package io.github.chsssssss.moneybook.feature.card.domain.model

/**
 * 처음 설치했을 때 넣는 기본 통장·카드. [id]는 고정값이라 시드를 여러 번 실행해도 중복되지 않는다.
 * 이름은 문자열 리소스에서 가져온다([DefaultCardNames]). 카드 혜택·실적 조건은 넣지 않는다.
 */
enum class DefaultCardItem(val id: String) {
    /** 체크카드 연결 계좌이자 신용카드 대금 출금 계좌. 초기 잔액 0원. */
    BANK_ACCOUNT("default-account-bank"),
    CHECK_CARD("default-card-check"),
    CREDIT_CARD("default-card-credit"),
}

/** 기본 통장·카드의 표시 이름(한국어 리소스). presentation 계층에서 구현한다. */
fun interface DefaultCardNames {
    suspend fun nameOf(item: DefaultCardItem): String
}
