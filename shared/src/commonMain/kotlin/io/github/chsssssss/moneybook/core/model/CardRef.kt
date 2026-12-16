package io.github.chsssssss.moneybook.core.model

enum class CardKind { CHECK, CREDIT }

/**
 * 거래 검증에 필요한 카드 정보만 담은 참조.
 * 사용자 카드 전체 모델(UserCard)은 Phase 5에서 만들고, 그 모델에서 이 값으로 변환한다.
 */
data class CardRef(
    val id: String,
    val kind: CardKind,
    val isActive: Boolean,
)
